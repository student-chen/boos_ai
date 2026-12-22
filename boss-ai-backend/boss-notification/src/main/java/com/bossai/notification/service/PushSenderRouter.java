package com.bossai.notification.service;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Push 通道路由：boss.notification.push.provider 选择主通道（mock|unipush），
 * 未配置时兼容旧开关 push-mock；fallback-provider 配置备用通道，enabled=false 时降级为站内信。
 */
@Slf4j
@Primary
@Component
public class PushSenderRouter implements PushSender {

    private final MockPushSender mockSender;
    private final UniPushSender uniPushSender;

    @Value("${boss.notification.push.provider:}")
    private String providerName;
    @Value("${boss.notification.push.fallback-provider:}")
    private String fallbackName;
    @Value("${boss.notification.push.enabled:true}")
    private boolean pushEnabled;
    @Value("${boss.notification.push-mock:true}")
    private boolean legacyPushMock;

    private volatile String lastUsed;

    public PushSenderRouter(MockPushSender mockSender, UniPushSender uniPushSender) {
        this.mockSender = mockSender;
        this.uniPushSender = uniPushSender;
    }

    private Map<String, PushSender> registry() {
        Map<String, PushSender> map = new LinkedHashMap<>();
        map.put("mock", mockSender);
        map.put("unipush", uniPushSender);
        return map;
    }

    private String primaryName() {
        if (StringUtils.hasText(providerName)) {
            return providerName.trim().toLowerCase(Locale.ROOT);
        }
        return legacyPushMock ? "mock" : "unipush";
    }

    private String backupName() {
        if (!StringUtils.hasText(fallbackName)) {
            return null;
        }
        String n = fallbackName.trim().toLowerCase(Locale.ROOT);
        return n.equals(primaryName()) ? null : n;
    }

    @Override
    public String provider() {
        return primaryName();
    }

    @Override
    public String lastProvider() {
        String used = lastUsed;
        return used == null ? primaryName() : used;
    }

    @Override
    public boolean enabled() {
        return pushEnabled;
    }

    @Override
    public String send(Long userId, String cid, String title, String content, Map<String, Object> payload) {
        if (!pushEnabled) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "Push 通道已降级关闭");
        }
        Map<String, PushSender> map = registry();
        String primary = primaryName();
        PushSender first = map.get(primary);
        if (first == null) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "未知 Push 通道: " + primary);
        }
        try {
            String pid = first.send(userId, cid, title, content, payload);
            lastUsed = primary;
            return pid;
        } catch (Exception primaryErr) {
            String backup = backupName();
            PushSender second = backup == null ? null : map.get(backup);
            if (second == null) {
                log.warn("[NTC-PUSH] 主通道 {} 推送失败 cid={}: {}", primary, cid, primaryErr.getMessage());
                if (primaryErr instanceof BizException) {
                    throw (BizException) primaryErr;
                }
                throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "Push 推送失败");
            }
            log.warn("[NTC-PUSH] 主通道 {} 失败({})，切换备用通道 {}", primary, primaryErr.getMessage(), backup);
            try {
                String pid = second.send(userId, cid, title, content, payload);
                lastUsed = backup;
                return pid;
            } catch (Exception backupErr) {
                lastUsed = backup;
                log.warn("[NTC-PUSH] 备用通道 {} 推送失败 cid={}: {}", backup, cid, backupErr.getMessage());
                if (backupErr instanceof BizException) {
                    throw (BizException) backupErr;
                }
                throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "Push 推送失败（主备通道均失败）");
            }
        }
    }

    public Map<String, Object> status() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("provider", primaryName());
        m.put("fallbackProvider", backupName());
        m.put("enabled", pushEnabled);
        m.put("lastProvider", lastProvider());
        List<Map<String, Object>> channels = new ArrayList<>();
        Map<String, Object> mock = new LinkedHashMap<>();
        mock.put("name", "mock");
        mock.put("configured", true);
        channels.add(mock);
        Map<String, Object> unipush = new LinkedHashMap<>();
        unipush.put("name", "unipush");
        unipush.put("configured", uniPushSender.configured());
        channels.add(unipush);
        m.put("channels", channels);
        return m;
    }
}
