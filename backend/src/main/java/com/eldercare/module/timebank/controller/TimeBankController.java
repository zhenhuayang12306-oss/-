package com.eldercare.module.timebank.controller;

import com.eldercare.common.ratelimit.RateLimit;
import com.eldercare.common.result.PageResult;
import com.eldercare.common.result.Result;
import com.eldercare.module.elder.service.ElderService;
import com.eldercare.module.timebank.entity.MallExchangeOrder;
import com.eldercare.module.timebank.entity.MallItem;
import com.eldercare.module.timebank.entity.TimeBankAccount;
import com.eldercare.module.timebank.entity.TimeBankLedger;
import com.eldercare.module.timebank.service.MallService;
import com.eldercare.module.timebank.service.TimeBankLedgerService;
import com.eldercare.security.LoginUser;
import com.eldercare.security.SecurityUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Tag(name = "4. 时间银行与爱心驿站")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class TimeBankController {

    private final TimeBankLedgerService ledgerService;
    private final MallService mallService;
    private final ElderService elderService;

    @GetMapping("/timebank/account")
    public Result<TimeBankAccount> getAccount(@RequestParam(required = false) Long elderId) {
        if (elderId != null) {
            elderService.assertCanAccessElderAccount(elderId, SecurityUtils.currentUser());
            return Result.success(ledgerService.getElderAccount(elderId));
        }
        return Result.success(ledgerService.getOrCreateUserAccount(SecurityUtils.currentUser().getUserId()));
    }

    @GetMapping("/timebank/ledgers")
    public Result<PageResult<TimeBankLedger>> listLedgers(
            @RequestParam(required = false) Long elderId,
            @RequestParam(required = false) Boolean allAccounts,
            @RequestParam(required = false) String bizType,
            @RequestParam(required = false) String assetType,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "15") long pageSize) {
        LoginUser user = SecurityUtils.currentUser();
        Long accountId = null;
        if (Boolean.TRUE.equals(allAccounts) && user.hasRole("ROLE_ADMIN")) {
            accountId = null;
        } else if (elderId != null) {
            elderService.assertCanAccessElderAccount(elderId, user);
            accountId = ledgerService.getElderAccount(elderId).getId();
        } else {
            accountId = ledgerService.getOrCreateUserAccount(user.getUserId()).getId();
        }
        return Result.success(ledgerService.listLedgers(accountId, bizType, assetType, pageNum, pageSize));
    }

    @PostMapping("/timebank/transfer")
    @PreAuthorize("hasAnyRole('FAMILY', 'VOLUNTEER')")
    @RateLimit(key = "timebank:transfer", windowSeconds = 3, maxRequests = 2, limitType = RateLimit.LimitType.USER, message = "亲情转赠处理中，请勿重复提交")
    public Result<Map<String, Object>> transfer(@Valid @RequestBody TransferRequest req) {
        String bizNo = ledgerService.transferToElder(
                SecurityUtils.currentUser().getUserId(),
                req.getTargetElderId(),
                req.getAmount(),
                req.getRemark());
        return Result.success("亲情转赠实时到账", Map.of("bizNo", bizNo));
    }

    @PostMapping("/admin/timebank/subsidy/grant")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> grantSubsidy(@Valid @RequestBody SubsidyGrantRequest req) {
        ledgerService.grantSubsidy(req.getElderId(), req.getAmount(), req.getRemark());
        return Result.ok();
    }

    // ================= 社区爱心驿站 =================

    @GetMapping("/mall/items")
    public Result<List<MallItem>> listMallItems(@RequestParam(required = false) Boolean includeOffShelf) {
        boolean showAll = Boolean.TRUE.equals(includeOffShelf) && SecurityUtils.currentUser().hasRole("ROLE_ADMIN");
        return Result.success(mallService.listItems(showAll));
    }

    @PostMapping("/admin/mall/items")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<MallItem> saveMallItem(@RequestBody MallItem item) {
        return Result.success(mallService.saveItem(item));
    }

    @PostMapping("/mall/exchanges")
    @RateLimit(key = "mall:exchange", windowSeconds = 3, maxRequests = 2, limitType = RateLimit.LimitType.USER, message = "物资兑换处理中，请勿重复提交")
    public Result<MallExchangeOrder> exchange(@Valid @RequestBody ExchangeRequest req) {
        return Result.success("兑换成功，请凭 8 位核销码到爱心驿站领取",
                mallService.exchange(SecurityUtils.currentUser().getUserId(), req.getItemId(), req.getQuantity()));
    }

    @GetMapping("/mall/exchanges/my")
    public Result<PageResult<MallExchangeOrder>> myExchanges(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "15") long pageSize) {
        return Result.success(mallService.listExchanges(SecurityUtils.currentUser().getUserId(), status, pageNum, pageSize));
    }

    @GetMapping("/admin/mall/exchanges")
    @PreAuthorize("hasAnyRole('ADMIN', 'GRID_WORKER')")
    public Result<PageResult<MallExchangeOrder>> allExchanges(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "15") long pageSize) {
        return Result.success(mallService.listExchanges(null, status, pageNum, pageSize));
    }

    @PostMapping("/mall/exchanges/{id}/cancel")
    public Result<MallExchangeOrder> cancelExchange(@PathVariable Long id) {
        return Result.success("已撤单并原路退回时间币",
                mallService.cancelExchange(SecurityUtils.currentUser().getUserId(), id));
    }

    @PostMapping("/admin/mall/exchanges/verify")
    @PreAuthorize("hasAnyRole('ADMIN', 'GRID_WORKER')")
    public Result<MallExchangeOrder> verifyExchange(@Valid @RequestBody VerifyCodeRequest req) {
        return Result.success("核销发放成功",
                mallService.verifyByCode(req.getVerifyCode(), SecurityUtils.currentUser().getUserId()));
    }

    @Data
    public static class TransferRequest {
        @NotNull(message = "目标老人档案ID不能为空")
        private Long targetElderId;
        @NotNull(message = "转赠金额不能为空")
        private BigDecimal amount;
        private String remark;
    }

    @Data
    public static class SubsidyGrantRequest {
        @NotNull(message = "老人档案ID不能为空")
        private Long elderId;
        @NotNull(message = "补贴金额不能为空")
        private BigDecimal amount;
        private String remark;
    }

    @Data
    public static class ExchangeRequest {
        @NotNull(message = "商品ID不能为空")
        private Long itemId;
        private int quantity = 1;
    }

    @Data
    public static class VerifyCodeRequest {
        @NotBlank(message = "核销码不能为空")
        private String verifyCode;
    }
}
