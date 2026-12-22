package com.bossai.im.service;

import com.bossai.common.security.InternalAuthSigner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import javax.annotation.PostConstruct;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationClient {

    private final InternalAuthSigner internalAuthSigner;

    @Value("${boss.im.notification-url:http://127.0.0.1:8088}")
    private String baseUrl;

    private RestTemplate restTemplate;

    @PostConstruct
    public void init() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(factory);
    }

    /** 离线消息 Push（仅渠道 2；同类消息 5 分钟合并由通知服务处理） */
    public void pushNewMessage(Long userId, int userRole, String senderName, String preview, Long msgId) {
        if (userId == null) {
            return;
        }
        try {
            Map<String, Object> vars = new LinkedHashMap<>();
            vars.put("senderName", senderName);
            vars.put("preview", preview == null ? "" : preview);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("templateCode", "PUSH_NEW_MESSAGE");
            body.put("userId", userId);
            body.put("userRole", userRole);
            body.put("channels", Collections.singletonList(2));
            body.put("variables", vars);
            body.put("bizType", "message");
            body.put("bizId", String.valueOf(msgId));
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            String url = baseUrl + "/internal/v1/notifications/send";
            internalAuthSigner.sign(headers, "POST", url);
            restTemplate.postForEntity(url, new HttpEntity<>(body, headers), Map.class);
        } catch (Exception e) {
            log.warn("offline push trigger failed, userId={}, msgId={}, err={}", userId, msgId, e.getMessage());
        }
    }
}
