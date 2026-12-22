package com.bossai.admin.controller;

import com.bossai.admin.support.AdminSupport;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 供其他微服务内部调用的字典/配置/敏感词/举报工单接口（不经网关对外暴露） */
@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class InternalAdminController {

    private final AdminSupport support;

    @GetMapping("/dicts/{dictType}")
    public Result<List<Map<String, Object>>> dict(@PathVariable String dictType) {
        return Result.ok(support.xmlList("admin.internal.dict_1", dictType));
    }

    @GetMapping("/configs/{key}")
    public Result<Map<String, Object>> config(@PathVariable String key) {
        Map<String, Object> row = support.xmlOne("admin.internal.config_1", key);
        Map<String, Object> out = new LinkedHashMap<>();
        if (row != null) {
            out.put("key", row.get("configKey"));
            out.put("value", row.get("configValue"));
        }
        return Result.ok(out);
    }

    @GetMapping("/sensitive/words")
    public Result<List<Map<String, Object>>> sensitiveWords(@RequestParam(required = false) Integer action) {
        if (action != null) {
            return Result.ok(support.xmlList("admin.internal.sensitiveWords_2", action));
        }
        return Result.ok(support.xmlList("admin.internal.sensitiveWords_1"));
    }

    @PostMapping("/reports")
    public Result<Map<String, Object>> createReport(@RequestBody Map<String, Object> b) {
        Long reporterId = AdminSupport.longVal(b.get("reporterId"));
        if (reporterId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "reporterId 不能为空");
        }
        Integer targetType = AdminSupport.intVal(b, "targetType");
        if (targetType == null || targetType < 1 || targetType > 5) {
            throw new BizException(ErrorCode.BAD_REQUEST, "targetType 仅支持 1-5");
        }
        Long targetId = AdminSupport.longVal(b.get("targetId"));
        if (targetId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "targetId 不能为空");
        }
        String reasonCode = AdminSupport.require(b, "reasonCode", "举报原因");
        String reportNo = "R" + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + String.format("%04d", (int) (Math.random() * 10000));
        Long id = support.xmlInsert("admin.internal.createReport_2", reportNo, reporterId, AdminSupport.intVal(b, "reporterRole", 1), targetType, targetId, AdminSupport.longVal(b.get("targetOwnerId")), reasonCode, AdminSupport.strOr(b, "description", ""), b.get("evidence") == null ? "[]" : AdminSupport.toJson(b.get("evidence")));
        return Result.ok(support.xmlOne("admin.internal.createReport_1", id));
    }
}
