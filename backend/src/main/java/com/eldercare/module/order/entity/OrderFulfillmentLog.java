package com.eldercare.module.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("order_fulfillment_log")
public class OrderFulfillmentLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long volunteerUserId;
    private String actionType;
    private BigDecimal lat;
    private BigDecimal lng;
    private BigDecimal distanceMeters;
    private Integer geofencePassed;
    private Integer isMockLocation;
    private String photoUrls;
    private String remark;
    private LocalDateTime createdAt;
}
