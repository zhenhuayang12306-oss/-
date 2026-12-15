package com.eldercare.module.elder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("volunteer_profile")
public class VolunteerProfile {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String skillTags;
    private Long homeGridId;
    private BigDecimal homeLat;
    private BigDecimal homeLng;
    private BigDecimal avgRating;
    private Integer completedOrderCount;
    private Integer activeOrderCount;
    private Integer violationCount;
    private Integer starLevel;
    private Integer availableStatus;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
