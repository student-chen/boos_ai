package com.bossai.notification.service;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.security.CryptoService;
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

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * HTTP 短信网关适配器：POST JSON，签名头 X-Sms-Api-Key / X-Sms-Timestamp / X-Sms-Sign。
 * 签名原文: phone + "\n" + content + "\n" + timestamp，HMAC-SHA256(hex)。
 */
@Slf4j
@Component
public class HttpSmsSender implements SmsSender {

    @Value("${boss.notification.sms.http.url:}")
    private String url;
    @Value("${boss.notification.sms.http.api-key:}")
    private String apiKey;
    @Value("${boss.notification.sms.http.sign-secret:}")
    private String signSecret;
    @Value("${boss.notification.sms.http.template-id:}")
    private String defaultTemplateId;

    private final RestTemplate restTemplate;

    public HttpSmsSender() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(3000);
        f.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(f);
    }

    @Override
    public String provider() {
        return "http";
    }

    public boolean configured() {
        return StringUtils.hasText(url) && StringUtils.hasText(signSecret);
    }

    @Override
    public String send(String phone, String content, String thirdTplId, Map<String, Object> params) {
        if (!configured()) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "HTTP 短信通道未配置 url/signSecret");
        }
        String ts = String.valueOf(System.currentTimeMillis() / 1000L);
        String canonical = phone + "\n" + (content == null ? "" : content) + "\n" + ts;
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (StringUtils.hasText(apiKey)) {
            headers.set("X-Sms-Api-Key", apiKey);
        }
        headers.set("X-Sms-Timestamp", ts);
        headers.set("X-Sms-Sign", CryptoService.hmacSha256Hex(signSecret, canonical));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("phone", phone);
        body.put("content", content == null ? "" : content);
        body.put("templateId", StringUtils.hasText(thirdTplId) ? thirdTplId : defaultTemplateId);
        body.put("params", params == null ? new LinkedHashMap<>() : params);
        body.put("timestamp", ts);
        JsonNode resp;
        try {
            String raw = restTemplate.postForObject(url, new HttpEntity<>(body, headers), String.class);
            resp = NtcSupport.OM.readTree(raw == null ? "{}" : raw);
        } catch (Exception e) {
            log.warn("[NTC-SMS] HTTP 短信网关调用异常 url={} err={}", url, e.getMessage());
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "短信网关调用异常");
        }
        boolean ok = resp.path("code").asInt(-1) == 0 || resp.path("code").asInt(-1) == 200
                || resp.path("errcode").asInt(-1) == 0 || resp.path("success").asBoolean(false);
        if (!ok) {
            String msg = resp.path("msg").asText(resp.path("message").asText("unknown"));
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "短信网关返回失败: " + msg);
        }
        String msgId = resp.path("msgId").asText(null);
        if (!StringUtils.hasText(msgId)) {
            msgId = resp.path("data").path("msgId").asText(null);
        }
        if (!StringUtils.hasText(msgId) && resp.path("data").isTextual()) {
            msgId = resp.path("data").asText();
        }
        return StringUtils.hasText(msgId) ? msgId : "HTTP-SMS-" + ts;
    }
}
