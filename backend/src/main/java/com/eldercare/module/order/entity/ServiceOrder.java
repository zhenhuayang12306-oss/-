package com.eldercare.module.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("service_order")
public class ServiceOrder {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long elderId;
    private Long categoryId;
    private String orderChannel;
    private Long creatorUserId;
    private Long volunteerUserId;
    private String dispatchMode;
    private String urgencyLevel;
    private Long serviceGridId;
    private Long serviceBuildingId;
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
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime acceptedAt;
    private LocalDateTime checkinAt;
    private LocalDateTime checkoutAt;
    private LocalDateTime completedAt;
    private LocalDateTime updatedAt;
}
