package com.bossai.gateway.filter;

import com.bossai.common.security.JwtService;
import io.jsonwebtoken.Claims;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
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
import org.springframework.stereotype.Service;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * 网关统一鉴权：校验 JWT、防伪造身份头、向下游透传 X-User-* / X-Client / X-Trace-Id。
 */
@Slf4j
@Component
public class JwtAuthGlobalFilter implements GlobalFilter, Ordered {

    private final JwtService jwtService;
    private final WhitelistProperties whitelistProperties;
    private final AntPathMatcher matcher = new AntPathMatcher();

    public JwtAuthGlobalFilter(JwtService jwtService, WhitelistProperties whitelistProperties) {
        this.jwtService = jwtService;
        this.whitelistProperties = whitelistProperties;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        String traceId = header(request, "X-Trace-Id");
        if (traceId == null) {
            traceId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
        exchange.getResponse().getHeaders().set("X-Trace-Id", traceId);

        String client = normalizeClient(header(request, "X-Client"));
        final String finalTraceId = traceId;
        final String finalClient = client;

        Claims claims = null;
        if (!HttpMethod.OPTIONS.equals(request.getMethod())) {
            String authorization = header(request, "Authorization");
            boolean hasBearer = authorization != null && authorization.startsWith("Bearer ");
            if (!isWhitelisted(path)) {
                if (!hasBearer) {
                    return writeError(exchange, HttpStatus.UNAUTHORIZED, 10401, "未登录或 Token 失效", traceId);
                }
                try {
                    claims = jwtService.parse(authorization.substring(7));
                } catch (Exception e) {
                    return writeError(exchange, HttpStatus.UNAUTHORIZED, 10401, "未登录或 Token 失效", traceId);
                }
                if (!JwtService.TYPE_ACCESS.equals(claims.get("type", String.class))) {
                    return writeError(exchange, HttpStatus.UNAUTHORIZED, 10401, "未登录或 Token 失效", traceId);
                }
            } else if (hasBearer) {
                // 白名单接口支持可选登录态（如职位详情返回是否已收藏）；
                // admin 公开接口（/api/admin/v1/public/**）被 C 端共用时，非 admin token 按匿名透传，避免落入下方 admin 域 403
                try {
                    Claims optional = jwtService.parse(authorization.substring(7));
                    if (JwtService.TYPE_ACCESS.equals(optional.get("type", String.class))
                            && (!path.startsWith("/api/admin/") || "admin".equals(optional.get("client", String.class)))) {
                        claims = optional;
                    }
                } catch (Exception ignored) {
                }
            }
        }
        if (claims == null) {
            ServerHttpRequest mutated = request.mutate().headers(h -> cleanHeaders(h, finalTraceId, finalClient)).build();
            return chain.filter(exchange.mutate().request(mutated).build());
        }

        String tokenClient = claims.get("client", String.class);
        Long userId = JwtService.longClaim(claims, "uid");
        Long recruiterId = JwtService.longClaim(claims, "rid");
        Long companyId = JwtService.longClaim(claims, "cid");
        List<String> roles = JwtService.stringListClaim(claims, "roles");
        final String jti = claims.getId();

        if (path.startsWith("/api/admin/") && !"admin".equals(tokenClient)) {
            return writeError(exchange, HttpStatus.FORBIDDEN, 10403, "无权限", traceId);
        }

        ServerHttpRequest mutated = request.mutate().headers(h -> {
            cleanHeaders(h, finalTraceId, finalClient);
            if (userId != null) {
                h.set("X-User-Id", String.valueOf(userId));
            }
            h.set("X-User-Roles", String.join(",", roles));
            if (recruiterId != null) {
                h.set("X-Recruiter-Id", String.valueOf(recruiterId));
            }
            if (companyId != null) {
                h.set("X-Company-Id", String.valueOf(companyId));
            }
            if (tokenClient != null && !tokenClient.isEmpty()) {
                h.set("X-Client", tokenClient);
            }
            if (jti != null) {
                h.set("X-Token-Jti", jti);
            }
        }).build();
        return chain.filter(exchange.mutate().request(mutated).build());
    }

    private void cleanHeaders(HttpHeaders h, String traceId, String client) {
        h.remove("X-User-Id");
        h.remove("X-User-Roles");
        h.remove("X-Recruiter-Id");
        h.remove("X-Company-Id");
        h.remove("X-Token-Jti");
        h.remove("X-Internal-Token");
        h.remove("X-Internal-Timestamp");
        h.remove("X-Internal-Nonce");
        h.remove("X-Internal-Sign");
        h.remove("X-Forwarded-User");
        h.set("X-Trace-Id", traceId);
        h.set("X-Client", client);
    }

    private boolean isWhitelisted(String path) {
        List<String> patterns = whitelistProperties.getPaths();
        if (patterns == null) {
            return false;
        }
        for (String p : patterns) {
            if (matcher.match(p, path)) {
                return true;
            }
        }
        return false;
    }

    private static String header(ServerHttpRequest request, String name) {
        String v = request.getHeaders().getFirst(name);
        return v == null || v.trim().isEmpty() ? null : v.trim();
    }

    private static String normalizeClient(String client) {
        if ("web".equals(client) || "app".equals(client) || "admin".equals(client)) {
            return client;
        }
        return "web";
    }

    private Mono<Void> writeError(ServerWebExchange exchange, HttpStatus status, int code, String message, String traceId) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"code\":" + code + ",\"message\":\"" + message + "\",\"data\":null,\"traceId\":\"" + traceId + "\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }

    @Service
    @ConfigurationProperties(prefix = "boss.gateway.whitelist")
    public static class WhitelistProperties {
        private List<String> paths = new ArrayList<>(Arrays.asList(
                "/api/auth/v1/captcha",
                "/api/auth/v1/sms/send",
                "/api/auth/v1/register",
                "/api/auth/v1/login/**",
                "/api/auth/v1/refresh",
                "/api/auth/v1/password/reset",
                "/api/auth/v1/admin/login",
                "/api/admin/v1/public/**",
                "/api/user/v1/users/*/card"
        ));

        public List<String> getPaths() {
            return paths;
        }

        public void setPaths(List<String> paths) {
            this.paths = paths;
        }
    }
}
