package com.eldercare.module.order.service;

import com.eldercare.common.exception.BusinessException;
import com.eldercare.common.result.ErrorCode;
import com.eldercare.module.order.entity.ServiceOrder;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 公海高并发抢单【外层分布式锁服务（严禁标注 @Transactional）】
 * 严格遵循“外层 Redisson 加锁 -> 内层独立 Bean 执行事务并 COMMIT -> 外层 finally 释放锁”架构红线
 */
@Service
@RequiredArgsConstructor
public class OrderGrabService {

    public static final String GRAB_LOCK_PREFIX = "lock:order:grab:";

    private final RedissonClient redissonClient;
    private final OrderGrabTxService orderGrabTxService;

    public ServiceOrder grabOrder(Long orderId, Long volunteerUserId) {
        return lockAndAccept(orderId, volunteerUserId, "POOL_GRAB", null);
    }

    public ServiceOrder dispatchOrder(Long orderId, Long volunteerUserId, String scoreSnapshot) {
        return lockAndAccept(orderId, volunteerUserId, "SMART_DISPATCH", scoreSnapshot);
    }

    private ServiceOrder lockAndAccept(Long orderId, Long volunteerUserId, String mode, String scoreSnapshot) {
        RLock lock = redissonClient.getLock(GRAB_LOCK_PREFIX + orderId);
        boolean locked = false;
        try {
            // 高并发抢单采用快速失败（waitTime=0），避免大量线程阻塞堆积
            locked = lock.tryLock(0, 10, TimeUnit.SECONDS);
            if (!locked) {
                throw new BusinessException(ErrorCode.ORDER_ALREADY_GRABBED);
            }
            return orderGrabTxService.doAcceptInTransaction(orderId, volunteerUserId, mode, scoreSnapshot);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "抢单加锁过程被中断");
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
