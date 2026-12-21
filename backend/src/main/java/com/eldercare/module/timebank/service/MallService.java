package com.eldercare.module.timebank.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eldercare.common.exception.BusinessException;
import com.eldercare.common.result.ErrorCode;
import com.eldercare.common.result.PageResult;
import com.eldercare.module.timebank.entity.MallExchangeOrder;
import com.eldercare.module.timebank.entity.MallItem;
import com.eldercare.module.timebank.entity.TimeBankAccount;
import com.eldercare.module.timebank.mapper.MallExchangeOrderMapper;
import com.eldercare.module.timebank.mapper.MallItemMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 社区爱心驿站物资兑换与 8 位核销码核销服务（乐观锁防超卖）
 */
@Service
@RequiredArgsConstructor
public class MallService {

    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final MallItemMapper mallItemMapper;
    private final MallExchangeOrderMapper exchangeOrderMapper;
    private final TimeBankLedgerService ledgerService;

    public List<MallItem> listItems(boolean includeOffShelf) {
        LambdaQueryWrapper<MallItem> qw = new LambdaQueryWrapper<>();
        if (!includeOffShelf) {
            qw.eq(MallItem::getStatus, 1);
        }
        qw.orderByAsc(MallItem::getId);
        return mallItemMapper.selectList(qw);
    }

    public MallItem saveItem(MallItem item) {
        if (item.getId() == null) {
            if (item.getVersion() == null) {
                item.setVersion(0);
            }
            if (item.getStatus() == null) {
                item.setStatus(1);
            }
            mallItemMapper.insert(item);
        } else {
            MallItem db = mallItemMapper.selectById(item.getId());
            if (db == null) {
                throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
            }
            item.setVersion(db.getVersion());
            mallItemMapper.updateById(item);
        }
        return mallItemMapper.selectById(item.getId());
    }

    @Transactional(rollbackFor = Exception.class)
    public MallExchangeOrder exchange(Long userId, Long itemId, int quantity) {
        if (quantity <= 0) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "兑换数量须大于 0");
        }
        MallItem item = mallItemMapper.selectById(itemId);
        if (item == null || item.getStatus() == null || item.getStatus() != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "商品不存在或已下架");
        }
        if (item.getStock() < quantity) {
            throw new BusinessException(ErrorCode.ITEM_STOCK_INSUFFICIENT);
        }
        item.setStock(item.getStock() - quantity);
        int rows = mallItemMapper.updateById(item);
        if (rows == 0) {
            throw new BusinessException(ErrorCode.ITEM_STOCK_INSUFFICIENT, "商品抢兑繁忙，请重试");
        }

        BigDecimal totalCoins = item.getRequiredCoins().multiply(BigDecimal.valueOf(quantity));
        String exchangeNo = "EXC" + System.currentTimeMillis()
                + String.format("%04d", java.util.concurrent.ThreadLocalRandom.current().nextInt(10000));
        TimeBankAccount acct = ledgerService.deductCoinsForMall(userId, exchangeNo, totalCoins, item.getItemName());

        MallExchangeOrder order = new MallExchangeOrder();
        order.setExchangeNo(exchangeNo);
        order.setUserId(userId);
        order.setAccountId(acct.getId());
        order.setItemId(item.getId());
        order.setItemName(item.getItemName());
        order.setQuantity(quantity);
        order.setTotalCoins(totalCoins);
        order.setVerifyCode(generateUniqueVerifyCode());
        order.setStatus("PENDING_VERIFY");
        exchangeOrderMapper.insert(order);
        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    public MallExchangeOrder cancelExchange(Long userId, Long exchangeId) {
        MallExchangeOrder order = exchangeOrderMapper.selectById(exchangeId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (!"PENDING_VERIFY".equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.ORDER_STATUS_INVALID, "仅待核销订单支持撤单退币");
        }
        // 原子条件状态更新：防并发双击撤单导致重复退币与库存双倍回补
        int updated = exchangeOrderMapper.update(null, new LambdaUpdateWrapper<MallExchangeOrder>()
                .eq(MallExchangeOrder::getId, exchangeId)
                .eq(MallExchangeOrder::getStatus, "PENDING_VERIFY")
                .set(MallExchangeOrder::getStatus, "CANCELLED"));
        if (updated == 0) {
            throw new BusinessException(ErrorCode.OPTIMISTIC_LOCK_CONFLICT, "该兑换单已被处理，请勿重复撤单");
        }
        order.setStatus("CANCELLED");

        MallItem item = mallItemMapper.selectById(order.getItemId());
        if (item != null) {
            item.setStock(item.getStock() + order.getQuantity());
            mallItemMapper.updateById(item);
        }
        ledgerService.refundCoinsForMall(order.getAccountId(), order.getExchangeNo(), order.getTotalCoins(), order.getItemName());
        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    public MallExchangeOrder verifyByCode(String verifyCode, Long operatorId) {
        MallExchangeOrder order = exchangeOrderMapper.selectOne(
                new LambdaQueryWrapper<MallExchangeOrder>().eq(MallExchangeOrder::getVerifyCode, verifyCode.trim().toUpperCase()));
        if (order == null || !"PENDING_VERIFY".equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.VERIFY_CODE_INVALID);
        }
        LocalDateTime now = LocalDateTime.now();
        int updated = exchangeOrderMapper.update(null, new LambdaUpdateWrapper<MallExchangeOrder>()
                .eq(MallExchangeOrder::getId, order.getId())
                .eq(MallExchangeOrder::getStatus, "PENDING_VERIFY")
                .set(MallExchangeOrder::getStatus, "VERIFIED")
                .set(MallExchangeOrder::getVerifiedBy, operatorId)
                .set(MallExchangeOrder::getVerifiedAt, now));
        if (updated == 0) {
            throw new BusinessException(ErrorCode.VERIFY_CODE_INVALID);
        }
        order.setStatus("VERIFIED");
        order.setVerifiedBy(operatorId);
        order.setVerifiedAt(now);
        return order;
    }

    public PageResult<MallExchangeOrder> listExchanges(Long userId, String status, long pageNum, long pageSize) {
        LambdaQueryWrapper<MallExchangeOrder> qw = new LambdaQueryWrapper<>();
        if (userId != null) {
            qw.eq(MallExchangeOrder::getUserId, userId);
        }
        if (status != null && !status.isBlank()) {
            qw.eq(MallExchangeOrder::getStatus, status);
        }
        qw.orderByDesc(MallExchangeOrder::getCreatedAt);
        Page<MallExchangeOrder> page = exchangeOrderMapper.selectPage(new Page<>(pageNum, pageSize), qw);
        return PageResult.of(page.getTotal(), pageNum, pageSize, page.getRecords());
    }

    private String generateUniqueVerifyCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder(8);
            for (int i = 0; i < 8; i++) {
                sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
            }
            String code = sb.toString();
            Long cnt = exchangeOrderMapper.selectCount(
                    new LambdaQueryWrapper<MallExchangeOrder>().eq(MallExchangeOrder::getVerifyCode, code));
            if (cnt == 0) {
                return code;
            }
        }
        throw new BusinessException(ErrorCode.INTERNAL_ERROR, "生成唯一核销码失败");
    }
}
