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
 * 短信通道路由：boss.notification.sms.provider 选择主通道（mock|http），
 * fallback-provider 配置备用通道，enabled=false 时整体降级关闭。
 */
@Slf4j
@Primary
@Component
public class SmsSenderRouter implements SmsSender {

    private final MockSmsSender mockSender;
    private final HttpSmsSender httpSender;

    @Value("${boss.notification.sms.provider:mock}")
    private String providerName;
    @Value("${boss.notification.sms.fallback-provider:}")
    private String fallbackName;
    @Value("${boss.notification.sms.enabled:true}")
    private boolean smsEnabled;

    private volatile String lastUsed;

    public SmsSenderRouter(MockSmsSender mockSender, HttpSmsSender httpSender) {
        this.mockSender = mockSender;
        this.httpSender = httpSender;
    }

    private Map<String, SmsSender> registry() {
        Map<String, SmsSender> map = new LinkedHashMap<>();
        map.put("mock", mockSender);
        map.put("http", httpSender);
        return map;
    }

    private String primaryName() {
        return StringUtils.hasText(providerName) ? providerName.trim().toLowerCase(Locale.ROOT) : "mock";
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
        return smsEnabled;
    }

    @Override
    public String send(String phone, String content, String thirdTplId, Map<String, Object> params) {
        if (!smsEnabled) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "短信通道已降级关闭");
        }
        Map<String, SmsSender> map = registry();
        String primary = primaryName();
        SmsSender first = map.get(primary);
        if (first == null) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "未知短信通道: " + primary);
        }
        try {
            String pid = first.send(phone, content, thirdTplId, params);
            lastUsed = primary;
            return pid;
        } catch (Exception primaryErr) {
            String backup = backupName();
            SmsSender second = backup == null ? null : map.get(backup);
            if (second == null) {
                log.warn("[NTC-SMS] 主通道 {} 发送失败: {}", primary, primaryErr.getMessage());
                if (primaryErr instanceof BizException) {
                    throw (BizException) primaryErr;
                }
                throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "短信发送失败");
            }
            log.warn("[NTC-SMS] 主通道 {} 失败({})，切换备用通道 {}", primary, primaryErr.getMessage(), backup);
            try {
                String pid = second.send(phone, content, thirdTplId, params);
                lastUsed = backup;
                return pid;
            } catch (Exception backupErr) {
                lastUsed = backup;
                log.warn("[NTC-SMS] 备用通道 {} 发送失败: {}", backup, backupErr.getMessage());
                if (backupErr instanceof BizException) {
                    throw (BizException) backupErr;
                }
                throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "短信发送失败（主备通道均失败）");
            }
        }
    }

    public Map<String, Object> status() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("provider", primaryName());
        m.put("fallbackProvider", backupName());
        m.put("enabled", smsEnabled);
        m.put("lastProvider", lastProvider());
        List<Map<String, Object>> channels = new ArrayList<>();
        Map<String, Object> mock = new LinkedHashMap<>();
        mock.put("name", "mock");
        mock.put("configured", true);
        channels.add(mock);
        Map<String, Object> http = new LinkedHashMap<>();
        http.put("name", "http");
        http.put("configured", httpSender.configured());
        channels.add(http);
        m.put("channels", channels);
        return m;
    }
}
