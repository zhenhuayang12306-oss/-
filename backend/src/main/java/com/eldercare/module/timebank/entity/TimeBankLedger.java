package com.eldercare.module.timebank.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("time_bank_ledger")
public class TimeBankLedger {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String ledgerNo;
    private String bizNo;
    private Long accountId;
    private String bizType;
    private String assetType;
    private String direction;
    private BigDecimal amount;
    private BigDecimal balanceBefore;
    private BigDecimal balanceAfter;
    private Long counterpartyAccountId;
    private String remark;
    private LocalDateTime createdAt;
}
