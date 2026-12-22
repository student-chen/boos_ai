package com.bossai.admin.controller;

import com.bossai.admin.security.RequirePerm;
import com.bossai.admin.support.AdminSupport;
import com.bossai.admin.support.RemoteClient;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import com.bossai.common.web.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/v1")
@RequiredArgsConstructor
public class AdminCompanyController {

    private final AdminSupport support;
    private final RemoteClient remoteClient;

    // ------------------------------------------------------------------ 企业认证审核

    @GetMapping("/companies/audits")
    @RequirePerm("company:audit:list")
    public Result<Map<String, Object>> audits(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("companyId", AdminSupport.longVal(q, "companyId"));
        params.put("keyword", AdminSupport.str(q, "keyword"));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        return Result.ok(support.pageXml("admin.company.audits_count", "admin.company.audits_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @GetMapping("/companies/audits/{id}")
    @RequirePerm("company:audit:list")
    public Result<Map<String, Object>> auditDetail(@PathVariable Long id) {
        Map<String, Object> audit = support.xmlOne("admin.company.auditDetail_5", id);
        if (audit == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "审核记录不存在");
        }
        Long companyId = AdminSupport.longVal(audit.get("companyId"));
        Map<String, Object> company = support.xmlOne("admin.company.auditDetail_4", companyId);
        List<Map<String, Object>> history = support.xmlList("admin.company.auditDetail_3", companyId);
        List<Map<String, Object>> members = support.xmlList("admin.company.auditDetail_2", companyId);
        for (Map<String, Object> m : members) {
            Object cipher = m.remove("phoneCipher");
            m.put("phone", support.maskCipher(cipher == null ? null : String.valueOf(cipher)));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("audit", audit);
        out.put("company", company);
        out.put("history", history);
        out.put("members", members);
        out.put("jobCount", support.xmlCount("admin.company.auditDetail_1", companyId));
        return Result.ok(out);
    }

    @PostMapping("/companies/audits/{id}/approve")
    @RequirePerm("company:audit:review")
    public Result<Map<String, Object>> approveAudit(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> b) {
        Map<String, Object> audit = requirePendingAudit(id);
        Long companyId = AdminSupport.longVal(audit.get("companyId"));
        String remark = b == null ? null : AdminSupport.str(b, "remark");
        int n = support.xmlUpdate("admin.company.approveAudit_5", UserContext.requireUserId(), remark, id);
        if (n == 0) {
            throw new BizException(ErrorCode.AUDIT_STATUS_CHANGED, "审核状态已变更，请刷新后重试");
        }
        support.xmlUpdate("admin.company.approveAudit_4", remark, companyId);
        support.xmlUpdate("admin.company.approveAudit_3", companyId);
        Map<String, Object> company = support.xmlOne("admin.company.approveAudit_2", companyId);
        notify(company, "企业认证", "通过", remark);
        return Result.ok(support.xmlOne("admin.company.approveAudit_1", id));
    }

    @PostMapping("/companies/audits/{id}/reject")
    @RequirePerm("company:audit:review")
    public Result<Map<String, Object>> rejectAudit(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> b) {
        requirePendingAudit(id);
        String remark = b == null ? null : AdminSupport.str(b, "remark");
        if (remark == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "驳回原因不能为空");
        }
        Map<String, Object> audit = support.xmlOne("admin.company.rejectAudit_5", id);
        Long companyId = AdminSupport.longVal(audit.get("companyId"));
        int n = support.xmlUpdate("admin.company.rejectAudit_4", UserContext.requireUserId(), remark, id);
        if (n == 0) {
            throw new BizException(ErrorCode.AUDIT_STATUS_CHANGED, "审核状态已变更，请刷新后重试");
        }
        support.xmlUpdate("admin.company.rejectAudit_3", remark, companyId);
        Map<String, Object> company = support.xmlOne("admin.company.rejectAudit_2", companyId);
        notify(company, "企业认证", "驳回", remark);
        return Result.ok(support.xmlOne("admin.company.rejectAudit_1", id));
    }

    private Map<String, Object> requirePendingAudit(Long id) {
        Map<String, Object> audit = support.xmlOne("admin.company.requirePendingAudit_1", id);
        if (audit == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "审核记录不存在");
        }
        if (AdminSupport.intVal(audit, "status", 0) != 1) {
            throw new BizException(ErrorCode.AUDIT_STATUS_CHANGED, "该记录已审核，请刷新后重试");
        }
        return audit;
    }

    private void notify(Map<String, Object> company, String bizName, String result, String remark) {
        if (company == null) {
            return;
        }
        Long userId = AdminSupport.longVal(company.get("createdBy"));
        if (userId == null) {
            userId = AdminSupport.longVal(support.xmlScalar("admin.company.notify_1", Long.class, company.get("id")));
        }
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("bizName", bizName + "（" + company.get("name") + "）");
        vars.put("result", result);
        vars.put("remark", remark == null ? "" : remark);
        // 通知服务按 (templateCode, bizType, bizId) 去重，bizId 需区分同一企业的每次审核结果（驳回后重提再通过）
        remoteClient.notifyUser(userId, 2, "IN_APP_AUDIT_RESULT", vars, "company_audit",
                company.get("id") + ":" + System.currentTimeMillis());
    }

    // ------------------------------------------------------------------ 企业库

    @GetMapping("/companies")
    @RequirePerm("company:list")
    public Result<Map<String, Object>> companies(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("keyword", AdminSupport.str(q, "keyword"));
        params.put("verifyStatus", AdminSupport.intVal(q, "verifyStatus"));
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("industryCode", AdminSupport.str(q, "industryCode"));
        params.put("cityCode", AdminSupport.str(q, "cityCode"));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        return Result.ok(support.pageXml("admin.company.companies_count", "admin.company.companies_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @GetMapping("/companies/{id}")
    @RequirePerm("company:list")
    public Result<Map<String, Object>> companyDetail(@PathVariable Long id) {
        Map<String, Object> company = support.xmlOne("admin.company.companyDetail_7", id);
        if (company == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "企业不存在");
        }
        List<Map<String, Object>> members = support.xmlList("admin.company.companyDetail_6", id);
        for (Map<String, Object> m : members) {
            Object cipher = m.remove("phoneCipher");
            m.put("phone", support.maskCipher(cipher == null ? null : String.valueOf(cipher)));
        }
        List<Map<String, Object>> audits = support.xmlList("admin.company.companyDetail_5", id);
        List<Map<String, Object>> jobs = support.xmlList("admin.company.companyDetail_4", id);
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("jobCount", support.xmlCount("admin.company.companyDetail_3", id));
        stats.put("onlineJobCount", support.xmlCount("admin.company.companyDetail_2", id));
        stats.put("reportCount", support.xmlCount("admin.company.companyDetail_1", id));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("company", company);
        out.put("members", members);
        out.put("audits", audits);
        out.put("jobs", jobs);
        out.put("stats", stats);
        return Result.ok(out);
    }

    @PutMapping("/companies/{id}/status")
    @RequirePerm("company:status")
    public Result<Map<String, Object>> companyStatus(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        Map<String, Object> company = support.xmlOne("admin.company.companyStatus_3", id);
        if (company == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "企业不存在");
        }
        Integer status = AdminSupport.intVal(b, "status");
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "status 仅支持 0正常/1禁用");
        }
        String reason = AdminSupport.strOr(b, "reason", status == 1 ? "企业被平台禁用" : "企业恢复启用");
        support.xmlUpdate("admin.company.companyStatus_2", status, id);
        int offline = 0;
        if (status == 1) {
            offline = forceOfflineJobs(id, reason);
            List<Map<String, Object>> members = support.xmlList("admin.company.companyStatus_1", id);
            for (Map<String, Object> m : members) {
                try {
                    remoteClient.imPost("/internal/v1/im/kick/" + m.get("userId"), null);
                } catch (Exception ignored) {
                }
            }
        }
        return Result.ok(single(id, "offlineJobs", offline));
    }

    @PutMapping("/companies/{id}/verify")
    @RequirePerm("company:status")
    public Result<Map<String, Object>> companyVerify(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        if (support.xmlCount("admin.company.companyVerify_4", id) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "企业不存在");
        }
        Integer verify = AdminSupport.intVal(b, "verifyStatus");
        if (verify == null || verify < 0 || verify > 3) {
            throw new BizException(ErrorCode.BAD_REQUEST, "verifyStatus 仅支持 0-3");
        }
        String remark = AdminSupport.strOr(b, "remark", "管理员调整认证状态");
        support.xmlUpdate("admin.company.companyVerify_3", verify, remark, verify, id);
        support.xmlUpdate("admin.company.companyVerify_2", verify == 2 ? 1 : 0, id);
        return Result.ok(support.xmlOne("admin.company.companyVerify_1", id));
    }

    @PostMapping("/companies/{id}/force-offline-jobs")
    @RequirePerm("company:force-offline")
    public Result<Map<String, Object>> forceOfflineCompanyJobs(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> b) {
        Map<String, Object> company = support.xmlOne("admin.company.forceOfflineCompanyJobs_1", id);
        if (company == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "企业不存在");
        }
        String reason = b == null ? null : AdminSupport.str(b, "reason");
        if (reason == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "下架原因不能为空");
        }
        int offline = forceOfflineJobs(id, reason);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("companyId", id);
        out.put("offlineJobs", offline);
        return Result.ok(out);
    }

    private int forceOfflineJobs(Long companyId, String reason) {
        List<Map<String, Object>> jobs = support.xmlList("admin.company.forceOfflineJobs_3", companyId);
        int count = 0;
        for (Map<String, Object> job : jobs) {
            Long jobId = AdminSupport.longVal(job.get("id"));
            int n = support.xmlUpdate("admin.company.forceOfflineJobs_2", reason, jobId);
            if (n > 0) {
                count++;
                support.xmlUpdate("admin.company.forceOfflineJobs_1", jobId, "FORCE_OFFLINE", 2, UserContext.requireUserId(), reason, AdminSupport.toJson(job));
            }
        }
        return count;
    }

    private Map<String, Object> single(Long id, String extraKey, Object extraVal) {
        Map<String, Object> company = support.xmlOne("admin.company.single_1", id);
        if (company != null) {
            company.put(extraKey, extraVal);
        }
        return company;
    }
}
