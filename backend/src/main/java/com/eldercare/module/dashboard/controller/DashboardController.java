package com.eldercare.module.dashboard.controller;

import com.eldercare.common.result.Result;
import com.eldercare.module.dashboard.service.DashboardService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "5. 老龄态势感知大屏（居委会管理员专属）")
@RestController
@RequestMapping("/api/v1/dashboard")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/overview")
    public Result<Map<String, Object>> overview(
            @RequestParam(required = false) Long gridId,
            @RequestParam(defaultValue = "false") boolean refresh) {
        return Result.success(dashboardService.getOverview(gridId, refresh));
    }

    @GetMapping("/elder-structure")
    public Result<Map<String, Object>> elderStructure(
            @RequestParam(required = false) Long gridId,
            @RequestParam(defaultValue = "false") boolean refresh) {
        return Result.success(dashboardService.getElderStructure(gridId, refresh));
    }

    @GetMapping("/order-trend")
    public Result<Map<String, Object>> orderTrend(
            @RequestParam(required = false) Long gridId,
            @RequestParam(defaultValue = "false") boolean refresh) {
        return Result.success(dashboardService.getOrderTrend(gridId, refresh));
    }

    @GetMapping("/grid-heatmap")
    public Result<Map<String, Object>> gridHeatmap(
            @RequestParam(defaultValue = "false") boolean refresh) {
        return Result.success(dashboardService.getGridHeatmap(refresh));
    }

    @GetMapping("/sla-metrics")
    public Result<Map<String, Object>> slaMetrics(
            @RequestParam(required = false) Long gridId,
            @RequestParam(defaultValue = "false") boolean refresh) {
        return Result.success(dashboardService.getSlaMetrics(gridId, refresh));
    }

    @GetMapping("/volunteer-rank")
    public Result<Map<String, Object>> volunteerRank(
            @RequestParam(defaultValue = "false") boolean refresh) {
        return Result.success(dashboardService.getVolunteerRank(refresh));
    }

    @GetMapping("/live-alerts")
    public Result<Map<String, Object>> liveAlerts(
            @RequestParam(required = false) Long gridId,
            @RequestParam(defaultValue = "false") boolean refresh) {
        return Result.success(dashboardService.getLiveAlerts(gridId, refresh));
    }
}
