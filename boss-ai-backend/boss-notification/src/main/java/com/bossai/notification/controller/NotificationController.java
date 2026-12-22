package com.bossai.notification.controller;

import com.bossai.common.result.Result;
import com.bossai.common.web.UserContext;
import com.bossai.notification.dto.DeviceRegisterRequest;
import com.bossai.notification.dto.ReadRequest;
import com.bossai.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/notification/v1")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping("/me/notifications")
    public Result<Map<String, Object>> list(@RequestParam(required = false) Integer type,
                                            @RequestParam(required = false) Integer isRead,
                                            @RequestParam(required = false) Integer userRole,
                                            @RequestParam(required = false) Integer pageNum,
                                            @RequestParam(required = false) Integer pageSize) {
        Long userId = UserContext.requireUserId();
        return Result.ok(notificationService.list(userId, userRole, type, isRead, pageNum, pageSize));
    }

    @GetMapping("/me/notifications/unread-count")
    public Result<Map<String, Object>> unreadCount(@RequestParam(required = false) Integer userRole) {
        Long userId = UserContext.requireUserId();
        return Result.ok(notificationService.unreadCount(userId, userRole));
    }

    @PostMapping("/me/notifications/read")
    public Result<Map<String, Object>> markRead(@RequestBody(required = false) ReadRequest req) {
        Long userId = UserContext.requireUserId();
        return Result.ok(notificationService.markRead(userId, req));
    }

    @PostMapping("/devices/register")
    public Result<Map<String, Object>> registerDevice(@RequestBody(required = false) DeviceRegisterRequest req) {
        Long userId = UserContext.requireUserId();
        return Result.ok(notificationService.registerDevice(userId, req));
    }

    @DeleteMapping("/me/devices/{deviceId}")
    public Result<Map<String, Object>> unbindDevice(@PathVariable String deviceId) {
        Long userId = UserContext.requireUserId();
        return Result.ok(notificationService.unbindDevice(userId, deviceId));
    }
}
