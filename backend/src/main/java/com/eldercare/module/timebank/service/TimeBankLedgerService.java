package com.eldercare.module.timebank.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eldercare.common.exception.BusinessException;
import com.eldercare.common.result.ErrorCode;
import com.eldercare.common.result.PageResult;
import com.eldercare.module.elder.entity.ElderProfile;
import com.eldercare.module.elder.entity.FamilyElderBind;
import com.eldercare.module.elder.mapper.ElderProfileMapper;
import com.eldercare.module.elder.mapper.FamilyElderBindMapper;
import com.eldercare.module.system.service.SysConfigService;
import com.eldercare.module.timebank.entity.TimeBankAccount;
import com.eldercare.module.timebank.entity.TimeBankLedger;
import com.eldercare.module.timebank.mapper.TimeBankAccountMapper;
import com.eldercare.module.timebank.mapper.TimeBankLedgerMapper;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * “时间银行”双指标单账本核心账务引擎
 * 红线：严禁绕过流水直接改余额；所有变更受事务 + 乐观锁(@Version) 保护；双轨冻结原路退回防套利
 */
@Service
@RequiredArgsConstructor
public class TimeBankLedgerService {

    private final TimeBankAccountMapper accountMapper;
    private final TimeBankLedgerMapper ledgerMapper;
    private final ElderProfileMapper elderProfileMapper;
    private final FamilyElderBindMapper familyBindMapper;
    private final SysConfigService sysConfigService;

    @Data
    @AllArgsConstructor
    public static class FreezeAllocation {
        private BigDecimal frozenSubsidy;
        private BigDecimal frozenCoin;
    }

    /**
     * 纯函数计算双轨冻结拆分（优先公益补贴、不足扣个人时间币），便于单元测试直接验证
     */
    public static FreezeAllocation computeFreezeSplit(BigDecimal subsidyAvailable,
                                                      BigDecimal coinAvailable,
                                                      BigDecimal required) {
        BigDecimal subAvail = subsidyAvailable != null ? subsidyAvailable : BigDecimal.ZERO;
        BigDecimal coinAvail = coinAvailable != null ? coinAvailable : BigDecimal.ZERO;
        if (subAvail.add(coinAvail).compareTo(required) < 0) {
            throw new BusinessException(ErrorCode.BALANCE_INSUFFICIENT);
        }
        BigDecimal useSub = subAvail.min(required).setScale(2, RoundingMode.HALF_UP);
        BigDecimal useCoin = required.subtract(useSub).setScale(2, RoundingMode.HALF_UP);
        return new FreezeAllocation(useSub, useCoin);
    }

    /**
     * 计算老人月度公益补贴标准（取最高档）
     */
    public BigDecimal calculateMonthlySubsidy(ElderProfile elder) {
        BigDecimal normalAmt = sysConfigService.getDecimal("subsidy.monthly.normal_elder", "20.00");
        BigDecimal solitaryAmt = sysConfigService.getDecimal("subsidy.monthly.solitary", "40.00");
        BigDecimal disabledAmt = sysConfigService.getDecimal("subsidy.monthly.disabled", "60.00");
        if (elder.getDisabilityLevel() != null && elder.getDisabilityLevel() >= 1) {
            return disabledAmt;
        }
        if (elder.getIsSolitary() != null && elder.getIsSolitary() == 1) {
            return solitaryAmt;
        }
        if (elder.getAge() != null && elder.getAge() >= 75) {
            return normalAmt;
        }
        return normalAmt;
    }

    /**
     * 为新建老人档案初始化独立时间银行账户并发放首月公益补贴
     */
    @Transactional(rollbackFor = Exception.class)
    public TimeBankAccount initAccountForElder(ElderProfile elder) {
        TimeBankAccount existing = accountMapper.selectOne(
                new LambdaQueryWrapper<TimeBankAccount>().eq(TimeBankAccount::getElderId, elder.getId()));
        if (existing != null) {
            return existing;
        }
        BigDecimal initialSubsidy = calculateMonthlySubsidy(elder);
        TimeBankAccount acct = new TimeBankAccount();
        acct.setAccountNo("TB" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + String.format("%06d", elder.getId()));
        acct.setUserId(elder.getUserId());
        acct.setElderId(elder.getId());
        acct.setTimeCoinBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        acct.setFrozenCoin(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        acct.setMonthlySubsidyBalance(initialSubsidy);
        acct.setFrozenSubsidy(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        acct.setTotalVolunteerHours(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        acct.setVersion(0);
        accountMapper.insert(acct);

        String bizNo = "SUB-INIT-" + elder.getId();
        insertLedger(bizNo, acct.getId(), "SUBSIDY_GRANT", "SUBSIDY", "IN",
                initialSubsidy, BigDecimal.ZERO, initialSubsidy, null, "建档自动发放首月社区公益补贴");
        return acct;
    }

    /**
     * 获取或创建用户关联账户
     */
    @Transactional(rollbackFor = Exception.class)
    public TimeBankAccount getOrCreateUserAccount(Long userId) {
        TimeBankAccount acct = accountMapper.selectOne(
                new LambdaQueryWrapper<TimeBankAccount>().eq(TimeBankAccount::getUserId, userId));
        if (acct != null) {
            return acct;
        }
        // 若用户关联了老人档案，同步绑定
        ElderProfile elder = elderProfileMapper.selectOne(
                new LambdaQueryWrapper<ElderProfile>().eq(ElderProfile::getUserId, userId));
        if (elder != null) {
            TimeBankAccount elderAcct = accountMapper.selectOne(
                    new LambdaQueryWrapper<TimeBankAccount>().eq(TimeBankAccount::getElderId, elder.getId()));
            if (elderAcct != null) {
                elderAcct.setUserId(userId);
                updateAccountOptimistic(elderAcct);
                return elderAcct;
            }
        }
        TimeBankAccount created = new TimeBankAccount();
        created.setAccountNo("TB" + System.currentTimeMillis() + userId);
        created.setUserId(userId);
        created.setElderId(elder != null ? elder.getId() : null);
        created.setTimeCoinBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        created.setFrozenCoin(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        created.setMonthlySubsidyBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        created.setFrozenSubsidy(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        created.setTotalVolunteerHours(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        created.setVersion(0);
        accountMapper.insert(created);
        return created;
    }

    public TimeBankAccount getElderAccount(Long elderId) {
        TimeBankAccount acct = accountMapper.selectOne(
                new LambdaQueryWrapper<TimeBankAccount>().eq(TimeBankAccount::getElderId, elderId));
        if (acct == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "老人时间银行账户不存在");
        }
        return acct;
    }

    /**
     * 下单双轨预冻结：优先冻结公益补贴，不足冻结时间币
     */
    @Transactional(rollbackFor = Exception.class)
    public FreezeAllocation freezeForOrder(Long elderId, String orderNo, BigDecimal estimatedCoins) {
        TimeBankAccount acct = getElderAccount(elderId);
        FreezeAllocation split = computeFreezeSplit(
                acct.getMonthlySubsidyBalance(), acct.getTimeCoinBalance(), estimatedCoins);

        if (split.getFrozenSubsidy().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal before = acct.getMonthlySubsidyBalance();
            BigDecimal after = before.subtract(split.getFrozenSubsidy());
            acct.setMonthlySubsidyBalance(after);
            acct.setFrozenSubsidy(acct.getFrozenSubsidy().add(split.getFrozenSubsidy()));
            insertLedger(orderNo, acct.getId(), "ORDER_FREEZE", "SUBSIDY", "FREEZE",
                    split.getFrozenSubsidy(), before, after, null, "工单预冻结公益补贴");
        }
        if (split.getFrozenCoin().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal before = acct.getTimeCoinBalance();
            BigDecimal after = before.subtract(split.getFrozenCoin());
            acct.setTimeCoinBalance(after);
            acct.setFrozenCoin(acct.getFrozenCoin().add(split.getFrozenCoin()));
            insertLedger(orderNo, acct.getId(), "ORDER_FREEZE", "TIME_COIN", "FREEZE",
                    split.getFrozenCoin(), before, after, null, "工单预冻结个人时间币");
        }
        updateAccountOptimistic(acct);
        return split;
    }

    /**
     * 取消工单或复核驳回：严格按原路解冻补贴与时间币，杜绝公益补贴套现
     */
    @Transactional(rollbackFor = Exception.class)
    public void unfreezeForOrder(Long elderId, String orderNo, BigDecimal frozenSub, BigDecimal frozenCoin, String reason) {
        TimeBankAccount acct = getElderAccount(elderId);
        if (frozenSub != null && frozenSub.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal before = acct.getMonthlySubsidyBalance();
            BigDecimal after = before.add(frozenSub);
            acct.setMonthlySubsidyBalance(after);
            acct.setFrozenSubsidy(acct.getFrozenSubsidy().subtract(frozenSub).max(BigDecimal.ZERO));
            insertLedger(orderNo, acct.getId(), "ORDER_UNFREEZE", "SUBSIDY", "UNFREEZE",
                    frozenSub, before, after, null, reason + "（原路退回公益补贴）");
        }
        if (frozenCoin != null && frozenCoin.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal before = acct.getTimeCoinBalance();
            BigDecimal after = before.add(frozenCoin);
            acct.setTimeCoinBalance(after);
            acct.setFrozenCoin(acct.getFrozenCoin().subtract(frozenCoin).max(BigDecimal.ZERO));
            insertLedger(orderNo, acct.getId(), "ORDER_UNFREEZE", "TIME_COIN", "UNFREEZE",
                    frozenCoin, before, after, null, reason + "（原路退回时间币）");
        }
        updateAccountOptimistic(acct);
    }

    /**
     * 工单完结自动结算：核销老人双轨冻结（多退少补）+ 志愿者入账时间币与累计荣誉工时
     */
    @Transactional(rollbackFor = Exception.class)
    public void settleOrder(Long elderId, Long volunteerUserId, String orderNo,
                            BigDecimal frozenSub, BigDecimal frozenCoin,
                            BigDecimal settledCoins, BigDecimal volunteerHours) {
        TimeBankAccount elderAcct = getElderAccount(elderId);
        TimeBankAccount volAcct = getOrCreateUserAccount(volunteerUserId);

        BigDecimal fSub = frozenSub != null ? frozenSub : BigDecimal.ZERO;
        BigDecimal fCoin = frozenCoin != null ? frozenCoin : BigDecimal.ZERO;
        BigDecimal totalFrozen = fSub.add(fCoin);

        // 1. 核销老人冻结额度
        elderAcct.setFrozenSubsidy(elderAcct.getFrozenSubsidy().subtract(fSub).max(BigDecimal.ZERO));
        elderAcct.setFrozenCoin(elderAcct.getFrozenCoin().subtract(fCoin).max(BigDecimal.ZERO));

        if (settledCoins.compareTo(totalFrozen) <= 0) {
            // 优先消耗补贴，剩余结余优先退回个人时间币、再退回公益补贴
            BigDecimal surplus = totalFrozen.subtract(settledCoins);
            BigDecimal refundCoin = surplus.min(fCoin);
            BigDecimal refundSub = surplus.subtract(refundCoin);
            BigDecimal usedSub = fSub.subtract(refundSub);
            BigDecimal usedCoin = fCoin.subtract(refundCoin);

            if (usedSub.compareTo(BigDecimal.ZERO) > 0) {
                insertLedger(orderNo, elderAcct.getId(), "ORDER_SETTLE_OUT", "SUBSIDY", "OUT",
                        usedSub, elderAcct.getMonthlySubsidyBalance(), elderAcct.getMonthlySubsidyBalance(),
                        volAcct.getId(), "工单完结核销公益补贴");
            }
            if (usedCoin.compareTo(BigDecimal.ZERO) > 0) {
                insertLedger(orderNo, elderAcct.getId(), "ORDER_SETTLE_OUT", "TIME_COIN", "OUT",
                        usedCoin, elderAcct.getTimeCoinBalance(), elderAcct.getTimeCoinBalance(),
                        volAcct.getId(), "工单完结核销个人时间币");
            }
            if (refundCoin.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal before = elderAcct.getTimeCoinBalance();
                BigDecimal after = before.add(refundCoin);
                elderAcct.setTimeCoinBalance(after);
                insertLedger(orderNo, elderAcct.getId(), "ORDER_UNFREEZE", "TIME_COIN", "UNFREEZE",
                        refundCoin, before, after, null, "工单实际结算结余退回时间币");
            }
            if (refundSub.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal before = elderAcct.getMonthlySubsidyBalance();
                BigDecimal after = before.add(refundSub);
                elderAcct.setMonthlySubsidyBalance(after);
                insertLedger(orderNo, elderAcct.getId(), "ORDER_UNFREEZE", "SUBSIDY", "UNFREEZE",
                        refundSub, before, after, null, "工单实际结算结余退回公益补贴");
            }
        } else {
            // 管理员复核调增时长：先记录已冻结额度的核销流水，再补扣差额（若老人余额不足则社区公益兜底并单独立流水）
            if (fSub.compareTo(BigDecimal.ZERO) > 0) {
                insertLedger(orderNo, elderAcct.getId(), "ORDER_SETTLE_OUT", "SUBSIDY", "OUT",
                        fSub, elderAcct.getMonthlySubsidyBalance(), elderAcct.getMonthlySubsidyBalance(),
                        volAcct.getId(), "复核调增核销原冻结公益补贴");
            }
            if (fCoin.compareTo(BigDecimal.ZERO) > 0) {
                insertLedger(orderNo, elderAcct.getId(), "ORDER_SETTLE_OUT", "TIME_COIN", "OUT",
                        fCoin, elderAcct.getTimeCoinBalance(), elderAcct.getTimeCoinBalance(),
                        volAcct.getId(), "复核调增核销原冻结时间币");
            }
            BigDecimal extra = settledCoins.subtract(totalFrozen);
            BigDecimal extraSub = elderAcct.getMonthlySubsidyBalance().min(extra);
            if (extraSub.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal before = elderAcct.getMonthlySubsidyBalance();
                elderAcct.setMonthlySubsidyBalance(before.subtract(extraSub));
                insertLedger(orderNo, elderAcct.getId(), "ORDER_SETTLE_OUT", "SUBSIDY", "OUT",
                        extraSub, before, elderAcct.getMonthlySubsidyBalance(), volAcct.getId(), "复核调增补扣公益补贴");
            }
            BigDecimal rem = extra.subtract(extraSub);
            BigDecimal extraCoin = elderAcct.getTimeCoinBalance().min(rem);
            if (extraCoin.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal before = elderAcct.getTimeCoinBalance();
                elderAcct.setTimeCoinBalance(before.subtract(extraCoin));
                insertLedger(orderNo, elderAcct.getId(), "ORDER_SETTLE_OUT", "TIME_COIN", "OUT",
                        extraCoin, before, elderAcct.getTimeCoinBalance(), volAcct.getId(), "复核调增补扣时间币");
            }
            BigDecimal communityTopup = rem.subtract(extraCoin);
            if (communityTopup.compareTo(BigDecimal.ZERO) > 0) {
                insertLedger(orderNo, elderAcct.getId(), "SUBSIDY_GRANT", "SUBSIDY", "IN",
                        communityTopup, elderAcct.getMonthlySubsidyBalance(), elderAcct.getMonthlySubsidyBalance(),
                        volAcct.getId(), "复核调增余额不足部分由社区公益兜底补贴");
            }
        }

        // 2. 志愿者双指标入账（可流通时间币 + 只增不减荣誉工时）
        BigDecimal volCoinBefore = volAcct.getTimeCoinBalance();
        BigDecimal volCoinAfter = volCoinBefore.add(settledCoins);
        volAcct.setTimeCoinBalance(volCoinAfter);

        BigDecimal volHoursBefore = volAcct.getTotalVolunteerHours();
        BigDecimal volHoursAfter = volHoursBefore.add(volunteerHours);
        volAcct.setTotalVolunteerHours(volHoursAfter);

        // 按账户 ID 升序执行乐观锁更新，避免死锁
        if (elderAcct.getId().equals(volAcct.getId())) {
            updateAccountOptimistic(volAcct);
        } else if (elderAcct.getId() < volAcct.getId()) {
            updateAccountOptimistic(elderAcct);
            updateAccountOptimistic(volAcct);
        } else {
            updateAccountOptimistic(volAcct);
            updateAccountOptimistic(elderAcct);
        }

        insertLedger(orderNo, volAcct.getId(), "ORDER_SETTLE_IN", "TIME_COIN", "IN",
                settledCoins, volCoinBefore, volCoinAfter, elderAcct.getId(), "完成助老服务获得时间币");
        insertLedger(orderNo, volAcct.getId(), "ORDER_SETTLE_IN", "VOLUNTEER_HOURS", "IN",
                volunteerHours, volHoursBefore, volHoursAfter, elderAcct.getId(), "累计志愿服务荣誉工时入账");
    }

    /**
     * 亲情代际转赠：校验有效亲情绑定 -> 乐观锁原子转出/入账 -> 保留荣誉工时不变 -> 同 biz_no 双边流水
     */
    @Transactional(rollbackFor = Exception.class)
    public String transferToElder(Long fromUserId, Long targetElderId, BigDecimal amount, String remark) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "转赠金额必须大于 0");
        }
        Long bindCount = familyBindMapper.selectCount(new LambdaQueryWrapper<FamilyElderBind>()
                .eq(FamilyElderBind::getFamilyUserId, fromUserId)
                .eq(FamilyElderBind::getElderId, targetElderId)
                .eq(FamilyElderBind::getBindStatus, "APPROVED"));
        if (bindCount == 0) {
            throw new BusinessException(ErrorCode.FAMILY_BIND_INVALID);
        }

        TimeBankAccount fromAcct = getOrCreateUserAccount(fromUserId);
        TimeBankAccount toAcct = getElderAccount(targetElderId);
        if (fromAcct.getId().equals(toAcct.getId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "不能向同一账户转赠");
        }
        if (fromAcct.getTimeCoinBalance().compareTo(amount) < 0) {
            throw new BusinessException(ErrorCode.BALANCE_INSUFFICIENT, "可用时间币不足（公益补贴不可转赠）");
        }

        BigDecimal fromBefore = fromAcct.getTimeCoinBalance();
        BigDecimal fromAfter = fromBefore.subtract(amount);
        fromAcct.setTimeCoinBalance(fromAfter);
        // 注意：绝不扣减 fromAcct.totalVolunteerHours！

        BigDecimal toBefore = toAcct.getTimeCoinBalance();
        BigDecimal toAfter = toBefore.add(amount);
        toAcct.setTimeCoinBalance(toAfter);

        if (fromAcct.getId() < toAcct.getId()) {
            updateAccountOptimistic(fromAcct);
            updateAccountOptimistic(toAcct);
        } else {
            updateAccountOptimistic(toAcct);
            updateAccountOptimistic(fromAcct);
        }

        String bizNo = "TRF" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        String msg = (remark != null && !remark.isBlank()) ? remark : "子女亲情代际转赠";
        insertLedger(bizNo, fromAcct.getId(), "TRANSFER_OUT", "TIME_COIN", "OUT",
                amount, fromBefore, fromAfter, toAcct.getId(), msg);
        insertLedger(bizNo, toAcct.getId(), "TRANSFER_IN", "TIME_COIN", "IN",
                amount, toBefore, toAfter, fromAcct.getId(), msg);
        return bizNo;
    }

    /**
     * 管理员手动发放困难补贴
     */
    @Transactional(rollbackFor = Exception.class)
    public void grantSubsidy(Long elderId, BigDecimal amount, String remark) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "补贴金额必须大于 0");
        }
        TimeBankAccount acct = getElderAccount(elderId);
        BigDecimal before = acct.getMonthlySubsidyBalance();
        BigDecimal after = before.add(amount);
        acct.setMonthlySubsidyBalance(after);
        updateAccountOptimistic(acct);
        String bizNo = "SUB-MAN-" + System.currentTimeMillis();
        insertLedger(bizNo, acct.getId(), "SUBSIDY_GRANT", "SUBSIDY", "IN",
                amount, before, after, null,
                (remark != null && !remark.isBlank()) ? remark : "居委会手工发放定向困难补贴");
    }

    /**
     * 消费可用时间币（爱心驿站兑换）
     */
    @Transactional(rollbackFor = Exception.class)
    public TimeBankAccount deductCoinsForMall(Long userId, String exchangeNo, BigDecimal totalCoins, String itemName) {
        TimeBankAccount acct = getOrCreateUserAccount(userId);
        if (acct.getTimeCoinBalance().compareTo(totalCoins) < 0) {
            throw new BusinessException(ErrorCode.BALANCE_INSUFFICIENT, "可用时间币余额不足（公益补贴不可用于兑换物资）");
        }
        BigDecimal before = acct.getTimeCoinBalance();
        BigDecimal after = before.subtract(totalCoins);
        acct.setTimeCoinBalance(after);
        updateAccountOptimistic(acct);
        insertLedger(exchangeNo, acct.getId(), "MALL_EXCHANGE", "TIME_COIN", "OUT",
                totalCoins, before, after, null, "爱心驿站兑换：" + itemName);
        return acct;
    }

    /**
     * 退还可用时间币（爱心驿站撤单）
     */
    @Transactional(rollbackFor = Exception.class)
    public void refundCoinsForMall(Long accountId, String exchangeNo, BigDecimal totalCoins, String itemName) {
        TimeBankAccount acct = accountMapper.selectById(accountId);
        if (acct == null) {
            return;
        }
        BigDecimal before = acct.getTimeCoinBalance();
        BigDecimal after = before.add(totalCoins);
        acct.setTimeCoinBalance(after);
        updateAccountOptimistic(acct);
        insertLedger(exchangeNo, acct.getId(), "MALL_REFUND", "TIME_COIN", "IN",
                totalCoins, before, after, null, "撤销爱心驿站兑换退币：" + itemName);
    }

    /**
     * 月度公益补贴自动重置与发放（幂等）
     */
    @Transactional(rollbackFor = Exception.class)
    public int resetMonthlySubsidyForAllElders() {
        String ym = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        List<ElderProfile> elders = elderProfileMapper.selectList(null);
        int count = 0;
        for (ElderProfile elder : elders) {
            String bizNo = "SUBSIDY-" + ym + "-" + elder.getId();
            Long already = ledgerMapper.selectCount(new LambdaQueryWrapper<TimeBankLedger>()
                    .eq(TimeBankLedger::getBizNo, bizNo));
            if (already > 0) {
                continue;
            }
            TimeBankAccount acct = accountMapper.selectOne(
                    new LambdaQueryWrapper<TimeBankAccount>().eq(TimeBankAccount::getElderId, elder.getId()));
            if (acct == null) {
                initAccountForElder(elder);
                count++;
                continue;
            }
            BigDecimal monthlyQuota = calculateMonthlySubsidy(elder);
            BigDecimal before = acct.getMonthlySubsidyBalance();
            acct.setMonthlySubsidyBalance(monthlyQuota);
            updateAccountOptimistic(acct);
            insertLedger(bizNo, acct.getId(), "SUBSIDY_RESET", "SUBSIDY", "IN",
                    monthlyQuota, before, monthlyQuota, null, ym + "月度社区公益补贴发放");
            count++;
        }
        return count;
    }

    public PageResult<TimeBankLedger> listLedgers(Long accountId, String bizType, String assetType, long pageNum, long pageSize) {
        LambdaQueryWrapper<TimeBankLedger> qw = new LambdaQueryWrapper<>();
        if (accountId != null) {
            qw.eq(TimeBankLedger::getAccountId, accountId);
        }
        if (bizType != null && !bizType.isBlank()) {
            qw.eq(TimeBankLedger::getBizType, bizType);
        }
        if (assetType != null && !assetType.isBlank()) {
            qw.eq(TimeBankLedger::getAssetType, assetType);
        }
        qw.orderByDesc(TimeBankLedger::getCreatedAt, TimeBankLedger::getId);
        Page<TimeBankLedger> page = ledgerMapper.selectPage(new Page<>(pageNum, pageSize), qw);
        return PageResult.of(page.getTotal(), pageNum, pageSize, page.getRecords());
    }

    public void insertLedger(String bizNo, Long accountId, String bizType, String assetType, String direction,
                             BigDecimal amount, BigDecimal before, BigDecimal after,
                             Long counterpartyAccountId, String remark) {
        TimeBankLedger ledger = new TimeBankLedger();
        ledger.setLedgerNo("LDG" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase());
        ledger.setBizNo(bizNo);
        ledger.setAccountId(accountId);
        ledger.setBizType(bizType);
        ledger.setAssetType(assetType);
        ledger.setDirection(direction);
        ledger.setAmount(amount.setScale(2, RoundingMode.HALF_UP));
        ledger.setBalanceBefore(before.setScale(2, RoundingMode.HALF_UP));
        ledger.setBalanceAfter(after.setScale(2, RoundingMode.HALF_UP));
        ledger.setCounterpartyAccountId(counterpartyAccountId);
        ledger.setRemark(remark);
        ledgerMapper.insert(ledger);
    }

    private void updateAccountOptimistic(TimeBankAccount acct) {
        int rows = accountMapper.updateById(acct);
        if (rows == 0) {
            throw new BusinessException(ErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }
    }
}
