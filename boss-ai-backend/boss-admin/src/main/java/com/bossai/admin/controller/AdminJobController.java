package com.bossai.admin.controller;

import com.bossai.admin.security.RequirePerm;
import com.bossai.admin.support.AdminSupport;
import com.bossai.admin.support.RemoteClient;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import com.bossai.common.web.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/v1")
@RequiredArgsConstructor
public class AdminJobController {

    private final AdminSupport support;
    private final RemoteClient remoteClient;

    // ------------------------------------------------------------------ 职位审核

    @GetMapping("/jobs/audits")
    @RequirePerm("job:audit:list")
    public Result<Map<String, Object>> jobAudits(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("status", AdminSupport.intVal(q, "status", 1));
        params.put("companyId", AdminSupport.longVal(q, "companyId"));
        params.put("keyword", AdminSupport.str(q, "keyword"));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        return Result.ok(support.pageXml("admin.job.jobAudits_count", "admin.job.jobAudits_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @GetMapping("/jobs/audits/{id}")
    @RequirePerm("job:audit:list")
    public Result<Map<String, Object>> jobAuditDetail(@PathVariable Long id) {
        return Result.ok(jobDetail(id));
    }

    @PostMapping("/jobs/audits/{id}/approve")
    @RequirePerm("job:audit:review")
    public Result<Map<String, Object>> approveJob(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> b) {
        Map<String, Object> job = requireJob(id);
        if (AdminSupport.intVal(job, "status", 0) != 1) {
            throw new BizException(ErrorCode.AUDIT_STATUS_CHANGED, "职位状态已变更，请刷新后重试");
        }
        int days = configInt("job.online.days", 30);
        String remark = b == null ? null : AdminSupport.str(b, "remark");
        int n = support.xmlUpdate("admin.job.approveJob_2", remark, days, id);
        if (n == 0) {
            throw new BizException(ErrorCode.AUDIT_STATUS_CHANGED, "职位状态已变更，请刷新后重试");
        }
        writeJobLog(id, "APPROVE", remark, job);
        notifyJobOwner(job, "通过", remark);
        return Result.ok(support.xmlOne("admin.job.approveJob_1", id));
    }

    @PostMapping("/jobs/audits/{id}/reject")
    @RequirePerm("job:audit:review")
    public Result<Map<String, Object>> rejectJob(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> b) {
        Map<String, Object> job = requireJob(id);
        if (AdminSupport.intVal(job, "status", 0) != 1) {
            throw new BizException(ErrorCode.AUDIT_STATUS_CHANGED, "职位状态已变更，请刷新后重试");
        }
        String remark = b == null ? null : AdminSupport.str(b, "remark");
        if (remark == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "驳回原因不能为空");
        }
        int n = support.xmlUpdate("admin.job.rejectJob_2", remark, id);
        if (n == 0) {
            throw new BizException(ErrorCode.AUDIT_STATUS_CHANGED, "职位状态已变更，请刷新后重试");
        }
        writeJobLog(id, "REJECT", remark, job);
        notifyJobOwner(job, "驳回", remark);
        return Result.ok(support.xmlOne("admin.job.rejectJob_1", id));
    }

    // ------------------------------------------------------------------ 全量职位

    @GetMapping("/jobs")
    @RequirePerm("job:list")
    public Result<Map<String, Object>> jobs(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("keyword", AdminSupport.str(q, "keyword"));
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("companyId", AdminSupport.longVal(q, "companyId"));
        params.put("cityCode", AdminSupport.str(q, "cityCode"));
        params.put("categoryId", AdminSupport.longVal(q, "categoryId"));
        params.put("top", support.boolVal(q, "top", false));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        return Result.ok(support.pageXml("admin.job.jobs_count", "admin.job.jobs_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @GetMapping("/jobs/{id}")
    @RequirePerm("job:list")
    public Result<Map<String, Object>> jobGet(@PathVariable Long id) {
        return Result.ok(jobDetail(id));
    }

    @PostMapping("/jobs/{id}/force-offline")
    @RequirePerm("job:force")
    public Result<Map<String, Object>> forceOffline(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> b) {
        Map<String, Object> job = requireJob(id);
        String reason = b == null ? null : AdminSupport.str(b, "reason");
        if (reason == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "下架原因不能为空");
        }
        int status = AdminSupport.intVal(job, "status", 0);
        if (status == 4 || status == 5 || status == 6) {
            throw new BizException(ErrorCode.BAD_REQUEST, "职位已是下线/关闭/过期状态");
        }
        support.xmlUpdate("admin.job.forceOffline_2", reason, id);
        writeJobLog(id, "FORCE_OFFLINE", reason, job);
        notifyJobOwner(job, "强制下架", reason);
        return Result.ok(support.xmlOne("admin.job.forceOffline_1", id));
    }

    @PostMapping("/jobs/{id}/restore")
    @RequirePerm("job:force")
    public Result<Map<String, Object>> restore(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> b) {
        Map<String, Object> job = requireJob(id);
        String reason = b == null ? null : AdminSupport.str(b, "reason");
        int days = configInt("job.online.days", 30);
        support.xmlUpdate("admin.job.restore_2", reason, days, id);
        writeJobLog(id, "RESTORE", reason, job);
        return Result.ok(support.xmlOne("admin.job.restore_1", id));
    }

    @PostMapping("/jobs/{id}/top")
    @RequirePerm("job:top")
    public Result<Map<String, Object>> top(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> b) {
        Map<String, Object> job = requireJob(id);
        Timestamp topUntil = b == null ? null : parseTs(AdminSupport.str(b, "topUntil"));
        boolean cancel = b != null && b.get("topUntil") == null;
        if (!cancel && topUntil == null) {
            topUntil = Timestamp.valueOf(LocalDateTime.now().plusDays(7));
        }
        if (cancel) {
            support.xmlUpdate("admin.job.top_3", id);
        } else {
            support.xmlUpdate("admin.job.top_2", topUntil, id);
        }
        writeJobLog(id, cancel ? "UNTOP" : "TOP", cancel ? null : "置顶至 " + topUntil, job);
        return Result.ok(support.xmlOne("admin.job.top_1", id));
    }

    // ------------------------------------------------------------------ 职位分类

    @GetMapping("/job-categories")
    @RequirePerm("job:category:list")
    public Result<Object> categories(@RequestParam(required = false) String tree) {
        List<Map<String, Object>> rows = support.xmlList("admin.job.categories_1");
        if ("false".equalsIgnoreCase(tree) || "0".equals(tree)) {
            return Result.ok(rows);
        }
        return Result.ok(AdminSupport.tree(rows, "id", "parentId", "children"));
    }

    @PostMapping("/job-categories")
    @RequirePerm("job:category:edit")
    public Result<Map<String, Object>> createCategory(@RequestBody Map<String, Object> b) {
        String name = AdminSupport.require(b, "name", "分类名称");
        Long parentId = AdminSupport.longVal(b.get("parentId"));
        String code = AdminSupport.str(b, "code");
        if (code == null) {
            code = "cat_" + System.currentTimeMillis();
        }
        if (support.xmlCount("admin.job.createCategory_3", code) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "分类编码已存在");
        }
        int level = AdminSupport.intVal(b, "level", parentId == null || parentId == 0 ? 1 : 2);
        Long id = support.xmlInsert("admin.job.createCategory_2", parentId == null ? 0L : parentId, code, name, level, AdminSupport.strOr(b, "icon", ""), AdminSupport.intVal(b, "sort", 0), AdminSupport.intVal(b, "status", 0));
        return Result.ok(support.xmlOne("admin.job.createCategory_1", id));
    }

    @PutMapping("/job-categories/{id}")
    @RequirePerm("job:category:edit")
    public Result<Map<String, Object>> updateCategory(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireCategory(id);
        support.xmlUpdate("admin.job.updateCategory_2", AdminSupport.str(b, "name"), AdminSupport.str(b, "icon"), AdminSupport.intVal(b, "sort"), AdminSupport.longVal(b.get("parentId")), AdminSupport.intVal(b, "status"), id);
        return Result.ok(support.xmlOne("admin.job.updateCategory_1", id));
    }

    @PutMapping("/job-categories/{id}/status")
    @RequirePerm("job:category:edit")
    public Result<Map<String, Object>> categoryStatus(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireCategory(id);
        Integer status = AdminSupport.intVal(b, "status");
        if (status == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "status 不能为空");
        }
        support.xmlUpdate("admin.job.categoryStatus_2", status, id);
        return Result.ok(support.xmlOne("admin.job.categoryStatus_1", id));
    }

    @DeleteMapping("/job-categories/{id}")
    @RequirePerm("job:category:edit")
    public Result<Void> deleteCategory(@PathVariable Long id) {
        requireCategory(id);
        if (support.xmlCount("admin.job.deleteCategory_3", id) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "存在子分类，无法删除");
        }
        if (support.xmlCount("admin.job.deleteCategory_2", id) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该分类下仍有职位使用，无法删除");
        }
        support.xmlUpdate("admin.job.deleteCategory_1", id);
        return Result.ok();
    }

    // ------------------------------------------------------------------ 简历抽检

    @GetMapping("/resumes/inspect")
    @RequirePerm("risk:resume:inspect")
    public Result<Map<String, Object>> resumeInspect(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("keyword", AdminSupport.str(q, "keyword"));
        params.put("userId", AdminSupport.longVal(q, "userId"));
        params.put("hasReport", support.boolVal(q, "hasReport", false));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        Map<String, Object> page = support.pageXml("admin.job.resumeInspect_count", "admin.job.resumeInspect_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize"));
        maskList((List<?>) page.get("list"), "phoneCipher", "phone");
        return Result.ok(page);
    }

    // ------------------------------------------------------------------ 举报工单

    @GetMapping("/reports")
    @RequirePerm("risk:report:list")
    public Result<Map<String, Object>> reports(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("targetType", AdminSupport.intVal(q, "targetType"));
        params.put("reasonCode", AdminSupport.str(q, "reasonCode"));
        params.put("keyword", AdminSupport.str(q, "keyword"));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        return Result.ok(support.pageXml("admin.job.reports_count", "admin.job.reports_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @GetMapping("/reports/{id}")
    @RequirePerm("risk:report:list")
    public Result<Map<String, Object>> reportDetail(@PathVariable Long id) {
        Map<String, Object> report = requireReport(id);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("report", report);
        out.put("target", reportTarget(report));
        out.put("punishments", support.xmlList("admin.job.reportDetail_2", id));
        out.put("ownerHistory", support.xmlList("admin.job.reportDetail_1", AdminSupport.longVal(report.get("targetOwnerId"))));
        return Result.ok(out);
    }

    @PostMapping("/reports/{id}/accept")
    @RequirePerm("risk:report:handle")
    public Result<Map<String, Object>> acceptReport(@PathVariable Long id) {
        Map<String, Object> report = requireReport(id);
        if (AdminSupport.intVal(report, "status", 0) != 0) {
            throw new BizException(ErrorCode.REPORT_HANDLED, "该工单已被处理或受理");
        }
        int n = support.xmlUpdate("admin.job.acceptReport_2", UserContext.requireUserId(), id);
        if (n == 0) {
            throw new BizException(ErrorCode.REPORT_HANDLED, "该工单已被处理或受理");
        }
        return Result.ok(support.xmlOne("admin.job.acceptReport_1", id));
    }

    @PostMapping("/reports/{id}/handle")
    @RequirePerm("risk:report:handle")
    public Result<Map<String, Object>> handleReport(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        Map<String, Object> report = requireReport(id);
        int cur = AdminSupport.intVal(report, "status", 0);
        if (cur == 2 || cur == 3) {
            throw new BizException(ErrorCode.REPORT_HANDLED, "该工单已处理完成");
        }
        String action = AdminSupport.require(b, "action", "处理动作").toLowerCase();
        String reason = AdminSupport.require(b, "reason", "处理说明");
        int durationHours = AdminSupport.intVal(b, "durationHours", 72);
        Long ownerId = AdminSupport.longVal(report.get("targetOwnerId"));
        Long targetId = AdminSupport.longVal(report.get("targetId"));
        int reportType = AdminSupport.intVal(report, "targetType", 1);
        int ownerRole = AdminSupport.intVal(b, "targetRole", 0);
        if (ownerRole == 0) {
            if (reportType == 4) {
                Map<String, Object> msg = targetId == null ? null : support.xmlOne("admin.job.reportTarget_5", targetId);
                ownerRole = msg != null && AdminSupport.intVal(msg, "senderRole", 1) == 2 ? 2 : 1;
            } else {
                ownerRole = reportType == 2 ? 2 : 1;
            }
        }
        Integer handleStatus = 2;
        Long punishmentId = null;

        switch (action) {
            case "dismiss":
                handleStatus = 3;
                break;
            case "warning":
            case "mute":
            case "restrict":
            case "ban_user": {
                int punishType = "warning".equals(action) ? 1 : "mute".equals(action) ? 2 : "restrict".equals(action) ? 3 : 4;
                if (ownerId == null) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "工单缺少被举报人信息，无法执行处罚");
                }
                Timestamp endAt = punishType == 1 ? null : Timestamp.valueOf(LocalDateTime.now().plusHours(durationHours));
                int role = "ban_user".equals(action) && AdminSupport.intVal(report, "targetType", 1) == 2 ? 2 : ownerRole;
                punishmentId = support.xmlInsert("admin.job.handleReport_11", ownerId, role, punishType, reason, endAt, id, UserContext.requireUserId());
                if (punishType == 4) {
                    if (role == 1) {
                        support.xmlUpdate("admin.job.handleReport_10", endAt, ownerId);
                    } else {
                        support.xmlUpdate("admin.job.handleReport_9", ownerId);
                    }
                }
                break;
            }
            case "force_offline_job": {
                Long jobId = AdminSupport.longVal(b.get("jobId"));
                if (jobId == null && AdminSupport.intVal(report, "targetType", 1) == 1) {
                    jobId = targetId;
                }
                if (jobId == null) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "请指定要下架的职位");
                }
                Map<String, Object> job = support.xmlOne("admin.job.handleReport_8", jobId);
                if (job == null) {
                    throw new BizException(ErrorCode.NOT_FOUND, "职位不存在");
                }
                support.xmlUpdate("admin.job.handleReport_7", reason, jobId);
                writeJobLog(jobId, "FORCE_OFFLINE", reason, job);
                break;
            }
            case "disable_company": {
                Long companyId = AdminSupport.longVal(b.get("companyId"));
                if (companyId == null && AdminSupport.intVal(report, "targetType", 1) == 2) {
                    companyId = targetId;
                }
                if (companyId == null) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "请指定要禁用的企业");
                }
                support.xmlUpdate("admin.job.handleReport_6", companyId);
                for (Map<String, Object> job : support.xmlList("admin.job.handleReport_5", companyId)) {
                    Long jid = AdminSupport.longVal(job.get("id"));
                    support.xmlUpdate("admin.job.handleReport_4", reason, jid);
                    writeJobLog(jid, "FORCE_OFFLINE", reason, job);
                }
                break;
            }
            default:
                throw new BizException(ErrorCode.BAD_REQUEST, "不支持的处理动作：" + action);
        }

        int n = support.xmlUpdate("admin.job.handleReport_3", handleStatus, UserContext.requireUserId(), action.toUpperCase(), reason, id);
        if (n == 0) {
            throw new BizException(ErrorCode.REPORT_HANDLED, "该工单已处理完成");
        }
        if (ownerId != null && !"dismiss".equals(action)) {
            notify(ownerId, ownerRole, "您因被举报（" + report.get("reportNo") + "）受到平台处理：" + reason, "report_handle", String.valueOf(id));
        }
        boolean notifyReporter = !"false".equalsIgnoreCase(String.valueOf(b.get("notifyReporter")));
        if (notifyReporter) {
            Long reporterId = AdminSupport.longVal(report.get("reporterId"));
            int reporterRole = AdminSupport.intVal(report, "reporterRole", 1);
            notify(reporterId, reporterRole, "您提交的举报（" + report.get("reportNo") + "）已处理：" + ("dismiss".equals(action) ? "经核实不成立" : reason),
                    "report_result", String.valueOf(id));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("report", support.xmlOne("admin.job.handleReport_2", id));
        if (punishmentId != null) {
            out.put("punishment", support.xmlOne("admin.job.handleReport_1", punishmentId));
        }
        return Result.ok(out);
    }

    // ------------------------------------------------------------------ 敏感词

    @GetMapping("/sensitive-words")
    @RequirePerm("risk:sensitive:list")
    public Result<Map<String, Object>> sensitiveWords(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("keyword", AdminSupport.str(q, "keyword"));
        params.put("wordType", AdminSupport.intVal(q, "wordType"));
        params.put("action", AdminSupport.intVal(q, "action"));
        params.put("status", AdminSupport.intVal(q, "status"));
        return Result.ok(support.pageXml("admin.job.sensitiveWords_count", "admin.job.sensitiveWords_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/sensitive-words")
    @RequirePerm("risk:sensitive:edit")
    public Result<Map<String, Object>> createWord(@RequestBody Map<String, Object> b) {
        String word = AdminSupport.require(b, "word", "敏感词");
        if (support.xmlCount("admin.job.createWord_3", word) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "敏感词已存在");
        }
        Long id = support.xmlInsert("admin.job.createWord_2", word, AdminSupport.intVal(b, "wordType", 1), AdminSupport.intVal(b, "action", 1), AdminSupport.intVal(b, "status", 0), AdminSupport.strOr(b, "remark", ""), UserContext.requireUserId());
        return Result.ok(support.xmlOne("admin.job.createWord_1", id));
    }

    @PutMapping("/sensitive-words/{id}")
    @RequirePerm("risk:sensitive:edit")
    public Result<Map<String, Object>> updateWord(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        if (support.xmlCount("admin.job.updateWord_3", id) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "敏感词不存在");
        }
        support.xmlUpdate("admin.job.updateWord_2", AdminSupport.str(b, "word"), AdminSupport.intVal(b, "wordType"), AdminSupport.intVal(b, "action"), AdminSupport.intVal(b, "status"), AdminSupport.str(b, "remark"), id);
        return Result.ok(support.xmlOne("admin.job.updateWord_1", id));
    }

    @DeleteMapping("/sensitive-words/{id}")
    @RequirePerm("risk:sensitive:edit")
    public Result<Void> deleteWord(@PathVariable Long id) {
        if (support.xmlCount("admin.job.deleteWord_2", id) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "敏感词不存在");
        }
        support.xmlUpdate("admin.job.deleteWord_1", id);
        return Result.ok();
    }

    @PostMapping("/sensitive-words/import")
    @RequirePerm("risk:sensitive:edit")
    public Result<Map<String, Object>> importWords(@RequestBody Map<String, Object> b) {
        String text = AdminSupport.str(b, "text");
        Object linesObj = b.get("words");
        List<String> lines = new ArrayList<>();
        if (text != null) {
            for (String line : text.split("\\r?\\n")) {
                if (StringUtils.hasText(line)) {
                    lines.add(line.trim());
                }
            }
        } else if (linesObj instanceof List) {
            for (Object o : (List<?>) linesObj) {
                if (o != null && StringUtils.hasText(String.valueOf(o))) {
                    lines.add(String.valueOf(o).trim());
                }
            }
        }
        int ok = 0;
        List<Map<String, Object>> failed = new ArrayList<>();
        for (String line : lines) {
            String[] parts = line.split("[,，\\t]");
            String word = parts[0] == null ? "" : parts[0].trim();
            Map<String, Object> fail = new LinkedHashMap<>();
            fail.put("line", line);
            if (word.isEmpty()) {
                fail.put("reason", "敏感词为空");
                failed.add(fail);
                continue;
            }
            int wordType = 1;
            int action = 1;
            try {
                if (parts.length > 1 && StringUtils.hasText(parts[1])) {
                    wordType = Integer.parseInt(parts[1].trim());
                }
                if (parts.length > 2 && StringUtils.hasText(parts[2])) {
                    action = Integer.parseInt(parts[2].trim());
                }
            } catch (NumberFormatException e) {
                fail.put("reason", "类型/动作必须为数字");
                failed.add(fail);
                continue;
            }
            if (wordType < 1 || wordType > 5 || action < 1 || action > 3) {
                fail.put("reason", "类型或动作超出范围");
                failed.add(fail);
                continue;
            }
            if (support.xmlCount("admin.job.importWords_2", word) > 0) {
                fail.put("reason", "敏感词已存在");
                failed.add(fail);
                continue;
            }
            support.xmlUpdate("admin.job.importWords_1", word, wordType, action, UserContext.requireUserId());
            ok++;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", lines.size());
        out.put("success", ok);
        out.put("failedCount", failed.size());
        out.put("failed", failed);
        return Result.ok(out);
    }

    // ------------------------------------------------------------------ 聊天质检

    @GetMapping("/chat-inspect/conversations")
    @RequirePerm("risk:chat:inspect")
    public Result<Map<String, Object>> conversations(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("keyword", AdminSupport.str(q, "keyword"));
        params.put("userId", AdminSupport.longVal(q, "userId"));
        params.put("recruiterId", AdminSupport.longVal(q, "recruiterId"));
        params.put("companyId", AdminSupport.longVal(q, "companyId"));
        params.put("reported", support.boolVal(q, "reported", false));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        Map<String, Object> page = support.pageXml("admin.job.conversations_count", "admin.job.conversations_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize"));
        auditLog("chat-inspect", "QUERY conversations", "/api/admin/v1/chat-inspect/conversations");
        return Result.ok(page);
    }

    @GetMapping("/chat-inspect/conversations/{convId}/messages")
    @RequirePerm("risk:chat:inspect")
    public Result<Map<String, Object>> conversationMessages(@PathVariable Long convId, @RequestParam Map<String, Object> q) {
        Map<String, Object> conv = support.xmlOne("admin.job.conversationMessages_2", convId);
        if (conv == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "会话不存在");
        }
        int pageSize = Math.min(AdminSupport.intVal(q, "pageSize", 200), 500);
        long beforeSeq = AdminSupport.longVal(q.get("beforeSeq")) == null ? Long.MAX_VALUE : AdminSupport.longVal(q.get("beforeSeq"));
        List<Map<String, Object>> rows = support.xmlList("admin.job.conversationMessages_1", convId, beforeSeq, pageSize);
        auditLog("chat-inspect", "VIEW conversation " + convId, "/api/admin/v1/chat-inspect/conversations/" + convId + "/messages");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("conversation", conv);
        out.put("messages", rows);
        return Result.ok(out);
    }

    // ------------------------------------------------------------------ 工具

    private Map<String, Object> jobDetail(Long id) {
        Map<String, Object> job = requireJob(id);
        Long companyId = AdminSupport.longVal(job.get("companyId"));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("job", job);
        out.put("company", support.xmlOne("admin.job.jobDetail_6", companyId));
        out.put("recruiter", support.xmlOne("admin.job.jobDetail_5", AdminSupport.longVal(job.get("recruiterId"))));
        out.put("auditLogs", support.xmlList("admin.job.jobDetail_4", id));
        out.put("reports", support.xmlList("admin.job.jobDetail_3", id));
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("applicationCount", support.xmlCount("admin.job.jobDetail_2", id));
        stats.put("conversationCount", support.xmlCount("admin.job.jobDetail_1", id));
        out.put("stats", stats);
        return out;
    }

    private Map<String, Object> requireJob(Long id) {
        Map<String, Object> job = support.xmlOne("admin.job.requireJob_1", id);
        if (job == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "职位不存在");
        }
        return job;
    }

    private void requireCategory(Long id) {
        if (support.xmlCount("admin.job.requireCategory_1", id) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "分类不存在");
        }
    }

    private void writeJobLog(Long jobId, String action, String remark, Map<String, Object> snapshot) {
        support.xmlUpdate("admin.job.writeJobLog_1", jobId, action, 2, UserContext.requireUserId(), remark, AdminSupport.toJson(snapshot));
    }

    private void notifyJobOwner(Map<String, Object> job, String result, String remark) {
        Long userId = AdminSupport.longVal(job.get("publisherId"));
        if (userId == null) {
            Map<String, Object> r = support.xmlOne("admin.job.notifyJobOwner_1", AdminSupport.longVal(job.get("recruiterId")));
            userId = r == null ? null : AdminSupport.longVal(r.get("userId"));
        }
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("bizName", "职位「" + job.get("title") + "」");
        vars.put("result", result);
        vars.put("remark", remark == null ? "" : remark);
        // 通知服务按 (templateCode, bizType, bizId) 去重，bizId 需区分同职位的每次审核结果（驳回后重提再通过）
        remoteClient.notifyUser(userId, 2, "IN_APP_AUDIT_RESULT", vars, "job_audit",
                job.get("id") + ":" + System.currentTimeMillis());
    }

    private Map<String, Object> requireReport(Long id) {
        Map<String, Object> report = support.xmlOne("admin.job.requireReport_1", id);
        if (report == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "举报工单不存在");
        }
        return report;
    }

    private Map<String, Object> reportTarget(Map<String, Object> report) {
        int type = AdminSupport.intVal(report, "targetType", 0);
        Long targetId = AdminSupport.longVal(report.get("targetId"));
        Map<String, Object> target = new LinkedHashMap<>();
        if (targetId == null) {
            return target;
        }
        if (type == 1) {
            target = support.xmlOne("admin.job.reportTarget_4", targetId);
        } else if (type == 2) {
            target = support.xmlOne("admin.job.reportTarget_3", targetId);
        } else if (type == 4) {
            target = support.xmlOne("admin.job.reportTarget_5", targetId);
        } else if (type == 3) {
            target = support.xmlOne("admin.job.reportTarget_2", targetId);
            if (target != null) {
                Object cipher = target.remove("phoneCipher");
                target.put("phone", support.maskCipher(cipher == null ? null : String.valueOf(cipher)));
            }
        } else if (type == 5) {
            target = support.xmlOne("admin.job.reportTarget_1", targetId);
        }
        return target == null ? new LinkedHashMap<>() : target;
    }

    private void notify(Long userId, int role, String content, String bizType, String bizId) {
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("content", content);
        remoteClient.notifyUser(userId, role, "IN_APP_SYSTEM_NOTICE", vars, bizType, bizId);
    }

    private int configInt(String key, int fallback) {
        Map<String, Object> row = support.xmlOne("admin.job.configInt_1", key);
        if (row == null || row.get("configValue") == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(String.valueOf(row.get("configValue")).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void auditLog(String module, String action, String uri) {
        try {
            Long adminId = UserContext.getUserId();
            if (adminId == null) {
                return;
            }
            String name = support.xmlScalar("admin.job.auditLog_2", String.class, adminId);
            support.xmlUpdate("admin.job.auditLog_1", adminId, name, module, action, "INSPECT", AdminSupport.truncate(uri, 255));
        } catch (Exception ignored) {
        }
    }

    private void maskList(List<?> list, String cipherKey, String maskKey) {
        if (list == null) {
            return;
        }
        for (Object o : list) {
            if (o instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> m = (Map<String, Object>) o;
                Object cipher = m.remove(cipherKey);
                m.put(maskKey, support.maskCipher(cipher == null ? null : String.valueOf(cipher)));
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
