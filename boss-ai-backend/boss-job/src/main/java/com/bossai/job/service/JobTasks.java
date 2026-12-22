package com.bossai.job.service;

import com.bossai.job.entity.JobAuditLogEntity;
import com.bossai.job.mapper.JobAuditLogMapper;
import com.bossai.job.mapper.JobMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 定时任务：在线职位(2)过期扫描 → 置为已过期(6)并写 audit log */
@Slf4j
@Component
@RequiredArgsConstructor
public class JobTasks {

    private static final int BATCH = 500;

    private final JobMapper jobMapper;
    private final JobAuditLogMapper auditLogMapper;

    @Scheduled(fixedDelayString = "${boss.job.task-interval-ms:600000}",
            initialDelayString = "${boss.job.task-initial-delay-ms:30000}")
    public void tick() {
        try {
            Map<String, Object> r = runExpire();
            Object n = r.get("expired");
            if (n instanceof Number && ((Number) n).intValue() > 0) {
                log.info("[JOB-TASK] expired {} online jobs", n);
            }
        } catch (Exception e) {
            log.warn("[JOB-TASK] expire failed: {}", e.getMessage());
        }
    }

    public Map<String, Object> runExpire() {
        int total = 0;
        for (int round = 0; round < 20; round++) {
            List<Long> ids = jobMapper.selectExpireDueIds(BATCH);
            if (ids == null || ids.isEmpty()) {
                break;
            }
            for (Long id : ids) {
                if (jobMapper.expireJob(id) > 0) {
                    JobAuditLogEntity log = new JobAuditLogEntity();
                    log.setJobId(id);
                    log.setAction("expire");
                    log.setOperatorType(2);
                    log.setOperatorId(0L);
                    log.setRemark("职位到期自动过期");
                    auditLogMapper.insert(log);
                    total++;
                }
            }
            if (ids.size() < BATCH) {
                break;
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("expired", total);
        return out;
    }
}
