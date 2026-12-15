package com.eldercare.module.timebank.service;

import com.eldercare.module.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 核心定时任务：
 * 1. 每月 1 日 00:05 统一重置并发放社区公益补贴额度
 * 2. 每 30 分钟扫描超 48 小时未评价工单，自动默认好评并触发风控与结算
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TimeBankScheduledTasks {

    private final TimeBankLedgerService ledgerService;
    private final OrderService orderService;

    @Scheduled(cron = "0 5 0 1 * ?")
    public void monthlySubsidyJob() {
        int updated = ledgerService.resetMonthlySubsidyForAllElders();
        log.info("[Scheduled] 月度社区公益补贴发放完成，处理老人数={}", updated);
    }

    @Scheduled(cron = "0 */30 * * * ?")
    public void autoEvaluateJob() {
        int processed = orderService.autoEvaluateExpiredOrders();
        if (processed > 0) {
            log.info("[Scheduled] 超时未评价工单自动默认好评处理数={}", processed);
        }
    }
}
