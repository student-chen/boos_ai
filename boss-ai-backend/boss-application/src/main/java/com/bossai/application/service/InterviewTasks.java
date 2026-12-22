package com.bossai.application.service;

import com.bossai.application.entity.InterviewEntity;
import com.bossai.application.mapper.InterviewMapper;
import com.bossai.application.mapper.LookupMapper;
import com.bossai.application.mapper.row.JobRow;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 面试定时任务：
 * 1) 开始前 24h/1h 提醒（仅状态 0待确认 / 1已接受，按 remind_*_at 原子标记去重）；
 * 2) 状态 1已接受 且 结束时间+2h 已过 → 自动完成(5)。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InterviewTasks {

    private final InterviewMapper interviewMapper;
    private final LookupMapper lookupMapper;
    private final NotificationClient notificationClient;

    @Scheduled(fixedDelayString = "${boss.application.task-interval-ms:300000}",
            initialDelayString = "${boss.application.task-initial-delay-ms:30000}")
    public void tick() {
        try {
            Map<String, Object> r = runAutoComplete();
            if (NumberHelper.gtZero(r.get("completed"))) {
                log.info("[APP-TASK] auto completed {} interviews", r.get("completed"));
            }
        } catch (Exception e) {
            log.warn("[APP-TASK] auto complete failed: {}", e.getMessage());
        }
        try {
            Map<String, Object> r = runReminders();
            if (NumberHelper.gtZero(r.get("total"))) {
                log.info("[APP-TASK] interview reminders sent: {}", r);
            }
        } catch (Exception e) {
            log.warn("[APP-TASK] interview remind failed: {}", e.getMessage());
        }
    }

    public Map<String, Object> runAutoComplete() {
        int completed = interviewMapper.autoCompleteExpired();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("completed", completed);
        return out;
    }

    public Map<String, Object> runReminders() {
        int remind1h = 0;
        int remind24h = 0;
        for (InterviewEntity iv : interviewMapper.selectRemind1h()) {
            if (interviewMapper.markRemind1h(iv.getId()) == 1) {
                sendReminder(iv, "1h");
                remind1h++;
            }
        }
        for (InterviewEntity iv : interviewMapper.selectRemind24h()) {
            if (interviewMapper.markRemind24h(iv.getId()) == 1) {
                sendReminder(iv, "24h");
                remind24h++;
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("remind1h", remind1h);
        out.put("remind24h", remind24h);
        out.put("total", remind1h + remind24h);
        return out;
    }

    private void sendReminder(InterviewEntity iv, String tag) {
        if (iv.getUserId() == null) {
            return;
        }
        Map<String, Object> vars = new LinkedHashMap<>();
        JobRow job = iv.getJobId() == null ? null : lookupMapper.selectJob(iv.getJobId());
        vars.put("jobTitle", job == null || job.getTitle() == null ? "" : job.getTitle());
        vars.put("time", AppSupport.fmt(iv.getStartTime()));
        notificationClient.sendAfterCommit("INTERVIEW_REMIND", iv.getUserId(), ApplicationService.ROLE_SEEKER,
                Arrays.asList(1, 2, 3), vars, "interview_remind", iv.getId() + ":" + tag);
    }

    private static final class NumberHelper {
        static boolean gtZero(Object v) {
            return v instanceof Number && ((Number) v).longValue() > 0;
        }
    }
}
