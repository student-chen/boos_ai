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
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class ApplicationClient {

    private final InternalAuthSigner internalAuthSigner;

    @Value("${boss.im.application-url:http://127.0.0.1:8086}")
    private String baseUrl;

    private RestTemplate restTemplate;

    @PostConstruct
    public void init() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(2000);
        this.restTemplate = new RestTemplate(factory);
    }

    /** 会话创建时确保求职进展存在（失败仅告警，不阻断沟通） */
    public void ensureApplication(Long jobId, Long userId, Long recruiterId, Long companyId, Integer source) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("jobId", jobId);
            body.put("userId", userId);
            body.put("recruiterId", recruiterId);
            body.put("companyId", companyId);
            body.put("source", source == null ? 3 : source);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            String url = baseUrl + "/internal/v1/applications/ensure";
            internalAuthSigner.sign(headers, "POST", url);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
            restTemplate.postForEntity(url, entity, Map.class);
        } catch (Exception e) {
            log.warn("ensure application failed, jobId={}, userId={}, err={}", jobId, userId, e.getMessage());
        }
    }
}
