package com.eldercare.module.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eldercare.common.exception.BusinessException;
import com.eldercare.common.result.ErrorCode;
import com.eldercare.common.util.GeoDistanceUtil;
import com.eldercare.module.auth.entity.SysUser;
import com.eldercare.module.auth.mapper.SysUserMapper;
import com.eldercare.module.elder.entity.ElderProfile;
import com.eldercare.module.elder.entity.VolunteerProfile;
import com.eldercare.module.elder.mapper.ElderProfileMapper;
import com.eldercare.module.elder.mapper.VolunteerProfileMapper;
import com.eldercare.module.order.entity.ServiceCategory;
import com.eldercare.module.order.entity.ServiceOrder;
import com.eldercare.module.order.mapper.ServiceCategoryMapper;
import com.eldercare.module.order.mapper.ServiceOrderMapper;
import com.eldercare.module.system.entity.CommunityGrid;
import com.eldercare.module.system.mapper.CommunityGridMapper;
import com.eldercare.module.system.service.SysConfigService;
import com.eldercare.security.LoginUser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 多属性加权可解释智能推荐派单引擎（离线 Haversine 球面距离 + 4 维度动态权重打分）
 */
@Service
@RequiredArgsConstructor
public class RecommendDispatchService {

    private final ServiceOrderMapper orderMapper;
    private final ServiceCategoryMapper categoryMapper;
    private final ElderProfileMapper elderProfileMapper;
    private final VolunteerProfileMapper volunteerProfileMapper;
    private final SysUserMapper userMapper;
    private final CommunityGridMapper gridMapper;
    private final SysConfigService sysConfigService;
    private final ObjectMapper objectMapper;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Weights {
        private double distance;
        private double skill;
        private double rating;
        private double load;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScoreBreakdown {
        private double distanceScore;
        private double distanceWeighted;
        private double skillScore;
        private double skillWeighted;
        private double ratingScore;
        private double ratingWeighted;
        private double loadScore;
        private double loadWeighted;
    }

    @Data
    public static class CandidateVO {
        private Long volunteerUserId;
        private String realName;
        private String homeGridName;
        private List<String> skillTags;
        private double distanceKm;
        private double avgRating;
        private int activeOrderCount;
        private int violationCount;
        private double totalScore;
        private ScoreBreakdown scoreBreakdown;
    }

    /**
     * 纯函数计算单个候选志愿者的四维归一化与加权总分（百分制），便于单元测试与算法对比实验直接调用
     */
    public static ScoreBreakdown computeScore(double distanceKm, double maxDistanceKm,
                                              String requiredSkill, List<String> volunteerSkills,
                                              double avgRating, int violationCount,
                                              int activeOrders, int maxActiveOrders,
                                              Weights w) {
        double dScore = Math.max(0.0, 1.0 - distanceKm / Math.max(0.1, maxDistanceKm));

        double kScore;
        if (requiredSkill == null || requiredSkill.isBlank()) {
            kScore = 1.0;
        } else if (volunteerSkills != null && volunteerSkills.contains(requiredSkill)) {
            kScore = 1.0;
        } else if (volunteerSkills != null && (volunteerSkills.contains("COMPANION") || volunteerSkills.contains("HOUSEKEEPING"))) {
            kScore = 0.5;
        } else {
            kScore = 0.2;
        }

        double rawRatingScore = Math.min(1.0, Math.max(0.0, avgRating / 5.0));
        double rScore = Math.max(0.0, rawRatingScore - violationCount * 0.05);

        double lScore = Math.max(0.0, 1.0 - (double) activeOrders / Math.max(1, maxActiveOrders));

        return new ScoreBreakdown(
                round3(dScore), round2(dScore * w.getDistance() * 100.0),
                round3(kScore), round2(kScore * w.getSkill() * 100.0),
                round3(rScore), round2(rScore * w.getRating() * 100.0),
                round3(lScore), round2(lScore * w.getLoad() * 100.0)
        );
    }

    public Map<String, Object> recommendForOrder(Long orderId) {
        return recommendForOrder(orderId, null);
    }

    public Map<String, Object> recommendForOrder(Long orderId, LoginUser operator) {
        ServiceOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "工单不存在");
        }
        if (operator != null && operator.hasRole("ROLE_GRID_WORKER") && !operator.hasRole("ROLE_ADMIN")) {
            if (operator.getGridId() == null || !Objects.equals(operator.getGridId(), order.getServiceGridId())) {
                throw new BusinessException(ErrorCode.GRID_SCOPE_DENIED);
            }
        }
        ServiceCategory category = categoryMapper.selectById(order.getCategoryId());
        ElderProfile elder = elderProfileMapper.selectById(order.getElderId());

        Weights weights = new Weights(
                sysConfigService.getDouble("dispatch.weight.distance", 0.35),
                sysConfigService.getDouble("dispatch.weight.skill", 0.30),
                sysConfigService.getDouble("dispatch.weight.rating", 0.20),
                sysConfigService.getDouble("dispatch.weight.load", 0.15)
        );
        double maxDistanceKm = sysConfigService.getDouble("dispatch.max_distance_km", 5.0);
        int maxActiveOrders = sysConfigService.getInt("order.volunteer.max_active", 3);

        List<VolunteerProfile> profiles = volunteerProfileMapper.selectList(
                new LambdaQueryWrapper<VolunteerProfile>()
                        .eq(VolunteerProfile::getAvailableStatus, 1)
                        .lt(VolunteerProfile::getActiveOrderCount, maxActiveOrders));

        if (profiles.isEmpty()) {
            return buildResponse(order, category, weights, List.of());
        }

        Set<Long> userIds = profiles.stream().map(VolunteerProfile::getUserId).collect(Collectors.toSet());
        Map<Long, SysUser> userMap = userMapper.selectBatchIds(userIds).stream()
                .filter(u -> u.getStatus() != null && u.getStatus() == 1)
                .collect(Collectors.toMap(SysUser::getId, u -> u));
        Map<Long, String> gridMap = gridMapper.selectList(null).stream()
                .collect(Collectors.toMap(CommunityGrid::getId, CommunityGrid::getGridName, (a, b) -> a));

        List<CandidateVO> candidates = new ArrayList<>();
        for (VolunteerProfile vp : profiles) {
            SysUser user = userMap.get(vp.getUserId());
            if (user == null) {
                continue;
            }
            if (elder != null && Objects.equals(elder.getUserId(), vp.getUserId())) {
                continue;
            }
            double distKm = GeoDistanceUtil.distanceKm(
                    order.getServiceLat().doubleValue(), order.getServiceLng().doubleValue(),
                    vp.getHomeLat().doubleValue(), vp.getHomeLng().doubleValue());
            List<String> skills = parseSkills(vp.getSkillTags());
            double avgRating = vp.getAvgRating() != null ? vp.getAvgRating().doubleValue() : 5.0;
            int activeOrders = vp.getActiveOrderCount() != null ? vp.getActiveOrderCount() : 0;
            int violations = vp.getViolationCount() != null ? vp.getViolationCount() : 0;

            ScoreBreakdown bd = computeScore(
                    distKm, maxDistanceKm,
                    category != null ? category.getRequiredSkillTag() : null,
                    skills, avgRating, violations, activeOrders, maxActiveOrders, weights);
            double total = round2(bd.getDistanceWeighted() + bd.getSkillWeighted()
                    + bd.getRatingWeighted() + bd.getLoadWeighted());

            CandidateVO vo = new CandidateVO();
            vo.setVolunteerUserId(vp.getUserId());
            vo.setRealName(user.getRealName());
            vo.setHomeGridName(gridMap.getOrDefault(vp.getHomeGridId(), "社区网格"));
            vo.setSkillTags(skills);
            vo.setDistanceKm(round2(distKm));
            vo.setAvgRating(avgRating);
            vo.setActiveOrderCount(activeOrders);
            vo.setViolationCount(violations);
            vo.setTotalScore(total);
            vo.setScoreBreakdown(bd);
            candidates.add(vo);
        }

        candidates.sort(Comparator.comparingDouble(CandidateVO::getTotalScore).reversed());
        List<CandidateVO> top = candidates.size() > 10 ? candidates.subList(0, 10) : candidates;
        return buildResponse(order, category, weights, top);
    }

    private Map<String, Object> buildResponse(ServiceOrder order, ServiceCategory category,
                                              Weights weights, List<CandidateVO> candidates) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("orderId", order.getId());
        res.put("orderNo", order.getOrderNo());
        res.put("categoryName", category != null ? category.getCategoryName() : "");
        res.put("requiredSkillTag", category != null ? category.getRequiredSkillTag() : null);
        res.put("weights", weights);
        res.put("candidates", candidates);
        return res;
    }

    private List<String> parseSkills(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private static double round2(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private static double round3(double v) {
        return BigDecimal.valueOf(v).setScale(3, RoundingMode.HALF_UP).doubleValue();
    }
}
