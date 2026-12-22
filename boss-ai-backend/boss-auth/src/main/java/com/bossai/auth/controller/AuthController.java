package com.bossai.auth.controller;

import com.bossai.auth.dto.AdminLoginRequest;
import com.bossai.auth.dto.ChangePasswordRequest;
import com.bossai.auth.dto.LoginPasswordRequest;
import com.bossai.auth.dto.LoginSmsRequest;
import com.bossai.auth.dto.RefreshRequest;
import com.bossai.auth.dto.RegisterRequest;
import com.bossai.auth.dto.ResetPasswordRequest;
import com.bossai.auth.dto.SendSmsRequest;
import com.bossai.auth.service.AuthService;
import com.bossai.auth.vo.AdminLoginVO;
import com.bossai.auth.vo.CaptchaVO;
import com.bossai.auth.vo.SmsSendVO;
import com.bossai.auth.vo.TokenVO;
import com.bossai.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.Map;

@RestController
@RequestMapping("/api/auth/v1")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @GetMapping("/captcha")
    public Result<CaptchaVO> captcha() {
        return Result.ok(authService.captcha());
    }

    @PostMapping("/sms/send")
    public Result<SmsSendVO> sendSms(@Valid @RequestBody SendSmsRequest req) {
        return Result.ok(authService.sendSms(req));
    }

    @PostMapping("/register")
    public Result<TokenVO> register(@Valid @RequestBody RegisterRequest req, HttpServletRequest request) {
        return Result.ok(authService.register(req, clientOf(request), ipOf(request)));
    }

    @PostMapping("/login/password")
    public Result<TokenVO> loginPassword(@Valid @RequestBody LoginPasswordRequest req, HttpServletRequest request) {
        return Result.ok(authService.loginPassword(req, clientOf(request), ipOf(request)));
    }

    @PostMapping("/login/sms")
    public Result<TokenVO> loginSms(@Valid @RequestBody LoginSmsRequest req, HttpServletRequest request) {
        return Result.ok(authService.loginSms(req, clientOf(request), ipOf(request)));
    }

    @PostMapping("/refresh")
    public Result<TokenVO> refresh(@Valid @RequestBody RefreshRequest req) {
        return Result.ok(authService.refresh(req));
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestBody(required = false) Map<String, String> body) {
        authService.logout(body == null ? null : body.get("refreshToken"));
        return Result.ok();
    }

    @PostMapping("/password/reset")
    public Result<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
        authService.resetPassword(req);
        return Result.ok();
    }

    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        authService.changePassword(req);
        return Result.ok();
    }

    @PostMapping("/admin/login")
    public Result<AdminLoginVO> adminLogin(@Valid @RequestBody AdminLoginRequest req, HttpServletRequest request) {
        return Result.ok(authService.adminLogin(req, ipOf(request)));
    }

    @PostMapping("/admin/logout")
    public Result<Void> adminLogout() {
        authService.logout(null);
        return Result.ok();
    }

    private static String clientOf(HttpServletRequest request) {
        String c = request.getHeader("X-Client");
        if ("web".equals(c) || "app".equals(c) || "admin".equals(c)) {
            return c;
        }
        return "web";
    }

    private static String ipOf(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.trim().isEmpty()) {
            int idx = xff.indexOf(',');
            return (idx > 0 ? xff.substring(0, idx) : xff).trim();
        }
        return request.getRemoteAddr();
    }
}
