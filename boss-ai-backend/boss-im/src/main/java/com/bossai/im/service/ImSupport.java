package com.bossai.im.service;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.security.CryptoService;
import com.bossai.im.entity.ConversationEntity;
import com.bossai.im.mapper.LookupMapper;
import com.bossai.im.mapper.row.RecruiterRow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ImSupport {

    public static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.of("Asia/Shanghai"));
    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private static final String[] MSG_TYPE = {"未知", "文本", "图片", "附件简历", "职位卡片", "面试邀请", "联系方式", "系统通知", "表情"};

    private final LookupMapper lookupMapper;
    private final CryptoService cryptoService;

    public static String fmt(OffsetDateTime t) {
        return t == null ? null : DT.format(t);
    }

    public static String msgTypeText(Integer t) {
        return t == null || t < 0 || t >= MSG_TYPE.length ? "未知" : MSG_TYPE[t];
    }

    public static String salaryText(Integer min, Integer max, Integer months) {
        if (min == null || max == null || (min <= 0 && max <= 0)) {
            return "面议";
        }
        int m = months == null || months <= 0 ? 12 : months;
        return fmtK(min) + "-" + fmtK(max) + "·" + m + "薪";
    }

    private static String fmtK(int n) {
        return n >= 1000 ? Math.round(n / 1000.0) + "K" : n + "元";
    }

    public static String preview(int msgType, Map<String, Object> content) {
        Map<String, Object> c = content == null ? new LinkedHashMap<>() : content;
        String p;
        switch (msgType) {
            case 1:
            case 7:
                p = str(c.get("text"));
                if (p == null) {
                    p = "[消息]";
                }
                break;
            case 2:
                p = "[图片]";
                break;
            case 3:
                p = "[附件简历]";
                break;
            case 4:
                p = str(c.get("title")) == null ? "[职位]" : "[职位] " + str(c.get("title"));
                break;
            case 5:
                p = "[面试邀请]";
                break;
            case 6:
                p = "[联系方式交换]";
                break;
            case 8:
                p = "[表情]";
                break;
            default:
                p = "[消息]";
        }
        p = p.replaceAll("\\s+", " ").trim();
        return p.length() > 120 ? p.substring(0, 120) + "…" : p;
    }

    private static String str(Object o) {
        if (o == null) {
            return null;
        }
        String s = String.valueOf(o).trim();
        return s.isEmpty() ? null : s;
    }

    public static String sha256Hex(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("sha256 failed", e);
        }
    }

    public static String maskWechat(String wechat) {
        if (!StringUtils.hasText(wechat)) {
            return null;
        }
        String w = wechat.trim();
        if (w.length() <= 2) {
            return "**";
        }
        if (w.length() <= 4) {
            return w.charAt(0) + "***";
        }
        return w.substring(0, 2) + "****" + w.substring(w.length() - 2);
    }

    public static String maskPhone(String phone) {
        return phone == null ? null : CryptoService.maskPhone(phone.trim());
    }

    public static String activeText(boolean online, OffsetDateTime lastActiveAt) {
        if (online) {
            return "在线";
        }
        if (lastActiveAt == null) {
            return "离线";
        }
        long mins = Duration.between(lastActiveAt, OffsetDateTime.now()).toMinutes();
        if (mins < 5) {
            return "刚刚活跃";
        }
        if (mins < 60) {
            return mins + "分钟前活跃";
        }
        long hours = mins / 60;
        if (hours < 24) {
            return hours + "小时前活跃";
        }
        long days = hours / 24;
        if (days < 30) {
            return days + "天前活跃";
        }
        return "离线";
    }

    public String safeDecrypt(String cipher) {
        if (!StringUtils.hasText(cipher)) {
            return null;
        }
        try {
            return cryptoService.decrypt(cipher);
        } catch (Exception e) {
            return null;
        }
    }

    public String encrypt(String plain) {
        if (!StringUtils.hasText(plain)) {
            return null;
        }
        return cryptoService.encrypt(plain.trim());
    }

    public String cityName(String code) {
        if (!StringUtils.hasText(code)) {
            return null;
        }
        String name = lookupMapper.selectRegionName(code);
        return name != null ? name : code;
    }

    /** 读取 sys_config 整数配置，不存在或非法时用默认值 */
    public int configInt(String key, int defaultVal) {
        String raw = lookupMapper.selectConfig(key);
        if (!StringUtils.hasText(raw)) {
            return defaultVal;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }

    /** 校验当前用户是会话参与者：求职者返回 1，招聘者返回 2，否则抛 25001 */
    public int requireRole(ConversationEntity conv, Long userId) {
        if (conv == null || userId == null) {
            throw new BizException(ErrorCode.CONV_NOT_FOUND);
        }
        if (userId.equals(conv.getUserId())) {
            return 1;
        }
        RecruiterRow r = lookupMapper.selectRecruiterByUserId(userId);
        if (r != null && r.getId().equals(conv.getRecruiterId())) {
            return 2;
        }
        throw new BizException(ErrorCode.CONV_NOT_FOUND);
    }

    /** 会话对端 userId：role=1 的对端是招聘者账号，role=2 的对端是求职者 */
    public Long peerUserId(ConversationEntity conv, int viewerRole) {
        if (viewerRole == 1) {
            RecruiterRow r = lookupMapper.selectRecruiterById(conv.getRecruiterId());
            return r == null ? null : r.getUserId();
        }
        return conv.getUserId();
    }
}
