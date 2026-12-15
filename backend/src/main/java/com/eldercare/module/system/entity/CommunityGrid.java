package com.eldercare.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("community_grid")
public class CommunityGrid {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String gridCode;
    private String gridName;
    private BigDecimal centerLat;
    private BigDecimal centerLng;
    private String description;
    private LocalDateTime createdAt;
}
