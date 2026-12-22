package com.bossai.admin.task;

import com.bossai.admin.service.PushTaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 定时派发到期的运营推送任务（替代内存 ScheduledExecutor，重启不丢任务） */
@Slf4j
@Component
@RequiredArgsConstructor
public class PushTaskDispatcher {

    private final PushTaskService pushTaskService;

    @Scheduled(fixedDelayString = "${boss.admin.push-task-scan-ms:5000}",
            initialDelayString = "${boss.admin.push-task-initial-delay-ms:8000}")
    public void dispatchDue() {
        try {
            pushTaskService.dispatchDue();
        } catch (Exception e) {
            log.warn("[ADMIN-PUSH] dispatch due failed: {}", e.getMessage());
        }
    }
}
