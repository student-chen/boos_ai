package com.bossai.admin.support;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.security.InternalAuthSigner;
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
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResponseErrorHandler;
import org.springframework.web.client.RestTemplate;

import javax.annotation.PostConstruct;
import java.util.LinkedHashMap;
import java.util.Map;

/** 调用其他服务（auth 公开接口 / payment、notification、im 内部接口） */
@Slf4j
@Component
public class RemoteClient {

    @Value("${boss.admin.auth-url:http://127.0.0.1:8081}")
    private String authUrl;
    @Value("${boss.admin.payment-url:http://127.0.0.1:8089}")
    private String paymentUrl;
    @Value("${boss.admin.notification-url:http://127.0.0.1:8088}")
    private String notificationUrl;
    @Value("${boss.admin.im-url:http://127.0.0.1:8087}")
    private String imUrl;
    @Value("${boss.admin.job-url:http://127.0.0.1:8083}")
    private String jobUrl;
    @Value("${boss.admin.application-url:http://127.0.0.1:8086}")
    private String applicationUrl;

    private RestTemplate rest;
    private final InternalAuthSigner internalAuthSigner;

    public RemoteClient(InternalAuthSigner internalAuthSigner) {
        this.internalAuthSigner = internalAuthSigner;
    }

    @PostConstruct
    public void init() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(1500);
        f.setReadTimeout(8000);
        rest = new RestTemplate(f);
        rest.setErrorHandler(new ResponseErrorHandler() {
            @Override
            public boolean hasError(ClientHttpResponse response) {
                return false;
            }

            @Override
            public void handleError(ClientHttpResponse response) {
            }
        });
    }

    public Map<String, Object> authPost(String path, Object body) {
        return callRaw(HttpMethod.POST, authUrl + path, body);
    }

    public Map<String, Object> authGet(String path) {
        return callRaw(HttpMethod.GET, authUrl + path, null);
    }

    public Object paymentPost(String path, Object body) {
        return dataOf(post(paymentUrl + path, body));
    }

    public Object notificationPost(String path, Object body) {
        return dataOf(post(notificationUrl + path, body));
    }

    public Object imPost(String path, Object body) {
        return dataOf(post(imUrl + path, body));
    }

    public Object jobPost(String path, Object body) {
        return dataOf(post(jobUrl + path, body));
    }

    public Object applicationPost(String path, Object body) {
        return dataOf(post(applicationUrl + path, body));
    }

    public Object imGet(String path) {
        return dataOf(get(imUrl + path));
    }

    /** 发送站内信通知，失败仅记录日志不影响主流程 */
    public void notifyUser(Long userId, int userRole, String templateCode, Map<String, Object> variables, String bizType, String bizId) {
        if (userId == null) {
            return;
        }
        try {
            Map<String, Object> req = new LinkedHashMap<>();
            req.put("templateCode", templateCode);
            req.put("userId", userId);
            req.put("userRole", userRole);
            req.put("variables", variables == null ? new LinkedHashMap<>() : variables);
            req.put("channels", java.util.Collections.singletonList(1));
            req.put("bizType", bizType);
            req.put("bizId", String.valueOf(bizId));
            notificationPost("/internal/v1/notifications/send", req);
        } catch (Exception e) {
            log.warn("notify user {} failed: {}", userId, e.getMessage());
        }
    }

    public Map<String, Object> post(String url, Object body) {
        Map<String, Object> resp = callRaw(HttpMethod.POST, url, body);
        return unwrap(resp);
    }

    public Map<String, Object> get(String url) {
        Map<String, Object> resp = callRaw(HttpMethod.GET, url, null);
        return unwrap(resp);
    }

    @SuppressWarnings("unchecked")
    private Object dataOf(Map<String, Object> result) {
        return result == null ? null : result.get("data");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> unwrap(Map<String, Object> resp) {
        if (resp == null) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "依赖服务暂不可用，请稍后重试");
        }
        Object codeObj = resp.get("code");
        int code = codeObj instanceof Number ? ((Number) codeObj).intValue() : -1;
        if (code != 0 && code != 200) {
            String msg = resp.get("message") == null ? "依赖服务处理失败" : String.valueOf(resp.get("message"));
            throw remoteError(code, msg);
        }
        return resp;
    }

    private BizException remoteError(int code, String msg) {
        switch (code) {
            case 26002: return new BizException(ErrorCode.PACKAGE_NOT_FOUND, msg);
            case 26003: return new BizException(ErrorCode.ORDER_STATUS_INVALID, msg);
            case 26006: return new BizException(ErrorCode.REFUND_AMOUNT_EXCEEDED, msg);
            case 26001: return new BizException(ErrorCode.INSUFFICIENT_BALANCE, msg);
            case 10501: return new BizException(ErrorCode.SERVICE_UNAVAILABLE, msg);
            case 10401: return new BizException(ErrorCode.UNAUTHORIZED, msg);
            case 10403: return new BizException(ErrorCode.FORBIDDEN, msg);
            case 10001: return new BizException(ErrorCode.BAD_REQUEST, msg);
            case 28002: return new BizException(ErrorCode.NTC_BROADCAST_TOO_LARGE, msg);
            default: return new BizException(ErrorCode.BAD_REQUEST, msg);
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> callRaw(HttpMethod method, String url, Object body) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            internalAuthSigner.sign(headers, method.name(), url);
            HttpEntity<Object> entity = new HttpEntity<>(body, headers);
            ResponseEntity<Map> resp = rest.exchange(url, method, entity, Map.class);
            Object b = resp.getBody();
            return b instanceof Map ? (Map<String, Object>) b : null;
        } catch (Exception e) {
            log.warn("remote call {} {} failed: {}", method, url, e.getMessage());
            return null;
        }
    }
}
