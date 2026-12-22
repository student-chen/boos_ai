package com.bossai.admin.controller;

import com.bossai.admin.security.RequirePerm;
import com.bossai.admin.service.StatDailyService;
import com.bossai.admin.support.RemoteClient;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 定时任务运维代理（docs 04 §13.9）：任务清单 + 手动触发，便于联调与补偿 */
@RestController
@RequestMapping("/api/admin/v1")
@RequiredArgsConstructor
public class AdminTaskController {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final List<Map<String, Object>> TASKS = buildTasks();

    private final StatDailyService statDailyService;
    private final RemoteClient remoteClient;

    private static List<Map<String, Object>> buildTasks() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(task("job-expire", "职位过期扫描", "boss-job", "0 */10 * * * ?", "每10分钟", "在线职位到期后置为已过期(6)"));
        list.add(task("interview-remind", "面试开始前提醒", "boss-application", "0 */5 * * * ?", "每5分钟", "面试前24h/1h 提醒求职者"));
        list.add(task("interview-auto-complete", "面试自动完成", "boss-application", "0 */5 * * * ?", "每5分钟", "面试结束2小时后自动置为已完成(5)"));
        list.add(task("notification-cleanup", "通知过期清理", "boss-notification", "0 30 3 * * ?", "每日03:30", "清理180天前站内信与90天前发送记录"));
        list.add(task("stat-daily-generate", "每日统计汇总", "boss-admin", "0 0 1 * * ?", "每日01:00", "汇总昨日核心指标写入 sys_stat_daily"));
        return list;
    }

    private static Map<String, Object> task(String id, String name, String service, String cron, String cronText, String desc) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("name", name);
        m.put("service", service);
        m.put("cron", cron);
        m.put("cronText", cronText);
        m.put("description", desc);
        m.put("triggerable", true);
        return m;
    }

    @GetMapping("/tasks")
    @RequirePerm("system:oplog:list")
    public Result<Map<String, Object>> tasks() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("list", TASKS);
        out.put("total", TASKS.size());
        return Result.ok(out);
    }

    @PostMapping("/tasks/{id}/trigger")
    @RequirePerm("system:oplog:list")
    public Result<Map<String, Object>> trigger(@PathVariable String id) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("taskId", id);
        switch (id) {
            case "stat-daily-generate":
                out.put("result", statDailyService.generate(LocalDate.now().minusDays(1)));
                break;
            case "job-expire":
                out.put("result", remoteClient.jobPost("/internal/v1/tasks/run", Collections.singletonMap("name", id)));
                break;
            case "interview-remind":
            case "interview-auto-complete":
                out.put("result", remoteClient.applicationPost("/internal/v1/tasks/run", Collections.singletonMap("name", id)));
                break;
            case "notification-cleanup":
                out.put("result", remoteClient.notificationPost("/internal/v1/tasks/run", Collections.singletonMap("name", id)));
                break;
            default:
                throw new BizException(ErrorCode.NOT_FOUND, "任务不存在: " + id);
        }
        out.put("triggeredAt", LocalDateTime.now().format(DT));
        return Result.ok(out);
    }
}
