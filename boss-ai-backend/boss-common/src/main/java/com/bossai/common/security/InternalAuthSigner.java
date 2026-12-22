package com.bossai.common.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

/**
 * 服务间 /internal/** 接口签名：X-Internal-Token = timestamp.nonce.hmacHex。
 * 签名串：METHOD\npath[?query]\ntimestamp\nnonce，密钥由 boss.internal.secret 提供（生产通过环境变量/Secret 注入）。
 */
@Component
public class InternalAuthSigner {

    public static final String HEADER_TOKEN = "X-Internal-Token";
    public static final String HEADER_TIMESTAMP = "X-Internal-Timestamp";

    private final String secret;
    private final boolean enabled;

    public InternalAuthSigner(@Value("${boss.internal.secret:bossai-dev-internal-secret-please-change-32bytes}") String secret,
                              @Value("${boss.internal.auth-enabled:true}") boolean enabled) {
        this.secret = secret;
        this.enabled = enabled;
    }

    public void sign(HttpHeaders headers, String method, String urlOrPath) {
        if (!enabled || headers == null || urlOrPath == null) {
            return;
        }
        String path = extractPath(urlOrPath);
        if (path == null || !path.startsWith("/internal/")) {
            return;
        }
        String ts = String.valueOf(System.currentTimeMillis());
        String nonce = UUID.randomUUID().toString().replace("-", "");
        String sign = hmacHex(secret, canonical(method == null ? "GET" : method.toUpperCase(), path, ts, nonce));
        headers.set(HEADER_TOKEN, ts + "." + nonce + "." + sign);
        headers.set(HEADER_TIMESTAMP, ts);
    }

    public void sign(HttpHeaders headers, String method, URI uri) {
        if (uri == null) {
            return;
        }
        String path = uri.getRawPath();
        if (uri.getRawQuery() != null && !uri.getRawQuery().isEmpty()) {
            path = path + "?" + uri.getRawQuery();
        }
        if (path != null && path.startsWith("/internal/") && enabled && headers != null) {
            String ts = String.valueOf(System.currentTimeMillis());
            String nonce = UUID.randomUUID().toString().replace("-", "");
            String sign = hmacHex(secret, canonical(method == null ? "GET" : method.toUpperCase(), path, ts, nonce));
            headers.set(HEADER_TOKEN, ts + "." + nonce + "." + sign);
            headers.set(HEADER_TIMESTAMP, ts);
        }
    }

    public static String extractPath(String urlOrPath) {
        if (urlOrPath == null) {
            return null;
        }
        String s = urlOrPath;
        if (s.startsWith("http://") || s.startsWith("https://")) {
            try {
                URI uri = URI.create(s);
                String p = uri.getRawPath();
                if (uri.getRawQuery() != null && !uri.getRawQuery().isEmpty()) {
                    p = p + "?" + uri.getRawQuery();
                }
                return p;
            } catch (Exception e) {
                int scheme = s.indexOf("://");
                int slash = s.indexOf('/', scheme + 3);
                return slash < 0 ? "/" : s.substring(slash);
            }
        }
        return s;
    }

    public static String canonical(String method, String path, String timestamp, String nonce) {
        return method.toUpperCase() + "\n" + path + "\n" + timestamp + "\n" + nonce;
    }

    public static String hmacHex(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            byte[] key = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] bytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("internal sign failed", e);
        }
    }
}
