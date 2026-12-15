package com.eldercare;

import com.eldercare.common.exception.BusinessException;
import com.eldercare.common.result.ErrorCode;
import com.eldercare.common.sensitive.SensitiveContext;
import com.eldercare.common.sensitive.SensitiveContextHolder;
import com.eldercare.common.util.GeoDistanceUtil;
import com.eldercare.common.util.WatermarkUtil;
import com.eldercare.module.elder.vo.ElderProfileVO;
import com.eldercare.module.order.service.RecommendDispatchService;
import com.eldercare.module.order.vo.ServiceOrderVO;
import com.eldercare.module.timebank.service.TimeBankLedgerService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 核心引擎单元测试套件：
 * 覆盖 Haversine 距离、Graphics2D 水印、@Sensitive 分级动态脱敏、多属性推荐算法及双轨冻结规则
 */
class CoreEnginesUnitTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @AfterEach
    void tearDown() {
        SensitiveContextHolder.clear();
    }

    @Test
    void testHaversineDistanceAndGeofence() {
        // 同一坐标距离应为 0
        assertEquals(0.0, GeoDistanceUtil.distanceMeters(23.3542, 116.6821, 23.3542, 116.6821), 0.01);
        // 约 0.001 度纬度 ≈ 111 米（应在 200 米地理围栏内）
        double near = GeoDistanceUtil.distanceMeters(23.3542, 116.6821, 23.3552, 116.6821);
        assertTrue(near > 100 && near < 125, "近距离应约 111m, actual=" + near);
        // 约 0.005 度纬度 ≈ 556 米（超出 200 米地理围栏）
        double far = GeoDistanceUtil.distanceMeters(23.3542, 116.6821, 23.3592, 116.6821);
        assertTrue(far > 500, "远距离应触发围栏告警, actual=" + far);
    }

    @Test
    void testGraphics2DWatermarkGeneration(@TempDir Path tempDir) throws Exception {
        BufferedImage img = new BufferedImage(640, 480, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 640, 480);
        g.dispose();

        String url = WatermarkUtil.saveBufferedImageWithWatermark(
                img, tempDir, "阳光社区第一网格·3号楼", "ORD2026TEST01", LocalDateTime.of(2026, 12, 14, 15, 0, 0));
        assertTrue(url.startsWith("/uploads/watermark/2026/12/"));
        Path saved = tempDir.resolve(url.replace("/uploads/", ""));
        assertTrue(Files.exists(saved));
        assertTrue(Files.size(saved) > 1000);
    }

    @Test
    void testSensitiveDynamicMaskingAcrossRoles() throws Exception {
        ElderProfileVO elder = new ElderProfileVO();
        elder.setId(10L);
        elder.setGridId(1L);
        elder.setName("张建国");
        elder.setIdCard("440507194305181234");
        elder.setPhone("13812345678");
        elder.setRoomNo("2单元502室");
        elder.setChronicDiseases("高血压二级");

        // 1. 居委会管理员常规列表：默认全脱敏
        SensitiveContext adminCtx = new SensitiveContext();
        adminCtx.setUserId(1L);
        adminCtx.setRoles(Set.of("ROLE_ADMIN"));
        SensitiveContextHolder.set(adminCtx);
        String adminListJson = objectMapper.writeValueAsString(elder);
        assertTrue(adminListJson.contains("138****5678"));
        assertTrue(adminListJson.contains("440***********1234"));
        assertTrue(adminListJson.contains("[已脱敏健康照护备注]"));

        // 2. 居委会管理员强制审计后 forceUnmask：全明文
        SensitiveContextHolder.enableForceUnmask();
        String adminUnmaskJson = objectMapper.writeValueAsString(elder);
        assertTrue(adminUnmaskJson.contains("13812345678"));
        assertTrue(adminUnmaskJson.contains("440507194305181234"));
        assertTrue(adminUnmaskJson.contains("高血压二级"));

        // 3. 网格员本网格可见电话/门牌，身份证仍脱敏；跨网格全脱敏
        SensitiveContext gridCtx = new SensitiveContext();
        gridCtx.setUserId(2L);
        gridCtx.setRoles(Set.of("ROLE_GRID_WORKER"));
        gridCtx.setUserGridId(1L);
        SensitiveContextHolder.set(gridCtx);
        String sameGridJson = objectMapper.writeValueAsString(elder);
        assertTrue(sameGridJson.contains("13812345678"));
        assertTrue(sameGridJson.contains("2单元502室"));
        assertTrue(sameGridJson.contains("440***********1234"));

        gridCtx.setUserGridId(2L); // 跨网格
        String crossGridJson = objectMapper.writeValueAsString(elder);
        assertTrue(crossGridJson.contains("138****5678"));

        // 4. 志愿者仅本人已接单/服务中可见电话与门牌，完单后恢复脱敏
        ServiceOrderVO order = new ServiceOrderVO();
        order.setElderId(10L);
        order.setServiceGridId(1L);
        order.setVolunteerUserId(5L);
        order.setElderPhone("13812345678");
        order.setServiceRoomNo("2单元502室");
        order.setStatus("IN_SERVICE");

        SensitiveContext volCtx = new SensitiveContext();
        volCtx.setUserId(5L);
        volCtx.setRoles(Set.of("ROLE_VOLUNTEER"));
        SensitiveContextHolder.set(volCtx);
        String inServiceJson = objectMapper.writeValueAsString(order);
        assertTrue(inServiceJson.contains("13812345678"));
        assertTrue(inServiceJson.contains("2单元502室"));

        order.setStatus("COMPLETED");
        String completedJson = objectMapper.writeValueAsString(order);
        assertTrue(completedJson.contains("138****5678"));
        assertFalse(completedJson.contains("2单元502室"));
    }

    @Test
    void testMultiAttributeRecommendDispatchScoring() {
        RecommendDispatchService.Weights w = new RecommendDispatchService.Weights(0.35, 0.30, 0.20, 0.15);
        // 志愿者 A：距离近(0.3km)、技能完全匹配、评分 5.0、空闲
        var scoreA = RecommendDispatchService.computeScore(
                0.3, 5.0, "MEDICAL_ESCORT", List.of("MEDICAL_ESCORT"), 5.0, 0, 0, 3, w);
        double totalA = scoreA.getDistanceWeighted() + scoreA.getSkillWeighted()
                + scoreA.getRatingWeighted() + scoreA.getLoadWeighted();

        // 志愿者 B：距离远(3.5km)、技能不匹配、评分 4.0、已有 2 单在途
        var scoreB = RecommendDispatchService.computeScore(
                3.5, 5.0, "MEDICAL_ESCORT", List.of("REPAIR"), 4.0, 1, 2, 3, w);
        double totalB = scoreB.getDistanceWeighted() + scoreB.getSkillWeighted()
                + scoreB.getRatingWeighted() + scoreB.getLoadWeighted();

        assertTrue(totalA > 95.0, "优质匹配候选人得分应 > 95, actual=" + totalA);
        assertTrue(totalA > totalB + 40.0, "优质候选人应大幅领先不匹配候选人");
    }

    @Test
    void testDualTrackFreezeSubsidyPriority() {
        // 补贴 40 + 时间币 50，下单需 55 -> 优先冻结 40 补贴 + 15 时间币
        var split = TimeBankLedgerService.computeFreezeSplit(
                new BigDecimal("40.00"), new BigDecimal("50.00"), new BigDecimal("55.00"));
        assertEquals(new BigDecimal("40.00"), split.getFrozenSubsidy());
        assertEquals(new BigDecimal("15.00"), split.getFrozenCoin());

        // 合计不足应抛出 BALANCE_INSUFFICIENT (42201)
        BusinessException ex = assertThrows(BusinessException.class, () ->
                TimeBankLedgerService.computeFreezeSplit(
                        new BigDecimal("20.00"), new BigDecimal("10.00"), new BigDecimal("35.00")));
        assertEquals(ErrorCode.BALANCE_INSUFFICIENT, ex.getErrorCode());
    }
}
