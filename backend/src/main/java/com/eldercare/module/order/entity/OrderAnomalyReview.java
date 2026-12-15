package com.eldercare.module.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("order_anomaly_review")
public class OrderAnomalyReview {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private String riskTypes;
    private Long reviewerUserId;
    private String decision;
    private Integer adjustedMinutes;
    private BigDecimal adjustedCoins;
    private String reviewComment;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
}
