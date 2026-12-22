package com.bossai.common.web;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 读取网关注入的身份头，写入 UserContext 与 TraceId(MDC)。下游服务不解析 Token。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class UserContextFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String traceId = TraceContext.ensureTraceId(request.getHeader(TraceContext.HEADER));
        response.setHeader(TraceContext.HEADER, traceId);
        try {
            UserContext.Ctx ctx = new UserContext.Ctx();
            ctx.traceId = traceId;
            ctx.userId = parseLong(request.getHeader("X-User-Id"));
            ctx.recruiterId = parseLong(request.getHeader("X-Recruiter-Id"));
            ctx.companyId = parseLong(request.getHeader("X-Company-Id"));
            ctx.client = request.getHeader("X-Client");
            ctx.tokenJti = request.getHeader("X-Token-Jti");
            String roles = request.getHeader("X-User-Roles");
            if (roles != null && !roles.trim().isEmpty()) {
                List<String> list = new ArrayList<>();
                for (String r : roles.split(",")) {
                    if (!r.trim().isEmpty()) {
                        list.add(r.trim());
                    }
                }
                ctx.roles = list;
            }
            UserContext.set(ctx);
            chain.doFilter(request, response);
        } finally {
            UserContext.clear();
            TraceContext.clear();
        }
    }

    private static Long parseLong(String v) {
        if (v == null || v.trim().isEmpty() || "null".equals(v)) {
            return null;
        }
        try {
            return Long.valueOf(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
