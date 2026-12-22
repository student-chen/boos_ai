package com.bossai.application.controller;

import com.bossai.application.dto.EnsureRequest;
import com.bossai.application.dto.StatusUpdateRequest;
import com.bossai.application.entity.ApplicationEntity;
import com.bossai.application.entity.InterviewEntity;
import com.bossai.application.mapper.ApplicationMapper;
import com.bossai.application.mapper.InterviewMapper;
import com.bossai.application.mapper.LookupMapper;
import com.bossai.application.mapper.row.JobRow;
import com.bossai.application.mapper.row.UserRow;
import com.bossai.application.service.ApplicationService;
import com.bossai.application.service.AppSupport;
import com.bossai.application.service.InterviewTasks;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class InternalApplicationController {

    private final ApplicationService applicationService;
    private final ApplicationMapper applicationMapper;
    private final InterviewMapper interviewMapper;
    private final LookupMapper lookupMapper;
    private final AppSupport support;
    private final InterviewTasks interviewTasks;

    @PostMapping("/tasks/run")
    public Result<Map<String, Object>> runTask(@RequestBody(required = false) Map<String, Object> body) {
        String name = body == null ? null : str(body.get("name"), null);
        if ("interview-remind".equals(name)) {
            return Result.ok(interviewTasks.runReminders());
        }
        if ("interview-auto-complete".equals(name)) {
            return Result.ok(interviewTasks.runAutoComplete());
        }
        throw new BizException(ErrorCode.BAD_REQUEST, "未知任务: " + name);
    }

    @PostMapping("/applications/ensure")
    public Result<Map<String, Object>> ensure(@RequestBody(required = false) EnsureRequest req) {
        return Result.ok(applicationService.ensure(req));
    }

    @PostMapping("/applications/{id}/status")
    public Result<Map<String, Object>> updateStatus(@PathVariable Long id, @RequestBody(required = false) StatusUpdateRequest req) {
        return Result.ok(applicationService.systemUpdateStatus(id, req));
    }

    @GetMapping("/applications/stats/daily")
    public Result<Map<String, Object>> dailyStats(@RequestParam(required = false) String date) {
        return Result.ok(applicationService.dailyStats(date));
    }

    @PostMapping("/reports/target-info")
    public Result<Map<String, Object>> targetInfo(@RequestBody(required = false) Map<String, Object> body) {
        String type = body == null ? null : str(body.get("targetType"), body.get("type"));
        Object rawId = body == null ? null : (body.get("targetId") != null ? body.get("targetId") : body.get("id"));
        Long id;
        try {
            id = rawId == null ? null : Long.valueOf(String.valueOf(rawId));
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "targetId 不合法");
        }
        if (type == null || id == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "targetType 与 targetId 不能为空");
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("targetType", type);
        m.put("targetId", String.valueOf(id));
        switch (type.toLowerCase()) {
            case "job": {
                JobRow j = lookupMapper.selectJob(id);
                if (j == null) throw new BizException(ErrorCode.NOT_FOUND);
                m.put("title", j.getTitle());
                m.put("summary", "职位ID " + id);
                break;
            }
            case "user": {
                UserRow u = lookupMapper.selectUser(id);
                if (u == null) throw new BizException(ErrorCode.NOT_FOUND);
                m.put("title", u.getNickname());
                m.put("summary", "用户ID " + id);
                break;
            }
            case "application": {
                ApplicationEntity a = applicationMapper.selectById(id);
                if (a == null) throw new BizException(ErrorCode.NOT_FOUND);
                JobRow j = lookupMapper.selectJob(a.getJobId());
                m.put("title", j == null ? a.getApplicationNo() : j.getTitle());
                m.put("summary", "求职进展 " + a.getApplicationNo() + " 状态:" + AppSupport.appStatusText(a.getStatus()));
                break;
            }
            case "interview": {
                InterviewEntity iv = interviewMapper.selectById(id);
                if (iv == null) throw new BizException(ErrorCode.NOT_FOUND);
                JobRow j = lookupMapper.selectJob(iv.getJobId());
                m.put("title", j == null ? iv.getInterviewNo() : j.getTitle());
                m.put("summary", "面试 " + iv.getInterviewNo() + " " + AppSupport.fmt(iv.getStartTime()));
                break;
            }
            default:
                m.put("title", type);
                m.put("summary", "目标 " + type + "#" + id);
        }
        return Result.ok(m);
    }

    private static String str(Object a, Object b) {
        Object v = a != null ? a : b;
        return v == null ? null : String.valueOf(v);
    }
}
