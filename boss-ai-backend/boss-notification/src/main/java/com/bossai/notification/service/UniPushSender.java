package com.bossai.notification.service;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 个推 UniPush 2.0 单推实现，由 PushSenderRouter 选用，按需配置 appId/appKey/masterSecret。
 * 通过 cid 下发通知栏消息，离线时由厂商通道兜底。
 */
@Slf4j
@Component
public class UniPushSender implements PushSender {

    @Value("${boss.notification.unipush.base-url:https://restapi.getui.com}")
    private String baseUrl;
    @Value("${boss.notification.unipush.app-id:}")
    private String appId;
    @Value("${boss.notification.unipush.app-key:}")
    private String appKey;
    @Value("${boss.notification.unipush.master-secret:}")
    private String masterSecret;

    private final RestTemplate restTemplate;
    private volatile String token;
    private volatile long tokenExpireAt;

    public UniPushSender() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(3000);
        f.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(f);
    }

    @Override
    public String provider() {
        return "unipush";
    }

    public boolean configured() {
        return StringUtils.hasText(appId) && StringUtils.hasText(appKey) && StringUtils.hasText(masterSecret);
    }

    @Override
    public String send(Long userId, String cid, String title, String content, Map<String, Object> payload) {
        if (!configured()) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "UniPush 未配置 appId/appKey/masterSecret");
        }
        String tk = ensureToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("token", tk);
        Map<String, Object> notification = new LinkedHashMap<>();
        notification.put("title", title == null ? "" : title);
        notification.put("content", content == null ? "" : content);
        notification.put("click_type", "startapp");
        Map<String, Object> pushMessage = new LinkedHashMap<>();
        pushMessage.put("notification", notification);
        Map<String, Object> audience = new LinkedHashMap<>();
        audience.put("cid", Collections.singletonList(cid));
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("ttl", 3600000L);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("request_id", UUID.randomUUID().toString().replace("-", ""));
        body.put("audience", audience);
        body.put("push_message", pushMessage);
        body.put("settings", settings);
        JsonNode resp = post("/v2/" + appId + "/push/single/cid", headers, body);
        if (resp.path("code").asInt(-1) != 0) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "UniPush 推送失败: " + resp.path("msg").asText());
        }
        String taskId = resp.path("data").path("taskid").asText(null);
        if (taskId == null) {
            taskId = resp.path("data").path("$taskid").asText(null);
        }
        return taskId == null ? "unipush-ok" : taskId;
    }

    private String ensureToken() {
        long now = System.currentTimeMillis();
        String tk = token;
        if (tk != null && now < tokenExpireAt - 60000L) {
            return tk;
        }
        synchronized (this) {
            if (token != null && System.currentTimeMillis() < tokenExpireAt - 60000L) {
                return token;
            }
            String ts = String.valueOf(System.currentTimeMillis());
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("sign", sha256(appKey + ts + masterSecret));
            body.put("timestamp", ts);
            body.put("appkey", appKey);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            JsonNode resp = post("/v2/" + appId + "/auth", headers, body);
            if (resp.path("code").asInt(-1) != 0) {
                throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "UniPush 鉴权失败: " + resp.path("msg").asText());
            }
            token = resp.path("data").path("token").asText(null);
            long expire = resp.path("data").path("expire_time").asLong(System.currentTimeMillis() + 86400000L);
            tokenExpireAt = expire;
            if (!StringUtils.hasText(token)) {
                throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "UniPush 鉴权未返回 token");
            }
            return token;
        }
    }

    private JsonNode post(String path, HttpHeaders headers, Map<String, Object> body) {
        try {
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
            String raw = restTemplate.postForObject(baseUrl + path, entity, String.class);
            return NtcSupport.OM.readTree(raw == null ? "{}" : raw);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.warn("[NTC-PUSH] UniPush 调用异常 path={} err={}", path, e.getMessage());
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "UniPush 调用异常");
        }
    }

    private static String sha256(String raw) {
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
}
