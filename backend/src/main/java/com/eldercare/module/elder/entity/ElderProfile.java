package com.eldercare.module.elder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("elder_profile")
public class ElderProfile {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String name;
    private Integer gender;
    private LocalDate birthDate;
    private Integer age;
    private String idCard;
    private String phone;
    private Long gridId;
    private Long buildingId;
    private String roomNo;
    private Integer isSolitary;
    private Integer disabilityLevel;
    private String chronicDiseases;
    private String emergencyContactName;
    private String emergencyContactPhone;
    private Long createdBy;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
