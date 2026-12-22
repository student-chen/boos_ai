package com.bossai.job.controller;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import com.bossai.job.service.JobRecruiterService;
import com.bossai.job.service.JobTasks;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 内部接口：供其他微服务调用（网关不暴露 /internal/**） */
@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class InternalJobController {

    private final JobRecruiterService recruiterService;
    private final JobTasks jobTasks;

    @PostMapping("/tasks/run")
    public Result<Map<String, Object>> runTask(@RequestBody(required = false) Map<String, Object> body) {
        Object raw = body == null ? null : body.get("name");
        String name = raw == null ? null : String.valueOf(raw);
        if ("job-expire".equals(name)) {
            return Result.ok(jobTasks.runExpire());
        }
        throw new BizException(ErrorCode.BAD_REQUEST, "未知任务: " + name);
    }

    @PostMapping("/recruiters/{userId}/offline-excess")
    public Result<Map<String, Object>> offlineExcess(@PathVariable Long userId,
                                                     @RequestBody(required = false) Map<String, Object> body) {
        Integer limit = null;
        Object v = body == null ? null : body.get("limit");
        if (v instanceof Number) {
            limit = ((Number) v).intValue();
        } else if (v instanceof String) {
            try {
                limit = Integer.parseInt(((String) v).trim());
            } catch (NumberFormatException ignore) {
                limit = null;
            }
        }
        return Result.ok(recruiterService.offlineExcessByQuota(userId, limit));
    }
}
