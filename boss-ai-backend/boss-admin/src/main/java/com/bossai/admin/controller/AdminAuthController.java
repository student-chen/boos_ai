package com.bossai.admin.controller;

import com.bossai.admin.security.AdminAuthInterceptor;
import com.bossai.admin.support.AdminSupport;
import com.bossai.admin.support.RemoteClient;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import com.bossai.common.web.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/admin/v1/auth")
@RequiredArgsConstructor
public class AdminAuthController {

    private static final Pattern PWD = Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d).{8,20}$");

    private final AdminSupport support;
    private final RemoteClient remoteClient;
    private final AdminAuthInterceptor authInterceptor;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @GetMapping("/captcha")
    public Object captcha() {
        Map<String, Object> resp = remoteClient.authGet("/api/auth/v1/captcha");
        if (resp == null) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "认证服务暂不可用");
        }
        return resp;
    }

    @PostMapping("/login")
    public Object login(@RequestBody(required = false) Map<String, Object> body, HttpServletRequest request) {
        Map<String, Object> resp = remoteClient.authPost("/api/auth/v1/admin/login", body == null ? new LinkedHashMap<>() : body);
        String username = body == null ? null : AdminSupport.str(body, "username");
        int code = resp == null ? -1 : (resp.get("code") instanceof Number ? ((Number) resp.get("code")).intValue() : -1);
        Long adminId = null;
        String msg = resp == null ? "认证服务暂不可用" : String.valueOf(resp.get("message"));
        if (code == 0 && resp.get("data") instanceof Map) {
            Object admin = ((Map<?, ?>) resp.get("data")).get("admin");
            if (admin instanceof Map) {
                adminId = AdminSupport.longVal(((Map<?, ?>) admin).get("id"));
            }
        }
        support.xmlUpdate("admin.auth.login_1", adminId, AdminSupport.truncate(username, 50), AdminSupport.ip(request), AdminSupport.truncate(request.getHeader("User-Agent"), 500), code == 0 ? 1 : 0, AdminSupport.truncate(msg, 200));
        if (resp == null) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "认证服务暂不可用");
        }
        return resp;
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        return Result.ok();
    }

    @GetMapping("/me")
    public Result<Map<String, Object>> me() {
        Long adminId = UserContext.requireUserId();
        Map<String, Object> admin = support.xmlOne("admin.auth.me_1", adminId);
        if (admin == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        List<String> roles = authInterceptor.loadRoles(adminId);
        List<String> perms = new java.util.ArrayList<>(authInterceptor.loadPerms(adminId));
        List<Map<String, Object>> menus = authInterceptor.loadMenus(adminId, true);
        admin.put("roles", roles);
        admin.put("perms", perms);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("admin", admin);
        out.put("roles", roles);
        out.put("perms", perms);
        out.put("menus", menus);
        return Result.ok(out);
    }

    @PutMapping("/password")
    public Result<Void> changePassword(@RequestBody(required = false) Map<String, Object> body) {
        Long adminId = UserContext.requireUserId();
        String oldPwd = AdminSupport.require(body, "oldPassword", "原密码");
        String newPwd = AdminSupport.require(body, "newPassword", "新密码");
        if (!PWD.matcher(newPwd).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "新密码需为 8-20 位且同时包含字母和数字");
        }
        Map<String, Object> row = support.xmlOne("admin.auth.changePassword_2", adminId);
        if (row == null || row.get("password") == null || !encoder.matches(oldPwd, String.valueOf(row.get("password")))) {
            throw new BizException(ErrorCode.BAD_REQUEST, "原密码错误");
        }
        support.xmlUpdate("admin.auth.changePassword_1", encoder.encode(newPwd), adminId);
        return Result.ok();
    }
}
