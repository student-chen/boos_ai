package com.bossai.notification.controller;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import com.bossai.notification.dto.BroadcastRequest;
import com.bossai.notification.dto.SendNotificationRequest;
import com.bossai.notification.dto.SmsSendRequest;
import com.bossai.notification.service.NotificationSendService;
import com.bossai.notification.service.NotificationTasks;
import com.bossai.notification.service.PushSenderRouter;
import com.bossai.notification.service.SmsSenderRouter;
import com.bossai.notification.service.TemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class InternalNotificationController {

    private final NotificationSendService sendService;
    private final TemplateService templateService;
    private final NotificationTasks notificationTasks;
    private final SmsSenderRouter smsSenderRouter;
    private final PushSenderRouter pushSenderRouter;

    @GetMapping("/channels/status")
    public Result<Map<String, Object>> channelsStatus() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sms", smsSenderRouter.status());
        m.put("push", pushSenderRouter.status());
        return Result.ok(m);
    }

    @PostMapping("/tasks/run")
    public Result<Map<String, Object>> runTask(@RequestBody(required = false) Map<String, Object> body) {
        Object raw = body == null ? null : body.get("name");
        String name = raw == null ? null : String.valueOf(raw);
        if ("notification-cleanup".equals(name)) {
            return Result.ok(notificationTasks.runCleanup());
        }
        throw new BizException(ErrorCode.BAD_REQUEST, "未知任务: " + name);
    }

    @PostMapping("/notifications/send")
    public Result<Map<String, Object>> send(@RequestBody(required = false) SendNotificationRequest req) {
        return Result.ok(sendService.send(req));
    }

    @PostMapping("/sms/send")
    public Result<Map<String, Object>> smsSend(@RequestBody(required = false) SmsSendRequest req) {
        return Result.ok(sendService.smsSend(req));
    }

    @PostMapping("/push/broadcast")
    public Result<Map<String, Object>> broadcast(@RequestBody(required = false) BroadcastRequest req) {
        return Result.ok(sendService.broadcast(req));
    }

    @GetMapping("/templates/{code}")
    public Result<Map<String, Object>> template(@PathVariable String code) {
        Map<String, Object> t = templateService.describe(code);
        if (t == null) {
            throw new BizException(ErrorCode.NTC_TEMPLATE_NOT_FOUND, "通知模板不存在: " + code);
        }
        return Result.ok(t);
    }
}
