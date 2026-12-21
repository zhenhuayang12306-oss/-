package com.eldercare.module.dashboard.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eldercare.module.dashboard.vo.GridWorkbenchVO;
import com.eldercare.module.elder.entity.ElderProfile;
import com.eldercare.module.elder.mapper.ElderProfileMapper;
import com.eldercare.module.order.entity.OrderAnomalyReview;
import com.eldercare.module.order.entity.ServiceCategory;
import com.eldercare.module.order.entity.ServiceOrder;
import com.eldercare.module.order.mapper.OrderAnomalyReviewMapper;
import com.eldercare.module.order.mapper.ServiceCategoryMapper;
import com.eldercare.module.order.mapper.ServiceOrderMapper;
import com.eldercare.module.system.entity.CommunityBuilding;
import com.eldercare.module.system.entity.CommunityGrid;
import com.eldercare.module.system.mapper.CommunityBuildingMapper;
import com.eldercare.module.system.mapper.CommunityGridMapper;
import com.eldercare.module.timebank.entity.MallExchangeOrder;
import com.eldercare.module.timebank.mapper.MallExchangeOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 社区网格员专属一线工作台聚合服务（严格限定归属网格数据，并通过强类型 VO 接入 @Sensitive 动态脱敏框架）
 */
@Service
@RequiredArgsConstructor
public class GridWorkbenchService {

    private static final String EXCHANGE_STATUS_PENDING_VERIFY = "PENDING_VERIFY";

    private final CommunityGridMapper gridMapper;
    private final CommunityBuildingMapper buildingMapper;
    private final ElderProfileMapper elderMapper;
    private final ServiceOrderMapper orderMapper;
    private final ServiceCategoryMapper categoryMapper;
    private final OrderAnomalyReviewMapper anomalyReviewMapper;
    private final MallExchangeOrderMapper mallExchangeOrderMapper;

    /**
     * 查询网格员本网格 3 栋责任楼栋、一线待派工单、待核实异常单及重点关怀老人
     */
    public GridWorkbenchVO getGridWorkbench(Long gridId) {
        CommunityGrid grid = gridMapper.selectById(gridId);
        List<CommunityBuilding> buildings = buildingMapper.selectList(
                new LambdaQueryWrapper<CommunityBuilding>()
                        .eq(CommunityBuilding::getGridId, gridId)
                        .orderByAsc(CommunityBuilding::getId));
        List<ElderProfile> elders = elderMapper.selectList(
                new LambdaQueryWrapper<ElderProfile>()
                        .eq(ElderProfile::getGridId, gridId)
                        .orderByDesc(ElderProfile::getDisabilityLevel)
                        .orderByDesc(ElderProfile::getIsSolitary)
                        .orderByAsc(ElderProfile::getId));
        List<ServiceOrder> orders = orderMapper.selectList(
                new LambdaQueryWrapper<ServiceOrder>()
                        .eq(ServiceOrder::getServiceGridId, gridId)
                        .orderByDesc(ServiceOrder::getCreatedAt));

        long focusElderCount = elders.stream()
                .filter(e -> (e.getIsSolitary() != null && e.getIsSolitary() == 1)
                        || (e.getDisabilityLevel() != null && e.getDisabilityLevel() >= 1))
                .count();
        long noPhoneCount = elders.stream().filter(e -> e.getUserId() == null).count();
        List<ServiceOrder> pendingOrdersRaw = orders.stream().filter(o -> "PENDING".equals(o.getStatus())).toList();
        List<ServiceOrder> reviewOrdersRaw = orders.stream().filter(o -> "REVIEW_REQUIRED".equals(o.getStatus())).toList();
        long pendingExchangeCount = mallExchangeOrderMapper.selectCount(
                new LambdaQueryWrapper<MallExchangeOrder>()
                        .eq(MallExchangeOrder::getStatus, EXCHANGE_STATUS_PENDING_VERIFY));

        Map<Long, Long> bldElderCnt = elders.stream()
                .filter(e -> e.getBuildingId() != null)
                .collect(Collectors.groupingBy(ElderProfile::getBuildingId, Collectors.counting()));
        Map<Long, Long> bldNoPhoneCnt = elders.stream()
                .filter(e -> e.getBuildingId() != null && e.getUserId() == null)
                .collect(Collectors.groupingBy(ElderProfile::getBuildingId, Collectors.counting()));
        Map<Long, Long> bldAlertCnt = orders.stream()
                .filter(o -> o.getServiceBuildingId() != null
                        && ("PENDING".equals(o.getStatus()) || "REVIEW_REQUIRED".equals(o.getStatus())))
                .collect(Collectors.groupingBy(ServiceOrder::getServiceBuildingId, Collectors.counting()));

        List<GridWorkbenchVO.BuildingCardVO> buildingCards = new ArrayList<>();
        for (CommunityBuilding b : buildings) {
            GridWorkbenchVO.BuildingCardVO card = new GridWorkbenchVO.BuildingCardVO();
            card.setBuildingId(b.getId());
            card.setBuildingName(b.getBuildingName());
            card.setElderCount(bldElderCnt.getOrDefault(b.getId(), 0L));
            card.setNoPhoneCount(bldNoPhoneCnt.getOrDefault(b.getId(), 0L));
            card.setAlertCount(bldAlertCnt.getOrDefault(b.getId(), 0L));
            buildingCards.add(card);
        }

        Map<Long, String> bldNameMap = buildings.stream()
                .collect(Collectors.toMap(CommunityBuilding::getId, CommunityBuilding::getBuildingName, (a, b) -> a));
        Map<Long, String> catNameMap = categoryMapper.selectList(null).stream()
                .collect(Collectors.toMap(ServiceCategory::getId, ServiceCategory::getCategoryName, (a, b) -> a));
        Map<Long, ElderProfile> elderMap = elders.stream()
                .collect(Collectors.toMap(ElderProfile::getId, e -> e, (a, b) -> a));

        Set<Long> reviewIds = reviewOrdersRaw.stream().map(ServiceOrder::getId).collect(Collectors.toSet());
        Map<Long, OrderAnomalyReview> reviewMap = reviewIds.isEmpty() ? Map.of() :
                anomalyReviewMapper.selectList(new LambdaQueryWrapper<OrderAnomalyReview>()
                                .in(OrderAnomalyReview::getOrderId, reviewIds))
                        .stream().collect(Collectors.toMap(OrderAnomalyReview::getOrderId, r -> r, (a, b) -> a));

        DateTimeFormatter dtFmt = DateTimeFormatter.ofPattern("MM-dd HH:mm");

        List<GridWorkbenchVO.PendingOrderItemVO> pendingOrders = pendingOrdersRaw.stream().limit(8).map(o -> {
            ElderProfile ep = elderMap.get(o.getElderId());
            GridWorkbenchVO.PendingOrderItemVO item = new GridWorkbenchVO.PendingOrderItemVO();
            item.setOrderId(o.getId());
            item.setOrderNo(o.getOrderNo());
            item.setElderId(o.getElderId());
            item.setGridId(o.getServiceGridId());
            item.setCategoryName(catNameMap.getOrDefault(o.getCategoryId(), "助老服务"));
            item.setUrgencyLevel(o.getUrgencyLevel());
            item.setBuildingName(bldNameMap.getOrDefault(o.getServiceBuildingId(), ""));
            item.setElderName(ep != null ? ep.getName() : "本网格长辈");
            item.setRoomNo(ep != null ? ep.getRoomNo() : "");
            item.setPhone(ep != null ? ep.getPhone() : "");
            item.setCreatedAt(o.getCreatedAt() != null ? o.getCreatedAt().format(dtFmt) : "");
            return item;
        }).toList();

        List<GridWorkbenchVO.ReviewOrderItemVO> reviewOrders = reviewOrdersRaw.stream().limit(8).map(o -> {
            ElderProfile ep = elderMap.get(o.getElderId());
            OrderAnomalyReview rev = reviewMap.get(o.getId());
            GridWorkbenchVO.ReviewOrderItemVO item = new GridWorkbenchVO.ReviewOrderItemVO();
            item.setOrderId(o.getId());
            item.setOrderNo(o.getOrderNo());
            item.setElderId(o.getElderId());
            item.setGridId(o.getServiceGridId());
            item.setCategoryName(catNameMap.getOrDefault(o.getCategoryId(), "助老服务"));
            item.setBuildingName(bldNameMap.getOrDefault(o.getServiceBuildingId(), ""));
            item.setElderName(ep != null ? ep.getName() : "本网格长辈");
            item.setRoomNo(ep != null ? ep.getRoomNo() : "");
            item.setRiskReasons(o.getRiskReasons());
            item.setReviewComment(rev != null ? rev.getReviewComment() : null);
            item.setCreatedAt(o.getCreatedAt() != null ? o.getCreatedAt().format(dtFmt) : "");
            return item;
        }).toList();

        List<GridWorkbenchVO.FocusElderItemVO> focusElders = elders.stream().limit(6).map(e -> {
            GridWorkbenchVO.FocusElderItemVO item = new GridWorkbenchVO.FocusElderItemVO();
            item.setElderId(e.getId());
            item.setGridId(e.getGridId());
            item.setName(e.getName());
            item.setAge(e.getAge());
            item.setBuildingName(bldNameMap.getOrDefault(e.getBuildingId(), ""));
            item.setRoomNo(e.getRoomNo());
            item.setPhone(e.getPhone());
            item.setIsSolitary(e.getIsSolitary());
            item.setDisabilityLevel(e.getDisabilityLevel());
            item.setNoPhoneAccount(e.getUserId() == null);
            return item;
        }).toList();

        GridWorkbenchVO.GridSummaryVO summary = new GridWorkbenchVO.GridSummaryVO();
        summary.setGridId(gridId);
        summary.setGridCode(grid != null ? grid.getGridCode() : "GRID-" + gridId);
        summary.setGridName(grid != null ? grid.getGridName() : "社区网格");
        summary.setElderCount(elders.size());
        summary.setFocusElderCount(focusElderCount);
        summary.setNoPhoneCount(noPhoneCount);
        summary.setPendingOrderCount(pendingOrdersRaw.size());
        summary.setReviewOrderCount(reviewOrdersRaw.size());
        summary.setPendingExchangeCount(pendingExchangeCount);
        summary.setBuildings(buildingCards);

        GridWorkbenchVO vo = new GridWorkbenchVO();
        vo.setGrid(summary);
        vo.setPendingOrders(pendingOrders);
        vo.setReviewOrders(reviewOrders);
        vo.setFocusElders(focusElders);
        return vo;
    }
}
