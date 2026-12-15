package com.eldercare.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("community_building")
public class CommunityBuilding {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long gridId;
    private String buildingName;
    private String addressDetail;
    private BigDecimal lat;
    private BigDecimal lng;
    private LocalDateTime createdAt;
}
