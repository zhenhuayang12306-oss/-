package com.eldercare.module.order.vo;

import com.eldercare.common.sensitive.ElderDataScoped;
import com.eldercare.common.sensitive.Sensitive;
import com.eldercare.common.sensitive.SensitiveType;
import com.eldercare.module.order.entity.OrderAnomalyReview;
import com.eldercare.module.order.entity.OrderEvaluation;
import com.eldercare.module.order.entity.OrderFulfillmentLog;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 助老服务工单详情与列表视图对象（支持志愿者按履约态动态放行电话与门牌）
 */
@Data
public class ServiceOrderVO implements ElderDataScoped {
    private Long id;
    private String orderNo;
    private Long elderId;
    private String elderName;

    @Sensitive(SensitiveType.PHONE)
    private String elderPhone;

    private Long categoryId;
    private String categoryName;
    private String requiredSkillTag;
    private String orderChannel;
    private Long creatorUserId;
    private String creatorName;
    private Long volunteerUserId;
    private String volunteerName;
    private String dispatchMode;
    private String urgencyLevel;

    private Long serviceGridId;
    private String serviceGridName;
    private Long serviceBuildingId;
    private String serviceBuildingName;

    @Sensitive(SensitiveType.ROOM_NO)
    private String serviceRoomNo;

    private BigDecimal serviceLat;
    private BigDecimal serviceLng;
    private LocalDateTime appointmentTime;
    private String remark;

    private BigDecimal estimatedHours;
    private BigDecimal difficultyFactor;
    private BigDecimal estimatedCoins;
    private BigDecimal frozenSubsidyAmount;
    private BigDecimal frozenCoinAmount;
    private Integer actualMinutes;
    private BigDecimal settledCoins;

    private String status;
    private Integer riskFlag;
    private String riskReasons;
    private String dispatchScoreSnapshot;

    private LocalDateTime createdAt;
    private LocalDateTime acceptedAt;
    private LocalDateTime checkinAt;
    private LocalDateTime checkoutAt;
    private LocalDateTime completedAt;

    private List<OrderFulfillmentLog> fulfillmentLogs;
    private OrderEvaluation evaluation;
    private OrderAnomalyReview anomalyReview;

    @Override
    public Long getScopedElderId() {
        return elderId;
    }

    @Override
    public Long getScopedGridId() {
        return serviceGridId;
    }

    @Override
    public Long getScopedVolunteerUserId() {
        return volunteerUserId;
    }

    @Override
    public boolean isScopedInFulfillment() {
        return "ACCEPTED".equals(status) || "IN_SERVICE".equals(status);
    }
}
