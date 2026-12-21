package com.eldercare.module.dashboard.controller;

import com.eldercare.common.exception.BusinessException;
import com.eldercare.common.result.ErrorCode;
import com.eldercare.common.result.Result;
import com.eldercare.module.dashboard.service.GridWorkbenchService;
import com.eldercare.module.dashboard.vo.GridWorkbenchVO;
import com.eldercare.security.LoginUser;
import com.eldercare.security.SecurityUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 社区网格员专属一线工作台聚合接口（严格限定 GRID_WORKER 角色并锁定本网格数据，防止管理员绕过明文查阅审计）
 */
@Tag(name = "6. 社区网格员一线工作台")
@RestController
@RequestMapping("/api/v1/grid")
@PreAuthorize("hasRole('GRID_WORKER')")
@RequiredArgsConstructor
public class GridWorkbenchController {

    private final GridWorkbenchService gridWorkbenchService;

    @GetMapping("/workbench")
    public Result<GridWorkbenchVO> workbench() {
        LoginUser user = SecurityUtils.currentUser();
        Long scopedGridId = user.getGridId();
        if (scopedGridId == null) {
            throw new BusinessException(ErrorCode.GRID_SCOPE_DENIED, "当前网格员账号未绑定归属社区网格");
        }
        return Result.success(gridWorkbenchService.getGridWorkbench(scopedGridId));
    }
}
