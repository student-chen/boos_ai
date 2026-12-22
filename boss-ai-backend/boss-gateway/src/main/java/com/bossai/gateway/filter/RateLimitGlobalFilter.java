package com.bossai.gateway.filter;

import com.bossai.common.result.Result;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 网关限流（固定窗口，单机内存；生产可替换为 Redis 令牌桶）：
 * 登录 5/分钟/IP、短信 10/分钟/IP + 100/日/IP、搜索 60/分钟/IP + 20/分钟/用户、
 * 职位详情 120/分钟/IP、上传 20/分钟/用户（匿名按 IP）。
 */
@Slf4j
@Component
public class RateLimitGlobalFilter implements GlobalFilter, Ordered {

    private static final ObjectMapper OM = new ObjectMapper();
    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    private static final class Rule {
        final String id;
        final String method;
        final List<String> patterns;
        final String dimension;
        final int limit;
        final int windowSeconds;

        Rule(String id, String method, String dimension, int limit, int windowSeconds, String... patterns) {
            this.id = id;
            this.method = method;
            this.dimension = dimension;
            this.limit = limit;
            this.windowSeconds = windowSeconds;
            this.patterns = new ArrayList<>();
            for (String p : patterns) {
                this.patterns.add(p);
            }
        }
    }

    private final List<Rule> rules = new ArrayList<>();

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private volatile long lastCleanup = System.currentTimeMillis();

    @Value("${boss.gateway.rate-limit.enabled:true}")
    private boolean enabled;

    @Value("${boss.gateway.rate-limit.trust-proxy:false}")
    private boolean trustProxy;

    public RateLimitGlobalFilter() {
        // 登录：账号/IP 5 次/分钟（连续失败 5 次锁 15 分钟由 auth 服务持久化实现，此处按 IP 防刷）
        rules.add(new Rule("login-ip", "POST", "ip", 5, 60,
                "/api/auth/v1/login", "/api/auth/v1/login/**", "/api/admin/v1/auth/login"));
        // 短信验证码：手机号 60s 1 次、10 次/日由 auth 服务按手机号实现；网关按 IP 兜底
        rules.add(new Rule("sms-ip-min", "POST", "ip", 10, 60, "/api/auth/v1/sms/send"));
        rules.add(new Rule("sms-ip-day", "POST", "ip", 100, 86400, "/api/auth/v1/sms/send"));
        // 搜索/推荐：IP 60 次/分钟；登录用户 20 次/分钟，匿名 10 次/分钟
        rules.add(new Rule("search-ip", "GET", "ip", 60, 60, "/api/search/v1/**"));
        rules.add(new Rule("search-user", "GET", "user", 20, 60, "/api/search/v1/**"));
        rules.add(new Rule("search-anon", "GET", "ip", 10, 60, "/api/search/v1/**"));
        // 职位详情
        rules.add(new Rule("job-detail-ip", "GET", "ip", 120, 60, "/api/job/v1/jobs/*"));
        // 文件上传
        rules.add(new Rule("upload-user", "POST", "user", 20, 60,
                "/api/file/v1/upload", "/api/file/v1/presign/upload", "/api/file/v1/presign/confirm", "/api/file/v1/presign/put"));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!enabled) {
            return chain.filter(exchange);
        }
        ServerHttpRequest request = exchange.getRequest();
        String method = request.getMethodValue();
        String path = request.getURI().getPath();
        String ip = resolveIp(request);
        String userId = request.getHeaders().getFirst("X-User-Id");

        long now = System.currentTimeMillis();
        cleanupIfNeeded(now);

        for (Rule rule : rules) {
            if (rule.method != null && !rule.method.equalsIgnoreCase(method)) {
                continue;
            }
            if (!matches(rule, path)) {
                continue;
            }
            boolean hasUser = userId != null && !userId.isEmpty();
            if ("search-user".equals(rule.id) && !hasUser) {
                continue;
            }
            if ("search-anon".equals(rule.id) && hasUser) {
                continue;
            }
            String dimValue = "user".equals(rule.dimension) && hasUser ? "u:" + userId : "ip:" + ip;
            String key = rule.id + "|" + dimValue;
            long retryAfter = hit(key, rule.limit, rule.windowSeconds * 1000L, now);
            if (retryAfter > 0) {
                return writeTooMany(exchange, retryAfter);
            }
        }
        return chain.filter(exchange);
    }

    private static boolean matches(Rule rule, String path) {
        for (String p : rule.patterns) {
            if (MATCHER.match(p, path)) {
                return true;
            }
        }
        return false;
    }

    /** @return 0 表示放行；>0 为建议重试等待秒数 */
    private long hit(String key, int limit, long windowMs, long now) {
        Window w = windows.computeIfAbsent(key, k -> new Window());
        synchronized (w) {
            if (w.resetAt <= now) {
                w.startAt = now;
                w.resetAt = now + windowMs;
                w.count = 0;
            }
            w.count++;
            if (w.count > limit) {
                long wait = Math.max(1L, (w.resetAt - now + 999L) / 1000L);
                return wait;
            }
            return 0L;
        }
    }

    private void cleanupIfNeeded(long now) {
        if (now - lastCleanup < 60000L) {
            return;
        }
        lastCleanup = now;
        windows.entrySet().removeIf(e -> {
            Window w = e.getValue();
            synchronized (w) {
                return w.resetAt <= now;
            }
        });
    }

    private String resolveIp(ServerHttpRequest request) {
        if (trustProxy) {
            String xff = request.getHeaders().getFirst("X-Forwarded-For");
            if (xff != null && !xff.trim().isEmpty()) {
                int idx = xff.indexOf(',');
                String first = (idx > 0 ? xff.substring(0, idx) : xff).trim();
                if (!first.isEmpty()) {
                    return first;
                }
            }
        }
        InetSocketAddress remote = request.getRemoteAddress();
        if (remote == null) {
            return "unknown";
        }
        return remote.getAddress() != null ? remote.getAddress().getHostAddress() : remote.getHostString();
    }

    private Mono<Void> writeTooMany(ServerWebExchange exchange, long retryAfterSeconds) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().set(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        String traceId = exchange.getResponse().getHeaders().getFirst("X-Trace-Id");
        Result<Void> result = Result.fail(10429, "请求过于频繁，请稍后重试");
        String json;
        try {
            Map<String, Object> body = new java.util.LinkedHashMap<>();
            body.put("code", result.getCode());
            body.put("message", result.getMessage());
            body.put("data", null);
            body.put("traceId", traceId == null ? "" : traceId);
            json = OM.writeValueAsString(body);
        } catch (Exception e) {
            json = "{\"code\":10429,\"message\":\"请求过于频繁，请稍后重试\",\"data\":null}";
        }
        DataBuffer buffer = response.bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -90;
    }

    private static final class Window {
        long startAt;
        long resetAt;
        int count;
    }
}
