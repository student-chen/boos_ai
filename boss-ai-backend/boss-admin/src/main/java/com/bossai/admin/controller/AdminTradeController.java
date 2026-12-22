package com.bossai.admin.controller;

import com.bossai.admin.security.AdminAuthInterceptor;
import com.bossai.admin.security.RequirePerm;
import com.bossai.admin.support.AdminSupport;
import com.bossai.admin.support.ExportSupport;
import com.bossai.admin.support.RemoteClient;
import com.bossai.admin.support.XlsxWriter;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import com.bossai.common.web.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/v1")
@RequiredArgsConstructor
public class AdminTradeController {

    private static final Map<String, Integer> ASSET_KEYS = new LinkedHashMap<>();

    static {
        ASSET_KEYS.put("coin", 1);
        ASSET_KEYS.put("resumeDownload", 2);
        ASSET_KEYS.put("downloadVoucher", 2);
        ASSET_KEYS.put("resumeDownloadVoucher", 2);
        ASSET_KEYS.put("topCard", 3);
        ASSET_KEYS.put("urgentCard", 4);
        ASSET_KEYS.put("refreshCard", 5);
    }

    private final AdminSupport support;
    private final RemoteClient remoteClient;
    private final AdminAuthInterceptor authInterceptor;

    // ------------------------------------------------------------------ 套餐

    @GetMapping("/packages")
    @RequirePerm("trade:package:list")
    public Result<Map<String, Object>> packages(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("excludeDeleted", !support.boolVal(q, "includeDeleted", false));
        params.put("keyword", AdminSupport.str(q, "keyword"));
        params.put("userType", AdminSupport.intVal(q, "userType"));
        params.put("packageType", AdminSupport.intVal(q, "packageType"));
        params.put("status", AdminSupport.intVal(q, "status"));
        return Result.ok(support.pageXml("admin.trade.packages_count", "admin.trade.packages_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/packages")
    @RequirePerm("trade:package:edit")
    public Result<Map<String, Object>> createPackage(@RequestBody Map<String, Object> b) {
        String code = AdminSupport.require(b, "code", "套餐编码");
        if (support.xmlCount("admin.trade.createPackage_3", code) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "套餐编码已存在");
        }
        Integer price = AdminSupport.intVal(b, "price");
        if (price == null || price < 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "价格（分）不能为空且不能为负");
        }
        Long id = support.xmlInsert("admin.trade.createPackage_2", code, AdminSupport.require(b, "name", "套餐名称"), AdminSupport.intVal(b, "userType", 1), AdminSupport.intVal(b, "packageType", 1), price, AdminSupport.intVal(b, "originalPrice", price), AdminSupport.intVal(b, "durationDays", 0), AdminSupport.intVal(b, "quantity", 1), grantJson(b.get("grantConfig")), AdminSupport.strOr(b, "icon", ""), AdminSupport.strOr(b, "description", ""), AdminSupport.intVal(b, "sort", 0), AdminSupport.intVal(b, "status", 0));
        return Result.ok(support.xmlOne("admin.trade.createPackage_1", id));
    }

    @PutMapping("/packages/{id}")
    @RequirePerm("trade:package:edit")
    public Result<Map<String, Object>> updatePackage(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        if (support.xmlCount("admin.trade.updatePackage_3", id) == 0) {
            throw new BizException(ErrorCode.PACKAGE_NOT_FOUND, "套餐不存在");
        }
        Integer price = AdminSupport.intVal(b, "price");
        if (price != null && price < 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "价格不能为负");
        }
        support.xmlUpdate("admin.trade.updatePackage_2", AdminSupport.str(b, "name"), AdminSupport.intVal(b, "userType"), AdminSupport.intVal(b, "packageType"), price, AdminSupport.intVal(b, "originalPrice"), AdminSupport.intVal(b, "durationDays"), AdminSupport.intVal(b, "quantity"), b.get("grantConfig") == null ? null : grantJson(b.get("grantConfig")), AdminSupport.str(b, "icon"), AdminSupport.str(b, "description"), AdminSupport.intVal(b, "sort"), AdminSupport.intVal(b, "status"), id);
        return Result.ok(support.xmlOne("admin.trade.updatePackage_1", id));
    }

    @PutMapping("/packages/{id}/status")
    @RequirePerm("trade:package:edit")
    public Result<Map<String, Object>> packageStatus(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        if (support.xmlCount("admin.trade.packageStatus_3", id) == 0) {
            throw new BizException(ErrorCode.PACKAGE_NOT_FOUND, "套餐不存在");
        }
        Integer status = AdminSupport.intVal(b, "status");
        if (status == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "status 不能为空");
        }
        support.xmlUpdate("admin.trade.packageStatus_2", status, id);
        return Result.ok(support.xmlOne("admin.trade.packageStatus_1", id));
    }

    // ------------------------------------------------------------------ 订单

    @GetMapping("/orders")
    @RequirePerm("trade:order:list")
    public Result<Map<String, Object>> orders(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("orderNo", AdminSupport.str(q, "orderNo"));
        params.put("userId", AdminSupport.longVal(q, "userId"));
        params.put("userRole", AdminSupport.intVal(q, "userRole"));
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("payChannel", AdminSupport.intVal(q, "payChannel"));
        params.put("packageCode", AdminSupport.str(q, "packageCode"));
        params.put("minAmount", AdminSupport.intVal(q, "minAmount"));
        params.put("maxAmount", AdminSupport.intVal(q, "maxAmount"));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        return Result.ok(support.pageXml("admin.trade.orders_count", "admin.trade.orders_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @GetMapping("/orders/{orderNo}")
    @RequirePerm("trade:order:list")
    public Result<Map<String, Object>> orderDetail(@PathVariable String orderNo) {
        Map<String, Object> order = support.xmlOne("admin.trade.orderDetail_4", orderNo);
        if (order == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("order", order);
        out.put("refunds", support.xmlList("admin.trade.orderDetail_3", orderNo));
        out.put("assetLogs", support.xmlList("admin.trade.orderDetail_2", orderNo));
        out.put("memberships", support.xmlList("admin.trade.orderDetail_1", AdminSupport.longVal(order.get("id"))));
        return Result.ok(out);
    }

    @PostMapping("/orders/{orderNo}/close")
    @RequirePerm("trade:order:operate")
    public Result<Map<String, Object>> closeOrder(@PathVariable String orderNo, @RequestBody(required = false) Map<String, Object> b) {
        Map<String, Object> order = support.xmlOne("admin.trade.closeOrder_3", orderNo);
        if (order == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        if (AdminSupport.intVal(order, "status", 0) != 0) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "仅待支付订单可关闭");
        }
        int n = support.xmlUpdate("admin.trade.closeOrder_2", orderNo);
        if (n == 0) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "订单状态已变更，请刷新后重试");
        }
        return Result.ok(support.xmlOne("admin.trade.closeOrder_1", orderNo));
    }

    @PostMapping("/orders/{orderNo}/compensate")
    @RequirePerm("trade:order:operate")
    public Result<Map<String, Object>> compensateOrder(@PathVariable String orderNo, @RequestBody Map<String, Object> b) {
        String remark = AdminSupport.require(b, "remark", "补单说明");
        Map<String, Object> order = support.xmlOne("admin.trade.compensateOrder_7", orderNo);
        if (order == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        if (AdminSupport.intVal(order, "status", 0) != 1) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "仅已支付订单可补单");
        }
        if (support.xmlCount("admin.trade.compensateOrder_6", orderNo) > 0
                || support.xmlCount("admin.trade.compensateOrder_5", AdminSupport.longVal(order.get("id"))) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该订单权益已发放，无需补单");
        }
        Long userId = AdminSupport.longVal(order.get("userId"));
        int userRole = AdminSupport.intVal(order, "userRole", 1);
        int quantity = AdminSupport.intVal(order, "quantity", 1);
        Object snapObj = order.get("packageSnapshot");
        Map<String, Object> snap = snapObj instanceof Map ? castMap(snapObj) : new LinkedHashMap<>();
        String pkgName = snap.get("name") == null ? orderNo : String.valueOf(snap.get("name"));
        Map<String, Object> grants = snap.get("grantConfig") instanceof Map ? castMap(snap.get("grantConfig")) : new LinkedHashMap<>();
        List<Map<String, Object>> granted = new ArrayList<>();

        int pkgType = snapshotInt(snap, "packageType", 0);
        if (pkgType == 1) {
            int days = snapshotInt(snap, "durationDays", 0) * quantity;
            if (days > 0) {
                Map<String, Object> active = support.xmlOne("admin.trade.compensateOrder_4", userId, userRole);
                if (active != null) {
                    support.xmlUpdate("admin.trade.compensateOrder_3", days, AdminSupport.longVal(order.get("packageId")), AdminSupport.longVal(order.get("id")), AdminSupport.longVal(active.get("id")));
                    granted.add(item("membership", "extend", days));
                } else {
                    Long mid = support.xmlInsert("admin.trade.compensateOrder_2", userId, userRole, AdminSupport.longVal(order.get("packageId")), AdminSupport.longVal(order.get("id")), days);
                    granted.add(item("membership", "activate", days));
                    if (mid == null) {
                        throw new BizException(ErrorCode.INTERNAL_ERROR, "会员补发失败");
                    }
                }
            }
        }
        for (Map.Entry<String, Integer> e : ASSET_KEYS.entrySet()) {
            Integer val = snapshotIntObj(grants.get(e.getKey()));
            if (val == null || val <= 0) {
                continue;
            }
            int total = val * quantity;
            Map<String, Object> req = new LinkedHashMap<>();
            req.put("userId", userId);
            req.put("userRole", userRole);
            req.put("assetType", e.getValue());
            req.put("changeAmount", total);
            req.put("bizType", "order_pay_compensate");
            req.put("bizId", orderNo);
            req.put("remark", "管理员补发「" + pkgName + "」：" + remark);
            remoteClient.paymentPost("/internal/v1/assets/grant", req);
            granted.add(item("asset", e.getKey(), total));
        }
        support.xmlUpdate("admin.trade.compensateOrder_1", orderNo);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderNo", orderNo);
        out.put("granted", granted);
        out.put("operatorId", UserContext.requireUserId());
        return Result.ok(out);
    }

    // ------------------------------------------------------------------ 退款

    @GetMapping("/refunds")
    @RequirePerm("trade:refund:list")
    public Result<Map<String, Object>> refunds(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("orderNo", AdminSupport.str(q, "orderNo"));
        params.put("refundNo", AdminSupport.str(q, "refundNo"));
        params.put("userId", AdminSupport.longVal(q, "userId"));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        return Result.ok(support.pageXml("admin.trade.refunds_count", "admin.trade.refunds_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/refunds")
    @RequirePerm("trade:refund:operate")
    public Result<Object> createRefund(@RequestBody Map<String, Object> b) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("orderNo", AdminSupport.require(b, "orderNo", "订单号"));
        Integer amount = AdminSupport.intVal(b, "amount");
        if (amount != null) {
            req.put("amount", amount);
        }
        req.put("reason", AdminSupport.require(b, "reason", "退款原因"));
        req.put("refundChannel", AdminSupport.intVal(b, "refundChannel", 1));
        req.put("operatorId", UserContext.requireUserId());
        Object data = remoteClient.paymentPost("/internal/v1/refunds", req);
        audit("refund_create", "发起退款：" + req.get("orderNo") + " 金额=" + amount);
        return Result.ok(data);
    }

    @PostMapping("/refunds/{id}/confirm")
    @RequirePerm("trade:refund:operate")
    public Result<Object> confirmRefund(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> b) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("remark", b == null ? null : AdminSupport.str(b, "remark"));
        req.put("thirdRefundNo", b == null ? null : AdminSupport.str(b, "thirdRefundNo"));
        req.put("operatorId", UserContext.requireUserId());
        Object data = remoteClient.paymentPost("/internal/v1/refunds/" + id + "/confirm", req);
        audit("refund_confirm", "确认退款：" + id);
        return Result.ok(data);
    }

    @PostMapping("/refunds/{id}/reject")
    @RequirePerm("trade:refund:operate")
    public Result<Object> rejectRefund(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> b) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("remark", b == null ? null : AdminSupport.str(b, "remark"));
        req.put("operatorId", UserContext.requireUserId());
        Object data = remoteClient.paymentPost("/internal/v1/refunds/" + id + "/reject", req);
        audit("refund_reject", "驳回退款：" + id);
        return Result.ok(data);
    }

    // ------------------------------------------------------------------ 资产

    @GetMapping("/assets/logs")
    @RequirePerm("trade:asset:list")
    public Result<Map<String, Object>> assetLogs(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("userId", AdminSupport.longVal(q, "userId"));
        params.put("userRole", AdminSupport.intVal(q, "userRole"));
        params.put("assetType", AdminSupport.intVal(q, "assetType"));
        params.put("bizType", AdminSupport.str(q, "bizType"));
        params.put("bizId", AdminSupport.str(q, "bizId"));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        return Result.ok(support.pageXml("admin.trade.assetLogs_count", "admin.trade.assetLogs_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/assets/adjust")
    @RequirePerm("trade:asset:list")
    public Result<Object> adjustAsset(@RequestBody Map<String, Object> b) {
        if (!authInterceptor.loadRoles(UserContext.requireUserId()).contains("SUPER_ADMIN")) {
            throw new BizException(ErrorCode.ADMIN_FORBIDDEN, "仅超级管理员可调整用户资产");
        }
        Long userId = AdminSupport.longVal(b.get("userId"));
        if (userId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "userId 不能为空");
        }
        int userRole = AdminSupport.intVal(b, "userRole", 1);
        Integer assetType = AdminSupport.intVal(b, "assetType");
        if (assetType == null || assetType < 1 || assetType > 5) {
            throw new BizException(ErrorCode.BAD_REQUEST, "assetType 仅支持 1-5");
        }
        Integer changeAmount = AdminSupport.intVal(b, "changeAmount");
        if (changeAmount == null || changeAmount == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "changeAmount 不能为空且不能为 0");
        }
        String remark = AdminSupport.require(b, "remark", "调整原因");
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("userId", userId);
        req.put("userRole", userRole);
        req.put("assetType", assetType);
        req.put(changeAmount > 0 ? "changeAmount" : "amount", Math.abs(changeAmount));
        req.put("bizType", "admin_adjust");
        req.put("bizId", "admin_" + UserContext.requireUserId() + "_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        req.put("remark", remark);
        Object data = changeAmount > 0
                ? remoteClient.paymentPost("/internal/v1/assets/grant", req)
                : remoteClient.paymentPost("/internal/v1/assets/deduct", req);
        audit("asset_adjust", "调整资产 userId=" + userId + " assetType=" + assetType + " change=" + changeAmount + " " + remark);
        return Result.ok(data);
    }

    // ------------------------------------------------------------------ 收入报表

    @GetMapping("/revenue/report")
    @RequirePerm("trade:revenue:view")
    public Result<Map<String, Object>> revenueReport(@RequestParam Map<String, Object> q) {
        return Result.ok(buildRevenue(q));
    }

    @GetMapping("/revenue/export")
    @RequirePerm("trade:revenue:view")
    public ResponseEntity<byte[]> revenueExport(@RequestParam Map<String, Object> q) {
        Map<String, Object> report = buildRevenue(q);
        long paid = AdminSupport.longVal(report.get("totalPaidAmount")) == null ? 0L : AdminSupport.longVal(report.get("totalPaidAmount"));
        long refund = AdminSupport.longVal(report.get("totalRefundAmount")) == null ? 0L : AdminSupport.longVal(report.get("totalRefundAmount"));
        long orders = AdminSupport.longVal(report.get("totalOrders")) == null ? 0L : AdminSupport.longVal(report.get("totalOrders"));
        long refunds = AdminSupport.longVal(report.get("totalRefunds")) == null ? 0L : AdminSupport.longVal(report.get("totalRefunds"));

        List<List<Object>> summaryRows = new ArrayList<>();
        summaryRows.add(Arrays.asList("开始日期", report.get("startDate")));
        summaryRows.add(Arrays.asList("结束日期", report.get("endDate")));
        summaryRows.add(Arrays.asList("分组", report.get("groupBy")));
        summaryRows.add(Arrays.asList("订单数", orders));
        summaryRows.add(Arrays.asList("支付金额(分)", paid));
        summaryRows.add(Arrays.asList("退款笔数", refunds));
        summaryRows.add(Arrays.asList("退款金额(分)", refund));
        summaryRows.add(Arrays.asList("净收入(分)", paid - refund));

        List<List<Object>> detailRows = new ArrayList<>();
        Object rowsObj = report.get("rows");
        if (rowsObj instanceof List) {
            for (Object o : (List<?>) rowsObj) {
                if (o instanceof Map) {
                    Map<?, ?> m = (Map<?, ?>) o;
                    long rowPaid = AdminSupport.longVal(m.get("paidAmount")) == null ? 0L : AdminSupport.longVal(m.get("paidAmount"));
                    long rowRefund = AdminSupport.longVal(m.get("refundAmount")) == null ? 0L : AdminSupport.longVal(m.get("refundAmount"));
                    long rowOrders = AdminSupport.longVal(m.get("orderCount")) == null ? 0L : AdminSupport.longVal(m.get("orderCount"));
                    detailRows.add(Arrays.asList(
                            m.get("label") == null ? "" : String.valueOf(m.get("label")),
                            rowOrders, rowPaid, rowRefund, rowPaid - rowRefund));
                }
            }
        }
        byte[] data = XlsxWriter.write(Arrays.asList(
                XlsxWriter.sheet("汇总", Arrays.asList("指标", "值"), summaryRows),
                XlsxWriter.sheet("明细", Arrays.asList("日期/分组", "订单数", "支付金额(分)", "退款金额(分)", "净收入(分)"), detailRows)));
        String start = String.valueOf(report.get("startDate"));
        String end = String.valueOf(report.get("endDate"));
        support.audit("revenue_export", "导出收入报表 " + start + "~" + end + " groupBy=" + report.get("groupBy") + " rows=" + detailRows.size());
        return ExportSupport.xlsx("revenue_export_" + start + "_" + end + ".xlsx",
                "收入报表_" + start + "_" + end + ".xlsx", data);
    }

    private Map<String, Object> buildRevenue(Map<String, Object> q) {
        String startDate = AdminSupport.strOr(q, "startDate", LocalDate.now().minusDays(29).toString());
        String endDate = AdminSupport.strOr(q, "endDate", LocalDate.now().toString());
        String groupBy = AdminSupport.strOr(q, "groupBy", "day");

        Map<String, Object> totals = support.xmlOne("admin.trade.revenueTotals", startDate, endDate);
        Map<String, Object> refundTotals = support.xmlOne("admin.trade.refundTotals", startDate, endDate);

        String rowsStatement;
        if ("month".equalsIgnoreCase(groupBy)) {
            rowsStatement = "admin.trade.revenue_month";
        } else if ("package".equalsIgnoreCase(groupBy)) {
            rowsStatement = "admin.trade.revenue_package";
        } else if ("channel".equalsIgnoreCase(groupBy)) {
            rowsStatement = "admin.trade.revenue_channel";
        } else {
            rowsStatement = "admin.trade.revenue_day";
        }
        List<Map<String, Object>> rows = support.xmlList(rowsStatement, startDate, endDate);

        String refundStatement = "month".equalsIgnoreCase(groupBy) ? "admin.trade.refund_month"
                : "day".equalsIgnoreCase(groupBy) || !("channel".equalsIgnoreCase(groupBy) || "package".equalsIgnoreCase(groupBy))
                ? "admin.trade.refund_day" : null;
        if (refundStatement != null) {
            List<Map<String, Object>> refundRows = support.xmlList(refundStatement, startDate, endDate);
            Map<String, Long> byLabel = new LinkedHashMap<>();
            for (Map<String, Object> rr : refundRows) {
                byLabel.put(String.valueOf(rr.get("label")), AdminSupport.longVal(rr.get("refundAmount")) == null ? 0L : AdminSupport.longVal(rr.get("refundAmount")));
            }
            for (Map<String, Object> row : rows) {
                Long rv = byLabel.get(String.valueOf(row.get("label")));
                row.put("refundAmount", rv == null ? 0L : rv);
            }
        } else {
            for (Map<String, Object> row : rows) {
                row.put("refundAmount", 0L);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("startDate", startDate);
        out.put("endDate", endDate);
        out.put("groupBy", groupBy);
        out.put("totalPaidAmount", totals == null ? 0 : totals.get("totalPaidAmount"));
        out.put("totalOrders", totals == null ? 0 : totals.get("totalOrders"));
        out.put("totalRefundAmount", refundTotals == null ? 0 : refundTotals.get("totalRefundAmount"));
        out.put("totalRefunds", refundTotals == null ? 0 : refundTotals.get("totalRefunds"));
        out.put("rows", rows);
        return out;
    }

    // ------------------------------------------------------------------ 工具

    private void audit(String action, String detail) {
        try {
            Long adminId = UserContext.requireUserId();
            support.xmlUpdate("admin.trade.audit_2",
                    adminId,
                    support.xmlScalar("admin.trade.audit_1", String.class, adminId),
                    AdminSupport.truncate(action, 100), AdminSupport.truncate(detail, 255));
        } catch (Exception ignored) {
        }
    }

    private String grantJson(Object raw) {
        if (raw == null) {
            return "{}";
        }
        if (raw instanceof String) {
            String s = ((String) raw).trim();
            return StringUtils.hasText(s) ? s : "{}";
        }
        return AdminSupport.toJson(raw);
    }

    private static Map<String, Object> item(String type, String key, int value) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("key", key);
        m.put("value", value);
        return m;
    }

    private static int snapshotInt(Map<String, Object> m, String key, int fallback) {
        Integer v = snapshotIntObj(m.get(key));
        return v == null ? fallback : v;
    }

    private static Integer snapshotIntObj(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number) {
            return ((Number) o).intValue();
        }
        try {
            return (int) Double.parseDouble(String.valueOf(o).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Object o) {
        return (Map<String, Object>) o;
    }
}
