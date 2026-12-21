package com.eldercare.module.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eldercare.common.exception.BusinessException;
import com.eldercare.common.result.ErrorCode;
import com.eldercare.common.result.PageResult;
import com.eldercare.common.sensitive.SensitiveContextHolder;
import com.eldercare.common.util.GeoDistanceUtil;
import com.eldercare.module.auth.entity.SysUser;
import com.eldercare.module.auth.mapper.SysUserMapper;
import com.eldercare.module.elder.entity.ElderProfile;
import com.eldercare.module.elder.entity.VolunteerProfile;
import com.eldercare.module.elder.mapper.ElderProfileMapper;
import com.eldercare.module.elder.mapper.VolunteerProfileMapper;
import com.eldercare.module.elder.service.ElderService;
import com.eldercare.module.order.entity.*;
import com.eldercare.module.order.mapper.*;
import com.eldercare.module.order.vo.ServiceOrderVO;
import com.eldercare.module.system.entity.CommunityBuilding;
import com.eldercare.module.system.entity.CommunityGrid;
import com.eldercare.module.system.mapper.CommunityBuildingMapper;
import com.eldercare.module.system.mapper.CommunityGridMapper;
import com.eldercare.module.system.service.SysConfigService;
import com.eldercare.module.timebank.service.TimeBankLedgerService;
import com.eldercare.security.LoginUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final ServiceOrderMapper orderMapper;
    private final ServiceCategoryMapper categoryMapper;
    private final OrderFulfillmentLogMapper fulfillmentLogMapper;
    private final OrderEvaluationMapper evaluationMapper;
    private final OrderAnomalyReviewMapper anomalyReviewMapper;
    private final ElderProfileMapper elderMapper;
    private final VolunteerProfileMapper volunteerProfileMapper;
    private final SysUserMapper userMapper;
    private final CommunityGridMapper gridMapper;
    private final CommunityBuildingMapper buildingMapper;
    private final ElderService elderService;
    private final TimeBankLedgerService ledgerService;
    private final SysConfigService sysConfigService;
    private final OrderGrabService orderGrabService;
    private final ObjectMapper objectMapper;
    private final ApplicationContext applicationContext;

    /**
     * 三渠道统一提报助老工单（老人自主 / 子女代办 / 网格员代理登记）+ 双轨资产预冻结
     */
    @Transactional(rollbackFor = Exception.class)
    public ServiceOrderVO createOrder(Long elderId, Long categoryId, String orderChannel,
                                      String urgencyLevel, LocalDateTime appointmentTime,
                                      BigDecimal customHours, String remark, LoginUser creator) {
        ElderProfile elder;
        if ("ELDER_SELF".equals(orderChannel)) {
            // 严禁回退使用请求体中的任意 elderId，防止非老人账号绕过亲情/网格校验代他人冻结资产
            elder = elderMapper.selectOne(
                    new LambdaQueryWrapper<ElderProfile>().eq(ElderProfile::getUserId, creator.getUserId()));
            if (elder == null) {
                throw new BusinessException(ErrorCode.ACCESS_DENIED, "当前账号未关联老人档案，无法使用老人自主下单渠道");
            }
        } else {
            if (elderId == null) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "请选择服务受益老人档案");
            }
            elder = elderMapper.selectById(elderId);
        }
        if (elder == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "老人健康档案不存在");
        }

        if ("FAMILY_PROXY".equals(orderChannel) && !creator.hasRole("ROLE_ADMIN")) {
            if (!elderService.isFamilyBound(creator.getUserId(), elder.getId())) {
                throw new BusinessException(ErrorCode.FAMILY_BIND_INVALID);
            }
        }
        if ("GRID_PROXY".equals(orderChannel) && creator.hasRole("ROLE_GRID_WORKER") && !creator.hasRole("ROLE_ADMIN")) {
            if (creator.getGridId() != null && !Objects.equals(creator.getGridId(), elder.getGridId())) {
                throw new BusinessException(ErrorCode.GRID_SCOPE_DENIED);
            }
        }

        ServiceCategory category = categoryMapper.selectById(categoryId);
        if (category == null || category.getStatus() != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "服务类目不存在或已停用");
        }
        CommunityBuilding building = buildingMapper.selectById(elder.getBuildingId());
        if (building == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "老人所属楼栋坐标未配置");
        }

        BigDecimal estHours = (customHours != null && customHours.compareTo(BigDecimal.ZERO) > 0)
                ? customHours : category.getBaseHours();
        BigDecimal factor = category.getDifficultyFactor();
        BigDecimal estCoins = estHours.multiply(factor).multiply(BigDecimal.TEN).setScale(2, RoundingMode.HALF_UP);

        String orderNo = "ORD" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + String.format("%05d", ThreadLocalRandom.current().nextInt(100000));

        // 优先冻结公益补贴、不足部分冻结时间币
        TimeBankLedgerService.FreezeAllocation freeze = ledgerService.freezeForOrder(elder.getId(), orderNo, estCoins);

        ServiceOrder order = new ServiceOrder();
        order.setOrderNo(orderNo);
        order.setElderId(elder.getId());
        order.setCategoryId(category.getId());
        order.setOrderChannel(orderChannel);
        order.setCreatorUserId(creator.getUserId());
        order.setUrgencyLevel(urgencyLevel != null && !urgencyLevel.isBlank() ? urgencyLevel : "NORMAL");
        order.setServiceGridId(elder.getGridId());
        order.setServiceBuildingId(elder.getBuildingId());
        order.setServiceRoomNo(elder.getRoomNo());
        order.setServiceLat(building.getLat());
        order.setServiceLng(building.getLng());
        order.setAppointmentTime(appointmentTime != null ? appointmentTime : LocalDateTime.now().plusHours(2));
        order.setRemark(remark);
        order.setEstimatedHours(estHours);
        order.setDifficultyFactor(factor);
        order.setEstimatedCoins(estCoins);
        order.setFrozenSubsidyAmount(freeze.getFrozenSubsidy());
        order.setFrozenCoinAmount(freeze.getFrozenCoin());
        order.setStatus("PENDING");
        order.setRiskFlag(0);
        order.setVersion(0);
        orderMapper.insert(order);

        SensitiveContextHolder.allowElderId(elder.getId());
        return getOrderDetail(order.getId(), creator);
    }

    /**
     * 取消待接单工单：原路解冻公益补贴与时间币
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancelOrder(Long orderId, LoginUser operator) {
        ServiceOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (!"PENDING".equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.ORDER_STATUS_INVALID, "仅待接单状态的工单可直接取消");
        }
        boolean isCreator = Objects.equals(order.getCreatorUserId(), operator.getUserId());
        if (operator.hasRole("ROLE_ADMIN")) {
            // 居委会管理员可取消全社区待接单工单
        } else if (operator.hasRole("ROLE_GRID_WORKER")) {
            if (!isCreator) {
                assertGridScopeForOrder(operator, order);
            }
        } else if (!isCreator) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        order.setStatus("CANCELLED");
        int rows = orderMapper.updateById(order);
        if (rows == 0) {
            throw new BusinessException(ErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }
        ledgerService.unfreezeForOrder(order.getElderId(), order.getOrderNo(),
                order.getFrozenSubsidyAmount(), order.getFrozenCoinAmount(), "工单接单前取消");
    }

    /**
     * 社区公海待接单任务池（老人敏感信息自动脱敏）
     */
    public PageResult<ServiceOrderVO> listPoolOrders(long pageNum, long pageSize, Long gridId, Long categoryId) {
        LambdaQueryWrapper<ServiceOrder> qw = new LambdaQueryWrapper<ServiceOrder>()
                .eq(ServiceOrder::getStatus, "PENDING");
        if (gridId != null) qw.eq(ServiceOrder::getServiceGridId, gridId);
        if (categoryId != null) qw.eq(ServiceOrder::getCategoryId, categoryId);
        qw.orderByDesc(ServiceOrder::getUrgencyLevel, ServiceOrder::getCreatedAt);
        Page<ServiceOrder> page = orderMapper.selectPage(new Page<>(pageNum, pageSize), qw);
        return PageResult.of(page.getTotal(), pageNum, pageSize, batchToVO(page.getRecords(), false));
    }

    /**
     * 管理后台全量工单检索
     */
    public PageResult<ServiceOrderVO> listAllOrders(long pageNum, long pageSize, String status, Long gridId, String keyword) {
        LambdaQueryWrapper<ServiceOrder> qw = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) qw.eq(ServiceOrder::getStatus, status);
        if (gridId != null) qw.eq(ServiceOrder::getServiceGridId, gridId);
        if (keyword != null && !keyword.isBlank()) qw.like(ServiceOrder::getOrderNo, keyword);
        qw.orderByDesc(ServiceOrder::getCreatedAt);
        Page<ServiceOrder> page = orderMapper.selectPage(new Page<>(pageNum, pageSize), qw);
        return PageResult.of(page.getTotal(), pageNum, pageSize, batchToVO(page.getRecords(), false));
    }

    /**
     * 我的工单（按角色：volunteer 查接单履约单，elder/family 查本人及绑定父母工单）
     */
    public PageResult<ServiceOrderVO> listMyOrders(LoginUser user, String viewAs, String status, long pageNum, long pageSize) {
        LambdaQueryWrapper<ServiceOrder> qw = new LambdaQueryWrapper<>();
        if ("VOLUNTEER".equalsIgnoreCase(viewAs)) {
            qw.eq(ServiceOrder::getVolunteerUserId, user.getUserId());
        } else {
            Set<Long> myElderIds = new HashSet<>();
            ElderProfile self = elderMapper.selectOne(
                    new LambdaQueryWrapper<ElderProfile>().eq(ElderProfile::getUserId, user.getUserId()));
            if (self != null) myElderIds.add(self.getId());
            elderService.listMyBoundElders(user.getUserId()).forEach(m -> {
                Object elderObj = m.get("elder");
                if (elderObj instanceof com.eldercare.module.elder.vo.ElderProfileVO ev) {
                    myElderIds.add(ev.getId());
                }
            });
            myElderIds.forEach(SensitiveContextHolder::allowElderId);
            if (myElderIds.isEmpty()) {
                qw.eq(ServiceOrder::getCreatorUserId, user.getUserId());
            } else {
                qw.and(w -> w.eq(ServiceOrder::getCreatorUserId, user.getUserId())
                        .or().in(ServiceOrder::getElderId, myElderIds));
            }
        }
        if (status != null && !status.isBlank()) {
            qw.eq(ServiceOrder::getStatus, status);
        }
        qw.orderByDesc(ServiceOrder::getCreatedAt);
        Page<ServiceOrder> page = orderMapper.selectPage(new Page<>(pageNum, pageSize), qw);
        return PageResult.of(page.getTotal(), pageNum, pageSize, batchToVO(page.getRecords(), true));
    }

    public ServiceOrderVO getOrderDetail(Long orderId, LoginUser user) {
        ServiceOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        ElderProfile elder = elderMapper.selectById(order.getElderId());
        boolean isSelf = elder != null && Objects.equals(elder.getUserId(), user.getUserId());
        boolean isBound = elder != null && elderService.isFamilyBound(user.getUserId(), elder.getId());
        boolean isCreator = Objects.equals(order.getCreatorUserId(), user.getUserId());
        boolean isAssignedVol = Objects.equals(order.getVolunteerUserId(), user.getUserId());
        boolean isStaff = user.hasRole("ROLE_ADMIN") || user.hasRole("ROLE_GRID_WORKER");
        boolean isPoolVisible = "PENDING".equals(order.getStatus()) && user.hasRole("ROLE_VOLUNTEER");
        if (!isSelf && !isBound && !isCreator && !isAssignedVol && !isStaff && !isPoolVisible) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "无权查阅非本人参与的助老工单");
        }
        if (isSelf || isBound) {
            SensitiveContextHolder.allowElderId(elder.getId());
        }
        return batchToVO(List.of(order), true).get(0);
    }

    /**
     * 公海并发抢单（委托给外层 Redisson 锁服务）
     */
    public ServiceOrderVO grabOrder(Long orderId, LoginUser volunteer) {
        ServiceOrder updated = orderGrabService.grabOrder(orderId, volunteer.getUserId());
        return batchToVO(List.of(updated), true).get(0);
    }

    /**
     * 智能推荐派单确认指派（非管理员网格员强制校验工单所属网格）
     */
    public ServiceOrderVO dispatchOrder(Long orderId, Long volunteerUserId, Object scoreSnapshotObj, LoginUser operator) {
        if (operator != null) {
            ServiceOrder order = orderMapper.selectById(orderId);
            if (order == null) {
                throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
            }
            assertGridScopeForOrder(operator, order);
        }
        String snapJson = null;
        if (scoreSnapshotObj != null) {
            try {
                snapJson = objectMapper.writeValueAsString(scoreSnapshotObj);
            } catch (Exception ignored) {}
        }
        ServiceOrder updated = orderGrabService.dispatchOrder(orderId, volunteerUserId, snapJson);
        return batchToVO(List.of(updated), true).get(0);
    }

    public ServiceOrderVO dispatchOrder(Long orderId, Long volunteerUserId, Object scoreSnapshotObj) {
        return dispatchOrder(orderId, volunteerUserId, scoreSnapshotObj, null);
    }

    private void assertGridScopeForOrder(LoginUser operator, ServiceOrder order) {
        if (operator.hasRole("ROLE_GRID_WORKER") && !operator.hasRole("ROLE_ADMIN")) {
            if (operator.getGridId() == null || !Objects.equals(operator.getGridId(), order.getServiceGridId())) {
                throw new BusinessException(ErrorCode.GRID_SCOPE_DENIED);
            }
        }
    }

    /**
     * 志愿者上门签入打卡（Check-in + 离线 Haversine 地理围栏校验）
     */
    @Transactional(rollbackFor = Exception.class)
    public OrderFulfillmentLog checkIn(Long orderId, Long volunteerUserId, BigDecimal lat, BigDecimal lng,
                                       boolean isMockLocation, String remark) {
        ServiceOrder order = orderMapper.selectById(orderId);
        if (order == null) throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        if (!Objects.equals(order.getVolunteerUserId(), volunteerUserId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "仅本单接单志愿者可执行签入");
        }
        if (!"ACCEPTED".equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.ORDER_STATUS_INVALID, "当前工单不处于已接单状态");
        }

        double distMeters = GeoDistanceUtil.distanceMeters(
                lat.doubleValue(), lng.doubleValue(),
                order.getServiceLat().doubleValue(), order.getServiceLng().doubleValue());
        double radius = sysConfigService.getDouble("risk.geofence_radius_meters", 200.0);
        boolean passed = distMeters <= radius;

        OrderFulfillmentLog log = new OrderFulfillmentLog();
        log.setOrderId(orderId);
        log.setVolunteerUserId(volunteerUserId);
        log.setActionType("CHECK_IN");
        log.setLat(lat);
        log.setLng(lng);
        log.setDistanceMeters(BigDecimal.valueOf(distMeters).setScale(2, RoundingMode.HALF_UP));
        log.setGeofencePassed(passed ? 1 : 0);
        log.setIsMockLocation(isMockLocation ? 1 : 0);
        log.setRemark(remark);
        fulfillmentLogMapper.insert(log);

        order.setStatus("IN_SERVICE");
        order.setCheckinAt(LocalDateTime.now());
        if (orderMapper.updateById(order) == 0) {
            throw new BusinessException(ErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }
        return log;
    }

    /**
     * 志愿者完工签出（Check-out + 水印照片凭证 + 计算实际时长 + 恢复脱敏）
     */
    @Transactional(rollbackFor = Exception.class)
    public OrderFulfillmentLog checkOut(Long orderId, Long volunteerUserId, BigDecimal lat, BigDecimal lng,
                                        boolean isMockLocation, List<String> photoUrls, String remark) {
        ServiceOrder order = orderMapper.selectById(orderId);
        if (order == null) throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        if (!Objects.equals(order.getVolunteerUserId(), volunteerUserId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "仅本单接单志愿者可执行签出");
        }
        if (!"IN_SERVICE".equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.ORDER_STATUS_INVALID, "当前工单不处于服务中状态");
        }
        if (photoUrls == null || photoUrls.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "完工签出必须上传至少 1 张加盖水印的现场照片");
        }
        if (photoUrls.size() > 3) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "完工签出最多上传 3 张现场照片");
        }

        double distMeters = GeoDistanceUtil.distanceMeters(
                lat.doubleValue(), lng.doubleValue(),
                order.getServiceLat().doubleValue(), order.getServiceLng().doubleValue());
        double radius = sysConfigService.getDouble("risk.geofence_radius_meters", 200.0);
        boolean passed = distMeters <= radius;

        OrderFulfillmentLog log = new OrderFulfillmentLog();
        log.setOrderId(orderId);
        log.setVolunteerUserId(volunteerUserId);
        log.setActionType("CHECK_OUT");
        log.setLat(lat);
        log.setLng(lng);
        log.setDistanceMeters(BigDecimal.valueOf(distMeters).setScale(2, RoundingMode.HALF_UP));
        log.setGeofencePassed(passed ? 1 : 0);
        log.setIsMockLocation(isMockLocation ? 1 : 0);
        try {
            log.setPhotoUrls(objectMapper.writeValueAsString(photoUrls));
        } catch (Exception e) {
            log.setPhotoUrls("[]");
        }
        log.setRemark(remark);
        fulfillmentLogMapper.insert(log);

        LocalDateTime now = LocalDateTime.now();
        int actualMinutes = order.getCheckinAt() != null
                ? (int) Math.max(1, Duration.between(order.getCheckinAt(), now).toMinutes())
                : (int) Math.round(order.getEstimatedHours().doubleValue() * 60);

        order.setCheckoutAt(now);
        order.setActualMinutes(actualMinutes);
        order.setStatus("WAIT_EVALUATE");
        if (orderMapper.updateById(order) == 0) {
            throw new BusinessException(ErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        }

        // 完工后立即释放志愿者在途单计数
        volunteerProfileMapper.decrementActiveOrderCount(volunteerUserId);
        return log;
    }

    /**
     * 老人/子女提交服务评价与申诉 + 三类风控规则引擎自动拦截分流
     */
    @Transactional(rollbackFor = Exception.class)
    public ServiceOrderVO evaluateOrder(Long orderId, LoginUser evaluator, int rating,
                                        String comment, boolean isComplaint, String complaintReason,
                                        boolean isAutoRated) {
        ServiceOrder order = orderMapper.selectById(orderId);
        if (order == null) throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        if (!"WAIT_EVALUATE".equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.ORDER_STATUS_INVALID, "当前工单不处于待评价状态");
        }

        Long evaluatorUserId = null;
        if (!isAutoRated) {
            if (evaluator == null) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED);
            }
            evaluatorUserId = evaluator.getUserId();
            // 严禁接单志愿者本人评价自己履约的工单（防止刷单自评自结）
            if (Objects.equals(order.getVolunteerUserId(), evaluatorUserId)) {
                throw new BusinessException(ErrorCode.ACCESS_DENIED, "接单志愿者不可对本人履约工单进行评价");
            }
            ElderProfile elder = elderMapper.selectById(order.getElderId());
            boolean isSelf = elder != null && Objects.equals(elder.getUserId(), evaluatorUserId);
            boolean isBound = elder != null && elderService.isFamilyBound(evaluatorUserId, elder.getId());
            boolean isCreator = Objects.equals(order.getCreatorUserId(), evaluatorUserId);
            boolean isStaff = evaluator.hasRole("ROLE_ADMIN") || evaluator.hasRole("ROLE_GRID_WORKER");
            if (!isSelf && !isBound && !isCreator && !isStaff) {
                throw new BusinessException(ErrorCode.ACCESS_DENIED, "仅受益老人、已绑定亲属、下单人或社区人员可提交评价");
            }
        }

        OrderEvaluation eval = new OrderEvaluation();
        eval.setOrderId(orderId);
        eval.setEvaluatorUserId(evaluatorUserId);
        eval.setElderRating(rating);
        eval.setElderComment(comment);
        eval.setIsComplaint(isComplaint ? 1 : 0);
        eval.setComplaintReason(complaintReason);
        eval.setIsAutoRated(isAutoRated ? 1 : 0);
        evaluationMapper.insert(eval);

        // ========== 三类异常自动拦截风控引擎 ==========
        List<String> risks = new ArrayList<>();
        // 风控 A：低分或主动申诉
        if (rating <= 2) risks.add("LOW_RATING");
        if (isComplaint) risks.add("COMPLAINT");

        // 风控 B：服务时长异常（过短疑似刷单 / 超时疑似忘签退）
        int minMin = sysConfigService.getInt("risk.min_duration_minutes", 5);
        double maxMul = sysConfigService.getDouble("risk.max_duration_multiplier", 3.0);
        int actualMin = order.getActualMinutes() != null ? order.getActualMinutes() : 0;
        double maxAllowedMin = order.getEstimatedHours().doubleValue() * 60.0 * maxMul;
        if (actualMin < minMin) risks.add("DURATION_SHORT");
        if (actualMin > maxAllowedMin) risks.add("DURATION_LONG");

        // 风控 C：地理围栏偏离
        long failedGeo = fulfillmentLogMapper.selectCount(new LambdaQueryWrapper<OrderFulfillmentLog>()
                .eq(OrderFulfillmentLog::getOrderId, orderId)
                .eq(OrderFulfillmentLog::getGeofencePassed, 0));
        if (failedGeo > 0) risks.add("GEOFENCE_EXCEED");

        if (!risks.isEmpty()) {
            // 触发异常拦截：先用乐观锁更新工单状态，暂停时间币结算，转入居委会管理员人工复核队列
            String riskJson;
            try {
                riskJson = objectMapper.writeValueAsString(risks);
            } catch (Exception e) {
                riskJson = "[\"RISK_DETECTED\"]";
            }
            order.setRiskFlag(1);
            order.setRiskReasons(riskJson);
            order.setStatus("REVIEW_REQUIRED");
            if (orderMapper.updateById(order) == 0) {
                throw new BusinessException(ErrorCode.OPTIMISTIC_LOCK_CONFLICT);
            }

            OrderAnomalyReview review = new OrderAnomalyReview();
            review.setOrderId(orderId);
            review.setRiskTypes(riskJson);
            review.setDecision("PENDING");
            anomalyReviewMapper.insert(review);
        } else {
            // 风控正常：先以乐观锁抢占 COMPLETED 状态，校验影响行数后再执行账务结算，彻底杜绝并发双花
            BigDecimal hours = order.getEstimatedHours();
            BigDecimal settled = order.getEstimatedCoins();
            order.setSettledCoins(settled);
            order.setStatus("COMPLETED");
            order.setCompletedAt(LocalDateTime.now());
            if (orderMapper.updateById(order) == 0) {
                throw new BusinessException(ErrorCode.OPTIMISTIC_LOCK_CONFLICT);
            }

            ledgerService.settleOrder(
                    order.getElderId(), order.getVolunteerUserId(), order.getOrderNo(),
                    order.getFrozenSubsidyAmount(), order.getFrozenCoinAmount(),
                    settled, hours);
            refreshVolunteerAvgRating(order.getVolunteerUserId(), rating);
            incrementVolunteerCompleted(order.getVolunteerUserId());
        }
        return batchToVO(List.of(orderMapper.selectById(orderId)), true).get(0);
    }

    public void submitVolunteerFeedback(Long orderId, Long volunteerUserId, String feedback) {
        ServiceOrder order = orderMapper.selectById(orderId);
        if (order == null || !Objects.equals(order.getVolunteerUserId(), volunteerUserId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        OrderEvaluation eval = evaluationMapper.selectOne(
                new LambdaQueryWrapper<OrderEvaluation>().eq(OrderEvaluation::getOrderId, orderId));
        if (eval != null) {
            eval.setVolunteerFeedback(feedback);
            evaluationMapper.updateById(eval);
        }
    }

    /**
     * 异常工单复核队列查询（网格员仅查询归属网格，管理员查询全社区）
     */
    public PageResult<ServiceOrderVO> listAnomalyReviews(String decision, Long scopedGridId, long pageNum, long pageSize) {
        Set<Long> allowedOrderIds = null;
        if (scopedGridId != null) {
            allowedOrderIds = orderMapper.selectList(
                            new LambdaQueryWrapper<ServiceOrder>()
                                    .select(ServiceOrder::getId)
                                    .eq(ServiceOrder::getServiceGridId, scopedGridId))
                    .stream().map(ServiceOrder::getId).collect(Collectors.toSet());
            if (allowedOrderIds.isEmpty()) {
                return PageResult.of(0, pageNum, pageSize, List.of());
            }
        }
        LambdaQueryWrapper<OrderAnomalyReview> qw = new LambdaQueryWrapper<>();
        if (decision != null && !decision.isBlank()) {
            qw.eq(OrderAnomalyReview::getDecision, decision);
        }
        if (allowedOrderIds != null) {
            qw.in(OrderAnomalyReview::getOrderId, allowedOrderIds);
        }
        qw.orderByDesc(OrderAnomalyReview::getCreatedAt);
        Page<OrderAnomalyReview> page = anomalyReviewMapper.selectPage(new Page<>(pageNum, pageSize), qw);
        if (page.getRecords().isEmpty()) {
            return PageResult.of(0, pageNum, pageSize, List.of());
        }
        List<Long> orderIds = page.getRecords().stream().map(OrderAnomalyReview::getOrderId).toList();
        Map<Long, ServiceOrder> orderMap = orderMapper.selectBatchIds(orderIds).stream()
                .collect(Collectors.toMap(ServiceOrder::getId, o -> o));
        List<ServiceOrder> ordered = orderIds.stream().map(orderMap::get).filter(Objects::nonNull).toList();
        return PageResult.of(page.getTotal(), pageNum, pageSize, batchToVO(ordered, true));
    }

    /**
     * 网格员提交一线现场核实说明（仅记录初核意见供管理员终审，绝不改变结算状态或动用资金）
     */
    @Transactional(rollbackFor = Exception.class)
    public ServiceOrderVO submitGridFieldNote(Long orderId, String fieldNote, LoginUser worker) {
        if (fieldNote == null || fieldNote.trim().length() < 4) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "现场核实说明不少于 4 个字");
        }
        ServiceOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (!"REVIEW_REQUIRED".equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.ORDER_STATUS_INVALID, "当前工单不处于待复核状态");
        }
        assertGridScopeForOrder(worker, order);
        OrderAnomalyReview review = anomalyReviewMapper.selectOne(
                new LambdaQueryWrapper<OrderAnomalyReview>().eq(OrderAnomalyReview::getOrderId, orderId));
        if (review == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        String ts = LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm"));
        String noteLine = "[网格员现场核实 · " + worker.getRealName() + " " + ts + "] " + fieldNote.trim();
        String existing = review.getReviewComment();
        String merged = (existing == null || existing.isBlank())
                ? noteLine
                : existing.trim() + "\n" + noteLine;
        review.setReviewComment(truncateComment(merged, 490));
        anomalyReviewMapper.updateById(review);
        return batchToVO(List.of(order), true).get(0);
    }

    /**
     * 居委会管理员人工复核裁定（APPROVED_ORIGINAL / APPROVED_ADJUSTED / REJECTED）
     * 若此前已有网格员一线现场核实说明，完整保留初核记录并追加终审意见，避免覆盖审计轨迹
     */
    @Transactional(rollbackFor = Exception.class)
    public ServiceOrderVO decideAnomalyReview(Long orderId, String decision, Integer adjustedMinutes,
                                              BigDecimal adjustedCoins, String reviewComment, Long adminId) {
        ServiceOrder order = orderMapper.selectById(orderId);
        if (order == null) throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        if (!"REVIEW_REQUIRED".equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.ORDER_STATUS_INVALID, "该工单不处于异常待复核状态");
        }
        OrderAnomalyReview review = anomalyReviewMapper.selectOne(
                new LambdaQueryWrapper<OrderAnomalyReview>().eq(OrderAnomalyReview::getOrderId, orderId));
        if (review == null) throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);

        review.setReviewerUserId(adminId);
        review.setDecision(decision);
        String adminNote = reviewComment != null ? reviewComment.trim() : "";
        String existingNote = review.getReviewComment();
        if (existingNote != null && !existingNote.isBlank() && existingNote.contains("[网格员现场核实")) {
            String combined = adminNote.isEmpty()
                    ? existingNote
                    : existingNote.trim() + "\n[居委会终审] " + adminNote;
            review.setReviewComment(truncateComment(combined, 500));
        } else {
            review.setReviewComment(truncateComment(adminNote, 500));
        }
        review.setReviewedAt(LocalDateTime.now());

        if ("REJECTED".equals(decision)) {
            // 先以乐观锁抢占 REJECTED 状态，防止并发重复退币
            order.setSettledCoins(BigDecimal.ZERO);
            order.setStatus("REJECTED");
            order.setCompletedAt(LocalDateTime.now());
            if (orderMapper.updateById(order) == 0) {
                throw new BusinessException(ErrorCode.OPTIMISTIC_LOCK_CONFLICT);
            }
            // 裁定无效/刷单：原路退还老人冻结额度，不发放时间币并记录志愿者违约
            ledgerService.unfreezeForOrder(order.getElderId(), order.getOrderNo(),
                    order.getFrozenSubsidyAmount(), order.getFrozenCoinAmount(), "异常复核驳回判定无效服务");

            VolunteerProfile vp = volunteerProfileMapper.selectOne(
                    new LambdaQueryWrapper<VolunteerProfile>().eq(VolunteerProfile::getUserId, order.getVolunteerUserId()));
            if (vp != null) {
                vp.setViolationCount((vp.getViolationCount() != null ? vp.getViolationCount() : 0) + 1);
                volunteerProfileMapper.updateById(vp);
            }
        } else {
            BigDecimal finalCoins = ("APPROVED_ADJUSTED".equals(decision) && adjustedCoins != null)
                    ? adjustedCoins : order.getEstimatedCoins();
            BigDecimal finalHours = ("APPROVED_ADJUSTED".equals(decision) && adjustedMinutes != null && adjustedMinutes > 0)
                    ? BigDecimal.valueOf(adjustedMinutes).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP)
                    : order.getEstimatedHours();
            review.setAdjustedMinutes(adjustedMinutes);
            review.setAdjustedCoins(finalCoins);

            // 先以乐观锁抢占 COMPLETED 状态，再执行账务入账，彻底杜绝并发双花
            order.setSettledCoins(finalCoins);
            order.setStatus("COMPLETED");
            order.setCompletedAt(LocalDateTime.now());
            if (orderMapper.updateById(order) == 0) {
                throw new BusinessException(ErrorCode.OPTIMISTIC_LOCK_CONFLICT);
            }

            ledgerService.settleOrder(
                    order.getElderId(), order.getVolunteerUserId(), order.getOrderNo(),
                    order.getFrozenSubsidyAmount(), order.getFrozenCoinAmount(),
                    finalCoins, finalHours);
            OrderEvaluation eval = evaluationMapper.selectOne(
                    new LambdaQueryWrapper<OrderEvaluation>().eq(OrderEvaluation::getOrderId, orderId));
            if (eval != null && eval.getElderRating() != null) {
                refreshVolunteerAvgRating(order.getVolunteerUserId(), eval.getElderRating());
            }
            incrementVolunteerCompleted(order.getVolunteerUserId());
        }
        anomalyReviewMapper.updateById(review);
        return batchToVO(List.of(orderMapper.selectById(orderId)), true).get(0);
    }

    /**
     * 定时任务：自动处理超过 48 小时未评价工单（通过 Spring AOP 代理调用确保 @Transactional 生效）
     */
    public int autoEvaluateExpiredOrders() {
        int hours = sysConfigService.getInt("order.auto_evaluate_hours", 48);
        LocalDateTime deadline = LocalDateTime.now().minusHours(hours);
        List<ServiceOrder> expired = orderMapper.selectList(new LambdaQueryWrapper<ServiceOrder>()
                .eq(ServiceOrder::getStatus, "WAIT_EVALUATE")
                .le(ServiceOrder::getCheckoutAt, deadline));
        OrderService proxy = applicationContext.getBean(OrderService.class);
        int processed = 0;
        for (ServiceOrder o : expired) {
            try {
                proxy.evaluateOrder(o.getId(), null, 5, "超时系统自动默认好评", false, null, true);
                processed++;
            } catch (Exception ignored) {}
        }
        return processed;
    }

    private void refreshVolunteerAvgRating(Long volunteerUserId, int newRating) {
        if (volunteerUserId == null) return;
        VolunteerProfile vp = volunteerProfileMapper.selectOne(
                new LambdaQueryWrapper<VolunteerProfile>().eq(VolunteerProfile::getUserId, volunteerUserId));
        if (vp == null) return;
        int n = vp.getCompletedOrderCount() != null ? vp.getCompletedOrderCount() : 0;
        double oldAvg = vp.getAvgRating() != null ? vp.getAvgRating().doubleValue() : 5.0;
        double updated = (n <= 0) ? newRating : ((oldAvg * n + newRating) / (n + 1));
        vp.setAvgRating(BigDecimal.valueOf(updated).setScale(2, RoundingMode.HALF_UP));
        volunteerProfileMapper.updateById(vp);
    }

    private void incrementVolunteerCompleted(Long volunteerUserId) {
        if (volunteerUserId == null) return;
        VolunteerProfile vp = volunteerProfileMapper.selectOne(
                new LambdaQueryWrapper<VolunteerProfile>().eq(VolunteerProfile::getUserId, volunteerUserId));
        if (vp == null) return;
        int done = (vp.getCompletedOrderCount() != null ? vp.getCompletedOrderCount() : 0) + 1;
        vp.setCompletedOrderCount(done);
        vp.setStarLevel(Math.min(5, 1 + done / 5));
        volunteerProfileMapper.updateById(vp);
    }

    private List<ServiceOrderVO> batchToVO(List<ServiceOrder> orders, boolean includeDetails) {
        if (orders == null || orders.isEmpty()) return List.of();
        Map<Long, ServiceCategory> catMap = categoryMapper.selectList(null).stream()
                .collect(Collectors.toMap(ServiceCategory::getId, c -> c, (a, b) -> a));
        Map<Long, String> gridMap = gridMapper.selectList(null).stream()
                .collect(Collectors.toMap(CommunityGrid::getId, CommunityGrid::getGridName, (a, b) -> a));
        Map<Long, String> bldMap = buildingMapper.selectList(null).stream()
                .collect(Collectors.toMap(CommunityBuilding::getId, CommunityBuilding::getBuildingName, (a, b) -> a));

        Set<Long> elderIds = orders.stream().map(ServiceOrder::getElderId).collect(Collectors.toSet());
        Map<Long, ElderProfile> elderMap = elderMapper.selectBatchIds(elderIds).stream()
                .collect(Collectors.toMap(ElderProfile::getId, e -> e));

        Set<Long> userIds = new HashSet<>();
        orders.forEach(o -> {
            if (o.getCreatorUserId() != null) userIds.add(o.getCreatorUserId());
            if (o.getVolunteerUserId() != null) userIds.add(o.getVolunteerUserId());
        });
        Map<Long, String> userNames = userIds.isEmpty() ? Map.of() :
                userMapper.selectBatchIds(userIds).stream()
                        .collect(Collectors.toMap(SysUser::getId, SysUser::getRealName, (a, b) -> a));

        Map<Long, List<OrderFulfillmentLog>> logMap = Map.of();
        Map<Long, OrderEvaluation> evalMap = Map.of();
        Map<Long, OrderAnomalyReview> reviewMap = Map.of();
        if (includeDetails) {
            List<Long> oids = orders.stream().map(ServiceOrder::getId).toList();
            logMap = fulfillmentLogMapper.selectList(
                            new LambdaQueryWrapper<OrderFulfillmentLog>().in(OrderFulfillmentLog::getOrderId, oids)
                                    .orderByAsc(OrderFulfillmentLog::getCreatedAt))
                    .stream().collect(Collectors.groupingBy(OrderFulfillmentLog::getOrderId));
            evalMap = evaluationMapper.selectList(
                            new LambdaQueryWrapper<OrderEvaluation>().in(OrderEvaluation::getOrderId, oids))
                    .stream().collect(Collectors.toMap(OrderEvaluation::getOrderId, e -> e, (a, b) -> a));
            reviewMap = anomalyReviewMapper.selectList(
                            new LambdaQueryWrapper<OrderAnomalyReview>().in(OrderAnomalyReview::getOrderId, oids))
                    .stream().collect(Collectors.toMap(OrderAnomalyReview::getOrderId, r -> r, (a, b) -> a));
        }

        final Map<Long, List<OrderFulfillmentLog>> finalLogMap = logMap;
        final Map<Long, OrderEvaluation> finalEvalMap = evalMap;
        final Map<Long, OrderAnomalyReview> finalReviewMap = reviewMap;

        return orders.stream().map(o -> {
            ServiceOrderVO vo = new ServiceOrderVO();
            vo.setId(o.getId());
            vo.setOrderNo(o.getOrderNo());
            vo.setElderId(o.getElderId());
            ElderProfile ep = elderMap.get(o.getElderId());
            if (ep != null) {
                vo.setElderName(ep.getName());
                vo.setElderPhone(ep.getPhone());
            }
            vo.setCategoryId(o.getCategoryId());
            ServiceCategory cat = catMap.get(o.getCategoryId());
            if (cat != null) {
                vo.setCategoryName(cat.getCategoryName());
                vo.setRequiredSkillTag(cat.getRequiredSkillTag());
            }
            vo.setOrderChannel(o.getOrderChannel());
            vo.setCreatorUserId(o.getCreatorUserId());
            vo.setCreatorName(userNames.get(o.getCreatorUserId()));
            vo.setVolunteerUserId(o.getVolunteerUserId());
            vo.setVolunteerName(userNames.get(o.getVolunteerUserId()));
            vo.setDispatchMode(o.getDispatchMode());
            vo.setUrgencyLevel(o.getUrgencyLevel());
            vo.setServiceGridId(o.getServiceGridId());
            vo.setServiceGridName(gridMap.get(o.getServiceGridId()));
            vo.setServiceBuildingId(o.getServiceBuildingId());
            vo.setServiceBuildingName(bldMap.get(o.getServiceBuildingId()));
            vo.setServiceRoomNo(o.getServiceRoomNo());
            vo.setServiceLat(o.getServiceLat());
            vo.setServiceLng(o.getServiceLng());
            vo.setAppointmentTime(o.getAppointmentTime());
            vo.setRemark(o.getRemark());
            vo.setEstimatedHours(o.getEstimatedHours());
            vo.setDifficultyFactor(o.getDifficultyFactor());
            vo.setEstimatedCoins(o.getEstimatedCoins());
            vo.setFrozenSubsidyAmount(o.getFrozenSubsidyAmount());
            vo.setFrozenCoinAmount(o.getFrozenCoinAmount());
            vo.setActualMinutes(o.getActualMinutes());
            vo.setSettledCoins(o.getSettledCoins());
            vo.setStatus(o.getStatus());
            vo.setRiskFlag(o.getRiskFlag());
            vo.setRiskReasons(o.getRiskReasons());
            vo.setDispatchScoreSnapshot(o.getDispatchScoreSnapshot());
            vo.setCreatedAt(o.getCreatedAt());
            vo.setAcceptedAt(o.getAcceptedAt());
            vo.setCheckinAt(o.getCheckinAt());
            vo.setCheckoutAt(o.getCheckoutAt());
            vo.setCompletedAt(o.getCompletedAt());
            if (includeDetails) {
                vo.setFulfillmentLogs(finalLogMap.getOrDefault(o.getId(), List.of()));
                vo.setEvaluation(finalEvalMap.get(o.getId()));
                vo.setAnomalyReview(finalReviewMap.get(o.getId()));
            }
            return vo;
        }).toList();
    }

    private static String truncateComment(String text, int maxLen) {
        if (text == null || text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen - 3) + "...";
    }
}
