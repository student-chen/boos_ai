package com.bossai.admin.security;

import com.bossai.admin.support.AdminSupport;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.web.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class AdminAuthInterceptor implements HandlerInterceptor {

    private final AdminSupport support;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        long start = System.currentTimeMillis();
        request.setAttribute("adminStart", start);
        String path = request.getRequestURI();
        if (request.getMethod().equalsIgnoreCase("OPTIONS")
                || path.startsWith("/api/admin/v1/public/")
                || path.equals("/api/admin/v1/auth/login")
                || path.equals("/api/admin/v1/auth/captcha")) {
            return true;
        }
        Long adminId = UserContext.getUserId();
        if (adminId == null || !"admin".equals(UserContext.getClient())) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "请先登录管理后台");
        }
        Map<String, Object> admin = support.xmlOne("admin.security.preHandle_2", adminId);
        if (admin == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "管理员不存在");
        }
        if (AdminSupport.intVal(admin, "status", 0) != 0) {
            throw new BizException(ErrorCode.ADMIN_DISABLED);
        }
        List<String> roles = support.xmlList("admin.security.preHandle_1", adminId).stream()
                .map(m -> String.valueOf(m.get("roleCode"))).collect(Collectors.toList());
        request.setAttribute("adminId", adminId);
        request.setAttribute("adminName", admin.get("username"));
        if (StringUtils.hasText(request.getHeader("X-Trace-Id"))) {
            request.setAttribute("traceId", request.getHeader("X-Trace-Id"));
        }
        if (!roles.contains("SUPER_ADMIN") && handler instanceof HandlerMethod) {
            HandlerMethod hm = (HandlerMethod) handler;
            RequirePerm rp = AnnotatedElementUtils.findMergedAnnotation(hm.getMethod(), RequirePerm.class);
            if (rp == null) {
                rp = AnnotatedElementUtils.findMergedAnnotation(hm.getBeanType(), RequirePerm.class);
            }
            if (rp != null && StringUtils.hasText(rp.value())) {
                Set<String> perms = loadPerms(adminId);
                if (!perms.contains(rp.value()) && !perms.contains("*")) {
                    throw new BizException(ErrorCode.ADMIN_FORBIDDEN, "暂无权限：" + rp.value());
                }
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        if (!path.startsWith("/api/admin/v1/")) {
            return;
        }
        if ("GET".equalsIgnoreCase(method) || "OPTIONS".equalsIgnoreCase(method)) {
            return;
        }
        if (path.equals("/api/admin/v1/auth/login") || path.equals("/api/admin/v1/auth/logout")) {
            return;
        }
        try {
            Long adminId = (Long) request.getAttribute("adminId");
            if (adminId == null) {
                adminId = UserContext.getUserId();
            }
            String adminName = (String) request.getAttribute("adminName");
            Long start = (Long) request.getAttribute("adminStart");
            int ms = start == null ? 0 : (int) (System.currentTimeMillis() - start);
            String module = "auth";
            String[] segs = path.split("/");
            if (segs.length > 5) {
                module = segs[5];
            }
            String action = method + " " + path;
            String params = request.getQueryString();
            support.xmlUpdate("admin.security.afterCompletion_1", adminId, adminName, AdminSupport.truncate(module, 50), AdminSupport.truncate(action, 100), method, AdminSupport.truncate(path, 255), AdminSupport.truncate(params, 2000), AdminSupport.ip(request), AdminSupport.truncate(request.getHeader("User-Agent"), 500), ms, ex == null ? 1 : 0, ex == null ? null : AdminSupport.truncate(ex.getMessage(), 500));
        } catch (Exception ignored) {
        }
    }

    public Set<String> loadPerms(Long adminId) {
        List<Map<String, Object>> menus = loadMenus(adminId, false);
        Set<String> perms = new LinkedHashSet<>();
        for (Map<String, Object> m : menus) {
            String p = m.get("perms") == null ? null : String.valueOf(m.get("perms"));
            if (StringUtils.hasText(p)) {
                for (String s : p.split(",")) {
                    if (StringUtils.hasText(s)) {
                        perms.add(s.trim());
                    }
                }
            }
        }
        return perms;
    }

    public List<Map<String, Object>> loadMenus(Long adminId, boolean visibleOnly) {
        List<String> roles = support.xmlList("admin.security.loadMenus_1", adminId).stream()
                .map(m -> String.valueOf(m.get("roleCode"))).collect(Collectors.toList());
        List<Map<String, Object>> flat = roles.contains("SUPER_ADMIN")
                ? support.xmlList("admin.security.loadMenus_2")
                : support.xmlList("admin.security.loadMenus_3", adminId);
        if (visibleOnly) {
            flat = flat.stream().filter(m -> AdminSupport.intVal(m, "menuType", 2) != 3)
                    .filter(m -> AdminSupport.intVal(m, "visible", 0) == 0)
                    .collect(Collectors.toList());
        }
        return AdminSupport.tree(flat, "id", "parentId", "children");
    }

    public List<String> loadRoles(Long adminId) {
        return support.xmlList("admin.security.loadRoles_1", adminId).stream()
                .map(m -> String.valueOf(m.get("roleCode"))).collect(Collectors.toList());
    }
}
