package com.bossai.payment.controller;

import com.bossai.common.result.Result;
import com.bossai.common.web.UserContext;
import com.bossai.payment.dto.CreateOrderRequest;
import com.bossai.payment.dto.PayOrderRequest;
import com.bossai.payment.entity.PayOrderEntity;
import com.bossai.payment.mapper.OrderMapper;
import com.bossai.payment.service.BenefitService;
import com.bossai.payment.service.OrderService;
import com.bossai.payment.service.PackageService;
import com.bossai.payment.service.PaySupport;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/payment/v1")
@RequiredArgsConstructor
public class PaymentController {

    private final PackageService packageService;
    private final OrderService orderService;
    private final BenefitService benefitService;
    private final OrderMapper orderMapper;

    @GetMapping("/packages")
    public Result<Map<String, Object>> packages(@RequestParam(required = false) Integer userType,
                                                @RequestParam(required = false) Integer packageType,
                                                @RequestParam(required = false) Boolean includeOff) {
        return Result.ok(packageService.list(userType, packageType, includeOff));
    }

    @GetMapping("/packages/{id}")
    public Result<Map<String, Object>> packageDetail(@PathVariable Long id) {
        return Result.ok(packageService.detail(id));
    }

    @PostMapping("/orders")
    public Result<Map<String, Object>> createOrder(@RequestHeader(value = "Idempotency-Key", required = false) String idemKey,
                                                   @RequestBody(required = false) CreateOrderRequest req,
                                                   HttpServletRequest request) {
        Long userId = UserContext.requireUserId();
        return Result.ok(orderService.create(userId, idemKey, req, clientIp(request)));
    }

    @GetMapping("/orders/{orderNo}")
    public Result<Map<String, Object>> orderDetail(@PathVariable String orderNo) {
        Long userId = UserContext.requireUserId();
        return Result.ok(orderService.getOrder(userId, orderNo));
    }

    @PostMapping("/orders/{orderNo}/pay")
    public Result<Map<String, Object>> payOrder(@PathVariable String orderNo,
                                                @RequestBody(required = false) PayOrderRequest req) {
        Long userId = UserContext.requireUserId();
        return Result.ok(orderService.pay(userId, orderNo, req));
    }

    @PostMapping("/orders/{orderNo}/cancel")
    public Result<Map<String, Object>> cancelOrder(@PathVariable String orderNo) {
        Long userId = UserContext.requireUserId();
        return Result.ok(orderService.cancel(userId, orderNo));
    }

    @GetMapping("/orders/{orderNo}/pay-result")
    public Result<Map<String, Object>> payResult(@PathVariable String orderNo) {
        Long userId = UserContext.requireUserId();
        return Result.ok(orderService.payResult(userId, orderNo));
    }

    @GetMapping("/me/orders")
    public Result<Map<String, Object>> myOrders(@RequestParam(required = false) Integer status,
                                                @RequestParam(required = false) Integer userRole,
                                                @RequestParam(required = false) Integer pageNum,
                                                @RequestParam(required = false) Integer pageSize) {
        Long userId = UserContext.requireUserId();
        return Result.ok(orderService.myOrders(userId, status, userRole, pageNum, pageSize));
    }

    @GetMapping("/me/membership")
    public Result<Map<String, Object>> membership(@RequestParam(required = false) Integer userRole) {
        Long userId = UserContext.requireUserId();
        return Result.ok(benefitService.membership(userId, userRole));
    }

    @GetMapping("/me/assets")
    public Result<Map<String, Object>> assets(@RequestParam(required = false) Integer userRole) {
        Long userId = UserContext.requireUserId();
        return Result.ok(benefitService.assets(userId, userRole));
    }

    @GetMapping("/me/asset-logs")
    public Result<Map<String, Object>> assetLogs(@RequestParam(required = false) Integer assetType,
                                                 @RequestParam(required = false) Integer userRole,
                                                 @RequestParam(required = false) Integer pageNum,
                                                 @RequestParam(required = false) Integer pageSize) {
        Long userId = UserContext.requireUserId();
        return Result.ok(benefitService.assetLogs(userId, userRole, assetType, pageNum, pageSize));
    }

    /** 支付渠道异步回调（匿名）：mock 走本地模拟，wechat/alipay/offline 按渠道适配器验签 */
    @PostMapping("/callback/{channel}")
    public Result<Map<String, Object>> callback(@PathVariable String channel,
                                                @RequestBody(required = false) Map<String, Object> body) {
        return Result.ok(orderService.callback(channel, body == null ? new java.util.LinkedHashMap<>() : body));
    }

    /** Mock 收银台页面：展示订单信息并提供「模拟支付成功/失败」按钮 */
    @GetMapping(value = "/mock/pay", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> mockPayPage(@RequestParam(required = false) String orderNo) {
        PayOrderEntity order = orderNo == null || orderNo.trim().isEmpty() ? null : orderMapper.selectByOrderNo(orderNo.trim());
        if (order == null) {
            return ResponseEntity.ok(htmlPage("订单不存在", "<p class=\"err\">未找到订单：" + esc(orderNo) + "</p>", false, ""));
        }
        orderService.refreshExpired(order);
        Map<String, Object> snap = PaySupport.parseMap(order.getPackageSnapshot());
        String pkgName = snap.get("name") == null ? "" : String.valueOf(snap.get("name"));
        boolean payable = order.getStatus() != null
                && (order.getStatus() == PaySupport.ORDER_PENDING || order.getStatus() == PaySupport.ORDER_FAILED);
        StringBuilder body = new StringBuilder();
        body.append("<div class=\"row\"><span>订单号</span><b>").append(esc(order.getOrderNo())).append("</b></div>");
        body.append("<div class=\"row\"><span>商品</span><b>").append(esc(pkgName)).append("</b></div>");
        body.append("<div class=\"row\"><span>数量</span><b>").append(order.getQuantity() == null ? 1 : order.getQuantity()).append("</b></div>");
        body.append("<div class=\"row\"><span>金额</span><b class=\"price\">¥").append(PaySupport.yuan(order.getPayAmount())).append("</b></div>");
        body.append("<div class=\"row\"><span>状态</span><b id=\"st\">").append(esc(PaySupport.orderStatusText(order.getStatus()))).append("</b></div>");
        body.append("<div class=\"row\"><span>有效期至</span><b>").append(esc(PaySupport.fmt(order.getExpireAt()))).append("</b></div>");
        if (payable) {
            body.append("<div class=\"btns\">");
            body.append("<button id=\"ok\" onclick=\"notify('success')\">模拟支付成功</button>");
            body.append("<button id=\"fail\" class=\"gray\" onclick=\"notify('fail')\">模拟支付失败</button>");
            body.append("</div><div id=\"msg\" class=\"msg\"></div>");
            body.append("<script>var orderNo=").append(jsStr(order.getOrderNo())).append(";");
            body.append("function notify(result){var ok=document.getElementById('ok'),fail=document.getElementById('fail');ok.disabled=true;fail.disabled=true;");
            body.append("fetch('/api/payment/v1/callback/mock',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({orderNo:orderNo,result:result})})");
            body.append(".then(function(r){return r.json();}).then(function(d){var m=document.getElementById('msg');");
            body.append("if(d.code===0&&d.data){document.getElementById('st').innerText=d.data.statusText;result==='success'?m.className='msg ok':m.className='msg warn';");
            body.append("m.innerText=result==='success'?('支付成功，支付单号 '+(d.data.payNo||'')+'，权益已到账'):'已模拟支付失败，可重新支付';}");
            body.append("else{m.className='msg err';m.innerText=(d.message||'操作失败');ok.disabled=false;fail.disabled=false;}});}</script>");
        } else {
            body.append("<div class=\"msg warn\">当前订单状态为「").append(esc(PaySupport.orderStatusText(order.getStatus()))).append("」，无需支付</div>");
        }
        return ResponseEntity.ok(htmlPage("Mock 收银台", body.toString(), true, ""));
    }

    private static String htmlPage(String title, String body, boolean showTitle, String extra) {
        String head = showTitle ? "<h1>" + esc(title) + "</h1>" : "<h1>" + esc(title) + "</h1>";
        return "<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"UTF-8\"/>"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"/>"
                + "<title>" + esc(title) + "</title><style>"
                + "body{margin:0;background:#f5f7fa;font-family:-apple-system,'PingFang SC','Microsoft YaHei',sans-serif;color:#1f2329}"
                + ".card{max-width:420px;margin:48px auto;background:#fff;border-radius:12px;box-shadow:0 6px 24px rgba(0,0,0,.08);padding:28px}"
                + "h1{font-size:20px;margin:0 0 18px;text-align:center}"
                + ".row{display:flex;justify-content:space-between;padding:9px 0;border-bottom:1px dashed #eceef2;font-size:14px}"
                + ".row span{color:#8a9099}.price{color:#ff6b00;font-size:18px}"
                + ".btns{display:flex;gap:12px;margin-top:22px}"
                + "button{flex:1;height:42px;border:0;border-radius:8px;background:#00bebd;color:#fff;font-size:15px;cursor:pointer}"
                + "button.gray{background:#8a9099}button:disabled{opacity:.5;cursor:not-allowed}"
                + ".msg{margin-top:16px;font-size:14px;text-align:center}.msg.ok{color:#00a870}.msg.warn{color:#e6a23c}.msg.err{color:#f54a45}"
                + "</style></head><body><div class=\"card\">" + head + body + extra + "</div></body></html>";
    }

    private static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String jsStr(String s) {
        if (s == null) {
            return "\"\"";
        }
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("<", "\\u003c")
                .replace(">", "\\u003e").replace("\n", "").replace("\r", "") + "\"";
    }

    private static String clientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.trim().isEmpty()) {
            int idx = xff.indexOf(',');
            return (idx > 0 ? xff.substring(0, idx) : xff).trim();
        }
        String real = request.getHeader("X-Real-IP");
        if (real != null && !real.trim().isEmpty()) {
            return real.trim();
        }
        return request.getRemoteAddr();
    }
}
