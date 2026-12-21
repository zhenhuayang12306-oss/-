package com.eldercare;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eldercare.module.elder.entity.VolunteerProfile;
import com.eldercare.module.elder.mapper.VolunteerProfileMapper;
import com.eldercare.module.order.entity.OrderAnomalyReview;
import com.eldercare.module.order.entity.OrderEvaluation;
import com.eldercare.module.order.entity.OrderFulfillmentLog;
import com.eldercare.module.order.mapper.OrderAnomalyReviewMapper;
import com.eldercare.module.order.mapper.OrderEvaluationMapper;
import com.eldercare.module.order.mapper.OrderFulfillmentLogMapper;
import com.eldercare.module.order.mapper.ServiceOrderMapper;
import com.eldercare.module.system.mapper.SensitiveAuditLogMapper;
import com.eldercare.module.timebank.entity.TimeBankAccount;
import com.eldercare.module.timebank.entity.TimeBankLedger;
import com.eldercare.module.timebank.mapper.TimeBankAccountMapper;
import com.eldercare.module.timebank.mapper.TimeBankLedgerMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 第 6 章全链路安全鉴权、@Sensitive 动态脱敏审计、双轨冻结防套利、
 * 地理围栏风控拦截与核心 API 响应时间基准集成测试
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityAndWorkflowIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private SensitiveAuditLogMapper auditLogMapper;
    @Autowired private TimeBankAccountMapper accountMapper;
    @Autowired private TimeBankLedgerMapper ledgerMapper;
    @Autowired private ServiceOrderMapper orderMapper;
    @Autowired private OrderFulfillmentLogMapper fulfillmentLogMapper;
    @Autowired private OrderEvaluationMapper evalMapper;
    @Autowired private OrderAnomalyReviewMapper reviewMapper;
    @Autowired private VolunteerProfileMapper volunteerMapper;

    private String loginAs(String username) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return root.path("data").path("accessToken").asText();
    }

    @Test
    void testSecurityRbacAndJwtBlacklist() throws Exception {
        // 1. 匿名访问受保护资源 -> 401
        mockMvc.perform(get("/api/v1/elders"))
                .andExpect(status().isUnauthorized());

        // 2. 志愿者越权访问管理员参数配置 -> 403
        String volToken = loginAs("vol01");
        mockMvc.perform(get("/api/v1/admin/configs")
                        .header("Authorization", "Bearer " + volToken))
                .andExpect(status().isForbidden());

        // 3. 退出登录后复用旧 JWT 命中 Redis 黑名单 -> 401 (40102)
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + volToken))
                .andExpect(status().isOk());

        MvcResult afterLogout = mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + volToken))
                .andExpect(status().isUnauthorized())
                .andReturn();
        JsonNode err = objectMapper.readTree(afterLogout.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals(40102, err.path("code").asInt(), "黑名单令牌应返回 40102");
        System.out.println("[TEST_SECURITY] 匿名401 / 越权403 / JWT退出黑名单40102 全部通过");
    }

    @Test
    void testSensitiveMaskingAndMandatoryAuditUnmask() throws Exception {
        String adminToken = loginAs("admin");
        String grid01Token = loginAs("grid01");

        // 1. 管理员列表默认脱敏
        MvcResult listRes = mockMvc.perform(get("/api/v1/elders?pageNum=1&pageSize=3&gridId=1")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        String listBody = listRes.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(listBody.contains("****"), "管理员常规列表手机号/门牌应脱敏");
        assertTrue(listBody.contains("[已脱敏健康照护备注]"));

        // 2. 网格员查本网格老人：电话/门牌明文、身份证仍脱敏；查第二网格老人：全脱敏
        MvcResult sameGrid = mockMvc.perform(get("/api/v1/elders/2")
                        .header("Authorization", "Bearer " + grid01Token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode g1Node = objectMapper.readTree(sameGrid.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        assertEquals("13712345678", g1Node.path("phone").asText(), "第一网格员查看本网格老人应显示电话明文");
        assertTrue(g1Node.path("idCard").asText().contains("***********"), "网格员身份证仍需脱敏");

        MvcResult crossGrid = mockMvc.perform(get("/api/v1/elders?pageNum=1&pageSize=2&gridId=2")
                        .header("Authorization", "Bearer " + grid01Token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode g2First = objectMapper.readTree(crossGrid.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("data").path("records").get(0);
        assertTrue(g2First.path("phone").asText().contains("****"), "跨网格数据必须自动脱敏");

        // 3. 管理员明文查阅：事由不足 4 字拦截 400，合法事由放行明文并写审计表
        mockMvc.perform(post("/api/v1/elders/2/unmask")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"短\"}"))
                .andExpect(status().isBadRequest());

        MvcResult unmaskRes = mockMvc.perform(post("/api/v1/elders/2/unmask")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"第6章集成测试核验强审计闭环\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode uData = objectMapper.readTree(unmaskRes.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        long auditLogId = uData.path("auditLogId").asLong();
        try {
            assertEquals("440507194305181234", uData.path("idCard").asText());
            assertEquals("13712345678", uData.path("phone").asText());
            assertNotNull(auditLogMapper.selectById(auditLogId), "审计日志必须已真实落库");
            System.out.println("[TEST_SENSITIVE] 管理员脱敏/强审计明文(auditId=" + auditLogId + ")/网格员跨网隔离 全部通过");
        } finally {
            if (auditLogId > 0) {
                auditLogMapper.deleteById(auditLogId);
            }
        }
    }

    @Test
    void testDualTrackFreezeRefundAndGeofenceRiskReviewWorkflow() throws Exception {
        String familyToken = loginAs("zhang_family");
        String volToken = loginAs("vol01");
        String adminToken = loginAs("admin");

        TimeBankAccount beforeAcct = accountMapper.selectOne(
                new LambdaQueryWrapper<TimeBankAccount>().eq(TimeBankAccount::getElderId, 2L));
        BigDecimal origSub = beforeAcct.getMonthlySubsidyBalance();
        BigDecimal origCoin = beforeAcct.getTimeCoinBalance();

        VolunteerProfile volBefore = volunteerMapper.selectOne(
                new LambdaQueryWrapper<VolunteerProfile>().eq(VolunteerProfile::getUserId, 5L));
        int origViolations = volBefore.getViolationCount();
        int origActive = volBefore.getActiveOrderCount();

        Long cancelOrderId = null;
        String cancelOrderNo = null;
        Long riskOrderId = null;
        String riskOrderNo = null;

        try {
            // === 场景 A：下单双轨冻结 -> 接单前取消 -> 核验补贴与时间币原路退回 ===
            MvcResult createRes = mockMvc.perform(post("/api/v1/orders")
                            .header("Authorization", "Bearer " + familyToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"elderId\":2,\"categoryId\":2,\"orderChannel\":\"FAMILY_PROXY\",\"urgencyLevel\":\"NORMAL\",\"remark\":\"双轨冻结原路退回测试\"}"))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode cData = objectMapper.readTree(createRes.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
            cancelOrderId = cData.path("id").asLong();
            cancelOrderNo = cData.path("orderNo").asText();

            mockMvc.perform(post("/api/v1/orders/" + cancelOrderId + "/cancel")
                            .header("Authorization", "Bearer " + familyToken))
                    .andExpect(status().isOk());

            TimeBankAccount afterCancel = accountMapper.selectById(beforeAcct.getId());
            assertEquals(0, origSub.compareTo(afterCancel.getMonthlySubsidyBalance()), "公益补贴必须严格原路退回");
            assertEquals(0, origCoin.compareTo(afterCancel.getTimeCoinBalance()), "个人时间币必须严格原路退回");

            // === 场景 B：下单 -> 抢单 -> 超距500m签入 -> 签出 -> 评价触发围栏风控拦截 -> 管理员驳回退款记违约 ===
            MvcResult rCreate = mockMvc.perform(post("/api/v1/orders")
                            .header("Authorization", "Bearer " + familyToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"elderId\":2,\"categoryId\":1,\"orderChannel\":\"FAMILY_PROXY\",\"urgencyLevel\":\"URGENT\",\"remark\":\"围栏超距风控全链路测试\"}"))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode rData = objectMapper.readTree(rCreate.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
            riskOrderId = rData.path("id").asLong();
            riskOrderNo = rData.path("orderNo").asText();

            // 志愿者抢单
            mockMvc.perform(post("/api/v1/orders/" + riskOrderId + "/grab")
                            .header("Authorization", "Bearer " + volToken))
                    .andExpect(status().isOk());

            // 模拟偏离约 530 米签入
            mockMvc.perform(post("/api/v1/orders/" + riskOrderId + "/check-in")
                            .header("Authorization", "Bearer " + volToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"lat\":23.359000,\"lng\":116.682100,\"mockLocation\":true,\"remark\":\"模拟超距打卡\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.geofencePassed").value(0));

            // 完工签出
            mockMvc.perform(post("/api/v1/orders/" + riskOrderId + "/check-out")
                            .header("Authorization", "Bearer " + volToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"lat\":23.359000,\"lng\":116.682100,\"mockLocation\":true,\"photoUrls\":[\"/uploads/watermark/demo.jpg\"],\"remark\":\"签出\"}"))
                    .andExpect(status().isOk());

            // 即使给 5 星好评，由于触发围栏偏离+时长过短仍必须自动拦截至 REVIEW_REQUIRED
            MvcResult evalRes = mockMvc.perform(post("/api/v1/orders/" + riskOrderId + "/evaluate")
                            .header("Authorization", "Bearer " + familyToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"elderRating\":5,\"elderComment\":\"测试风控自动拦截\",\"complaint\":false}"))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode evalNode = objectMapper.readTree(evalRes.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
            assertEquals("REVIEW_REQUIRED", evalNode.path("status").asText(), "超距打卡必须自动拦截至 REVIEW_REQUIRED");
            assertTrue(evalNode.path("riskReasons").asText().contains("GEOFENCE_EXCEED"));

            // 管理员人工复核裁定 REJECTED（原路退回老人额度 + 志愿者违约+1）
            mockMvc.perform(post("/api/v1/admin/reviews/" + riskOrderId + "/decide")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"decision\":\"REJECTED\",\"reviewComment\":\"核查偏离围栏500米判定无效服务\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("REJECTED"));

            TimeBankAccount finalAcct = accountMapper.selectById(beforeAcct.getId());
            VolunteerProfile volAfter = volunteerMapper.selectById(volBefore.getId());
            assertEquals(0, origSub.compareTo(finalAcct.getMonthlySubsidyBalance()));
            assertEquals(0, origCoin.compareTo(finalAcct.getTimeCoinBalance()));
            assertEquals(origViolations + 1, volAfter.getViolationCount(), "驳回刷单后志愿者违约次数应+1");

            System.out.println("[TEST_WORKFLOW] 双轨冻结原路退回 + 超距围栏风控拦截 + 复核驳回退款记违约 全部通过");
        } finally {
            // 彻底清理测试产生的临时工单、日志、评价、复核单与流水，还原志愿者违约数
            if (cancelOrderNo != null) {
                ledgerMapper.delete(new LambdaQueryWrapper<TimeBankLedger>().eq(TimeBankLedger::getBizNo, cancelOrderNo));
            }
            if (cancelOrderId != null) {
                orderMapper.deleteById(cancelOrderId);
            }
            if (riskOrderNo != null) {
                ledgerMapper.delete(new LambdaQueryWrapper<TimeBankLedger>().eq(TimeBankLedger::getBizNo, riskOrderNo));
            }
            if (riskOrderId != null) {
                fulfillmentLogMapper.delete(new LambdaQueryWrapper<OrderFulfillmentLog>().eq(OrderFulfillmentLog::getOrderId, riskOrderId));
                evalMapper.delete(new LambdaQueryWrapper<OrderEvaluation>().eq(OrderEvaluation::getOrderId, riskOrderId));
                reviewMapper.delete(new LambdaQueryWrapper<OrderAnomalyReview>().eq(OrderAnomalyReview::getOrderId, riskOrderId));
                orderMapper.deleteById(riskOrderId);
            }
            VolunteerProfile vpRestore = volunteerMapper.selectById(volBefore.getId());
            if (vpRestore != null) {
                vpRestore.setViolationCount(origViolations);
                vpRestore.setActiveOrderCount(origActive);
                volunteerMapper.updateById(vpRestore);
            }
        }
    }

    @Test
    void testApiLatencyBenchmarksNfr04() throws Exception {
        String adminToken = loginAs("admin");

        // 预热一次消除首调冷加载抖动
        mockMvc.perform(get("/api/v1/elders?pageNum=1&pageSize=15").header("Authorization", "Bearer " + adminToken));

        long tElders = measureAvgMs(10, () ->
                mockMvc.perform(get("/api/v1/elders?pageNum=1&pageSize=15").header("Authorization", "Bearer " + adminToken))
                        .andExpect(status().isOk()));

        long tPool = measureAvgMs(10, () ->
                mockMvc.perform(get("/api/v1/orders/pool?pageNum=1&pageSize=15").header("Authorization", "Bearer " + adminToken))
                        .andExpect(status().isOk()));

        MvcResult poolRes = mockMvc.perform(get("/api/v1/orders/pool?pageNum=1&pageSize=1")
                        .header("Authorization", "Bearer " + adminToken)).andReturn();
        long poolId = objectMapper.readTree(poolRes.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("data").path("records").get(0).path("id").asLong();

        long tRec = measureAvgMs(10, () ->
                mockMvc.perform(get("/api/v1/orders/" + poolId + "/recommend-volunteers")
                                .header("Authorization", "Bearer " + adminToken))
                        .andExpect(status().isOk()));

        long tDashCold = measureAvgMs(3, () ->
                mockMvc.perform(get("/api/v1/dashboard/overview?refresh=true")
                                .header("Authorization", "Bearer " + adminToken))
                        .andExpect(status().isOk()));

        long tDashWarm = measureAvgMs(10, () ->
                mockMvc.perform(get("/api/v1/dashboard/overview?refresh=false")
                                .header("Authorization", "Bearer " + adminToken))
                        .andExpect(status().isOk()));

        System.out.printf(
                "[API_LATENCY] eldersListAvgMs=%d | poolListAvgMs=%d | recommendAvgMs=%d | dashColdMs=%d | dashWarmCacheMs=%d%n",
                tElders, tPool, tRec, tDashCold, tDashWarm);

        assertTrue(tElders < 300, "常规查询均值应 < 300ms");
        assertTrue(tPool < 300, "公海查询均值应 < 300ms");
        assertTrue(tRec < 200, "智能推荐接口均值应 < 200ms");
        assertTrue(tDashCold < 500, "大屏冷查询应 < 500ms");
        assertTrue(tDashWarm < 100, "大屏 Redis 缓存命中应 < 100ms");
    }

    @Test
    void testAuthorizationBoundariesAndHardeningEndpoints() throws Exception {
        String volToken = loginAs("vol01");

        // 1. 纯志愿者越权查阅他人老人档案 -> 403
        mockMvc.perform(get("/api/v1/elders/2")
                        .header("Authorization", "Bearer " + volToken))
                .andExpect(status().isForbidden());

        // 2. 纯志愿者越权查阅他人时间银行账户 -> 403
        mockMvc.perform(get("/api/v1/timebank/account?elderId=2")
                        .header("Authorization", "Bearer " + volToken))
                .andExpect(status().isForbidden());

        // 3. 纯志愿者试图借 ELDER_SELF 渠道代他人下单 -> 403
        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + volToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"elderId\":2,\"categoryId\":1,\"orderChannel\":\"ELDER_SELF\",\"remark\":\"越权测试\"}"))
                .andExpect(status().isForbidden());

        // 4. 纯志愿者调用评价接口 -> 403（杜绝自评自结）
        mockMvc.perform(post("/api/v1/orders/1/evaluate")
                        .header("Authorization", "Bearer " + volToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"elderRating\":5,\"elderComment\":\"自评测试\",\"complaint\":false}"))
                .andExpect(status().isForbidden());

        // 5. OpenAPI 3 与 Actuator 健康探针匿名可访问 -> 200
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists());

        System.out.println("[TEST_HARDENING] 越权读取403 / ELDER_SELF防绕过403 / 志愿者防自评403 / Actuator与OpenAPI 全部通过");
    }

    @FunctionalInterface
    interface CheckedRunnable {
        void run() throws Exception;
    }

    private long measureAvgMs(int rounds, CheckedRunnable action) throws Exception {
        long totalNs = 0;
        for (int i = 0; i < rounds; i++) {
            long t0 = System.nanoTime();
            action.run();
            totalNs += (System.nanoTime() - t0);
        }
        return (totalNs / rounds) / 1_000_000;
    }
}
