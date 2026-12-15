package com.eldercare.module.elder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("family_elder_bind")
public class FamilyElderBind {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long familyUserId;
    private Long elderId;
    private String relationType;
    private String bindStatus;
    private String verifyMethod;
    private Long verifiedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
