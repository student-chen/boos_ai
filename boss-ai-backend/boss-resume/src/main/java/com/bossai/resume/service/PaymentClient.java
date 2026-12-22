package com.bossai.resume.service;

import com.bossai.common.exception.ErrorCode;
import com.bossai.common.security.InternalAuthSigner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResponseErrorHandler;
import org.springframework.web.client.RestTemplate;

import javax.annotation.PostConstruct;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentClient {

    private final InternalAuthSigner internalAuthSigner;

    @Value("${boss.resume.payment-url:http://127.0.0.1:8089}")
    private String baseUrl;

    private RestTemplate restTemplate;

    @PostConstruct
    public void init() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(factory);
        this.restTemplate.setErrorHandler(new ResponseErrorHandler() {
            @Override
            public boolean hasError(ClientHttpResponse response) {
                return false;
            }

            @Override
            public void handleError(ClientHttpResponse response) {
            }
        });
    }

    public static class DeductResult {
        public boolean available;
        public boolean success;
        public boolean insufficient;
        public Map<String, Object> data;
        public String message;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> call(HttpMethod method, String path, Object body) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            internalAuthSigner.sign(headers, method.name(), baseUrl + path);
            ResponseEntity<Map> resp = restTemplate.exchange(baseUrl + path, method, new HttpEntity<>(body, headers), Map.class);
            return resp == null ? null : resp.getBody();
        } catch (Exception e) {
            log.warn("payment internal call failed, {} {}, err={}", method, path, e.getMessage());
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> resolveBenefits(Long userId, int userRole) {
        if (userId == null) {
            return null;
        }
        Map<String, Object> resp = call(HttpMethod.GET,
                "/internal/v1/benefits/resolve?userId=" + userId + "&userRole=" + userRole, null);
        if (resp == null) {
            return null;
        }
        Object code = resp.get("code");
        if (!isOk(code)) {
            return null;
        }
        Object data = resp.get("data");
        return data instanceof Map ? (Map<String, Object>) data : null;
    }

    public int benefitInt(Long userId, int userRole, String key, int fallback) {
        Map<String, Object> benefits = resolveBenefits(userId, userRole);
        if (benefits == null) {
            return fallback;
        }
        Object v = benefits.get(key);
        return v instanceof Number ? ((Number) v).intValue() : fallback;
    }

    public Boolean benefitBool(Long userId, int userRole, String key) {
        Map<String, Object> benefits = resolveBenefits(userId, userRole);
        if (benefits == null) {
            return null;
        }
        Object v = benefits.get(key);
        if (v instanceof Boolean) {
            return (Boolean) v;
        }
        if (v instanceof String) {
            return Boolean.parseBoolean((String) v);
        }
        return null;
    }

    public DeductResult deduct(Long userId, int userRole, int assetType, int amount,
                               String bizType, String bizId, String remark) {
        DeductResult out = new DeductResult();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userId", userId);
        body.put("userRole", userRole);
        body.put("assetType", assetType);
        body.put("amount", amount);
        body.put("bizType", bizType);
        body.put("bizId", bizId);
        body.put("remark", remark);
        Map<String, Object> resp = call(HttpMethod.POST, "/internal/v1/assets/deduct", body);
        if (resp == null) {
            return out;
        }
        out.available = true;
        Object codeObj = resp.get("code");
        int code = codeObj instanceof Number ? ((Number) codeObj).intValue() : -1;
        out.message = resp.get("message") == null ? null : String.valueOf(resp.get("message"));
        if (isOk(codeObj)) {
            out.success = true;
            Object data = resp.get("data");
            out.data = data instanceof Map ? castMap(data) : new LinkedHashMap<>();
        } else if (code == ErrorCode.INSUFFICIENT_BALANCE.getCode()) {
            out.insufficient = true;
        } else {
            log.warn("payment deduct rejected, code={}, msg={}", code, out.message);
        }
        return out;
    }

    private static boolean isOk(Object code) {
        if (!(code instanceof Number)) {
            return false;
        }
        int c = ((Number) code).intValue();
        return c == 0 || c == 200;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Object data) {
        return (Map<String, Object>) data;
    }
}
