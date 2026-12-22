package com.bossai.common.security;

import com.bossai.common.cache.CacheStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 校验 /internal/** 服务间接口签名（时间戳防过期 + nonce 防重放 + HMAC 防篡改）。
 * 可通过 boss.internal.auth-enabled=false 临时关闭（仅限本地排障）。
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class InternalAuthFilter extends OncePerRequestFilter {

    private final CacheStore cacheStore;
    private final String secret;
    private final boolean enabled;
    private final long skewSeconds;

    public InternalAuthFilter(CacheStore cacheStore,
                              @Value("${boss.internal.secret:bossai-dev-internal-secret-please-change-32bytes}") String secret,
                              @Value("${boss.internal.auth-enabled:true}") boolean enabled,
                              @Value("${boss.internal.skew-seconds:300}") long skewSeconds) {
        this.cacheStore = cacheStore;
        this.secret = secret;
        this.enabled = enabled;
        this.skewSeconds = skewSeconds <= 0 ? 300L : skewSeconds;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!enabled) {
            return true;
        }
        String uri = request.getRequestURI();
        return uri == null || !uri.startsWith("/internal/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = request.getHeader(InternalAuthSigner.HEADER_TOKEN);
        if (!StringUtils.hasText(token)) {
            reject(response, "缺少内部接口签名");
            return;
        }
        String[] parts = token.trim().split("\\.");
        if (parts.length != 3) {
            reject(response, "内部接口签名格式错误");
            return;
        }
        String ts = parts[0];
        String nonce = parts[1];
        String sign = parts[2];
        if (!ts.matches("\\d{10,16}") || !nonce.matches("[A-Za-z0-9_-]{8,64}") || !sign.matches("[0-9a-fA-F]{64}")) {
            reject(response, "内部接口签名格式错误");
            return;
        }
        long now = System.currentTimeMillis();
        long t;
        try {
            t = Long.parseLong(ts);
        } catch (NumberFormatException e) {
            reject(response, "内部接口签名格式错误");
            return;
        }
        if (Math.abs(now - t) > skewSeconds * 1000L) {
            reject(response, "内部接口签名已过期");
            return;
        }
        String path = request.getRequestURI();
        if (StringUtils.hasText(request.getQueryString())) {
            path = path + "?" + request.getQueryString();
        }
        String expected = InternalAuthSigner.hmacHex(secret,
                InternalAuthSigner.canonical(request.getMethod(), path, ts, nonce));
        if (!MessageDigest.isEqual(expected.toLowerCase().getBytes(StandardCharsets.UTF_8),
                sign.toLowerCase().getBytes(StandardCharsets.UTF_8))) {
            reject(response, "内部接口签名无效");
            return;
        }
        try {
            long seen = cacheStore.increment("boss:internal:nonce:" + nonce, skewSeconds * 2);
            if (seen > 1L) {
                reject(response, "内部接口请求重复（nonce 已使用）");
                return;
            }
        } catch (Exception e) {
            log.warn("[INTERNAL-AUTH] nonce check failed: {}", e.getMessage());
            reject(response, "内部接口签名校验失败");
            return;
        }
        chain.doFilter(request, response);
    }

    private void reject(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":10401,\"message\":\"" + message + "\",\"data\":null}");
    }
}
