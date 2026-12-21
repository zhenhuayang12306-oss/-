package com.eldercare.module.auth.controller;

import com.eldercare.common.ratelimit.RateLimit;
import com.eldercare.common.result.PageResult;
import com.eldercare.common.result.Result;
import com.eldercare.module.auth.entity.SysUser;
import com.eldercare.module.auth.service.AuthService;
import com.eldercare.security.SecurityUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "1. 认证与多角色 RBAC")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/auth/login")
    @RateLimit(key = "auth:login", windowSeconds = 60, maxRequests = 30, limitType = RateLimit.LimitType.IP, message = "登录请求过于频繁，请 1 分钟后再试")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginRequest req) {
        return Result.success("登录成功", authService.login(req.getUsername(), req.getPassword()));
    }

    @PostMapping("/auth/logout")
    public Result<Void> logout() {
        authService.logout(SecurityUtils.currentUser());
        return Result.ok();
    }

    @GetMapping("/auth/me")
    public Result<Map<String, Object>> me() {
        return Result.success(authService.getCurrentUserInfo(SecurityUtils.currentUser().getUserId()));
    }

    @PatchMapping("/auth/me/care-mode")
    public Result<Void> updateCareMode(@RequestBody CareModeRequest req) {
        authService.updateCareMode(SecurityUtils.currentUser().getUserId(), req.isElderCareMode());
        return Result.ok();
    }

    @GetMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<PageResult<Map<String, Object>>> listUsers(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "15") long pageSize,
            @RequestParam(required = false) String keyword) {
        return Result.success(authService.listUsers(pageNum, pageSize, keyword));
    }

    @PostMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<SysUser> createUser(@RequestBody CreateUserRequest req) {
        return Result.success(authService.createUser(
                req.getUsername(), req.getPassword(), req.getRealName(), req.getPhone(),
                req.getGridId(), req.getRoles()));
    }

    @PutMapping("/admin/users/{id}/roles")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> updateUserRoles(@PathVariable Long id, @RequestBody RoleAssignRequest req) {
        authService.updateUserRoles(id, req.getRoles());
        return Result.ok();
    }

    @GetMapping("/admin/roles")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<List<Map<String, Object>>> listRoles() {
        return Result.success(authService.listRolesWithPermissions());
    }

    @PutMapping("/admin/roles/{id}/permissions")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> updateRolePermissions(@PathVariable Long id, @RequestBody PermAssignRequest req) {
        authService.updateRolePermissions(id, req.getPermissionIds());
        return Result.ok();
    }

    @Data
    public static class LoginRequest {
        @NotBlank(message = "账号不能为空")
        private String username;
        @NotBlank(message = "密码不能为空")
        private String password;
    }

    @Data
    public static class CareModeRequest {
        private boolean elderCareMode;
    }

    @Data
    public static class CreateUserRequest {
        private String username;
        private String password;
        private String realName;
        private String phone;
        private Long gridId;
        private List<String> roles;
    }

    @Data
    public static class RoleAssignRequest {
        private List<String> roles;
    }

    @Data
    public static class PermAssignRequest {
        private List<Long> permissionIds;
    }
}
