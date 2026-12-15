package com.eldercare;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eldercare.common.exception.BusinessException;
import com.eldercare.common.result.ErrorCode;
import com.eldercare.module.auth.entity.SysUser;
import com.eldercare.module.auth.mapper.SysUserMapper;
import com.eldercare.module.elder.entity.ElderProfile;
import com.eldercare.module.elder.entity.FamilyElderBind;
import com.eldercare.module.elder.entity.VolunteerProfile;
import com.eldercare.module.elder.mapper.ElderProfileMapper;
import com.eldercare.module.elder.mapper.FamilyElderBindMapper;
import com.eldercare.module.elder.mapper.VolunteerProfileMapper;
import com.eldercare.module.order.entity.ServiceOrder;
import com.eldercare.module.order.mapper.ServiceOrderMapper;
import com.eldercare.module.order.service.OrderGrabService;
import com.eldercare.module.timebank.entity.MallExchangeOrder;
import com.eldercare.module.timebank.entity.MallItem;
import com.eldercare.module.timebank.entity.TimeBankAccount;
import com.eldercare.module.timebank.entity.TimeBankLedger;
import com.eldercare.module.timebank.mapper.MallExchangeOrderMapper;
import com.eldercare.module.timebank.mapper.MallItemMapper;
import com.eldercare.module.timebank.mapper.TimeBankAccountMapper;
import com.eldercare.module.timebank.mapper.TimeBankLedgerMapper;
import com.eldercare.module.timebank.service.MallService;
import com.eldercare.module.timebank.service.TimeBankLedgerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 第 6 章核心高并发与账务一致性集成压测套件（真实 MySQL 8.0 + Redis / Redisson）
 * 严格遵循测试数据零污染原则：每项压测独立创建临时实体并在 finally 中彻底清理还原
 */
@SpringBootTest
class ConcurrencyStressIntegrationTest {

    @Autowired private OrderGrabService orderGrabService;
    @Autowired private ServiceOrderMapper orderMapper;
    @Autowired private VolunteerProfileMapper volunteerMapper;
    @Autowired private TimeBankLedgerService ledgerService;
    @Autowired private TimeBankAccountMapper accountMapper;
    @Autowired private TimeBankLedgerMapper ledgerMapper;
    @Autowired private SysUserMapper userMapper;
    @Autowired private ElderProfileMapper elderMapper;
    @Autowired private FamilyElderBindMapper bindMapper;
    @Autowired private MallService mallService;
    @Autowired private MallItemMapper mallItemMapper;
    @Autowired private MallExchangeOrderMapper exchangeOrderMapper;

    @Test
    void testConcurrentPoolGrab50And100Threads() throws Exception {
        runConcurrentGrabBenchmark(50);
        runConcurrentGrabBenchmark(100);
    }

    private void runConcurrentGrabBenchmark(int threadCount) throws Exception {
        List<VolunteerProfile> volunteers = volunteerMapper.selectList(
                new LambdaQueryWrapper<VolunteerProfile>().eq(VolunteerProfile::getAvailableStatus, 1));
        assertFalse(volunteers.isEmpty(), "演示库应存在可用志愿者");
        List<Long> volUserIds = volunteers.stream().map(VolunteerProfile::getUserId).toList();

        // 创建临时待抢工单（elder_id=2 为张建国，无登录账号）
        ServiceOrder testOrder = new ServiceOrder();
        testOrder.setOrderNo("STRESS_GRAB_" + threadCount + "_" + System.currentTimeMillis());
        testOrder.setElderId(2L);
        testOrder.setCategoryId(1L);
        testOrder.setOrderChannel("GRID_PROXY");
        testOrder.setCreatorUserId(2L);
        testOrder.setUrgencyLevel("URGENT");
        testOrder.setServiceGridId(1L);
        testOrder.setServiceBuildingId(1L);
        testOrder.setServiceRoomNo("2单元502室");
        testOrder.setServiceLat(new BigDecimal("23.354200"));
        testOrder.setServiceLng(new BigDecimal("116.682100"));
        testOrder.setAppointmentTime(LocalDateTime.now().plusHours(4));
        testOrder.setRemark("并发抢单压测临时工单");
        testOrder.setEstimatedHours(new BigDecimal("1.00"));
        testOrder.setDifficultyFactor(new BigDecimal("1.00"));
        testOrder.setEstimatedCoins(new BigDecimal("10.00"));
        testOrder.setFrozenSubsidyAmount(new BigDecimal("10.00"));
        testOrder.setFrozenCoinAmount(BigDecimal.ZERO);
        testOrder.setStatus("PENDING");
        testOrder.setRiskFlag(0);
        testOrder.setVersion(0);
        orderMapper.insert(testOrder);

        Long winnerVolId = null;
        try {
            ExecutorService pool = Executors.newFixedThreadPool(threadCount);
            CountDownLatch readyLatch = new CountDownLatch(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);

            AtomicInteger successCount = new AtomicInteger();
            AtomicInteger grabbedConflictCount = new AtomicInteger();
            AtomicInteger unexpectedErrors = new AtomicInteger();
            List<Long> latenciesMs = Collections.synchronizedList(new ArrayList<>(threadCount));

            long wallStart = System.nanoTime();
            for (int i = 0; i < threadCount; i++) {
                final Long volId = volUserIds.get(i % volUserIds.size());
                pool.submit(() -> {
                    readyLatch.countDown();
                    try {
                        startLatch.await();
                        long t0 = System.nanoTime();
                        orderGrabService.grabOrder(testOrder.getId(), volId);
                        latenciesMs.add((System.nanoTime() - t0) / 1_000_000);
                        successCount.incrementAndGet();
                    } catch (BusinessException be) {
                        if (be.getErrorCode() == ErrorCode.ORDER_ALREADY_GRABBED) {
                            grabbedConflictCount.incrementAndGet();
                        } else {
                            unexpectedErrors.incrementAndGet();
                        }
                    } catch (Exception ex) {
                        unexpectedErrors.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            assertTrue(readyLatch.await(10, TimeUnit.SECONDS));
            startLatch.countDown();
            assertTrue(doneLatch.await(30, TimeUnit.SECONDS));
            long wallMs = (System.nanoTime() - wallStart) / 1_000_000;
            pool.shutdownNow();

            ServiceOrder after = orderMapper.selectById(testOrder.getId());
            winnerVolId = after.getVolunteerUserId();

            Collections.sort(latenciesMs);
            long winnerLatency = latenciesMs.isEmpty() ? 0 : latenciesMs.get(0);

            System.out.printf(
                    "[STRESS_GRAB] threads=%d | success=%d | conflict(40901)=%d | unexpected=%d | wallMs=%d | winnerLatencyMs=%d | finalStatus=%s | finalVersion=%d | winnerUserId=%d%n",
                    threadCount, successCount.get(), grabbedConflictCount.get(), unexpectedErrors.get(),
                    wallMs, winnerLatency, after.getStatus(), after.getVersion(), winnerVolId);

            // NFR-01 严格断言：严格仅 1 次成功、0 超抢、0 异常
            assertEquals(1, successCount.get(), "高并发下必须严格仅有 1 次抢单成功");
            assertEquals(threadCount - 1, grabbedConflictCount.get(), "其余线程应全部优雅返回 40901 抢单冲突");
            assertEquals(0, unexpectedErrors.get(), "不应出现未预期系统异常");
            assertEquals("ACCEPTED", after.getStatus());
            assertEquals(1, after.getVersion());
            assertNotNull(winnerVolId);
        } finally {
            if (winnerVolId != null) {
                volunteerMapper.decrementActiveOrderCount(winnerVolId);
            }
            orderMapper.deleteById(testOrder.getId());
        }
    }

    @Test
    void testConcurrentFamilyTransferLedgerConsistency() throws Exception {
        String tag = String.valueOf(System.currentTimeMillis());
        SysUser fromUser = new SysUser();
        fromUser.setUsername("stress_from_" + tag);
        fromUser.setPasswordHash("x");
        fromUser.setRealName("压测转出子女");
        fromUser.setPhone("139" + tag.substring(tag.length() - 8));
        fromUser.setGridId(1L);
        fromUser.setStatus(1);
        userMapper.insert(fromUser);

        ElderProfile toElder = new ElderProfile();
        toElder.setName("压测受赠老人");
        toElder.setGender(1);
        toElder.setBirthDate(LocalDate.of(1945, 1, 1));
        toElder.setAge(81);
        toElder.setIdCard("44050719450101" + tag.substring(tag.length() - 4));
        toElder.setPhone("137" + tag.substring(tag.length() - 8));
        toElder.setGridId(1L);
        toElder.setBuildingId(1L);
        toElder.setRoomNo("测试101");
        toElder.setIsSolitary(0);
        toElder.setDisabilityLevel(0);
        toElder.setCreatedBy(1L);
        elderMapper.insert(toElder);

        FamilyElderBind bind = new FamilyElderBind();
        bind.setFamilyUserId(fromUser.getId());
        bind.setElderId(toElder.getId());
        bind.setRelationType("子女");
        bind.setBindStatus("APPROVED");
        bind.setVerifyMethod("ID_CARD_LAST4");
        bindMapper.insert(bind);

        TimeBankAccount fromAcct = new TimeBankAccount();
        fromAcct.setAccountNo("TB_SF_" + tag);
        fromAcct.setUserId(fromUser.getId());
        fromAcct.setTimeCoinBalance(new BigDecimal("100.00"));
        fromAcct.setFrozenCoin(BigDecimal.ZERO);
        fromAcct.setMonthlySubsidyBalance(BigDecimal.ZERO);
        fromAcct.setFrozenSubsidy(BigDecimal.ZERO);
        fromAcct.setTotalVolunteerHours(new BigDecimal("25.00"));
        fromAcct.setVersion(0);
        accountMapper.insert(fromAcct);

        TimeBankAccount toAcct = new TimeBankAccount();
        toAcct.setAccountNo("TB_ST_" + tag);
        toAcct.setElderId(toElder.getId());
        toAcct.setTimeCoinBalance(BigDecimal.ZERO);
        toAcct.setFrozenCoin(BigDecimal.ZERO);
        toAcct.setMonthlySubsidyBalance(new BigDecimal("20.00"));
        toAcct.setFrozenSubsidy(BigDecimal.ZERO);
        toAcct.setTotalVolunteerHours(BigDecimal.ZERO);
        toAcct.setVersion(0);
        accountMapper.insert(toAcct);

        int threads = 20;
        BigDecimal each = new BigDecimal("10.00");
        try {
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            CountDownLatch start = new CountDownLatch(1);
            CountDownLatch done = new CountDownLatch(threads);
            AtomicInteger success = new AtomicInteger();
            AtomicInteger optimisticConflict = new AtomicInteger();
            AtomicInteger insufficient = new AtomicInteger();

            for (int i = 0; i < threads; i++) {
                pool.submit(() -> {
                    try {
                        start.await();
                        ledgerService.transferToElder(fromUser.getId(), toElder.getId(), each, "并发转赠压测");
                        success.incrementAndGet();
                    } catch (BusinessException be) {
                        if (be.getErrorCode() == ErrorCode.OPTIMISTIC_LOCK_CONFLICT) {
                            optimisticConflict.incrementAndGet();
                        } else if (be.getErrorCode() == ErrorCode.BALANCE_INSUFFICIENT) {
                            insufficient.incrementAndGet();
                        }
                    } catch (Exception ignored) {
                    } finally {
                        done.countDown();
                    }
                });
            }
            start.countDown();
            assertTrue(done.await(20, TimeUnit.SECONDS));
            pool.shutdownNow();

            TimeBankAccount fromAfter = accountMapper.selectById(fromAcct.getId());
            TimeBankAccount toAfter = accountMapper.selectById(toAcct.getId());
            List<TimeBankLedger> outLedgers = ledgerMapper.selectList(new LambdaQueryWrapper<TimeBankLedger>()
                    .eq(TimeBankLedger::getAccountId, fromAcct.getId())
                    .eq(TimeBankLedger::getBizType, "TRANSFER_OUT"));
            List<TimeBankLedger> inLedgers = ledgerMapper.selectList(new LambdaQueryWrapper<TimeBankLedger>()
                    .eq(TimeBankLedger::getAccountId, toAcct.getId())
                    .eq(TimeBankLedger::getBizType, "TRANSFER_IN"));

            BigDecimal expectedMoved = each.multiply(BigDecimal.valueOf(success.get()));
            BigDecimal sumOut = outLedgers.stream().map(TimeBankLedger::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal sumIn = inLedgers.stream().map(TimeBankLedger::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

            System.out.printf(
                    "[STRESS_TRANSFER] threads=%d | success=%d | lockConflict=%d | insufficient=%d | fromBal=%s | toBal=%s | honorHours=%s | outLedgers=%d | inLedgers=%d%n",
                    threads, success.get(), optimisticConflict.get(), insufficient.get(),
                    fromAfter.getTimeCoinBalance(), toAfter.getTimeCoinBalance(),
                    fromAfter.getTotalVolunteerHours(), outLedgers.size(), inLedgers.size());

            // NFR-01 账务一致性断言：零超扣、荣誉工时不减、双边总账与流水 100% 守恒
            assertTrue(success.get() >= 1 && success.get() <= 10);
            assertTrue(fromAfter.getTimeCoinBalance().compareTo(BigDecimal.ZERO) >= 0, "余额严禁超扣为负");
            assertEquals(0, new BigDecimal("100.00").subtract(expectedMoved).compareTo(fromAfter.getTimeCoinBalance()));
            assertEquals(0, expectedMoved.compareTo(toAfter.getTimeCoinBalance()));
            assertEquals(0, new BigDecimal("25.00").compareTo(fromAfter.getTotalVolunteerHours()), "转赠严禁扣减荣誉工时");
            assertEquals(success.get(), outLedgers.size());
            assertEquals(success.get(), inLedgers.size());
            assertEquals(0, sumOut.compareTo(sumIn));
            assertEquals(0, sumOut.compareTo(expectedMoved));
        } finally {
            ledgerMapper.delete(new LambdaQueryWrapper<TimeBankLedger>()
                    .in(TimeBankLedger::getAccountId, List.of(fromAcct.getId(), toAcct.getId())));
            accountMapper.deleteBatchIds(List.of(fromAcct.getId(), toAcct.getId()));
            bindMapper.deleteById(bind.getId());
            elderMapper.deleteById(toElder.getId());
            userMapper.deleteById(fromUser.getId());
        }
    }

    @Test
    void testConcurrentMallExchangeOversellProtection() throws Exception {
        String tag = String.valueOf(System.currentTimeMillis());
        SysUser buyer = new SysUser();
        buyer.setUsername("stress_buyer_" + tag);
        buyer.setPasswordHash("x");
        buyer.setRealName("压测兑换志愿者");
        buyer.setPhone("135" + tag.substring(tag.length() - 8));
        buyer.setGridId(1L);
        buyer.setStatus(1);
        userMapper.insert(buyer);

        TimeBankAccount acct = new TimeBankAccount();
        acct.setAccountNo("TB_MB_" + tag);
        acct.setUserId(buyer.getId());
        acct.setTimeCoinBalance(new BigDecimal("500.00"));
        acct.setFrozenCoin(BigDecimal.ZERO);
        acct.setMonthlySubsidyBalance(BigDecimal.ZERO);
        acct.setFrozenSubsidy(BigDecimal.ZERO);
        acct.setTotalVolunteerHours(BigDecimal.ZERO);
        acct.setVersion(0);
        accountMapper.insert(acct);

        MallItem item = new MallItem();
        item.setItemCode("STRESS-" + tag.substring(tag.length() - 5));
        item.setItemName("并发防超卖测试大米");
        item.setCategory("米面粮油");
        item.setRequiredCoins(new BigDecimal("10.00"));
        item.setStock(5);
        item.setStatus(1);
        item.setVersion(0);
        mallItemMapper.insert(item);

        int threads = 20;
        try {
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            CountDownLatch start = new CountDownLatch(1);
            CountDownLatch done = new CountDownLatch(threads);
            AtomicInteger success = new AtomicInteger();
            AtomicInteger stockOrLockFail = new AtomicInteger();

            for (int i = 0; i < threads; i++) {
                pool.submit(() -> {
                    try {
                        start.await();
                        mallService.exchange(buyer.getId(), item.getId(), 1);
                        success.incrementAndGet();
                    } catch (BusinessException be) {
                        stockOrLockFail.incrementAndGet();
                    } catch (Exception ignored) {
                    } finally {
                        done.countDown();
                    }
                });
            }
            start.countDown();
            assertTrue(done.await(20, TimeUnit.SECONDS));
            pool.shutdownNow();

            MallItem itemAfter = mallItemMapper.selectById(item.getId());
            TimeBankAccount acctAfter = accountMapper.selectById(acct.getId());
            List<MallExchangeOrder> orders = exchangeOrderMapper.selectList(
                    new LambdaQueryWrapper<MallExchangeOrder>().eq(MallExchangeOrder::getItemId, item.getId()));
            Set<String> uniqueCodes = orders.stream().map(MallExchangeOrder::getVerifyCode).collect(Collectors.toSet());

            System.out.printf(
                    "[STRESS_MALL] threads=%d | initStock=5 | success=%d | blocked=%d | remainStock=%d | uniqueCodes=%d | remainCoins=%s%n",
                    threads, success.get(), stockOrLockFail.get(), itemAfter.getStock(),
                    uniqueCodes.size(), acctAfter.getTimeCoinBalance());

            assertTrue(success.get() >= 1 && success.get() <= 5, "兑换成功数绝不能超库存 5");
            assertTrue(itemAfter.getStock() >= 0, "库存严禁为负");
            assertEquals(5, itemAfter.getStock() + success.get(), "剩余库存 + 成功兑换数必须严格等于初始库存 5");
            assertEquals(success.get(), uniqueCodes.size(), "每笔兑换生成的 8 位核销码必须唯一");
            BigDecimal expectedBal = new BigDecimal("500.00").subtract(BigDecimal.valueOf(success.get() * 10L));
            assertEquals(0, expectedBal.compareTo(acctAfter.getTimeCoinBalance()));
        } finally {
            exchangeOrderMapper.delete(new LambdaQueryWrapper<MallExchangeOrder>().eq(MallExchangeOrder::getItemId, item.getId()));
            ledgerMapper.delete(new LambdaQueryWrapper<TimeBankLedger>().eq(TimeBankLedger::getAccountId, acct.getId()));
            mallItemMapper.deleteById(item.getId());
            accountMapper.deleteById(acct.getId());
            userMapper.deleteById(buyer.getId());
        }
    }
}
