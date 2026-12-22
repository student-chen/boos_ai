package com.bossai.file.service;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.security.CryptoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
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

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * HTTP 对象存储适配器（对接自建/第三方对象存储网关）。
 * 签名头 X-Storage-Api-Key / X-Storage-Timestamp / X-Storage-Sign，
 * 签名原文: METHOD + "\n" + objectKey + "\n" + timestamp，HMAC-SHA256(hex)。
 */
@Slf4j
@Component
public class HttpStorageAdapter implements StorageAdapter {

    @Value("${boss.file.http-storage.endpoint:}")
    private String endpoint;
    @Value("${boss.file.http-storage.api-key:}")
    private String apiKey;
    @Value("${boss.file.http-storage.sign-secret:}")
    private String signSecret;
    @Value("${boss.file.http-storage.timeout-ms:5000}")
    private long timeoutMs;

    private final RestTemplate restTemplate;

    public HttpStorageAdapter() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(3000);
        f.setReadTimeout(5000);
        RestTemplate rt = new RestTemplate(f);
        rt.setErrorHandler(new ResponseErrorHandler() {
            @Override
            public boolean hasError(ClientHttpResponse response) {
                return false;
            }

            @Override
            public void handleError(ClientHttpResponse response) {
            }
        });
        this.restTemplate = rt;
    }

    @Override
    public String provider() {
        return "http";
    }

    public boolean configured() {
        return StringUtils.hasText(endpoint) && StringUtils.hasText(signSecret);
    }

    @Override
    public void checkKey(String objectKey) {
        StorageAdapter.validateKey(objectKey);
    }

    private String urlOf(String objectKey) {
        String base = endpoint == null ? "" : endpoint.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        StringBuilder sb = new StringBuilder(base);
        for (String seg : objectKey.split("/")) {
            sb.append('/').append(encodeSegment(seg));
        }
        return sb.toString();
    }

    private HttpHeaders signedHeaders(String method, String objectKey) {
        if (!configured()) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "HTTP 对象存储未配置 endpoint/signSecret");
        }
        String ts = String.valueOf(System.currentTimeMillis() / 1000L);
        HttpHeaders headers = new HttpHeaders();
        if (StringUtils.hasText(apiKey)) {
            headers.set("X-Storage-Api-Key", apiKey);
        }
        headers.set("X-Storage-Timestamp", ts);
        headers.set("X-Storage-Sign", CryptoService.hmacSha256Hex(signSecret, method + "\n" + objectKey + "\n" + ts));
        return headers;
    }

    private ResponseEntity<byte[]> exchange(HttpMethod method, String objectKey, HttpHeaders headers, byte[] body) {
        StorageAdapter.validateKey(objectKey);
        try {
            HttpEntity<byte[]> entity = new HttpEntity<>(body, headers);
            return restTemplate.exchange(urlOf(objectKey), method, entity, byte[].class);
        } catch (Exception e) {
            log.warn("[FILE-STORAGE-HTTP] 调用异常 method={} key={} err={}", method, objectKey, e.getMessage());
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "对象存储调用异常");
        }
    }

    @Override
    public void put(String objectKey, byte[] data) {
        HttpHeaders headers = signedHeaders("PUT", objectKey);
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        ResponseEntity<byte[]> resp = exchange(HttpMethod.PUT, objectKey, headers, data == null ? new byte[0] : data);
        if (!resp.getStatusCode().is2xxSuccessful()) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "对象存储上传失败: HTTP " + resp.getStatusCodeValue());
        }
    }

    @Override
    public boolean exists(String objectKey) {
        ResponseEntity<byte[]> resp = exchange(HttpMethod.HEAD, objectKey, signedHeaders("HEAD", objectKey), null);
        int code = resp.getStatusCodeValue();
        if (code >= 200 && code < 300) {
            return true;
        }
        if (code == 404 || code == 403) {
            return false;
        }
        throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "对象存储查询失败: HTTP " + code);
    }

    @Override
    public long size(String objectKey) {
        ResponseEntity<byte[]> resp = exchange(HttpMethod.HEAD, objectKey, signedHeaders("HEAD", objectKey), null);
        if (!resp.getStatusCode().is2xxSuccessful()) {
            return -1L;
        }
        long len = resp.getHeaders().getContentLength();
        if (len >= 0) {
            return len;
        }
        ResponseEntity<byte[]> full = exchange(HttpMethod.GET, objectKey, signedHeaders("GET", objectKey), null);
        if (full.getStatusCode().is2xxSuccessful() && full.getBody() != null) {
            return full.getBody().length;
        }
        return -1L;
    }

    @Override
    public byte[] readHead(String objectKey, int max) {
        HttpHeaders headers = signedHeaders("GET", objectKey);
        headers.set("Range", "bytes=0-" + Math.max(0, max - 1));
        ResponseEntity<byte[]> resp = exchange(HttpMethod.GET, objectKey, headers, null);
        if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) {
            return null;
        }
        byte[] body = resp.getBody();
        if (body.length <= max) {
            return body;
        }
        byte[] out = new byte[max];
        System.arraycopy(body, 0, out, 0, max);
        return out;
    }

    @Override
    public Resource load(String objectKey) {
        ResponseEntity<byte[]> resp = exchange(HttpMethod.GET, objectKey, signedHeaders("GET", objectKey), null);
        int code = resp.getStatusCodeValue();
        if (code == 404) {
            throw new BizException(ErrorCode.FILE_NOT_FOUND);
        }
        if (!resp.getStatusCode().is2xxSuccessful()) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "对象存储读取失败: HTTP " + code);
        }
        byte[] body = resp.getBody() == null ? new byte[0] : resp.getBody();
        return new ByteArrayResource(body);
    }

    @Override
    public void delete(String objectKey) {
        try {
            HttpHeaders headers = signedHeaders("DELETE", objectKey);
            ResponseEntity<byte[]> resp = exchange(HttpMethod.DELETE, objectKey, headers, null);
            if (!resp.getStatusCode().is2xxSuccessful() && resp.getStatusCodeValue() != 404) {
                log.warn("[FILE-STORAGE-HTTP] 删除失败 key={} status={}", objectKey, resp.getStatusCodeValue());
            }
        } catch (Exception e) {
            log.warn("[FILE-STORAGE-HTTP] 删除异常 key={} err={}", objectKey, e.getMessage());
        }
    }

    private static String encodeSegment(String seg) {
        try {
            return URLEncoder.encode(seg, StandardCharsets.UTF_8.name()).replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return seg;
        }
    }
}
