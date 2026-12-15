package com.eldercare.module.timebank.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("time_bank_account")
public class TimeBankAccount {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String accountNo;
    private Long userId;
    private Long elderId;
    private BigDecimal timeCoinBalance;
    private BigDecimal frozenCoin;
    private BigDecimal monthlySubsidyBalance;
    private BigDecimal frozenSubsidy;
    private BigDecimal totalVolunteerHours;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
