package com.eldercare.module.order.controller;

import com.eldercare.common.exception.BusinessException;
import com.eldercare.common.ratelimit.RateLimit;
import com.eldercare.common.result.ErrorCode;
import com.eldercare.common.result.PageResult;
import com.eldercare.common.result.Result;
import com.eldercare.common.util.WatermarkUtil;
import com.eldercare.module.order.entity.OrderFulfillmentLog;
import com.eldercare.module.order.service.OrderService;
import com.eldercare.module.order.service.RecommendDispatchService;
import com.eldercare.module.order.vo.ServiceOrderVO;
import com.eldercare.security.LoginUser;
import com.eldercare.security.SecurityUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Tag(name = "3. 助老工单调度与履约复核")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final RecommendDispatchService recommendDispatchService;

    @Value("${app.upload.base-dir:./uploads}")
    private String uploadBaseDir;

    @PostMapping("/orders")
    @PreAuthorize("hasAnyRole('ELDER', 'FAMILY', 'GRID_WORKER', 'ADMIN')")
    @RateLimit(key = "order:create", windowSeconds = 2, maxRequests = 2, limitType = RateLimit.LimitType.USER, message = "工单提交处理中，请勿重复点击")
    public Result<ServiceOrderVO> createOrder(@Valid @RequestBody CreateOrderRequest req) {
        return Result.success("助老工单提交成功，已预冻结对应额度", orderService.createOrder(
                req.getElderId(), req.getCategoryId(), req.getOrderChannel(),
                req.getUrgencyLevel(), req.getAppointmentTime(), req.getEstimatedHours(),
                req.getRemark(), SecurityUtils.currentUser()));
    }

    @PostMapping("/orders/{id}/cancel")
    public Result<Void> cancelOrder(@PathVariable Long id) {
        orderService.cancelOrder(id, SecurityUtils.currentUser());
        return Result.ok();
    }

    @GetMapping("/orders/pool")
    @PreAuthorize("hasAnyRole('VOLUNTEER', 'ADMIN', 'GRID_WORKER')")
    public Result<PageResult<ServiceOrderVO>> listPool(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "15") long pageSize,
            @RequestParam(required = false) Long gridId,
            @RequestParam(required = false) Long categoryId) {
        return Result.success(orderService.listPoolOrders(pageNum, pageSize, gridId, categoryId));
    }

    @GetMapping("/admin/orders")
    @PreAuthorize("hasAnyRole('ADMIN', 'GRID_WORKER')")
    public Result<PageResult<ServiceOrderVO>> listAdminOrders(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "15") long pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long gridId,
            @RequestParam(required = false) String keyword) {
        Long scopedGridId = resolveScopedGridId(SecurityUtils.currentUser(), gridId);
        return Result.success(orderService.listAllOrders(pageNum, pageSize, status, scopedGridId, keyword));
    }

    @GetMapping("/orders/my")
    public Result<PageResult<ServiceOrderVO>> listMyOrders(
            @RequestParam(defaultValue = "REQUESTER") String viewAs,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "15") long pageSize) {
        return Result.success(orderService.listMyOrders(SecurityUtils.currentUser(), viewAs, status, pageNum, pageSize));
    }

    @GetMapping("/orders/{id}")
    public Result<ServiceOrderVO> getOrderDetail(@PathVariable Long id) {
        return Result.success(orderService.getOrderDetail(id, SecurityUtils.currentUser()));
    }

    @PostMapping("/orders/{id}/grab")
    @PreAuthorize("hasRole('VOLUNTEER')")
    public Result<ServiceOrderVO> grabOrder(@PathVariable Long id) {
        return Result.success("抢单成功，履约期间已为您放行老人联系电话与门牌",
                orderService.grabOrder(id, SecurityUtils.currentUser()));
    }

    @GetMapping("/orders/{id}/recommend-volunteers")
    @PreAuthorize("hasAnyRole('ADMIN', 'GRID_WORKER')")
    public Result<Map<String, Object>> recommendVolunteers(@PathVariable Long id) {
        return Result.success(recommendDispatchService.recommendForOrder(id, SecurityUtils.currentUser()));
    }

    @PostMapping("/orders/{id}/dispatch")
    @PreAuthorize("hasAnyRole('ADMIN', 'GRID_WORKER')")
    public Result<ServiceOrderVO> dispatchOrder(@PathVariable Long id, @Valid @RequestBody DispatchRequest req) {
        return Result.success("智能派单指派成功",
                orderService.dispatchOrder(id, req.getVolunteerUserId(), req.getScoreSnapshot(), SecurityUtils.currentUser()));
    }

    @PostMapping("/files/watermark-upload")
    @PreAuthorize("hasAnyRole('VOLUNTEER', 'ADMIN', 'GRID_WORKER')")
    public Result<Map<String, Object>> uploadWatermarkPhoto(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String gridLabel,
            @RequestParam(required = false) String orderNo) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "上传图片不能为空");
        }
        if (file.getSize() > 5L * 1024 * 1024) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "单张现场照片大小不能超过 5MB");
        }
        String ct = file.getContentType();
        if (ct == null || (!ct.contains("jpeg") && !ct.contains("png") && !ct.contains("webp") && !ct.contains("jpg"))) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "仅支持 JPG/PNG/WEBP 图片格式");
        }
        try {
            String url = WatermarkUtil.saveWithWatermark(
                    file.getInputStream(), Paths.get(uploadBaseDir), gridLabel, orderNo, LocalDateTime.now());
            return Result.success("照片已加盖时间与社区网格水印", Map.of("url", url));
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "水印照片处理失败: " + e.getMessage());
        }
    }

    @PostMapping("/orders/{id}/check-in")
    @PreAuthorize("hasRole('VOLUNTEER')")
    public Result<OrderFulfillmentLog> checkIn(@PathVariable Long id, @Valid @RequestBody CheckInRequest req) {
        OrderFulfillmentLog log = orderService.checkIn(
                id, SecurityUtils.currentUser().getUserId(),
                req.getLat(), req.getLng(), req.isMockLocation(), req.getRemark());
        String msg = log.getGeofencePassed() == 1 ? "上门签入成功（地理围栏通过）" : "已签入，但定位偏离目标楼栋围栏，完单后将触发人工复核";
        return Result.success(msg, log);
    }

    @PostMapping("/orders/{id}/check-out")
    @PreAuthorize("hasRole('VOLUNTEER')")
    public Result<OrderFulfillmentLog> checkOut(@PathVariable Long id, @Valid @RequestBody CheckOutRequest req) {
        return Result.success("完工签出成功，现场水印照片已同步给老人与子女", orderService.checkOut(
                id, SecurityUtils.currentUser().getUserId(),
                req.getLat(), req.getLng(), req.isMockLocation(), req.getPhotoUrls(), req.getRemark()));
    }

    @PostMapping("/orders/{id}/evaluate")
    @PreAuthorize("hasAnyRole('ELDER', 'FAMILY', 'GRID_WORKER', 'ADMIN')")
    public Result<ServiceOrderVO> evaluateOrder(@PathVariable Long id, @Valid @RequestBody EvaluateRequest req) {
        ServiceOrderVO vo = orderService.evaluateOrder(
                id, SecurityUtils.currentUser(),
                req.getElderRating(), req.getElderComment(),
                req.isComplaint(), req.getComplaintReason(), false);
        String msg = "REVIEW_REQUIRED".equals(vo.getStatus())
                ? "评价已提交，因触发风控规则已暂停自动结算并转居委会人工复核"
                : "评价成功，时间币与志愿工时已自动结算入账";
        return Result.success(msg, vo);
    }

    @PostMapping("/orders/{id}/volunteer-feedback")
    @PreAuthorize("hasRole('VOLUNTEER')")
    public Result<Void> volunteerFeedback(@PathVariable Long id, @RequestBody Map<String, String> body) {
        orderService.submitVolunteerFeedback(id, SecurityUtils.currentUser().getUserId(), body.get("feedback"));
        return Result.ok();
    }

    @GetMapping("/admin/reviews")
    @PreAuthorize("hasAnyRole('ADMIN', 'GRID_WORKER')")
    public Result<PageResult<ServiceOrderVO>> listReviews(
            @RequestParam(required = false) String decision,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "15") long pageSize) {
        Long scopedGridId = resolveScopedGridId(SecurityUtils.currentUser(), null);
        return Result.success(orderService.listAnomalyReviews(decision, scopedGridId, pageNum, pageSize));
    }

    /**
     * 网格员网格作用域解析（Fail-Closed：未绑定归属网格的网格员直接拒绝访问）
     */
    private Long resolveScopedGridId(LoginUser user, Long requestedGridId) {
        if (user.hasRole("ROLE_GRID_WORKER") && !user.hasRole("ROLE_ADMIN")) {
            if (user.getGridId() == null) {
                throw new BusinessException(ErrorCode.GRID_SCOPE_DENIED, "当前网格员账号未绑定归属社区网格");
            }
            return user.getGridId();
        }
        return requestedGridId;
    }

    @PostMapping("/grid/reviews/{orderId}/field-note")
    @PreAuthorize("hasAnyRole('GRID_WORKER', 'ADMIN')")
    public Result<ServiceOrderVO> submitFieldNote(@PathVariable Long orderId,
                                                  @Valid @RequestBody FieldNoteRequest req) {
        return Result.success("现场核实说明已上报居委会管理员，等待终审裁定",
                orderService.submitGridFieldNote(orderId, req.getFieldNote(), SecurityUtils.currentUser()));
    }

    @PostMapping("/admin/reviews/{orderId}/decide")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<ServiceOrderVO> decideReview(@PathVariable Long orderId, @Valid @RequestBody ReviewDecisionRequest req) {
        return Result.success("复核裁定已生效", orderService.decideAnomalyReview(
                orderId, req.getDecision(), req.getAdjustedMinutes(),
                req.getAdjustedCoins(), req.getReviewComment(), SecurityUtils.currentUser().getUserId()));
    }

    @Data
    public static class CreateOrderRequest {
        private Long elderId;
        @NotNull(message = "请选择服务类目")
        private Long categoryId;
        @NotBlank(message = "下单渠道不能为空")
        private String orderChannel;
        private String urgencyLevel = "NORMAL";
        private LocalDateTime appointmentTime;
        private BigDecimal estimatedHours;
        private String remark;
    }

    @Data
    public static class DispatchRequest {
        @NotNull(message = "请选择目标志愿者")
        private Long volunteerUserId;
        private Object scoreSnapshot;
    }

    @Data
    public static class CheckInRequest {
        @NotNull(message = "纬度不能为空")
        private BigDecimal lat;
        @NotNull(message = "经度不能为空")
        private BigDecimal lng;
        private boolean mockLocation;
        private String remark;
    }

    @Data
    public static class CheckOutRequest {
        @NotNull(message = "纬度不能为空")
        private BigDecimal lat;
        @NotNull(message = "经度不能为空")
        private BigDecimal lng;
        private boolean mockLocation;
        private List<String> photoUrls;
        private String remark;
    }

    @Data
    public static class EvaluateRequest {
        @Min(1) @Max(5)
        private int elderRating = 5;
        private String elderComment;
        private boolean complaint;
        private String complaintReason;
    }

    @Data
    public static class FieldNoteRequest {
        @NotBlank(message = "请填写现场核实说明")
        @Size(min = 4, max = 420, message = "现场核实说明需为 4~420 个字")
        private String fieldNote;
    }

    @Data
    public static class ReviewDecisionRequest {
        @NotBlank(message = "裁定结论不能为空")
        private String decision;
        private Integer adjustedMinutes;
        private BigDecimal adjustedCoins;
        private String reviewComment;
    }
}
