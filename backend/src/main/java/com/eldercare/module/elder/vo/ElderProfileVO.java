package com.eldercare.module.elder.vo;

import com.eldercare.common.sensitive.ElderDataScoped;
import com.eldercare.common.sensitive.Sensitive;
import com.eldercare.common.sensitive.SensitiveType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 老人健康档案视图对象（含 @Sensitive 动态脱敏注解与上下文感知接口）
 */
@Data
public class ElderProfileVO implements ElderDataScoped {
    private Long id;
    private Long userId;
    private String name;
    private Integer gender;
    private LocalDate birthDate;
    private Integer age;

    @Sensitive(SensitiveType.ID_CARD)
    private String idCard;

    @Sensitive(SensitiveType.PHONE)
    private String phone;

    private Long gridId;
    private String gridName;
    private Long buildingId;
    private String buildingName;

    @Sensitive(SensitiveType.ROOM_NO)
    private String roomNo;

    private Integer isSolitary;
    private Integer disabilityLevel;

    @Sensitive(SensitiveType.HEALTH_NOTE)
    private String chronicDiseases;

    private String emergencyContactName;
    @Sensitive(SensitiveType.PHONE)
    private String emergencyContactPhone;
    private boolean hasLoginAccount;

    // 独立时间银行账户摘要
    private BigDecimal timeCoinBalance;
    private BigDecimal monthlySubsidyBalance;
    private BigDecimal frozenCoin;
    private BigDecimal frozenSubsidy;

    private Long auditLogId;
    private LocalDateTime createdAt;

    @Override
    public Long getScopedElderId() {
        return id;
    }

    @Override
    public Long getScopedGridId() {
        return gridId;
    }
}
