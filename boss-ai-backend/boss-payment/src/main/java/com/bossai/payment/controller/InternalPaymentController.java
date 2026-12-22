package com.bossai.payment.controller;

import com.bossai.common.result.Result;
import com.bossai.payment.dto.AssetDeductRequest;
import com.bossai.payment.dto.AssetGrantRequest;
import com.bossai.payment.dto.MockNotifyRequest;
import com.bossai.payment.dto.RefundApplyRequest;
import com.bossai.payment.dto.RefundOperateRequest;
import com.bossai.payment.service.AssetService;
import com.bossai.payment.service.BenefitService;
import com.bossai.payment.service.OrderService;
import com.bossai.payment.service.PayChannelRouter;
import com.bossai.payment.service.RefundService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/** 内部接口：供其他微服务 / 后台任务调用（网关不暴露 /internal/**） */
@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class InternalPaymentController {

    private final AssetService assetService;
    private final BenefitService benefitService;
    private final OrderService orderService;
    private final RefundService refundService;
    private final PayChannelRouter payChannelRouter;

    @GetMapping("/channels/status")
    public Result<Map<String, Object>> channelsStatus() {
        Map<String, Object> m = new LinkedHashMap<>();
        Map<String, Object> mock = new LinkedHashMap<>();
        mock.put("channel", 5);
        mock.put("name", "mock");
        mock.put("provider", "mock-local");
        mock.put("enabled", orderService.mockEnabledNow());
        mock.put("configured", true);
        m.put("mock", mock);
        m.putAll(payChannelRouter.status());
        return Result.ok(m);
    }

    @PostMapping("/assets/deduct")
    public Result<Map<String, Object>> deduct(@RequestBody(required = false) AssetDeductRequest req) {
        return Result.ok(assetService.deduct(req));
    }

    @PostMapping("/coupons/deduct")
    public Result<Map<String, Object>> couponDeduct(@RequestBody(required = false) AssetDeductRequest req) {
        return Result.ok(assetService.deduct(req));
    }

    @PostMapping("/assets/grant")
    public Result<Map<String, Object>> grant(@RequestBody(required = false) AssetGrantRequest req) {
        return Result.ok(assetService.adjust(req));
    }

    @GetMapping("/benefits/resolve")
    public Result<Map<String, Object>> resolveBenefits(@RequestParam(required = false) Long userId,
                                                       @RequestParam(required = false) Integer userRole) {
        return Result.ok(benefitService.resolveBenefits(userId, userRole));
    }

    @GetMapping("/membership/check")
    public Result<Map<String, Object>> membershipCheck(@RequestParam(required = false) Long userId,
                                                       @RequestParam(required = false) Integer userRole) {
        return Result.ok(benefitService.membershipCheck(userId, userRole));
    }

    @PostMapping("/refunds")
    public Result<Map<String, Object>> applyRefund(@RequestBody(required = false) RefundApplyRequest req) {
        return Result.ok(refundService.apply(req));
    }

    @PostMapping("/refunds/{id}/confirm")
    public Result<Map<String, Object>> confirmRefund(@PathVariable Long id,
                                                     @RequestBody(required = false) RefundOperateRequest req) {
        return Result.ok(refundService.confirm(id, req));
    }

    @PostMapping("/refunds/{id}/reject")
    public Result<Map<String, Object>> rejectRefund(@PathVariable Long id,
                                                    @RequestBody(required = false) RefundOperateRequest req) {
        return Result.ok(refundService.reject(id, req));
    }

    @GetMapping("/refunds")
    public Result<Map<String, Object>> listRefunds(@RequestParam(required = false) String orderNo) {
        return Result.ok(refundService.list(orderNo));
    }

    @PostMapping("/mock/notify")
    public Result<Map<String, Object>> mockNotify(@RequestBody(required = false) MockNotifyRequest req) {
        String orderNo = req == null ? null : req.getOrderNo();
        String result = req == null ? null : req.getResult();
        return Result.ok(orderService.callback("mock", orderNo, result));
    }

    @PostMapping("/tasks/close-expired")
    public Result<Map<String, Object>> taskCloseExpired() {
        int closed = orderService.closeExpiredOrders();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("closed", closed);
        return Result.ok(out);
    }

    @PostMapping("/tasks/daily-coin-grant")
    public Result<Map<String, Object>> taskDailyCoin(@RequestParam(required = false) String date) {
        return Result.ok(assetService.dailyCoinGrant(date));
    }
}
