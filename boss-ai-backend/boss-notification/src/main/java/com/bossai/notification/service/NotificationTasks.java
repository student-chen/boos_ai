package com.bossai.notification.service;

import com.bossai.notification.mapper.NotificationMapper;
import com.bossai.notification.mapper.SendRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** 通知保留期清理：站内信默认保留 180 天，发送记录保留 90 天（分批删除，每批 5000 行） */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationTasks {

    private static final int BATCH_SIZE = 5000;
    private static final int MAX_BATCHES = 100;

    private final NotificationMapper notificationMapper;
    private final SendRecordMapper sendRecordMapper;

    @Value("${boss.notification.retention-notification-days:180}")
    private int notificationDays;
    @Value("${boss.notification.retention-send-record-days:90}")
    private int sendRecordDays;

    @Scheduled(cron = "${boss.notification.cleanup-cron:0 30 3 * * ?}")
    public void scheduledCleanup() {
        try {
            Map<String, Object> r = runCleanup();
            long n = ((Number) r.get("notificationsDeleted")).longValue()
                    + ((Number) r.get("sendRecordsDeleted")).longValue();
            if (n > 0) {
                log.info("[NTC-TASK] cleanup done: {}", r);
            }
        } catch (Exception e) {
            log.warn("[NTC-TASK] cleanup failed: {}", e.getMessage());
        }
    }

    public Map<String, Object> runCleanup() {
        int notificationsDeleted = deleteInBatches(notificationDays, true);
        int sendRecordsDeleted = deleteInBatches(sendRecordDays, false);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("notificationDays", notificationDays);
        out.put("sendRecordDays", sendRecordDays);
        out.put("notificationsDeleted", notificationsDeleted);
        out.put("sendRecordsDeleted", sendRecordsDeleted);
        return out;
    }

    private int deleteInBatches(int days, boolean notification) {
        int total = 0;
        for (int i = 0; i < MAX_BATCHES; i++) {
            int n = notification
                    ? notificationMapper.deleteOlderThan(days, BATCH_SIZE)
                    : sendRecordMapper.deleteOlderThan(days, BATCH_SIZE);
            total += n;
            if (n < BATCH_SIZE) {
                break;
            }
        }
        return total;
    }
}
