package com.eldercare.module.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eldercare.common.exception.BusinessException;
import com.eldercare.common.result.ErrorCode;
import com.eldercare.module.elder.entity.ElderProfile;
import com.eldercare.module.elder.entity.VolunteerProfile;
import com.eldercare.module.elder.mapper.ElderProfileMapper;
import com.eldercare.module.elder.mapper.VolunteerProfileMapper;
import com.eldercare.module.order.entity.ServiceOrder;
import com.eldercare.module.order.mapper.ServiceOrderMapper;
import com.eldercare.module.system.service.SysConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 公海抢单与派单【内层事务 Bean】
 * 独立于 OrderGrabService 之外，确保事务先 COMMIT 再由外层释放 Redisson 分布式锁
 */
@Service
@RequiredArgsConstructor
public class OrderGrabTxService {

    private final ServiceOrderMapper orderMapper;
    private final VolunteerProfileMapper volunteerProfileMapper;
    private final ElderProfileMapper elderProfileMapper;
    private final SysConfigService sysConfigService;

    @Transactional(rollbackFor = Exception.class)
    public ServiceOrder doAcceptInTransaction(Long orderId, Long volunteerUserId,
                                              String dispatchMode, String scoreSnapshot) {
        ServiceOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "工单不存在");
        }
        if (!"PENDING".equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.ORDER_ALREADY_GRABBED);
        }

        // 防止老人本人自接自单
        ElderProfile elder = elderProfileMapper.selectById(order.getElderId());
        if (elder != null && Objects.equals(elder.getUserId(), volunteerUserId)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "不能认领本人名下的助老工单");
        }

        // 校验志愿者同时在途工单上限（防恶意囤单）
        int maxActive = sysConfigService.getInt("order.volunteer.max_active", 3);
        long activeCount = orderMapper.selectCount(new LambdaQueryWrapper<ServiceOrder>()
                .eq(ServiceOrder::getVolunteerUserId, volunteerUserId)
                .in(ServiceOrder::getStatus, List.of("ACCEPTED", "IN_SERVICE")));
        if (activeCount >= maxActive) {
            throw new BusinessException(ErrorCode.ACTIVE_ORDER_LIMIT,
                    "当前在途工单数已达上限(" + maxActive + "单)，请先完成现有服务");
        }

        // 数据库条件乐观锁更新（与外层 Redisson 锁形成双保险）
        int rows = orderMapper.acceptOrderWithOptimisticLock(
                orderId, volunteerUserId, dispatchMode, LocalDateTime.now(), scoreSnapshot, order.getVersion());
        if (rows == 0) {
            throw new BusinessException(ErrorCode.ORDER_ALREADY_GRABBED);
        }

        // 同步更新志愿者在途负载计数
        VolunteerProfile vp = volunteerProfileMapper.selectOne(
                new LambdaQueryWrapper<VolunteerProfile>().eq(VolunteerProfile::getUserId, volunteerUserId));
        if (vp != null) {
            volunteerProfileMapper.incrementActiveOrderCount(volunteerUserId);
        }
        return orderMapper.selectById(orderId);
    }
}
