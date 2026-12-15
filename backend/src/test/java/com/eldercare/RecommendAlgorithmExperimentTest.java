package com.eldercare;

import com.eldercare.common.util.GeoDistanceUtil;
import com.eldercare.module.order.service.RecommendDispatchService;
import com.eldercare.module.order.service.RecommendDispatchService.ScoreBreakdown;
import com.eldercare.module.order.service.RecommendDispatchService.Weights;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 第 6 章多属性加权智能推荐派单算法：50 候选人性能基准与 4 组权重对比实验
 */
class RecommendAlgorithmExperimentTest {

    record SyntheticVolunteer(
            String name, double lat, double lng, List<String> skills,
            double avgRating, int violations, int activeOrders) {}

    record RankedCandidate(
            String name, double distKm, String skills, double rating, int activeOrders,
            double totalScore, ScoreBreakdown breakdown) {}

    @Test
    void run50CandidateBenchmarkAndFourWeightSchemes() {
        // 目标老人所在楼栋：阳光社区第一网格 1 号楼，服务类目：助医陪诊 (MEDICAL_ESCORT)
        double targetLat = 23.354200;
        double targetLng = 116.682100;
        String requiredSkill = "MEDICAL_ESCORT";
        double maxDistKm = 5.0;
        int maxActive = 3;

        List<SyntheticVolunteer> volunteers = build50Volunteers(targetLat, targetLng);

        // 1. 性能基准测试：50 名候选人规模连续运行 100 轮（验证 NFR-04 < 200ms）
        Weights defaultW = new Weights(0.35, 0.30, 0.20, 0.15);
        long[] timesUs = new long[100];
        for (int run = 0; run < 100; run++) {
            long t0 = System.nanoTime();
            List<RankedCandidate> ranked = rankAll(volunteers, targetLat, targetLng, maxDistKm, requiredSkill, maxActive, defaultW);
            timesUs[run] = (System.nanoTime() - t0) / 1_000;
            assertEquals(50, ranked.size());
        }
        Arrays.sort(timesUs);
        double avgMs = Arrays.stream(timesUs).average().orElse(0) / 1000.0;
        double p99Ms = timesUs[98] / 1000.0;
        System.out.printf("[ALGO_PERF] candidates=50 | rounds=100 | avgMs=%.3f | p99Ms=%.3f%n", avgMs, p99Ms);
        assertTrue(p99Ms < 200.0, "50 候选人推荐计算耗时必须远小于 NFR-04 200ms 上限");

        // 2. 四组业务权重方案对比实验
        Map<String, Weights> schemes = new LinkedHashMap<>();
        schemes.put("方案A_默认均衡(0.35/0.30/0.20/0.15)", new Weights(0.35, 0.30, 0.20, 0.15));
        schemes.put("方案B_紧急就近优先(0.65/0.15/0.10/0.10)", new Weights(0.65, 0.15, 0.10, 0.10));
        schemes.put("方案C_专业技能优先(0.15/0.55/0.20/0.10)", new Weights(0.15, 0.55, 0.20, 0.10));
        schemes.put("方案D_高口碑低负载(0.15/0.15/0.40/0.30)", new Weights(0.15, 0.15, 0.40, 0.30));

        Map<String, String> top1ByScheme = new LinkedHashMap<>();
        for (var entry : schemes.entrySet()) {
            List<RankedCandidate> top5 = rankAll(volunteers, targetLat, targetLng, maxDistKm, requiredSkill, maxActive, entry.getValue())
                    .subList(0, 5);
            top1ByScheme.put(entry.getKey(), top5.get(0).name());
            System.out.println("=== " + entry.getKey() + " ===");
            for (int i = 0; i < top5.size(); i++) {
                RankedCandidate c = top5.get(i);
                System.out.printf("  #%d %-10s | dist=%.2fkm | rating=%.2f | load=%d | D=%.2f K=%.2f R=%.2f L=%.2f | TOTAL=%.2f%n",
                        i + 1, c.name(), c.distKm(), c.rating(), c.activeOrders(),
                        c.breakdown().getDistanceWeighted(), c.breakdown().getSkillWeighted(),
                        c.breakdown().getRatingWeighted(), c.breakdown().getLoadWeighted(),
                        c.totalScore());
            }
        }

        // 校验权重变化确实引导了符合预期的差异化调度排序
        assertEquals("V01_近距全能", top1ByScheme.get("方案A_默认均衡(0.35/0.30/0.20/0.15)"));
        assertEquals("V02_超近无专技", top1ByScheme.get("方案B_紧急就近优先(0.65/0.15/0.10/0.10)"));
        assertEquals("V03_远距陪诊专家", top1ByScheme.get("方案C_专业技能优先(0.15/0.55/0.20/0.10)"));
        assertEquals("V04_五星零负载", top1ByScheme.get("方案D_高口碑低负载(0.15/0.15/0.40/0.30)"));
    }

    private List<SyntheticVolunteer> build50Volunteers(double baseLat, double baseLng) {
        List<SyntheticVolunteer> list = new ArrayList<>();
        // 4 名典型画像候选人（用于清晰对照不同权重策略的调度导向）
        list.add(new SyntheticVolunteer("V01_近距全能", baseLat + 0.0070, baseLng + 0.0052,
                List.of("MEDICAL_ESCORT", "COMPANION"), 4.50, 0, 1));          // ~0.94km, 专技1.0, 4.50, 1单
        list.add(new SyntheticVolunteer("V02_超近无专技", baseLat + 0.0007, baseLng + 0.0005,
                List.of("COMPANION"), 4.60, 0, 0));                            // ~0.09km, 通用0.5, 4.60, 0单
        list.add(new SyntheticVolunteer("V03_远距陪诊专家", baseLat + 0.0110, baseLng + 0.0082,
                List.of("MEDICAL_ESCORT"), 5.00, 0, 1));                       // ~1.48km, 专技1.0, 5.00, 1单
        list.add(new SyntheticVolunteer("V04_五星零负载", baseLat + 0.0040, baseLng + 0.0030,
                List.of("HOUSEKEEPING"), 5.00, 0, 0));                         // ~0.54km, 通用0.5, 5.00, 0单

        Random rng = new Random(2026L);
        String[][] skillPools = {
                {"MEDICAL_ESCORT", "COMPANION"},
                {"HOUSEKEEPING", "MEAL_DELIVERY"},
                {"REPAIR", "SHOPPING"},
                {"COMPANION"}
        };
        for (int i = 5; i <= 50; i++) {
            // 其余 46 名社区背景志愿者分布于 1.4km ~ 4.5km，评分 3.85 ~ 4.65，负载 1~2 单
            double angle = (i * 137.5) * Math.PI / 180.0;
            double radiusDeg = 0.014 + rng.nextDouble() * 0.025;
            double dLat = Math.sin(angle) * radiusDeg;
            double dLng = Math.cos(angle) * radiusDeg;
            double rating = 3.85 + rng.nextDouble() * 0.80;
            int active = 1 + rng.nextInt(2);
            int viol = (i % 11 == 0) ? 1 : 0;
            list.add(new SyntheticVolunteer(
                    String.format("V%02d_社区志愿者", i),
                    baseLat + dLat, baseLng + dLng,
                    Arrays.asList(skillPools[i % skillPools.length]),
                    Math.round(rating * 100.0) / 100.0, viol, active));
        }
        return list;
    }

    private List<RankedCandidate> rankAll(List<SyntheticVolunteer> list, double tLat, double tLng,
                                          double maxDistKm, String reqSkill, int maxActive, Weights w) {
        List<RankedCandidate> out = new ArrayList<>(list.size());
        for (SyntheticVolunteer v : list) {
            double distKm = GeoDistanceUtil.distanceKm(tLat, tLng, v.lat(), v.lng());
            ScoreBreakdown bd = RecommendDispatchService.computeScore(
                    distKm, maxDistKm, reqSkill, v.skills(), v.avgRating(), v.violations(), v.activeOrders(), maxActive, w);
            double total = Math.round((bd.getDistanceWeighted() + bd.getSkillWeighted()
                    + bd.getRatingWeighted() + bd.getLoadWeighted()) * 100.0) / 100.0;
            out.add(new RankedCandidate(v.name(), distKm, String.join(",", v.skills()), v.avgRating(), v.activeOrders(), total, bd));
        }
        out.sort(Comparator.comparingDouble(RankedCandidate::totalScore).reversed());
        return out;
    }
}
