package com.bossai.payment.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** 支付模块常量、文案与工具方法 */
public final class PaySupport {

    private PaySupport() {
    }

    public static final ObjectMapper OM = new ObjectMapper();
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZONE);
    private static final DateTimeFormatter NO_TS = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS").withZone(ZONE);

    // 支付渠道
    public static final int CHANNEL_WECHAT = 1;
    public static final int CHANNEL_ALIPAY = 2;
    public static final int CHANNEL_APPLE = 3;
    public static final int CHANNEL_OFFLINE = 4;
    public static final int CHANNEL_MOCK = 5;

    // 订单状态
    public static final int ORDER_PENDING = 0;
    public static final int ORDER_PAID = 1;
    public static final int ORDER_CANCELLED = 2;
    public static final int ORDER_CLOSED = 3;
    public static final int ORDER_REFUNDED = 4;
    public static final int ORDER_FAILED = 5;

    // 资产类型
    public static final int ASSET_COIN = 1;
    public static final int ASSET_DOWNLOAD_VOUCHER = 2;
    public static final int ASSET_TOP_CARD = 3;
    public static final int ASSET_URGENT_CARD = 4;
    public static final int ASSET_REFRESH_CARD = 5;

    // 商品类型
    public static final int PKG_VIP = 1;

    // 退款状态/渠道
    public static final int REFUND_PENDING = 0;
    public static final int REFUND_DONE = 1;
    public static final int REFUND_REJECTED = 2;
    public static final int REFUND_CHANNEL_ORIGINAL = 1;
    public static final int REFUND_CHANNEL_OFFLINE = 2;

    // 会员状态
    public static final int MEMBER_ACTIVE = 1;
    public static final int MEMBER_TERMINATED = 2;

    public static String channelText(Integer channel) {
        if (channel == null) {
            return "";
        }
        switch (channel) {
            case CHANNEL_WECHAT: return "微信";
            case CHANNEL_ALIPAY: return "支付宝";
            case CHANNEL_APPLE: return "Apple IAP";
            case CHANNEL_OFFLINE: return "线下对公";
            case CHANNEL_MOCK: return "Mock";
            default: return "未知";
        }
    }

    public static String orderStatusText(Integer status) {
        if (status == null) {
            return "";
        }
        switch (status) {
            case ORDER_PENDING: return "待支付";
            case ORDER_PAID: return "已支付";
            case ORDER_CANCELLED: return "已取消";
            case ORDER_CLOSED: return "已关闭";
            case ORDER_REFUNDED: return "已退款";
            case ORDER_FAILED: return "支付失败";
            default: return "未知";
        }
    }

    public static String orderResultText(Integer status) {
        if (status == null) {
            return "UNKNOWN";
        }
        switch (status) {
            case ORDER_PENDING: return "PENDING";
            case ORDER_PAID: return "PAID";
            case ORDER_CANCELLED: return "CANCELLED";
            case ORDER_CLOSED: return "CLOSED";
            case ORDER_REFUNDED: return "REFUNDED";
            case ORDER_FAILED: return "FAILED";
            default: return "UNKNOWN";
        }
    }

    public static String assetName(Integer assetType) {
        if (assetType == null) {
            return "";
        }
        switch (assetType) {
            case ASSET_COIN: return "直豆";
            case ASSET_DOWNLOAD_VOUCHER: return "简历下载券";
            case ASSET_TOP_CARD: return "置顶卡";
            case ASSET_URGENT_CARD: return "加急卡";
            case ASSET_REFRESH_CARD: return "刷新卡";
            default: return "未知";
        }
    }

    public static String packageTypeText(Integer packageType) {
        if (packageType == null) {
            return "";
        }
        switch (packageType) {
            case 1: return "会员";
            case 2: return "直豆";
            case 3: return "道具";
            case 4: return "组合";
            default: return "未知";
        }
    }

    public static String refundStatusText(Integer status) {
        if (status == null) {
            return "";
        }
        switch (status) {
            case REFUND_PENDING: return "待处理";
            case REFUND_DONE: return "已退款";
            case REFUND_REJECTED: return "已驳回";
            default: return "未知";
        }
    }

    public static String refundChannelText(Integer channel) {
        if (channel == null) {
            return "";
        }
        return channel == REFUND_CHANNEL_OFFLINE ? "线下退款" : "原路退回";
    }

    public static String fmt(OffsetDateTime t) {
        return t == null ? null : DT.format(t);
    }

    public static String genNo(String prefix) {
        int rand = ThreadLocalRandom.current().nextInt(1000, 10000);
        return prefix + NO_TS.format(OffsetDateTime.now()) + rand;
    }

    /** 分转元展示，如 2900 -> "29.00" */
    public static String yuan(Integer cents) {
        int c = cents == null ? 0 : cents;
        return String.format("%.2f", c / 100.0);
    }

    public static Map<String, Object> parseMap(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> m = OM.readValue(json, new TypeReference<Map<String, Object>>() {
            });
            return m == null ? new LinkedHashMap<>() : m;
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    public static String toJson(Object o) {
        try {
            return OM.writeValueAsString(o == null ? Collections.emptyMap() : o);
        } catch (Exception e) {
            return "{}";
        }
    }

    public static Integer mapInt(Map<String, Object> m, String key) {
        if (m == null) {
            return null;
        }
        Object v = m.get(key);
        if (v instanceof Number) {
            return ((Number) v).intValue();
        }
        if (v instanceof Boolean) {
            return ((Boolean) v) ? 1 : 0;
        }
        if (v instanceof String) {
            try {
                return (int) Double.parseDouble((String) v);
            } catch (Exception ignore) {
            }
        }
        return null;
    }

    public static boolean mapBool(Map<String, Object> m, String key) {
        if (m == null) {
            return false;
        }
        Object v = m.get(key);
        if (v instanceof Boolean) {
            return (Boolean) v;
        }
        if (v instanceof Number) {
            return ((Number) v).intValue() != 0;
        }
        return v instanceof String && ("true".equalsIgnoreCase((String) v) || "1".equals(v));
    }

    public static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
