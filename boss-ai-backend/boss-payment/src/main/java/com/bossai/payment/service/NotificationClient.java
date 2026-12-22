package com.bossai.payment.service;

import com.bossai.common.security.InternalAuthSigner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.client.RestTemplate;

import javax.annotation.PostConstruct;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationClient {

    private final InternalAuthSigner internalAuthSigner;

    @Value("${boss.payment.notification-url:http://127.0.0.1:8088}")
    private String baseUrl;

    @Value("${boss.payment.notify-enabled:true}")
    private boolean enabled;

    private RestTemplate restTemplate;

    @PostConstruct
    public void init() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(factory);
    }

    /** 事务提交后再通知，未开启事务时立即发送；失败仅告警，不阻断业务 */
    public void sendAfterCommit(String templateCode, Long userId, int userRole, List<Integer> channels,
                                Map<String, Object> variables, String bizType, String bizId) {
        if (!enabled || userId == null) {
            return;
        }
        Runnable task = () -> send(templateCode, userId, userRole, channels, variables, bizType, bizId);
        if (TransactionSynchronizationManager.isSynchronizationActive() && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    private void send(String templateCode, Long userId, int userRole, List<Integer> channels,
                      Map<String, Object> variables, String bizType, String bizId) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("templateCode", templateCode);
            body.put("userId", userId);
            body.put("userRole", userRole);
            body.put("variables", variables == null ? new LinkedHashMap<>() : variables);
            body.put("channels", channels);
            body.put("bizType", bizType);
            body.put("bizId", bizId);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            String url = baseUrl + "/internal/v1/notifications/send";
            internalAuthSigner.sign(headers, "POST", url);
            restTemplate.postForEntity(url, new HttpEntity<>(body, headers), Map.class);
        } catch (Exception e) {
            log.warn("payment notification trigger failed, template={}, userId={}, biz={}:{}, err={}",
                    templateCode, userId, bizType, bizId, e.getMessage());
        }
    }
}
