package com.eldercare.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.eldercare.module.order.entity.ServiceOrder;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

public interface ServiceOrderMapper extends BaseMapper<ServiceOrder> {

    /**
     * 公海高并发抢单条件乐观锁更新（配合外层 Redisson 分布式锁双重防超抢）
     */
    @Update("""
            UPDATE service_order
            SET status = 'ACCEPTED',
                volunteer_user_id = #{volunteerUserId},
                dispatch_mode = #{dispatchMode},
                accepted_at = #{acceptedAt},
                dispatch_score_snapshot = #{scoreSnapshot},
                version = version + 1
            WHERE id = #{orderId}
              AND status = 'PENDING'
              AND version = #{expectedVersion}
            """)
    int acceptOrderWithOptimisticLock(@Param("orderId") Long orderId,
                                      @Param("volunteerUserId") Long volunteerUserId,
                                      @Param("dispatchMode") String dispatchMode,
                                      @Param("acceptedAt") LocalDateTime acceptedAt,
                                      @Param("scoreSnapshot") String scoreSnapshot,
                                      @Param("expectedVersion") Integer expectedVersion);
}
