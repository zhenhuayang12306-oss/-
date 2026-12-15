package com.eldercare.module.timebank.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("mall_exchange_order")
public class MallExchangeOrder {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String exchangeNo;
    private Long userId;
    private Long accountId;
    private Long itemId;
    private String itemName;
    private Integer quantity;
    private BigDecimal totalCoins;
    private String verifyCode;
    private String status;
    private Long verifiedBy;
    private LocalDateTime verifiedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
