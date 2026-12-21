package com.eldercare.module.elder.controller;

import com.eldercare.common.result.PageResult;
import com.eldercare.common.result.Result;
import com.eldercare.module.elder.entity.ElderProfile;
import com.eldercare.module.elder.entity.FamilyElderBind;
import com.eldercare.module.elder.service.ElderService;
import com.eldercare.module.elder.vo.ElderProfileVO;
import com.eldercare.security.SecurityUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "2. 老人档案、亲情绑定与明文审计")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ElderController {

    private final ElderService elderService;

    @PostMapping("/elders")
    @PreAuthorize("hasAnyRole('ADMIN', 'GRID_WORKER')")
    public Result<ElderProfileVO> createElder(@RequestBody ElderProfile req) {
        return Result.success("老人健康档案建档成功，已同步开通独立时间银行账户并发放首月公益补贴",
                elderService.createElder(req, SecurityUtils.currentUser()));
    }

    @GetMapping("/elders")
    @PreAuthorize("hasAnyRole('ADMIN', 'GRID_WORKER')")
    public Result<PageResult<ElderProfileVO>> listElders(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "15") long pageSize,
            @RequestParam(required = false) Long gridId,
            @RequestParam(required = false) Integer isSolitary,
            @RequestParam(required = false) Integer disabilityLevel,
            @RequestParam(required = false) String keyword) {
        return Result.success(elderService.listElders(pageNum, pageSize, gridId, isSolitary, disabilityLevel, keyword));
    }

    @GetMapping("/elders/my-profile")
    public Result<ElderProfileVO> myElderProfile() {
        return Result.success(elderService.getMyElderProfile(SecurityUtils.currentUser()));
    }

    @GetMapping("/elders/{id}")
    public Result<ElderProfileVO> getElderDetail(@PathVariable Long id) {
        return Result.success(elderService.getElderDetail(id, SecurityUtils.currentUser()));
    }

    @PostMapping("/elders/{id}/unmask")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<ElderProfileVO> unmaskElder(@PathVariable Long id,
                                              @Valid @RequestBody UnmaskRequest req,
                                              HttpServletRequest httpReq) {
        ElderProfileVO vo = elderService.unmaskElderWithAudit(
                id, req.getReason(), req.getFields(),
                SecurityUtils.currentUser(), httpReq.getRemoteAddr(), httpReq.getRequestURI());
        return Result.success("明文查阅已强制记录审计日志", vo);
    }

    @PostMapping("/elders/{id}/claim")
    @PreAuthorize("hasAnyRole('ADMIN', 'GRID_WORKER')")
    public Result<Map<String, Object>> claimElder(@PathVariable Long id, @Valid @RequestBody ClaimRequest req) {
        return Result.success("老人登录账号认领成功，历史时间账户已无缝继承",
                elderService.claimAccountForElder(id, req.getUsername(), req.getPhone(), req.getPassword()));
    }

    @PostMapping("/family-binds")
    @PreAuthorize("hasAnyRole('FAMILY', 'VOLUNTEER', 'ADMIN')")
    public Result<FamilyElderBind> applyBind(@Valid @RequestBody FamilyBindRequest req) {
        return Result.success(elderService.applyFamilyBind(
                SecurityUtils.currentUser().getUserId(),
                req.getElderName(), req.getIdCardLast4(), req.getRelationType()));
    }

    @GetMapping("/family-binds/my-elders")
    public Result<List<Map<String, Object>>> myBoundElders() {
        return Result.success(elderService.listMyBoundElders(SecurityUtils.currentUser().getUserId()));
    }

    @PutMapping("/admin/family-binds/{id}/audit")
    @PreAuthorize("hasAnyRole('ADMIN', 'GRID_WORKER')")
    public Result<Void> auditBind(@PathVariable Long id, @RequestBody AuditBindRequest req) {
        elderService.auditFamilyBind(id, req.isApprove(), SecurityUtils.currentUser().getUserId());
        return Result.ok();
    }

    @Data
    public static class UnmaskRequest {
        @NotBlank(message = "请填写明文查阅事由")
        private String reason;
        private List<String> fields;
    }

    @Data
    public static class ClaimRequest {
        private String username;
        @NotBlank(message = "绑定手机号不能为空")
        private String phone;
        private String password;
    }

    @Data
    public static class FamilyBindRequest {
        @NotBlank(message = "老人姓名不能为空")
        private String elderName;
        private String idCardLast4;
        private String relationType;
    }

    @Data
    public static class AuditBindRequest {
        private boolean approve;
    }
}
