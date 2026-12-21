package com.eldercare.module.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eldercare.common.result.PageResult;
import com.eldercare.common.result.Result;
import com.eldercare.module.order.entity.ServiceCategory;
import com.eldercare.module.order.mapper.ServiceCategoryMapper;
import com.eldercare.module.system.entity.CommunityBuilding;
import com.eldercare.module.system.entity.CommunityGrid;
import com.eldercare.module.system.entity.SensitiveAuditLog;
import com.eldercare.module.system.entity.SysConfig;
import com.eldercare.module.system.mapper.CommunityBuildingMapper;
import com.eldercare.module.system.mapper.CommunityGridMapper;
import com.eldercare.module.system.mapper.SensitiveAuditLogMapper;
import com.eldercare.module.system.service.SysConfigService;
import com.eldercare.security.SecurityUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Tag(name = "6. 社区网格、算法调参与审计日志")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class SystemController {

    private final CommunityGridMapper gridMapper;
    private final CommunityBuildingMapper buildingMapper;
    private final ServiceCategoryMapper categoryMapper;
    private final SysConfigService sysConfigService;
    private final SensitiveAuditLogMapper auditLogMapper;

    @GetMapping("/grids")
    public Result<List<Map<String, Object>>> listGridsWithBuildings() {
        List<CommunityGrid> grids = gridMapper.selectList(
                new LambdaQueryWrapper<CommunityGrid>().orderByAsc(CommunityGrid::getId));
        List<CommunityBuilding> buildings = buildingMapper.selectList(
                new LambdaQueryWrapper<CommunityBuilding>().orderByAsc(CommunityBuilding::getId));
        Map<Long, List<CommunityBuilding>> bMap = buildings.stream()
                .collect(Collectors.groupingBy(CommunityBuilding::getGridId));

        List<Map<String, Object>> result = new ArrayList<>();
        for (CommunityGrid g : grids) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", g.getId());
            item.put("gridCode", g.getGridCode());
            item.put("gridName", g.getGridName());
            item.put("centerLat", g.getCenterLat());
            item.put("centerLng", g.getCenterLng());
            item.put("description", g.getDescription());
            item.put("buildings", bMap.getOrDefault(g.getId(), List.of()));
            result.add(item);
        }
        return Result.success(result);
    }

    @PostMapping("/admin/grids")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<CommunityGrid> saveGrid(@RequestBody CommunityGrid grid) {
        if (grid.getId() == null) {
            gridMapper.insert(grid);
        } else {
            gridMapper.updateById(grid);
        }
        return Result.success(grid);
    }

    @PostMapping("/admin/buildings")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<CommunityBuilding> saveBuilding(@RequestBody CommunityBuilding building) {
        if (building.getId() == null) {
            buildingMapper.insert(building);
        } else {
            buildingMapper.updateById(building);
        }
        return Result.success(building);
    }

    @GetMapping("/categories")
    public Result<List<ServiceCategory>> listCategories(@RequestParam(required = false) Boolean includeDisabled) {
        LambdaQueryWrapper<ServiceCategory> qw = new LambdaQueryWrapper<>();
        if (!Boolean.TRUE.equals(includeDisabled)) {
            qw.eq(ServiceCategory::getStatus, 1);
        }
        qw.orderByAsc(ServiceCategory::getSortOrder, ServiceCategory::getId);
        return Result.success(categoryMapper.selectList(qw));
    }

    @PutMapping("/admin/categories/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<ServiceCategory> updateCategory(@PathVariable Long id, @RequestBody ServiceCategory req) {
        req.setId(id);
        categoryMapper.updateById(req);
        return Result.success(categoryMapper.selectById(id));
    }

    @GetMapping("/admin/configs")
    @PreAuthorize("hasAnyRole('ADMIN', 'GRID_WORKER')")
    public Result<List<SysConfig>> listConfigs(@RequestParam(required = false) String group) {
        return Result.success(sysConfigService.listConfigs(group));
    }

    @PutMapping("/admin/configs/dispatch-weights")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> updateDispatchWeights(@RequestBody DispatchWeightsRequest req) {
        sysConfigService.updateDispatchWeights(
                req.getDistance(), req.getSkill(), req.getRating(), req.getLoad(),
                SecurityUtils.currentUser().getUserId());
        return Result.ok();
    }

    @PutMapping("/admin/configs/batch")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> batchUpdateConfigs(@RequestBody Map<String, String> updates) {
        sysConfigService.batchUpdate(updates, SecurityUtils.currentUser().getUserId());
        return Result.ok();
    }

    @GetMapping("/admin/audit-logs/sensitive")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<PageResult<SensitiveAuditLog>> listSensitiveAuditLogs(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "15") long pageSize,
            @RequestParam(required = false) Long targetElderId) {
        LambdaQueryWrapper<SensitiveAuditLog> qw = new LambdaQueryWrapper<>();
        if (targetElderId != null) {
            qw.eq(SensitiveAuditLog::getTargetElderId, targetElderId);
        }
        qw.orderByDesc(SensitiveAuditLog::getCreatedAt);
        Page<SensitiveAuditLog> page = auditLogMapper.selectPage(new Page<>(pageNum, pageSize), qw);
        return Result.success(PageResult.of(page.getTotal(), pageNum, pageSize, page.getRecords()));
    }

    @Data
    public static class DispatchWeightsRequest {
        private double distance;
        private double skill;
        private double rating;
        private double load;
    }
}
