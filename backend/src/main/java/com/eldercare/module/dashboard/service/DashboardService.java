package com.eldercare.module.dashboard.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eldercare.module.auth.entity.SysUser;
import com.eldercare.module.auth.mapper.SysUserMapper;
import com.eldercare.module.elder.entity.ElderProfile;
import com.eldercare.module.elder.entity.VolunteerProfile;
import com.eldercare.module.elder.mapper.ElderProfileMapper;
import com.eldercare.module.elder.mapper.VolunteerProfileMapper;
import com.eldercare.module.order.entity.OrderEvaluation;
import com.eldercare.module.order.entity.ServiceCategory;
import com.eldercare.module.order.entity.ServiceOrder;
import com.eldercare.module.order.mapper.OrderEvaluationMapper;
import com.eldercare.module.order.mapper.ServiceCategoryMapper;
import com.eldercare.module.order.mapper.ServiceOrderMapper;
import com.eldercare.module.system.entity.CommunityBuilding;
import com.eldercare.module.system.entity.CommunityGrid;
import com.eldercare.module.system.mapper.CommunityBuildingMapper;
import com.eldercare.module.system.mapper.CommunityGridMapper;
import com.eldercare.module.timebank.entity.TimeBankAccount;
import com.eldercare.module.timebank.entity.TimeBankLedger;
import com.eldercare.module.timebank.mapper.TimeBankAccountMapper;
import com.eldercare.module.timebank.mapper.TimeBankLedgerMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * 社区老龄态势感知大屏 6 大核心聚合统计服务（支持 Redis 60s 短时缓存与网格筛选）
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final ElderProfileMapper elderMapper;
    private final VolunteerProfileMapper volunteerProfileMapper;
    private final ServiceOrderMapper orderMapper;
    private final ServiceCategoryMapper categoryMapper;
    private final OrderEvaluationMapper evaluationMapper;
    private final CommunityGridMapper gridMapper;
    private final CommunityBuildingMapper buildingMapper;
    private final TimeBankAccountMapper accountMapper;
    private final TimeBankLedgerMapper ledgerMapper;
    private final SysUserMapper userMapper;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public Map<String, Object> getOverview(Long gridId, boolean refresh) {
        return withCache("overview-v2", gridId, refresh, () -> {
            LambdaQueryWrapper<ElderProfile> eq = new LambdaQueryWrapper<>();
            if (gridId != null) eq.eq(ElderProfile::getGridId, gridId);
            long totalElders = elderMapper.selectCount(eq);
            long noPhoneElders = elderMapper.selectCount(
                    new LambdaQueryWrapper<ElderProfile>()
                            .eq(gridId != null, ElderProfile::getGridId, gridId)
                            .isNull(ElderProfile::getUserId));
            long focusElders = elderMapper.selectCount(
                    new LambdaQueryWrapper<ElderProfile>()
                            .eq(gridId != null, ElderProfile::getGridId, gridId)
                            .and(w -> w.eq(ElderProfile::getIsSolitary, 1)
                                    .or().ge(ElderProfile::getDisabilityLevel, 1)));

            LambdaQueryWrapper<ServiceOrder> oq = new LambdaQueryWrapper<>();
            if (gridId != null) oq.eq(ServiceOrder::getServiceGridId, gridId);
            List<ServiceOrder> orders = orderMapper.selectList(oq);

            long completedOrders = orders.stream().filter(o -> "COMPLETED".equals(o.getStatus())).count();
            long pendingReviewOrders = orders.stream().filter(o -> "REVIEW_REQUIRED".equals(o.getStatus())).count();
            long poolOrders = orders.stream().filter(o -> "PENDING".equals(o.getStatus())).count();
            long inProgressOrders = orders.stream()
                    .filter(o -> "ACCEPTED".equals(o.getStatus()) || "IN_SERVICE".equals(o.getStatus()) || "WAIT_EVALUATE".equals(o.getStatus()))
                    .count();

            double avgResponseMinutes = orders.stream()
                    .filter(o -> o.getCreatedAt() != null && o.getAcceptedAt() != null)
                    .mapToLong(o -> Math.max(1, Duration.between(o.getCreatedAt(), o.getAcceptedAt()).toMinutes()))
                    .average().orElse(12.5);

            List<TimeBankAccount> accounts = accountMapper.selectList(null);
            BigDecimal totalCirculatingCoins = accounts.stream()
                    .map(a -> a.getTimeCoinBalance().add(a.getFrozenCoin()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalVolunteerHours = accounts.stream()
                    .map(TimeBankAccount::getTotalVolunteerHours)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("totalElders", totalElders);
            res.put("noPhoneElders", noPhoneElders);
            res.put("focusElders", focusElders);
            res.put("totalOrders", orders.size());
            res.put("completedOrders", completedOrders);
            res.put("inProgressOrders", inProgressOrders);
            res.put("poolOrders", poolOrders);
            res.put("pendingReviewOrders", pendingReviewOrders);
            res.put("avgResponseMinutes", round1(avgResponseMinutes));
            res.put("totalCirculatingCoins", totalCirculatingCoins.setScale(2, RoundingMode.HALF_UP));
            res.put("totalVolunteerHours", totalVolunteerHours.setScale(2, RoundingMode.HALF_UP));
            return res;
        });
    }

    public Map<String, Object> getElderStructure(Long gridId, boolean refresh) {
        return withCache("elder-structure", gridId, refresh, () -> {
            List<ElderProfile> elders = elderMapper.selectList(
                    new LambdaQueryWrapper<ElderProfile>().eq(gridId != null, ElderProfile::getGridId, gridId));

            long disabled = 0, semiDisabled = 0, solitary = 0, normal = 0;
            long age60 = 0, age70 = 0, age80 = 0;
            for (ElderProfile e : elders) {
                int dl = e.getDisabilityLevel() != null ? e.getDisabilityLevel() : 0;
                int sol = e.getIsSolitary() != null ? e.getIsSolitary() : 0;
                if (dl == 2) disabled++;
                else if (dl == 1) semiDisabled++;
                else if (sol == 1) solitary++;
                else normal++;

                int age = e.getAge() != null ? e.getAge() : 70;
                if (age < 70) age60++;
                else if (age < 80) age70++;
                else age80++;
            }

            List<Map<String, Object>> careGroups = List.of(
                    Map.of("name", "普通高龄老人", "value", normal),
                    Map.of("name", "独居老人", "value", solitary),
                    Map.of("name", "半失能老人", "value", semiDisabled),
                    Map.of("name", "全失能老人", "value", disabled)
            );
            List<Map<String, Object>> ageGroups = List.of(
                    Map.of("name", "60-69岁", "value", age60),
                    Map.of("name", "70-79岁", "value", age70),
                    Map.of("name", "80岁及以上", "value", age80)
            );
            return Map.of("careGroups", careGroups, "ageGroups", ageGroups);
        });
    }

    public Map<String, Object> getOrderTrend(Long gridId, boolean refresh) {
        return withCache("order-trend-v3", gridId, refresh, () -> {
            DateTimeFormatter ymFmt = DateTimeFormatter.ofPattern("yyyy-MM");
            YearMonth now = YearMonth.now();
            List<String> months = new ArrayList<>();
            for (int i = 5; i >= 0; i--) {
                months.add(now.minusMonths(i).format(ymFmt));
            }
            LocalDateTime start = now.minusMonths(5).atDay(1).atStartOfDay();
            List<ServiceOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<ServiceOrder>()
                    .eq(gridId != null, ServiceOrder::getServiceGridId, gridId)
                    .ge(ServiceOrder::getCreatedAt, start));
            Map<Long, String> catNames = categoryMapper.selectList(null).stream()
                    .collect(Collectors.toMap(ServiceCategory::getId, ServiceCategory::getCategoryName, (a, b) -> a));

            List<String> topCats = List.of("助餐", "助医", "助洁", "代购");
            Map<String, List<Long>> seriesByCat = new LinkedHashMap<>();
            for (String c : topCats) {
                seriesByCat.put(c, new ArrayList<>(Collections.nCopies(months.size(), 0L)));
            }
            List<Long> otherCounts = new ArrayList<>(Collections.nCopies(months.size(), 0L));
            List<Double> completionRates = new ArrayList<>();
            List<Long> totalCounts = new ArrayList<>();
            List<Long> completedCounts = new ArrayList<>();
            List<Long> inProgressCounts = new ArrayList<>();
            long totalValidOrders = 0L;

            for (int idx = 0; idx < months.size(); idx++) {
                String m = months.get(idx);
                // 过滤已取消与复核驳回的无效工单，确保“完单状态”与“服务类目”口径 100% 一致
                List<ServiceOrder> validOrders = orders.stream()
                        .filter(o -> o.getCreatedAt() != null
                                && m.equals(o.getCreatedAt().format(ymFmt))
                                && !"CANCELLED".equals(o.getStatus())
                                && !"REJECTED".equals(o.getStatus()))
                        .toList();
                long done = validOrders.stream().filter(o -> "COMPLETED".equals(o.getStatus())).count();
                long active = validOrders.size() - done;
                long validTotal = validOrders.size();
                totalValidOrders += validTotal;
                double rate = validTotal == 0 ? 0.0 : round1(done * 100.0 / validTotal);
                completionRates.add(rate);
                totalCounts.add(validTotal);
                completedCounts.add(done);
                inProgressCounts.add(Math.max(0L, active));
                for (ServiceOrder o : validOrders) {
                    String cname = catNames.getOrDefault(o.getCategoryId(), "其他");
                    if (seriesByCat.containsKey(cname)) {
                        seriesByCat.get(cname).set(idx, seriesByCat.get(cname).get(idx) + 1);
                    } else {
                        otherCounts.set(idx, otherCounts.get(idx) + 1);
                    }
                }
            }
            seriesByCat.put("维修/陪护", otherCounts);

            long allCatTotal = Math.max(1L, totalValidOrders);
            List<Map<String, Object>> categoryTotals = new ArrayList<>();
            for (Map.Entry<String, List<Long>> en : seriesByCat.entrySet()) {
                long sum = en.getValue().stream().mapToLong(Long::longValue).sum();
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("name", en.getKey());
                item.put("count", sum);
                item.put("percent", round1(sum * 100.0 / allCatTotal));
                categoryTotals.add(item);
            }
            categoryTotals.sort((a, b) -> Long.compare(((Number) b.get("count")).longValue(), ((Number) a.get("count")).longValue()));

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("months", months);
            res.put("series", seriesByCat);
            res.put("completionRates", completionRates);
            res.put("totalCounts", totalCounts);
            res.put("completedCounts", completedCounts);
            res.put("inProgressCounts", inProgressCounts);
            res.put("categoryTotals", categoryTotals);
            return res;
        });
    }

    public Map<String, Object> getGridHeatmap(boolean refresh) {
        return withCache("grid-heatmap-v2", null, refresh, () -> {
            List<CommunityGrid> grids = gridMapper.selectList(
                    new LambdaQueryWrapper<CommunityGrid>().orderByAsc(CommunityGrid::getId));
            List<CommunityBuilding> allBuildings = buildingMapper.selectList(
                    new LambdaQueryWrapper<CommunityBuilding>().orderByAsc(CommunityBuilding::getId));
            List<ElderProfile> elders = elderMapper.selectList(null);
            List<ServiceOrder> orders = orderMapper.selectList(null);

            Map<Long, Long> elderCnt = elders.stream()
                    .collect(Collectors.groupingBy(ElderProfile::getGridId, Collectors.counting()));
            Map<Long, Long> focusCnt = elders.stream()
                    .filter(e -> (e.getIsSolitary() != null && e.getIsSolitary() == 1)
                            || (e.getDisabilityLevel() != null && e.getDisabilityLevel() >= 1))
                    .collect(Collectors.groupingBy(ElderProfile::getGridId, Collectors.counting()));
            Map<Long, Long> orderCnt = orders.stream()
                    .collect(Collectors.groupingBy(ServiceOrder::getServiceGridId, Collectors.counting()));
            Map<Long, Long> pendingOrderCnt = orders.stream()
                    .filter(o -> "PENDING".equals(o.getStatus()))
                    .collect(Collectors.groupingBy(ServiceOrder::getServiceGridId, Collectors.counting()));
            Map<Long, Long> reviewOrderCnt = orders.stream()
                    .filter(o -> "REVIEW_REQUIRED".equals(o.getStatus()))
                    .collect(Collectors.groupingBy(ServiceOrder::getServiceGridId, Collectors.counting()));
            Map<Long, Long> completedOrderCnt = orders.stream()
                    .filter(o -> "COMPLETED".equals(o.getStatus()))
                    .collect(Collectors.groupingBy(ServiceOrder::getServiceGridId, Collectors.counting()));

            Map<Long, Long> buildingElderCnt = elders.stream()
                    .filter(e -> e.getBuildingId() != null)
                    .collect(Collectors.groupingBy(ElderProfile::getBuildingId, Collectors.counting()));
            Map<Long, Long> buildingAlertCnt = orders.stream()
                    .filter(o -> o.getServiceBuildingId() != null
                            && ("PENDING".equals(o.getStatus()) || "REVIEW_REQUIRED".equals(o.getStatus())))
                    .collect(Collectors.groupingBy(ServiceOrder::getServiceBuildingId, Collectors.counting()));
            Map<Long, List<CommunityBuilding>> buildingsByGrid = allBuildings.stream()
                    .collect(Collectors.groupingBy(CommunityBuilding::getGridId));

            List<Map<String, Object>> points = new ArrayList<>();
            for (CommunityGrid g : grids) {
                long pending = pendingOrderCnt.getOrDefault(g.getId(), 0L);
                long review = reviewOrderCnt.getOrDefault(g.getId(), 0L);
                Map<String, Object> p = new LinkedHashMap<>();
                p.put("gridId", g.getId());
                p.put("gridCode", g.getGridCode());
                p.put("gridName", g.getGridName());
                p.put("lat", g.getCenterLat());
                p.put("lng", g.getCenterLng());
                p.put("elderCount", elderCnt.getOrDefault(g.getId(), 0L));
                p.put("focusElderCount", focusCnt.getOrDefault(g.getId(), 0L));
                p.put("orderCount", orderCnt.getOrDefault(g.getId(), 0L));
                p.put("completedCount", completedOrderCnt.getOrDefault(g.getId(), 0L));
                p.put("pendingCount", pending);
                p.put("reviewCount", review);
                p.put("activeAlertCount", pending + review);

                List<Map<String, Object>> bList = new ArrayList<>();
                for (CommunityBuilding b : buildingsByGrid.getOrDefault(g.getId(), List.of())) {
                    Map<String, Object> bm = new LinkedHashMap<>();
                    bm.put("buildingId", b.getId());
                    bm.put("buildingName", b.getBuildingName());
                    bm.put("lat", b.getLat());
                    bm.put("lng", b.getLng());
                    bm.put("elderCount", buildingElderCnt.getOrDefault(b.getId(), 0L));
                    bm.put("alertCount", buildingAlertCnt.getOrDefault(b.getId(), 0L));
                    bList.add(bm);
                }
                p.put("buildings", bList);
                points.add(p);
            }
            return Map.of("grids", points);
        });
    }

    public Map<String, Object> getSlaMetrics(Long gridId, boolean refresh) {
        return withCache("sla-metrics", gridId, refresh, () -> {
            List<ServiceOrder> orders = orderMapper.selectList(
                    new LambdaQueryWrapper<ServiceOrder>().eq(gridId != null, ServiceOrder::getServiceGridId, gridId));
            long total = Math.max(1, orders.size());
            long riskCount = orders.stream().filter(o -> o.getRiskFlag() != null && o.getRiskFlag() == 1).count();
            long onTimeCount = orders.stream()
                    .filter(o -> "COMPLETED".equals(o.getStatus()) && (o.getRiskFlag() == null || o.getRiskFlag() == 0))
                    .count();
            long completedTotal = Math.max(1, orders.stream().filter(o -> "COMPLETED".equals(o.getStatus())).count());

            double avgRespMin = orders.stream()
                    .filter(o -> o.getCreatedAt() != null && o.getAcceptedAt() != null)
                    .mapToLong(o -> Math.max(1, Duration.between(o.getCreatedAt(), o.getAcceptedAt()).toMinutes()))
                    .average().orElse(11.8);

            List<OrderEvaluation> evals;
            if (gridId != null) {
                List<Long> gridOrderIds = orders.stream().map(ServiceOrder::getId).toList();
                evals = gridOrderIds.isEmpty()
                        ? List.of()
                        : evaluationMapper.selectList(
                                new LambdaQueryWrapper<OrderEvaluation>().in(OrderEvaluation::getOrderId, gridOrderIds));
            } else {
                evals = evaluationMapper.selectList(null);
            }
            double avgSatisfaction = evals.stream().mapToInt(OrderEvaluation::getElderRating).average().orElse(4.85);
            long[] starDist = new long[5];
            for (OrderEvaluation e : evals) {
                int r = Math.max(1, Math.min(5, e.getElderRating()));
                starDist[r - 1]++;
            }

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("avgResponseMinutes", round1(avgRespMin));
            res.put("onTimeRate", round1(onTimeCount * 100.0 / completedTotal));
            res.put("anomalyInterceptRate", round1(riskCount * 100.0 / total));
            res.put("avgSatisfaction", round2(avgSatisfaction));
            res.put("ratingDistribution", List.of(
                    Map.of("star", "5星", "count", starDist[4]),
                    Map.of("star", "4星", "count", starDist[3]),
                    Map.of("star", "3星", "count", starDist[2]),
                    Map.of("star", "2星", "count", starDist[1]),
                    Map.of("star", "1星", "count", starDist[0])
            ));
            return res;
        });
    }

    public Map<String, Object> getVolunteerRank(boolean refresh) {
        return withCache("volunteer-rank-v2", null, refresh, () -> {
            List<TimeBankAccount> topAccts = accountMapper.selectList(
                    new LambdaQueryWrapper<TimeBankAccount>()
                            .isNotNull(TimeBankAccount::getUserId)
                            .gt(TimeBankAccount::getTotalVolunteerHours, BigDecimal.ZERO)
                            .orderByDesc(TimeBankAccount::getTotalVolunteerHours)
                            .last("LIMIT 10"));

            Set<Long> uids = topAccts.stream().map(TimeBankAccount::getUserId).collect(Collectors.toSet());
            Map<Long, SysUser> userMap = uids.isEmpty() ? Map.of() :
                    userMapper.selectBatchIds(uids).stream().collect(Collectors.toMap(SysUser::getId, u -> u));
            Map<Long, VolunteerProfile> vpMap = uids.isEmpty() ? Map.of() :
                    volunteerProfileMapper.selectList(new LambdaQueryWrapper<VolunteerProfile>().in(VolunteerProfile::getUserId, uids))
                            .stream().collect(Collectors.toMap(VolunteerProfile::getUserId, v -> v, (a, b) -> a));

            List<Map<String, Object>> ranking = new ArrayList<>();
            for (TimeBankAccount a : topAccts) {
                SysUser u = userMap.get(a.getUserId());
                if (u == null) continue;
                VolunteerProfile vp = vpMap.get(u.getId());
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("userId", u.getId());
                item.put("realName", u.getRealName());
                item.put("totalVolunteerHours", a.getTotalVolunteerHours());
                item.put("timeCoinBalance", a.getTimeCoinBalance());
                item.put("starLevel", vp != null && vp.getStarLevel() != null ? vp.getStarLevel() : 5);
                item.put("completedOrderCount", vp != null && vp.getCompletedOrderCount() != null ? vp.getCompletedOrderCount() : 0);
                ranking.add(item);
            }

            List<TimeBankLedger> transfers = ledgerMapper.selectList(
                    new LambdaQueryWrapper<TimeBankLedger>().eq(TimeBankLedger::getBizType, "TRANSFER_OUT"));
            BigDecimal totalTransferCoins = transfers.stream()
                    .map(TimeBankLedger::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

            return Map.of(
                    "topVolunteers", ranking,
                    "familyTransferCount", transfers.size(),
                    "familyTransferCoins", totalTransferCoins.setScale(2, RoundingMode.HALF_UP)
            );
        });
    }

    /**
     * 实时待办与风控预警动态（严格脱敏，仅返回网格楼栋与姓氏脱敏，供大屏一键直达处置）
     */
    public Map<String, Object> getLiveAlerts(Long gridId, boolean refresh) {
        return withCache("live-alerts", gridId, refresh, () -> {
            List<ServiceOrder> raw = orderMapper.selectList(new LambdaQueryWrapper<ServiceOrder>()
                    .eq(gridId != null, ServiceOrder::getServiceGridId, gridId)
                    .in(ServiceOrder::getStatus, List.of("REVIEW_REQUIRED", "PENDING"))
                    .orderByDesc(ServiceOrder::getCreatedAt)
                    .last("LIMIT 30"));

            // 优先级排序：风控异常待复核 > 紧急公海待接单 > 普通待接单
            raw.sort(Comparator
                    .comparingInt((ServiceOrder o) -> "REVIEW_REQUIRED".equals(o.getStatus()) ? 0 : ("URGENT".equals(o.getUrgencyLevel()) ? 1 : 2))
                    .thenComparing(ServiceOrder::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
            List<ServiceOrder> top = raw.size() > 8 ? raw.subList(0, 8) : raw;

            Map<Long, String> gridNames = gridMapper.selectList(null).stream()
                    .collect(Collectors.toMap(CommunityGrid::getId, CommunityGrid::getGridName, (a, b) -> a));
            Map<Long, String> buildingNames = buildingMapper.selectList(null).stream()
                    .collect(Collectors.toMap(CommunityBuilding::getId, CommunityBuilding::getBuildingName, (a, b) -> a));
            Map<Long, String> catNames = categoryMapper.selectList(null).stream()
                    .collect(Collectors.toMap(ServiceCategory::getId, ServiceCategory::getCategoryName, (a, b) -> a));
            Set<Long> elderIds = top.stream().map(ServiceOrder::getElderId).filter(Objects::nonNull).collect(Collectors.toSet());
            Map<Long, String> elderNames = elderIds.isEmpty() ? Map.of() :
                    elderMapper.selectBatchIds(elderIds).stream()
                            .collect(Collectors.toMap(ElderProfile::getId, ElderProfile::getName, (a, b) -> a));

            DateTimeFormatter dtFmt = DateTimeFormatter.ofPattern("MM-dd HH:mm");
            List<Map<String, Object>> alerts = new ArrayList<>();
            for (ServiceOrder o : top) {
                String rawName = elderNames.getOrDefault(o.getElderId(), "长辈");
                String maskedName = rawName.isEmpty() ? "长辈" : rawName.substring(0, 1) + "**";
                String alertType = "REVIEW_REQUIRED".equals(o.getStatus())
                        ? "REVIEW_REQUIRED"
                        : ("URGENT".equals(o.getUrgencyLevel()) ? "URGENT_PENDING" : "PENDING");
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("orderId", o.getId());
                m.put("orderNo", o.getOrderNo());
                m.put("alertType", alertType);
                m.put("categoryName", catNames.getOrDefault(o.getCategoryId(), "助老服务"));
                m.put("gridId", o.getServiceGridId());
                m.put("gridName", gridNames.getOrDefault(o.getServiceGridId(), "社区网格"));
                m.put("buildingName", buildingNames.getOrDefault(o.getServiceBuildingId(), ""));
                m.put("elderMaskedName", maskedName);
                m.put("riskReasons", o.getRiskReasons());
                m.put("createdAt", o.getCreatedAt() != null ? o.getCreatedAt().format(dtFmt) : "");
                alerts.add(m);
            }
            return Map.of("alerts", alerts);
        });
    }

    private Map<String, Object> withCache(String panel, Long gridId, boolean refresh,
                                          Supplier<Map<String, Object>> loader) {
        String key = "dashboard:stats:" + panel + ":" + (gridId != null ? gridId : "all");
        if (!refresh) {
            try {
                String cached = redisTemplate.opsForValue().get(key);
                if (cached != null) {
                    return objectMapper.readValue(cached, new TypeReference<>() {});
                }
            } catch (Exception ignored) {}
        }
        Map<String, Object> data = loader.get();
        try {
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(data), Duration.ofSeconds(60));
        } catch (Exception ignored) {}
        return data;
    }

    private static double round1(double v) {
        return BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private static double round2(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
