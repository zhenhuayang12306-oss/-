package com.eldercare.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sensitive_audit_log")
public class SensitiveAuditLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long operatorUserId;
    private String operatorName;
    private String operatorRole;
    private Long targetElderId;
    private String targetFields;
    private String reason;
    private String clientIp;
    private String requestUri;
    private LocalDateTime createdAt;
}
