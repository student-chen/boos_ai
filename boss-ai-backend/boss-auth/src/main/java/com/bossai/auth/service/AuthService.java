package com.bossai.auth.service;

import cn.hutool.captcha.CaptchaUtil;
import cn.hutool.captcha.LineCaptcha;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bossai.auth.dto.AdminLoginRequest;
import com.bossai.auth.dto.ChangePasswordRequest;
import com.bossai.auth.dto.LoginPasswordRequest;
import com.bossai.auth.dto.LoginSmsRequest;
import com.bossai.auth.dto.RefreshRequest;
import com.bossai.auth.dto.RegisterRequest;
import com.bossai.auth.dto.ResetPasswordRequest;
import com.bossai.auth.dto.SendSmsRequest;
import com.bossai.auth.entity.AdminEntity;
import com.bossai.auth.entity.RecruiterEntity;
import com.bossai.auth.entity.UserEntity;
import com.bossai.auth.entity.UserProfileEntity;
import com.bossai.auth.entity.UserSettingEntity;
import com.bossai.auth.mapper.AdminMapper;
import com.bossai.auth.mapper.RecruiterMapper;
import com.bossai.auth.mapper.UserMapper;
import com.bossai.auth.mapper.UserProfileMapper;
import com.bossai.auth.mapper.UserSettingMapper;
import com.bossai.auth.vo.AdminInfoVO;
import com.bossai.auth.vo.AdminLoginVO;
import com.bossai.auth.vo.CaptchaVO;
import com.bossai.auth.vo.MenuVO;
import com.bossai.auth.vo.SmsSendVO;
import com.bossai.auth.vo.TokenVO;
import com.bossai.auth.vo.UserInfoVO;
import com.bossai.common.cache.CacheStore;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.security.CryptoService;
import com.bossai.common.security.JwtService;
import com.bossai.common.web.UserContext;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final UserProfileMapper userProfileMapper;
    private final UserSettingMapper userSettingMapper;
    private final RecruiterMapper recruiterMapper;
    private final AdminMapper adminMapper;
    private final CacheStore cacheStore;
    private final JwtService jwtService;
    private final CryptoService cryptoService;
    private final NotificationSmsClient notificationSmsClient;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();

    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d).{8,20}$");
    private static final Set<String> SMS_SCENES = new LinkedHashSet<>(Arrays.asList("register", "login", "reset", "bind"));
    private static final String MOCK_UNIVERSAL_CODE = "888888";

    @Value("${boss.auth.sms-mock:true}")
    private boolean smsMock;

    @Value("${boss.auth.captcha-required:false}")
    private boolean captchaRequired;

    // ---------------------------------------------------------------- 图形验证码

    public CaptchaVO captcha() {
        LineCaptcha captcha = CaptchaUtil.createLineCaptcha(120, 40, 4, 20);
        String captchaId = UUID.randomUUID().toString().replace("-", "");
        cacheStore.set("boss:auth:captcha:" + captchaId, captcha.getCode(), 300L);
        return new CaptchaVO(captchaId, captcha.getImageBase64Data());
    }

    private void checkGraphCaptcha(String captchaId, String captchaCode) {
        if (!captchaRequired && (captchaId == null || captchaId.trim().isEmpty())) {
            return;
        }
        if (captchaId == null || captchaCode == null) {
            throw new BizException(ErrorCode.GRAPH_CAPTCHA_ERROR);
        }
        String key = "boss:auth:captcha:" + captchaId;
        String cached = cacheStore.get(key);
        cacheStore.delete(key);
        if (cached == null || !cached.equalsIgnoreCase(captchaCode.trim())) {
            throw new BizException(ErrorCode.GRAPH_CAPTCHA_ERROR);
        }
    }

    // ---------------------------------------------------------------- 短信验证码

    public SmsSendVO sendSms(SendSmsRequest req) {
        String phone = req.getPhone();
        String scene = req.getScene();
        if (!SMS_SCENES.contains(scene)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不支持的验证码场景");
        }
        checkGraphCaptcha(req.getCaptchaId(), req.getCaptchaCode());

        String intervalKey = "boss:auth:sms:interval:" + phone;
        if (cacheStore.exists(intervalKey)) {
            throw new BizException(ErrorCode.SMS_TOO_FREQUENT);
        }
        long daily = cacheStore.increment("boss:auth:sms:daily:" + phone, 86400L);
        if (daily > 10L) {
            throw new BizException(ErrorCode.SMS_TOO_FREQUENT, "今日验证码发送次数已达上限");
        }
        String code = String.format("%06d", random.nextInt(1000000));
        String codeKey = "boss:auth:sms:code:" + scene + ":" + phone;
        cacheStore.set(codeKey, code, 300L);
        cacheStore.set(intervalKey, "1", 60L);
        boolean sent = notificationSmsClient.sendCode(phone, scene, code);
        if (!sent) {
            if (!smsMock) {
                cacheStore.delete(codeKey);
                cacheStore.delete(intervalKey);
                throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "短信发送失败，请稍后重试");
            }
            log.info("[AUTH-SMS-MOCK] scene={}, phone={}, code={}", scene, CryptoService.maskPhone(phone), code);
        }
        return new SmsSendVO(300, smsMock ? code : null);
    }

    private void verifySmsCode(String phone, String scene, String code) {
        if (smsMock && MOCK_UNIVERSAL_CODE.equals(code)) {
            cacheStore.delete("boss:auth:sms:code:" + scene + ":" + phone);
            return;
        }
        String key = "boss:auth:sms:code:" + scene + ":" + phone;
        String cached = cacheStore.get(key);
        if (cached == null || !cached.equals(code)) {
            throw new BizException(ErrorCode.CAPTCHA_ERROR);
        }
        cacheStore.delete(key);
    }

    // ---------------------------------------------------------------- 注册

    @Transactional(rollbackFor = Exception.class)
    public TokenVO register(RegisterRequest req, String client, String ip) {
        String phone = req.getPhone();
        String roleIntent = req.getRoleIntent();
        if (!"seeker".equals(roleIntent) && !"recruiter".equals(roleIntent)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "roleIntent 仅支持 seeker/recruiter");
        }
        if (req.getPassword() != null && !req.getPassword().isEmpty()) {
            validatePassword(req.getPassword());
        }
        verifySmsCode(phone, "register", req.getCode());

        String phoneHash = cryptoService.hmacSha256(phone);
        Long count = userMapper.selectCount(new LambdaQueryWrapper<UserEntity>().eq(UserEntity::getPhoneHash, phoneHash));
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该手机号已注册，请直接登录");
        }

        UserEntity user = new UserEntity();
        user.setUserNo(genUserNo());
        user.setPhoneCipher(cryptoService.encrypt(phone));
        user.setPhoneHash(phoneHash);
        if (req.getPassword() != null && !req.getPassword().isEmpty()) {
            user.setPassword(passwordEncoder.encode(req.getPassword()));
        }
        String nickname = req.getNickname() == null ? "" : req.getNickname().trim();
        user.setNickname(nickname.isEmpty() ? "用户" + phone.substring(phone.length() - 4) : nickname);
        user.setAvatar("");
        user.setGender(0);
        user.setRealNameStatus(0);
        user.setStatus(0);
        user.setRegisterChannel(client);
        user.setRegisterIp(ip);
        userMapper.insert(user);

        UserProfileEntity profile = new UserProfileEntity();
        profile.setUserId(user.getId());
        userProfileMapper.insert(profile);

        UserSettingEntity setting = new UserSettingEntity();
        setting.setUserId(user.getId());
        userSettingMapper.insert(setting);

        RecruiterEntity recruiter = null;
        if ("recruiter".equals(roleIntent)) {
            recruiter = new RecruiterEntity();
            recruiter.setUserId(user.getId());
            recruiter.setRealName("");
            recruiter.setPositionTitle("");
            recruiter.setVerifyStatus(0);
            recruiter.setStatus(0);
            recruiterMapper.insert(recruiter);
        }
        return issueTokens(user, recruiter, client);
    }

    // ---------------------------------------------------------------- 登录

    public TokenVO loginPassword(LoginPasswordRequest req, String client, String ip) {
        String phone = req.getPhone();
        String failKey = "boss:auth:login:fail:" + phone;
        checkFailLock(failKey, 5L);
        checkGraphCaptcha(req.getCaptchaId(), req.getCaptchaCode());

        UserEntity user = findByPhone(phone);
        if (user == null || user.getPassword() == null || !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            recordFail(failKey);
            throw new BizException(ErrorCode.BAD_CREDENTIALS);
        }
        checkUserStatus(user);
        cacheStore.delete(failKey);
        touchLogin(user, ip);
        return issueTokens(user, findRecruiter(user.getId()), client);
    }

    public TokenVO loginSms(LoginSmsRequest req, String client, String ip) {
        verifySmsCode(req.getPhone(), "login", req.getCode());
        UserEntity user = findByPhone(req.getPhone());
        if (user == null) {
            throw new BizException(ErrorCode.LOGIN_TYPE_UNSUPPORTED, "该手机号未注册，请先注册");
        }
        checkUserStatus(user);
        touchLogin(user, ip);
        return issueTokens(user, findRecruiter(user.getId()), client);
    }

    public TokenVO refresh(RefreshRequest req) {
        Claims claims;
        try {
            claims = jwtService.parse(req.getRefreshToken());
        } catch (Exception e) {
            throw new BizException(ErrorCode.REFRESH_TOKEN_INVALID);
        }
        if (!JwtService.TYPE_REFRESH.equals(claims.get("type", String.class)) || claims.getId() == null) {
            throw new BizException(ErrorCode.REFRESH_TOKEN_INVALID);
        }
        Long userId = JwtService.longClaim(claims, "uid");
        String client = claims.get("client", String.class);
        String cacheKey = "boss:auth:refresh:" + claims.getId();
        String cached = cacheStore.get(cacheKey);
        if (userId == null || cached == null || !cached.equals(userId + ":" + client)) {
            throw new BizException(ErrorCode.REFRESH_TOKEN_INVALID);
        }
        // 一次性使用：旧 refresh 立即失效（轮换）
        cacheStore.delete(cacheKey);

        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.REFRESH_TOKEN_INVALID);
        }
        checkUserStatus(user);
        return issueTokens(user, findRecruiter(userId), client);
    }

    public void logout(String refreshToken) {
        String accessJti = UserContext.getTokenJti();
        if (accessJti != null) {
            cacheStore.delete("boss:auth:access:" + accessJti);
        }
        if (refreshToken != null && !refreshToken.trim().isEmpty()) {
            try {
                Claims claims = jwtService.parse(refreshToken);
                if (claims.getId() != null) {
                    cacheStore.delete("boss:auth:refresh:" + claims.getId());
                }
            } catch (Exception ignored) {
                // 已过期/非法 token 直接忽略
            }
        }
    }

    // ---------------------------------------------------------------- 密码

    public void resetPassword(ResetPasswordRequest req) {
        verifySmsCode(req.getPhone(), "reset", req.getCode());
        validatePassword(req.getNewPassword());
        UserEntity user = findByPhone(req.getPhone());
        if (user == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该手机号未注册");
        }
        UserEntity patch = new UserEntity();
        patch.setId(user.getId());
        patch.setPassword(passwordEncoder.encode(req.getNewPassword()));
        userMapper.updateById(patch);
        cacheStore.delete("boss:auth:login:fail:" + req.getPhone());
    }

    public void changePassword(ChangePasswordRequest req) {
        Long userId = UserContext.requireUserId();
        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (user.getPassword() == null || !passwordEncoder.matches(req.getOldPassword(), user.getPassword())) {
            throw new BizException(ErrorCode.BAD_CREDENTIALS, "原密码错误");
        }
        validatePassword(req.getNewPassword());
        UserEntity patch = new UserEntity();
        patch.setId(userId);
        patch.setPassword(passwordEncoder.encode(req.getNewPassword()));
        userMapper.updateById(patch);
    }

    // ---------------------------------------------------------------- 后台登录

    public AdminLoginVO adminLogin(AdminLoginRequest req, String ip) {
        String username = req.getUsername().trim();
        String failKey = "boss:auth:admin:fail:" + username;
        checkFailLock(failKey, 5L);
        checkGraphCaptcha(req.getCaptchaId(), req.getCaptchaCode());

        AdminEntity admin = adminMapper.selectOne(new LambdaQueryWrapper<AdminEntity>()
                .eq(AdminEntity::getUsername, username).last("LIMIT 1"));
        if (admin == null || !passwordEncoder.matches(req.getPassword(), admin.getPassword())) {
            recordFail(failKey);
            throw new BizException(ErrorCode.BAD_CREDENTIALS, "用户名或密码错误");
        }
        if (admin.getStatus() == null || admin.getStatus() != 0) {
            throw new BizException(ErrorCode.ADMIN_DISABLED);
        }
        cacheStore.delete(failKey);

        List<String> roleCodes = adminMapper.selectRoleCodes(admin.getId());
        boolean superAdmin = roleCodes.contains("SUPER_ADMIN");
        List<MenuVO> flatMenus = superAdmin ? adminMapper.selectAllMenus() : adminMapper.selectMenusByAdminId(admin.getId());

        Set<String> permSet = new LinkedHashSet<>();
        for (MenuVO m : flatMenus) {
            if (m.getPerms() != null && !m.getPerms().trim().isEmpty()) {
                for (String p : m.getPerms().split(",")) {
                    if (!p.trim().isEmpty()) {
                        permSet.add(p.trim());
                    }
                }
            }
        }
        List<String> perms = new ArrayList<>(permSet);

        String accessToken = jwtService.createAccessToken(admin.getId(), admin.getUsername(), roleCodes,
                null, null, "admin", perms);
        String refreshToken = jwtService.createRefreshToken(admin.getId(), "admin");
        storeWhitelist(accessToken, refreshToken, admin.getId() + ":admin");

        AdminEntity patch = new AdminEntity();
        patch.setId(admin.getId());
        patch.setLastLoginAt(OffsetDateTime.now());
        patch.setLastLoginIp(ip);
        adminMapper.updateById(patch);

        AdminInfoVO info = new AdminInfoVO();
        info.setId(admin.getId());
        info.setUsername(admin.getUsername());
        info.setNickname(admin.getNickname());
        info.setAvatar(admin.getAvatar());
        info.setRoles(roleCodes);

        AdminLoginVO vo = new AdminLoginVO();
        vo.setAccessToken(accessToken);
        vo.setRefreshToken(refreshToken);
        vo.setExpiresIn(jwtService.getAccessTtlSeconds());
        vo.setAdmin(info);
        vo.setPerms(perms);
        vo.setMenus(buildMenuTree(flatMenus));
        return vo;
    }

    public void adminLogout(AdminLoginVO ignored) {
        // 预留：与普通用户共用的 logout 逻辑已足够
    }

    // ---------------------------------------------------------------- 内部工具

    private TokenVO issueTokens(UserEntity user, RecruiterEntity recruiter, String client) {
        String resolvedClient = client == null ? "web" : client;
        List<String> roles = new ArrayList<>();
        roles.add("USER");
        Long recruiterId = null;
        Long companyId = null;
        if (recruiter != null && (recruiter.getStatus() == null || recruiter.getStatus() == 0)) {
            roles.add("RECRUITER");
            recruiterId = recruiter.getId();
            companyId = recruiter.getCompanyId();
        }
        String accessToken = jwtService.createAccessToken(user.getId(), user.getUserNo(), roles,
                recruiterId, companyId, resolvedClient, null);
        String refreshToken = jwtService.createRefreshToken(user.getId(), resolvedClient);
        storeWhitelist(accessToken, refreshToken, user.getId() + ":" + resolvedClient);

        TokenVO vo = new TokenVO();
        vo.setAccessToken(accessToken);
        vo.setRefreshToken(refreshToken);
        vo.setExpiresIn(jwtService.getAccessTtlSeconds());
        vo.setUser(buildUserInfo(user, recruiter, roles));
        return vo;
    }

    private void storeWhitelist(String accessToken, String refreshToken, String refreshValue) {
        Claims accessClaims = jwtService.parse(accessToken);
        Claims refreshClaims = jwtService.parse(refreshToken);
        cacheStore.set("boss:auth:access:" + accessClaims.getId(), accessClaims.getSubject(), jwtService.getAccessTtlSeconds());
        cacheStore.set("boss:auth:refresh:" + refreshClaims.getId(), refreshValue, jwtService.getRefreshTtlSeconds());
    }

    private UserInfoVO buildUserInfo(UserEntity user, RecruiterEntity recruiter, List<String> roles) {
        UserInfoVO vo = new UserInfoVO();
        vo.setId(user.getId());
        vo.setUserNo(user.getUserNo());
        String phone = "";
        try {
            phone = cryptoService.maskPhone(cryptoService.decrypt(user.getPhoneCipher()));
        } catch (Exception ignored) {
            // 解密失败时不暴露原号
        }
        vo.setPhone(phone);
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setGender(user.getGender());
        vo.setRealNameStatus(user.getRealNameStatus());
        vo.setRoles(roles);
        vo.setHasRecruiterIdentity(recruiter != null);
        return vo;
    }

    private UserEntity findByPhone(String phone) {
        return userMapper.selectOne(new LambdaQueryWrapper<UserEntity>()
                .eq(UserEntity::getPhoneHash, cryptoService.hmacSha256(phone)).last("LIMIT 1"));
    }

    private RecruiterEntity findRecruiter(Long userId) {
        return recruiterMapper.selectOne(new LambdaQueryWrapper<RecruiterEntity>()
                .eq(RecruiterEntity::getUserId, userId).last("LIMIT 1"));
    }

    private void checkUserStatus(UserEntity user) {
        Integer status = user.getStatus();
        if (status != null && status == 2) {
            throw new BizException(ErrorCode.ACCOUNT_DISABLED, "账号已被封禁");
        }
        if (status != null && (status == 3 || status == 4)) {
            throw new BizException(ErrorCode.ACCOUNT_DISABLED, "账号已注销或注销中");
        }
        if (user.getBanUntil() != null && user.getBanUntil().isAfter(OffsetDateTime.now())) {
            throw new BizException(ErrorCode.ACCOUNT_DISABLED, "账号已被封禁至 " + user.getBanUntil());
        }
    }

    private void touchLogin(UserEntity user, String ip) {
        UserEntity patch = new UserEntity();
        patch.setId(user.getId());
        patch.setLastLoginAt(OffsetDateTime.now());
        patch.setLastLoginIp(ip);
        userMapper.updateById(patch);
    }

    private void validatePassword(String password) {
        if (password == null || !PASSWORD_PATTERN.matcher(password).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "密码需为8-20位且同时包含字母和数字");
        }
    }

    private void checkFailLock(String failKey, long maxFail) {
        String v = cacheStore.get(failKey);
        if (v != null) {
            long fails;
            try {
                fails = Long.parseLong(v);
            } catch (NumberFormatException e) {
                fails = 0;
            }
            if (fails >= maxFail) {
                throw new BizException(ErrorCode.TOO_MANY_REQUESTS, "密码错误次数过多，请15分钟后再试");
            }
        }
    }

    private void recordFail(String failKey) {
        cacheStore.increment(failKey, 900L);
    }

    private String genUserNo() {
        return "U" + Long.toString(System.currentTimeMillis(), 36).toUpperCase()
                + String.format("%03d", random.nextInt(1000));
    }

    private List<MenuVO> buildMenuTree(List<MenuVO> flat) {
        List<MenuVO> roots = new ArrayList<>();
        Map<Long, MenuVO> map = new LinkedHashMap<>();
        for (MenuVO m : flat) {
            if (m.getMenuType() != null && m.getMenuType().intValue() == 2) {
                continue;
            }
            m.setChildren(null);
            map.put(m.getId(), m);
        }
        for (MenuVO m : flat) {
            if (m.getMenuType() != null && m.getMenuType().intValue() == 2) {
                continue;
            }
            Long pid = m.getParentId();
            if (pid == null || pid.longValue() == 0L) {
                roots.add(m);
                continue;
            }
            MenuVO parent = map.get(pid);
            if (parent == null) {
                roots.add(m);
            } else {
                if (parent.getChildren() == null) {
                    parent.setChildren(new ArrayList<>());
                }
                parent.getChildren().add(m);
            }
        }
        return roots;
    }
}
