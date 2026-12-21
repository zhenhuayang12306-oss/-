package com.eldercare.module.dashboard.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eldercare.module.auth.entity.SysUser;
import com.eldercare.module.auth.mapper.SysUserMapper;
import com.eldercare.module.elder.entity.ElderProfile;
import com.eldercare.module.elder.mapper.ElderProfileMapper;
import com.eldercare.module.order.entity.OrderEvaluation;
import com.eldercare.module.order.entity.ServiceCategory;
import com.eldercare.module.order.entity.ServiceOrder;
import com.eldercare.module.order.mapper.OrderEvaluationMapper;
import com.eldercare.module.order.mapper.ServiceCategoryMapper;
import com.eldercare.module.order.mapper.ServiceOrderMapper;
import com.eldercare.module.system.entity.CommunityGrid;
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
    private final ServiceOrderMapper orderMapper;
    private final ServiceCategoryMapper categoryMapper;
    private final OrderEvaluationMapper evaluationMapper;
    private final CommunityGridMapper gridMapper;
    private final TimeBankAccountMapper accountMapper;
    private final TimeBankLedgerMapper ledgerMapper;
    private final SysUserMapper userMapper;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public Map<String, Object> getOverview(Long gridId, boolean refresh) {
        return withCache("overview", gridId, refresh, () -> {
            LambdaQueryWrapper<ElderProfile> eq = new LambdaQueryWrapper<>();
            if (gridId != null) eq.eq(ElderProfile::getGridId, gridId);
            long totalElders = elderMapper.selectCount(eq);
            long noPhoneElders = elderMapper.selectCount(
                    new LambdaQueryWrapper<ElderProfile>()
                            .eq(gridId != null, ElderProfile::getGridId, gridId)
                            .isNull(ElderProfile::getUserId));

            LambdaQueryWrapper<ServiceOrder> oq = new LambdaQueryWrapper<>();
            if (gridId != null) oq.eq(ServiceOrder::getServiceGridId, gridId);
            List<ServiceOrder> orders = orderMapper.selectList(oq);

            long completedOrders = orders.stream().filter(o -> "COMPLETED".equals(o.getStatus())).count();
            long pendingReviewOrders = orders.stream().filter(o -> "REVIEW_REQUIRED".equals(o.getStatus())).count();
            long poolOrders = orders.stream().filter(o -> "PENDING".equals(o.getStatus())).count();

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
            res.put("totalOrders", orders.size());
            res.put("completedOrders", completedOrders);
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
        return withCache("order-trend", gridId, refresh, () -> {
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

            for (int idx = 0; idx < months.size(); idx++) {
                String m = months.get(idx);
                List<ServiceOrder> mOrders = orders.stream()
                        .filter(o -> o.getCreatedAt() != null && m.equals(o.getCreatedAt().format(ymFmt)))
                        .toList();
                long done = mOrders.stream().filter(o -> "COMPLETED".equals(o.getStatus())).count();
                double rate = mOrders.isEmpty() ? 100.0 : round1(done * 100.0 / mOrders.size());
                completionRates.add(rate);
                for (ServiceOrder o : mOrders) {
                    String cname = catNames.getOrDefault(o.getCategoryId(), "其他");
                    if (seriesByCat.containsKey(cname)) {
                        seriesByCat.get(cname).set(idx, seriesByCat.get(cname).get(idx) + 1);
                    } else {
                        otherCounts.set(idx, otherCounts.get(idx) + 1);
                    }
                }
            }
            seriesByCat.put("维修/陪护", otherCounts);

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("months", months);
            res.put("series", seriesByCat);
            res.put("completionRates", completionRates);
            return res;
        });
    }

    public Map<String, Object> getGridHeatmap(boolean refresh) {
        return withCache("grid-heatmap", null, refresh, () -> {
            List<CommunityGrid> grids = gridMapper.selectList(
                    new LambdaQueryWrapper<CommunityGrid>().orderByAsc(CommunityGrid::getId));
            List<ElderProfile> elders = elderMapper.selectList(null);
            List<ServiceOrder> orders = orderMapper.selectList(null);

            Map<Long, Long> elderCnt = elders.stream()
                    .collect(Collectors.groupingBy(ElderProfile::getGridId, Collectors.counting()));
            Map<Long, Long> orderCnt = orders.stream()
                    .collect(Collectors.groupingBy(ServiceOrder::getServiceGridId, Collectors.counting()));
            Map<Long, Long> pendingCnt = orders.stream()
                    .filter(o -> "PENDING".equals(o.getStatus()) || "REVIEW_REQUIRED".equals(o.getStatus()))
                    .collect(Collectors.groupingBy(ServiceOrder::getServiceGridId, Collectors.counting()));

            List<Map<String, Object>> points = new ArrayList<>();
            for (CommunityGrid g : grids) {
                Map<String, Object> p = new LinkedHashMap<>();
                p.put("gridId", g.getId());
                p.put("gridCode", g.getGridCode());
                p.put("gridName", g.getGridName());
                p.put("lat", g.getCenterLat());
                p.put("lng", g.getCenterLng());
                p.put("elderCount", elderCnt.getOrDefault(g.getId(), 0L));
                p.put("orderCount", orderCnt.getOrDefault(g.getId(), 0L));
                p.put("activeAlertCount", pendingCnt.getOrDefault(g.getId(), 0L));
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
        return withCache("volunteer-rank", null, refresh, () -> {
            List<TimeBankAccount> topAccts = accountMapper.selectList(
                    new LambdaQueryWrapper<TimeBankAccount>()
                            .isNotNull(TimeBankAccount::getUserId)
                            .gt(TimeBankAccount::getTotalVolunteerHours, BigDecimal.ZERO)
                            .orderByDesc(TimeBankAccount::getTotalVolunteerHours)
                            .last("LIMIT 10"));

            Set<Long> uids = topAccts.stream().map(TimeBankAccount::getUserId).collect(Collectors.toSet());
            Map<Long, SysUser> userMap = uids.isEmpty() ? Map.of() :
                    userMapper.selectBatchIds(uids).stream().collect(Collectors.toMap(SysUser::getId, u -> u));

            List<Map<String, Object>> ranking = new ArrayList<>();
            for (TimeBankAccount a : topAccts) {
                SysUser u = userMap.get(a.getUserId());
                if (u == null) continue;
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("userId", u.getId());
                item.put("realName", u.getRealName());
                item.put("totalVolunteerHours", a.getTotalVolunteerHours());
                item.put("timeCoinBalance", a.getTimeCoinBalance());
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
