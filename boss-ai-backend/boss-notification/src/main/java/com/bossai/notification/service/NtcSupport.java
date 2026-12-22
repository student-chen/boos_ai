package com.bossai.notification.service;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NtcSupport {

    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    public static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZONE);
    private static final DateTimeFormatter LOCAL_DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final ObjectMapper OM = new ObjectMapper();

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{\\s*([a-zA-Z0-9_]+)\\s*}}");
    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");
    private static final String[] TYPE_TEXT = {"未知", "系统通知", "求职进展", "面试", "聊天消息", "审核通知", "支付通知", "运营公告"};

    private NtcSupport() {
    }

    public static String fmt(OffsetDateTime t) {
        return t == null ? null : DT.format(t);
    }

    public static String typeText(Integer type) {
        return type == null || type < 0 || type >= TYPE_TEXT.length ? "未知" : TYPE_TEXT[type];
    }

    public static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    public static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }

    public static boolean isPhone(String phone) {
        return phone != null && PHONE.matcher(phone).matches();
    }

    /** 模板渲染：把 {{key}} 替换为变量值，缺失变量替换为空串 */
    public static String render(String tpl, Map<String, Object> vars) {
        if (tpl == null) {
            return null;
        }
        Map<String, Object> v = vars == null ? Collections.emptyMap() : vars;
        Matcher m = PLACEHOLDER.matcher(tpl);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            Object val = v.get(m.group(1));
            String rep = val == null ? "" : String.valueOf(val);
            m.appendReplacement(sb, Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    public static String stripPrefix(String code) {
        if (code == null) {
            return null;
        }
        String c = code.trim();
        if (c.startsWith("IN_APP_")) {
            return c.substring("IN_APP_".length());
        }
        if (c.startsWith("PUSH_")) {
            return c.substring("PUSH_".length());
        }
        if (c.startsWith("SMS_")) {
            return c.substring("SMS_".length());
        }
        return c;
    }

    public static String channelPrefix(int channel) {
        switch (channel) {
            case 1:
                return "IN_APP_";
            case 2:
                return "PUSH_";
            case 3:
                return "SMS_";
            default:
                return "";
        }
    }

    /** 是否为聊天类新消息模板（用于 5 分钟合并同类推送） */
    public static boolean isChatTemplate(String templateCode) {
        if (templateCode == null) {
            return false;
        }
        String base = stripPrefix(templateCode.toUpperCase());
        return base != null && (base.contains("NEW_MESSAGE") || base.contains("CHAT") || base.startsWith("IM_"));
    }

    public static String channelText(int channel) {
        switch (channel) {
            case 1:
                return "站内信";
            case 2:
                return "Push";
            case 3:
                return "短信";
            default:
                return "未知";
        }
    }

    /** 按模板 code / bizType 推导通知类型：1系统 2求职进展 3面试 4聊天 5审核 6支付 7运营 */
    public static int resolveType(String templateCode, String bizType) {
        String s = templateCode == null ? "" : templateCode.toUpperCase();
        String b = bizType == null ? "" : bizType.toUpperCase();
        if (s.contains("INTERVIEW") || b.contains("INTERVIEW")) {
            return 3;
        }
        if (s.contains("APPLICATION") || b.contains("APPLICATION") || b.contains("RESUME_STATUS")) {
            return 2;
        }
        if (s.contains("NEW_MESSAGE") || s.contains("CHAT") || b.contains("MESSAGE") || "IM".equals(b) || b.contains("CONVERSATION")) {
            return 4;
        }
        if (s.contains("AUDIT") || b.contains("AUDIT") || b.contains("VERIFY")) {
            return 5;
        }
        if (s.contains("PAY") || s.contains("ORDER") || s.contains("REFUND") || b.contains("PAY") || b.contains("ORDER") || b.contains("REFUND")) {
            return 6;
        }
        if (s.contains("MARKETING") || s.contains("OPERATION") || s.contains("ACTIVITY") || s.contains("BROADCAST")
                || b.contains("BROADCAST") || b.contains("MARKETING") || b.contains("OPERATION")) {
            return 7;
        }
        return 1;
    }

    public static Map<String, Object> parseJson(String json) {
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

    public static Map<String, Object> parseJsonObject(String json) {
        return parseJson(json);
    }

    public static String toJson(Map<String, Object> map) {
        if (map == null || map.isEmpty()) {
            return "{}";
        }
        try {
            return OM.writeValueAsString(map);
        } catch (Exception e) {
            return "{}";
        }
    }

    public static OffsetDateTime parseTime(String raw) {
        String s = trimToNull(raw);
        if (s == null) {
            return null;
        }
        try {
            return OffsetDateTime.parse(s);
        } catch (DateTimeParseException ignore) {
            // fallthrough
        }
        try {
            return LocalDateTime.parse(s, LOCAL_DT).atZone(ZONE).toOffsetDateTime();
        } catch (DateTimeParseException ignore) {
            // fallthrough
        }
        try {
            return LocalDateTime.parse(s).atZone(ZONE).toOffsetDateTime();
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "scheduleAt 时间格式不合法，应为 yyyy-MM-dd HH:mm:ss");
        }
    }
}
