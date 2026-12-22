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
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class JobClient {

    private final InternalAuthSigner internalAuthSigner;

    @Value("${boss.payment.job-url:http://127.0.0.1:8083}")
    private String baseUrl;

    @Value("${boss.payment.job-sync-enabled:true}")
    private boolean enabled;

    private RestTemplate restTemplate;

    @PostConstruct
    public void init() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(factory);
    }

    /** 事务提交后再同步职位额度（会员权益终止后自动下线超额在线职位）；未开启事务时立即执行，失败仅告警不阻断 */
    public void offlineExcessAfterCommit(Long userId, int limit, String bizId) {
        if (!enabled || userId == null) {
            return;
        }
        Runnable task = () -> sync(userId, limit, bizId);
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

    @SuppressWarnings("unchecked")
    private void sync(Long userId, int limit, String bizId) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("limit", limit);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            String url = baseUrl + "/internal/v1/recruiters/" + userId + "/offline-excess";
            internalAuthSigner.sign(headers, "POST", url);
            Map<String, Object> resp = restTemplate.postForEntity(
                    url,
                    new HttpEntity<>(body, headers), Map.class).getBody();
            log.info("payment -> job quota sync done, userId={}, limit={}, bizId={}, resp={}", userId, limit, bizId, resp);
        } catch (Exception e) {
            log.warn("payment -> job quota sync failed, userId={}, limit={}, bizId={}, err={}",
                    userId, limit, bizId, e.getMessage());
        }
    }
}
