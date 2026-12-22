package com.bossai.admin.controller;

import com.bossai.admin.security.AdminAuthInterceptor;
import com.bossai.admin.security.RequirePerm;
import com.bossai.admin.support.AdminSupport;
import com.bossai.admin.support.ExportSupport;
import com.bossai.admin.support.RemoteClient;
import com.bossai.admin.support.XlsxWriter;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import com.bossai.common.web.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/v1")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminSupport support;
    private final RemoteClient remoteClient;
    private final AdminAuthInterceptor authInterceptor;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    private static final Map<String, String> GENDERS = new HashMap<>();
    private static final Map<String, String> REAL_NAME_STATUS = new HashMap<>();
    private static final Map<String, String> USER_STATUS = new HashMap<>();

    static {
        GENDERS.put("0", "未知");
        GENDERS.put("1", "男");
        GENDERS.put("2", "女");
        REAL_NAME_STATUS.put("0", "未认证");
        REAL_NAME_STATUS.put("1", "已认证");
        REAL_NAME_STATUS.put("2", "认证失败");
        USER_STATUS.put("0", "正常");
        USER_STATUS.put("1", "封禁");
        USER_STATUS.put("2", "注销");
    }

    private static String label(Object v, Map<String, String> dict) {
        if (v == null) {
            return "";
        }
        String key = String.valueOf(v);
        String s = dict.get(key);
        return s == null ? key : s;
    }

    // ------------------------------------------------------------------ 求职者

    @GetMapping("/users/seekers")
    @RequirePerm("user:seeker:list")
    public Result<Map<String, Object>> seekers(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("keyword", AdminSupport.str(q, "keyword"));
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("realNameStatus", AdminSupport.intVal(q, "realNameStatus"));
        params.put("cityCode", AdminSupport.str(q, "cityCode"));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        Map<String, Object> page = support.pageXml("admin.user.seekers_count", "admin.user.seekers_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize"));
        maskPhones(page.get("list"));
        return Result.ok(page);
    }

    @GetMapping("/users/seekers/{id}")
    @RequirePerm("user:seeker:detail")
    public Result<Map<String, Object>> seekerDetail(@PathVariable Long id) {
        Map<String, Object> user = support.xmlOne("admin.user.seekerDetail_8", id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        user.put("phone", support.maskCipher((String) user.remove("phoneCipher")));
        Map<String, Object> profile = support.xmlOne("admin.user.seekerDetail_7", id);
        List<Map<String, Object>> resumes = support.xmlList("admin.user.seekerDetail_6", id);
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("applicationCount", support.xmlCount("admin.user.seekerDetail_5", id));
        stats.put("conversationCount", support.xmlCount("admin.user.seekerDetail_4", id));
        stats.put("reportCount", support.xmlCount("admin.user.seekerDetail_3", id));
        stats.put("punishmentCount", support.xmlCount("admin.user.seekerDetail_2", id));
        List<Map<String, Object>> punishments = support.xmlList("admin.user.seekerDetail_1", id);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("user", user);
        out.put("profile", profile);
        out.put("resumes", resumes);
        out.put("stats", stats);
        out.put("punishments", punishments);
        return Result.ok(out);
    }

    @PutMapping("/users/seekers/{id}/status")
    @RequirePerm("user:seeker:status")
    public Result<Map<String, Object>> seekerStatus(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        Map<String, Object> user = support.xmlOne("admin.user.seekerStatus_4", id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        Integer status = AdminSupport.intVal(b, "status");
        if (status == null || status < 0 || status > 2) {
            throw new BizException(ErrorCode.BAD_REQUEST, "status 仅支持 0正常/1封禁/2注销");
        }
        String reason = AdminSupport.strOr(b, "reason", "管理员调整用户状态");
        Timestamp banUntil = parseTs(AdminSupport.str(b, "banUntil"));
        support.xmlUpdate("admin.user.seekerStatus_3", status, banUntil, id);
        if (status != 0) {
            support.xmlUpdate("admin.user.seekerStatus_2", id, reason, banUntil, UserContext.requireUserId());
        }
        notifyUser(id, 1, status == 0 ? "您的账号已恢复正常，感谢配合。" : "您的账号已被限制：" + reason, "user_status", String.valueOf(id));
        if (status != 0) {
            try {
                remoteClient.imPost("/internal/v1/im/kick/" + id, null);
            } catch (Exception ignored) {
            }
        }
        return Result.ok(support.xmlOne("admin.user.seekerStatus_1", id));
    }

    @PostMapping("/users/seekers/export")
    @RequirePerm("user:seeker:export")
    public ResponseEntity<byte[]> exportSeekers(@RequestBody(required = false) Map<String, Object> q) {
        Map<String, Object> body = q == null ? new LinkedHashMap<>() : q;
        boolean plain = support.boolVal(body, "plain", false);
        boolean includePii = false;
        if (plain) {
            Long adminId = UserContext.requireUserId();
            List<String> roles = authInterceptor.loadRoles(adminId);
            if (roles == null || !roles.contains("SUPER_ADMIN")) {
                throw new BizException(ErrorCode.ADMIN_FORBIDDEN, "仅超级管理员可导出明文");
            }
            Map<String, Object> pwdRow = support.xmlOne("admin.auth.changePassword_2", adminId);
            String pwd = AdminSupport.str(body, "password");
            if (!StringUtils.hasText(pwd) || pwdRow == null || pwdRow.get("password") == null
                    || !encoder.matches(pwd, String.valueOf(pwdRow.get("password")))) {
                throw new BizException(ErrorCode.BAD_REQUEST, "明文导出需通过管理员密码二次验证");
            }
            includePii = true;
        }
        Map<String, Object> params = new LinkedHashMap<>();
        String keyword = AdminSupport.str(body, "keyword");
        params.put("keyword", keyword);
        params.put("status", AdminSupport.intVal(body, "status"));
        params.put("realNameStatus", AdminSupport.intVal(body, "realNameStatus"));
        params.put("cityCode", AdminSupport.str(body, "cityCode"));
        params.put("startDate", AdminSupport.str(body, "startDate"));
        params.put("endDate", AdminSupport.str(body, "endDate"));
        params.put("limit", 5000);
        long total = support.xmlCount("admin.user.exportSeekers_count", params);
        List<Map<String, Object>> list = support.xmlList("admin.user.exportSeekers_list", params);
        List<List<Object>> rows = new ArrayList<>();
        for (Map<String, Object> r : list) {
            Object cipher = r.get("phoneCipher");
            String phone = includePii
                    ? support.decryptCipher(cipher == null ? null : String.valueOf(cipher))
                    : support.maskCipher(cipher == null ? null : String.valueOf(cipher));
            List<Object> row = new ArrayList<>();
            row.add(r.get("id"));
            row.add(r.get("userNo"));
            row.add(r.get("nickname"));
            row.add(phone);
            row.add(label(r.get("gender"), GENDERS));
            row.add(label(r.get("realNameStatus"), REAL_NAME_STATUS));
            row.add(label(r.get("status"), USER_STATUS));
            row.add(r.get("currentCityCode"));
            row.add(r.get("registerChannel"));
            row.add(r.get("lastActiveAt"));
            row.add(r.get("createdAt"));
            rows.add(row);
        }
        byte[] data = XlsxWriter.write(java.util.Collections.singletonList(XlsxWriter.sheet("求职者",
                java.util.Arrays.asList("ID", "用户编号", "昵称", "手机号", "性别", "实名状态", "状态", "城市编码", "注册渠道", "最近活跃", "注册时间"),
                rows)));
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        support.audit("seeker_export", "导出求职者 plain=" + includePii + " rows=" + rows.size() + " total=" + total
                + " keyword=" + (keyword == null ? "" : keyword)
                + " status=" + params.get("status") + " realNameStatus=" + params.get("realNameStatus")
                + " cityCode=" + (params.get("cityCode") == null ? "" : params.get("cityCode"))
                + " startDate=" + (params.get("startDate") == null ? "" : params.get("startDate"))
                + " endDate=" + (params.get("endDate") == null ? "" : params.get("endDate")));
        return ExportSupport.xlsx("seekers_export_" + stamp + ".xlsx", "求职者导出_" + stamp + ".xlsx", data);
    }

    // ------------------------------------------------------------------ 招聘者

    @GetMapping("/users/recruiters")
    @RequirePerm("user:recruiter:list")
    public Result<Map<String, Object>> recruiters(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("keyword", AdminSupport.str(q, "keyword"));
        params.put("verifyStatus", AdminSupport.intVal(q, "verifyStatus"));
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("companyId", AdminSupport.longVal(q, "companyId"));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        return Result.ok(support.pageXml("admin.user.recruiters_count", "admin.user.recruiters_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @GetMapping("/users/recruiters/{id}")
    @RequirePerm("user:recruiter:list")
    public Result<Map<String, Object>> recruiterDetail(@PathVariable Long id) {
        Map<String, Object> r = support.xmlOne("admin.user.recruiterDetail_4", id);
        if (r == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "招聘者不存在");
        }
        Object cipher = r.remove("phoneCipher");
        r.put("phone", support.maskCipher(cipher == null ? null : String.valueOf(cipher)));
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("jobCount", support.xmlCount("admin.user.recruiterDetail_3", id));
        stats.put("onlineJobCount", support.xmlCount("admin.user.recruiterDetail_2", id));
        stats.put("conversationCount", support.xmlCount("admin.user.recruiterDetail_1", id));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("recruiter", r);
        out.put("stats", stats);
        return Result.ok(out);
    }

    @PutMapping("/users/recruiters/{id}/status")
    @RequirePerm("user:recruiter:status")
    public Result<Map<String, Object>> recruiterStatus(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        Map<String, Object> r = support.xmlOne("admin.user.recruiterStatus_4", id);
        if (r == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "招聘者不存在");
        }
        Integer status = AdminSupport.intVal(b, "status");
        if (status == null || status < 0 || status > 2) {
            throw new BizException(ErrorCode.BAD_REQUEST, "status 仅支持 0正常/1禁用/2注销");
        }
        String reason = AdminSupport.strOr(b, "reason", "管理员调整招聘者状态");
        support.xmlUpdate("admin.user.recruiterStatus_3", status, id);
        if (status != 0) {
            support.xmlUpdate("admin.user.recruiterStatus_2", AdminSupport.longVal(r.get("userId")), reason, UserContext.requireUserId());
        }
        Long userId = AdminSupport.longVal(r.get("userId"));
        notifyUser(userId, 2, status == 0 ? "您的招聘者账号已恢复正常。" : "您的招聘者账号已被限制：" + reason, "recruiter_status", String.valueOf(id));
        return Result.ok(support.xmlOne("admin.user.recruiterStatus_1", id));
    }

    // ------------------------------------------------------------------ 处罚记录

    @GetMapping("/punishments")
    @RequirePerm("user:punishment:list")
    public Result<Map<String, Object>> punishments(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("userId", AdminSupport.longVal(q, "userId"));
        params.put("userRole", AdminSupport.intVal(q, "userRole"));
        params.put("punishType", AdminSupport.intVal(q, "punishType"));
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        return Result.ok(support.pageXml("admin.user.punishments_count", "admin.user.punishments_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/punishments")
    @RequirePerm("user:punishment:list")
    public Result<Map<String, Object>> createPunishment(@RequestBody Map<String, Object> b) {
        Long userId = AdminSupport.longVal(b.get("userId"));
        if (userId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "userId 不能为空");
        }
        int userRole = AdminSupport.intVal(b, "userRole", 1);
        int punishType = AdminSupport.intVal(b, "punishType", 1);
        String reason = AdminSupport.require(b, "reason", "处罚原因");
        Timestamp endAt = parseTs(AdminSupport.str(b, "endAt"));
        Long id = support.xmlInsert("admin.user.createPunishment_4", userId, userRole, punishType, reason, endAt, AdminSupport.longVal(b.get("relatedReportId")), UserContext.requireUserId());
        if (punishType == 4) {
            if (userRole == 1) {
                support.xmlUpdate("admin.user.createPunishment_3", endAt, userId);
            } else {
                support.xmlUpdate("admin.user.createPunishment_2", userId);
            }
        }
        notifyUser(userId, userRole, "您收到一条平台处罚：" + reason, "punishment", String.valueOf(id));
        return Result.ok(support.xmlOne("admin.user.createPunishment_1", id));
    }

    @PostMapping("/punishments/{id}/revoke")
    @RequirePerm("user:punishment:revoke")
    public Result<Map<String, Object>> revokePunishment(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> b) {
        Map<String, Object> p = support.xmlOne("admin.user.revokePunishment_5", id);
        if (p == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "处罚记录不存在");
        }
        if (AdminSupport.intVal(p, "status", 1) != 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该处罚已解除");
        }
        support.xmlUpdate("admin.user.revokePunishment_4", b == null ? null : AdminSupport.str(b, "reason"), id);
        int userRole = AdminSupport.intVal(p, "userRole", 1);
        Long userId = AdminSupport.longVal(p.get("userId"));
        if (AdminSupport.intVal(p, "punishType", 1) == 4) {
            if (userRole == 1) {
                support.xmlUpdate("admin.user.revokePunishment_3", userId);
            } else {
                support.xmlUpdate("admin.user.revokePunishment_2", userId);
            }
        }
        notifyUser(userId, userRole, "您的处罚已被解除。", "punishment_revoke", String.valueOf(id));
        return Result.ok(support.xmlOne("admin.user.revokePunishment_1", id));
    }

    // ------------------------------------------------------------------ 意见反馈

    @GetMapping("/feedback")
    @RequirePerm("cms:feedback:list")
    public Result<Map<String, Object>> feedback(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("userRole", AdminSupport.intVal(q, "userRole"));
        params.put("keyword", AdminSupport.str(q, "keyword"));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        return Result.ok(support.pageXml("admin.user.feedback_count", "admin.user.feedback_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/feedback/{id}/reply")
    @RequirePerm("cms:feedback:list")
    public Result<Map<String, Object>> replyFeedback(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        Map<String, Object> fb = support.xmlOne("admin.user.replyFeedback_3", id);
        if (fb == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "反馈不存在");
        }
        String reply = AdminSupport.require(b, "reply", "回复内容");
        support.xmlUpdate("admin.user.replyFeedback_2", reply, UserContext.requireUserId(), id);
        notifyUser(AdminSupport.longVal(fb.get("userId")), AdminSupport.intVal(fb, "userRole", 1),
                "您的反馈已收到回复：" + reply, "feedback", String.valueOf(id));
        return Result.ok(support.xmlOne("admin.user.replyFeedback_1", id));
    }

    // ------------------------------------------------------------------ 工具

    private void notifyUser(Long userId, int userRole, String content, String bizType, String bizId) {
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("content", content);
        remoteClient.notifyUser(userId, userRole, "IN_APP_SYSTEM_NOTICE", vars, bizType, bizId);
    }

    private void maskPhones(Object listObj) {
        if (!(listObj instanceof List)) {
            return;
        }
        for (Object o : (List<?>) listObj) {
            if (o instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> m = (Map<String, Object>) o;
                Object cipher = m.remove("phoneCipher");
                m.put("phone", support.maskCipher(cipher == null ? null : String.valueOf(cipher)));
            }
        }
    }

    private static Timestamp parseTs(String s) {
        if (!StringUtils.hasText(s)) {
            return null;
        }
        try {
            String v = s.trim().replace('T', ' ');
            if (v.length() == 10) {
                v = v + " 23:59:59";
            }
            if (v.length() == 16) {
                v = v + ":00";
            }
            return Timestamp.valueOf(v);
        } catch (Exception e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "时间格式不合法");
        }
    }
}
