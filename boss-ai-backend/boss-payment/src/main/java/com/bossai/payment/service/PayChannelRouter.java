package com.bossai.payment.service;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.security.CryptoService;
import com.bossai.payment.entity.PayOrderEntity;
import com.bossai.payment.entity.PayRefundEntity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 真实支付渠道适配器：微信/支付宝/线下转账共用统一支付网关（HTTP + HMAC 签名），
 * Apple IAP 暂未接入。Mock 渠道仍由 OrderService 本地处理。
 * <p>
 * 网关签名（HMAC-SHA256 hex，secret=boss.payment.gateway.secret）：
 * 下单 PREPARE\n{channel}\n{orderNo}\n{amount}\n{timestamp}
 * 退款 REFUND\n{channel}\n{orderNo}\n{refundNo}\n{amount}\n{timestamp}
 * 回调 CALLBACK\n{channel}\n{orderNo}\n{result}\n{tradeNo}\n{timestamp}，result 归一化为 success|fail
 */
@Slf4j
@Component
public class PayChannelRouter {

    @Value("${boss.payment.channels.wechat-enabled:false}")
    private boolean wechatEnabled;
    @Value("${boss.payment.channels.alipay-enabled:false}")
    private boolean alipayEnabled;
    @Value("${boss.payment.channels.offline-enabled:false}")
    private boolean offlineEnabled;
    @Value("${boss.payment.channels.apple-enabled:false}")
    private boolean appleEnabled;
    @Value("${boss.payment.channels.offline-instructions:请线下对公转账并在备注中填写订单号，转账完成后联系客服确认到账}")
    private String offlineInstructions;

    @Value("${boss.payment.gateway.base-url:}")
    private String gatewayBaseUrl;
    @Value("${boss.payment.gateway.app-id:}")
    private String gatewayAppId;
    @Value("${boss.payment.gateway.secret:}")
    private String gatewaySecret;
    @Value("${boss.payment.gateway.timeout-ms:5000}")
    private long gatewayTimeoutMs;
    @Value("${boss.payment.callback-skew-seconds:300}")
    private long callbackSkewSeconds;

    private final RestTemplate restTemplate;

    public PayChannelRouter() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(3000);
        f.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(f);
    }

    public static String channelName(int channel) {
        switch (channel) {
            case PaySupport.CHANNEL_WECHAT:
                return "wechat";
            case PaySupport.CHANNEL_ALIPAY:
                return "alipay";
            case PaySupport.CHANNEL_OFFLINE:
                return "offline";
            case PaySupport.CHANNEL_MOCK:
                return "mock";
            case PaySupport.CHANNEL_APPLE:
                return "apple";
            default:
                return "unknown";
        }
    }

    public static Integer channelOfPath(String path) {
        if (!StringUtils.hasText(path)) {
            return null;
        }
        String p = path.trim().toLowerCase(Locale.ROOT);
        if ("wechat".equals(p)) {
            return PaySupport.CHANNEL_WECHAT;
        }
        if ("alipay".equals(p)) {
            return PaySupport.CHANNEL_ALIPAY;
        }
        if ("offline".equals(p)) {
            return PaySupport.CHANNEL_OFFLINE;
        }
        if ("apple".equals(p)) {
            return PaySupport.CHANNEL_APPLE;
        }
        return null;
    }

    public boolean enabled(int channel) {
        switch (channel) {
            case PaySupport.CHANNEL_WECHAT:
                return wechatEnabled;
            case PaySupport.CHANNEL_ALIPAY:
                return alipayEnabled;
            case PaySupport.CHANNEL_OFFLINE:
                return offlineEnabled;
            case PaySupport.CHANNEL_APPLE:
                return appleEnabled;
            default:
                return false;
        }
    }

    private boolean gatewayConfigured() {
        return StringUtils.hasText(gatewayBaseUrl) && StringUtils.hasText(gatewayAppId)
                && StringUtils.hasText(gatewaySecret);
    }

    public boolean configured(int channel) {
        switch (channel) {
            case PaySupport.CHANNEL_WECHAT:
            case PaySupport.CHANNEL_ALIPAY:
                return gatewayConfigured();
            case PaySupport.CHANNEL_OFFLINE:
                return StringUtils.hasText(gatewaySecret);
            default:
                return false;
        }
    }

    /** 校验渠道是否可用，不可用时抛出 PAY_CHANNEL_UNSUPPORTED */
    public void ensureAvailable(int channel) {
        if (channel == PaySupport.CHANNEL_APPLE) {
            throw new BizException(ErrorCode.PAY_CHANNEL_UNSUPPORTED, "支付渠道「Apple IAP」暂未接入");
        }
        if (channel != PaySupport.CHANNEL_WECHAT && channel != PaySupport.CHANNEL_ALIPAY
                && channel != PaySupport.CHANNEL_OFFLINE) {
            throw new BizException(ErrorCode.PAY_CHANNEL_UNSUPPORTED, "不支持的支付渠道: " + channel);
        }
        String text = PaySupport.channelText(channel);
        if (!enabled(channel)) {
            throw new BizException(ErrorCode.PAY_CHANNEL_UNSUPPORTED,
                    "支付渠道「" + text + "」暂未开启，请使用 Mock 支付（payChannel=5）");
        }
        if (!configured(channel)) {
            throw new BizException(ErrorCode.PAY_CHANNEL_UNSUPPORTED,
                    "支付渠道「" + text + "」已开启但未配置网关参数");
        }
    }

    // ------------------------------------------------------------------ 下单预支付

    public Map<String, Object> prepare(int channel, PayOrderEntity order, String subject) {
        ensureAvailable(channel);
        String name = channelName(channel);
        if (channel == PaySupport.CHANNEL_OFFLINE) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("channel", channel);
            out.put("provider", "offline");
            out.put("offline", true);
            out.put("instructions", offlineInstructions);
            out.put("orderNo", order.getOrderNo());
            out.put("payAmount", order.getPayAmount());
            out.put("payAmountYuan", PaySupport.yuan(order.getPayAmount()));
            return out;
        }
        String ts = String.valueOf(System.currentTimeMillis() / 1000L);
        int amount = order.getPayAmount() == null ? 0 : order.getPayAmount();
        String canonical = "PREPARE\n" + name + "\n" + order.getOrderNo() + "\n" + amount + "\n" + ts;
        HttpHeaders headers = gatewayHeaders("PREPARE", ts, canonical);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("orderNo", order.getOrderNo());
        body.put("amount", amount);
        body.put("subject", subject == null ? "" : subject);
        body.put("channel", name);
        body.put("timestamp", ts);
        Map<String, Object> resp = postGateway("/channels/" + name + "/prepay", headers, body, "下单");
        if (!isGatewayOk(resp)) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE,
                    "支付网关下单失败: " + gatewayMessage(resp));
        }
        Object data = resp.get("data");
        Map<String, Object> out = new LinkedHashMap<>();
        if (data instanceof Map) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) data).entrySet()) {
                out.put(String.valueOf(e.getKey()), e.getValue());
            }
        }
        if (!out.containsKey("prepayId")) {
            out.put("prepayId", resp.get("prepayId") != null ? resp.get("prepayId") : PaySupport.genNo("PREPAY"));
        }
        out.put("channel", channel);
        out.put("channelText", PaySupport.channelText(channel));
        out.put("provider", "http-gateway");
        return out;
    }

    // ------------------------------------------------------------------ 回调验签

    public PayCallback verifyCallback(String channelPath, Map<String, Object> body) {
        Integer ch = channelOfPath(channelPath);
        if (ch == null || ch == PaySupport.CHANNEL_MOCK) {
            throw new BizException(ErrorCode.PAY_CHANNEL_UNSUPPORTED, "不支持的支付渠道回调: " + channelPath);
        }
        if (ch == PaySupport.CHANNEL_APPLE) {
            throw new BizException(ErrorCode.PAY_CHANNEL_UNSUPPORTED, "支付渠道「Apple IAP」暂未接入");
        }
        if (!enabled(ch)) {
            throw new BizException(ErrorCode.PAY_CHANNEL_UNSUPPORTED,
                    "支付渠道「" + PaySupport.channelText(ch) + "」回调未启用");
        }
        if (!StringUtils.hasText(gatewaySecret)) {
            throw new BizException(ErrorCode.PAY_CHANNEL_UNSUPPORTED,
                    "支付渠道「" + PaySupport.channelText(ch) + "」回调验签未配置");
        }
        Map<String, Object> b = body == null ? new LinkedHashMap<>() : body;
        String orderNo = trim(b.get("orderNo"));
        if (!StringUtils.hasText(orderNo)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "orderNo 不能为空");
        }
        String rawResult = trim(b.get("result"));
        boolean success = !("fail".equalsIgnoreCase(rawResult) || "failed".equalsIgnoreCase(rawResult)
                || "0".equals(rawResult));
        String resultNorm = success ? "success" : "fail";
        String tradeNo = trim(b.get("tradeNo"));
        String rawTs = trim(b.get("timestamp"));
        String sign = trim(b.get("sign"));
        if (!StringUtils.hasText(rawTs) || !StringUtils.hasText(sign)) {
            throw new BizException(ErrorCode.FORBIDDEN, "回调缺少时间戳或签名");
        }
        long tsSec;
        try {
            long ts = Long.parseLong(rawTs);
            tsSec = ts > 100000000000L ? ts / 1000L : ts;
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "回调时间戳无效");
        }
        long nowSec = System.currentTimeMillis() / 1000L;
        if (Math.abs(nowSec - tsSec) > callbackSkewSeconds) {
            throw new BizException(ErrorCode.BAD_REQUEST, "回调时间戳已过期");
        }
        String name = channelName(ch);
        String canonical = "CALLBACK\n" + name + "\n" + orderNo + "\n" + resultNorm + "\n"
                + (tradeNo == null ? "" : tradeNo) + "\n" + tsSec;
        String expected = CryptoService.hmacSha256Hex(gatewaySecret, canonical);
        if (!CryptoService.constantTimeEquals(expected, sign.toLowerCase(Locale.ROOT))) {
            throw new BizException(ErrorCode.FORBIDDEN, "回调验签失败");
        }
        Integer amount = PaySupport.mapInt(b, "amount");
        return new PayCallback(ch, orderNo, success, tradeNo, amount);
    }

    // ------------------------------------------------------------------ 原路退款

    public String refund(PayOrderEntity order, PayRefundEntity refund) {
        int channel = order.getPayChannel() == null ? 0 : order.getPayChannel();
        if (channel != PaySupport.CHANNEL_WECHAT && channel != PaySupport.CHANNEL_ALIPAY) {
            throw new BizException(ErrorCode.PAY_CHANNEL_UNSUPPORTED, "该支付渠道不支持网关原路退款");
        }
        ensureAvailable(channel);
        String name = channelName(channel);
        String ts = String.valueOf(System.currentTimeMillis() / 1000L);
        int amount = refund.getAmount() == null ? 0 : refund.getAmount();
        String canonical = "REFUND\n" + name + "\n" + order.getOrderNo() + "\n" + refund.getRefundNo() + "\n" + amount + "\n" + ts;
        HttpHeaders headers = gatewayHeaders("REFUND", ts, canonical);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("orderNo", order.getOrderNo());
        body.put("refundNo", refund.getRefundNo());
        body.put("amount", amount);
        body.put("tradeNo", order.getPayNo());
        body.put("timestamp", ts);
        Map<String, Object> resp = postGateway("/channels/" + name + "/refund", headers, body, "退款");
        if (!isGatewayOk(resp)) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE,
                    "支付网关退款失败: " + gatewayMessage(resp));
        }
        Object data = resp.get("data");
        if (data instanceof Map) {
            Object rid = ((Map<?, ?>) data).get("refundId");
            if (rid != null && StringUtils.hasText(String.valueOf(rid))) {
                return String.valueOf(rid);
            }
        }
        Object rid = resp.get("refundId");
        if (rid != null && StringUtils.hasText(String.valueOf(rid))) {
            return String.valueOf(rid);
        }
        return "GWREF-" + refund.getRefundNo();
    }

    // ------------------------------------------------------------------ 状态

    public Map<String, Object> status() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("wechat", channelStatus(PaySupport.CHANNEL_WECHAT, "http-gateway"));
        m.put("alipay", channelStatus(PaySupport.CHANNEL_ALIPAY, "http-gateway"));
        m.put("offline", channelStatus(PaySupport.CHANNEL_OFFLINE, "offline"));
        m.put("apple", channelStatus(PaySupport.CHANNEL_APPLE, "none"));
        m.put("callbackSkewSeconds", callbackSkewSeconds);
        return m;
    }

    private Map<String, Object> channelStatus(int channel, String provider) {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("channel", channel);
        c.put("name", channelName(channel));
        c.put("provider", provider);
        c.put("enabled", enabled(channel));
        c.put("configured", channel == PaySupport.CHANNEL_APPLE ? false : configured(channel));
        return c;
    }

    // ------------------------------------------------------------------ helpers

    private HttpHeaders gatewayHeaders(String action, String ts, String canonical) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Pay-App-Id", gatewayAppId);
        headers.set("X-Pay-Timestamp", ts);
        headers.set("X-Pay-Sign", CryptoService.hmacSha256Hex(gatewaySecret, canonical));
        return headers;
    }

    private Map<String, Object> postGateway(String path, HttpHeaders headers, Map<String, Object> body, String action) {
        String base = gatewayBaseUrl == null ? "" : gatewayBaseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        try {
            String raw = restTemplate.postForObject(base + path, new HttpEntity<>(body, headers), String.class);
            if (!StringUtils.hasText(raw)) {
                return new LinkedHashMap<>();
            }
            Map<String, Object> parsed = PaySupport.parseMap(raw);
            if (parsed.isEmpty()) {
                throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "支付网关返回格式异常");
            }
            return parsed;
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.warn("[PAY-GATEWAY] {} 调用异常 path={} err={}", action, path, e.getMessage());
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "支付网关" + action + "调用异常");
        }
    }

    private static boolean isGatewayOk(Map<String, Object> resp) {
        if (resp.containsKey("code")) {
            Integer code = PaySupport.mapInt(resp, "code");
            return code != null && (code == 0 || code == 200);
        }
        if (resp.containsKey("success")) {
            Object s = resp.get("success");
            return Boolean.TRUE.equals(s) || "true".equalsIgnoreCase(String.valueOf(s));
        }
        return true;
    }

    private static String gatewayMessage(Map<String, Object> resp) {
        Object msg = resp.get("msg") != null ? resp.get("msg") : resp.get("message");
        if (msg == null) {
            msg = resp.get("code");
        }
        return msg == null ? "unknown" : String.valueOf(msg);
    }

    private static String trim(Object o) {
        return o == null ? null : String.valueOf(o).trim();
    }

    public static class PayCallback {
        public final int channel;
        public final String orderNo;
        public final boolean success;
        public final String tradeNo;
        public final Integer amount;

        public PayCallback(int channel, String orderNo, boolean success, String tradeNo, Integer amount) {
            this.channel = channel;
            this.orderNo = orderNo;
            this.success = success;
            this.tradeNo = tradeNo;
            this.amount = amount;
        }
    }
}
