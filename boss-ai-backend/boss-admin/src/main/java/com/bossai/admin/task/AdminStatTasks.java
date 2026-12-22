package com.bossai.admin.task;

import com.bossai.admin.service.StatDailyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Map;

/** 每日 01:00 生成昨日核心指标汇总（sys_stat_daily） */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminStatTasks {

    private final StatDailyService statDailyService;

    @Scheduled(cron = "${boss.admin.stat-daily-cron:0 0 1 * * ?}")
    public void generateYesterday() {
        try {
            Map<String, Object> r = statDailyService.generate(LocalDate.now().minusDays(1));
            log.info("[ADMIN-STAT] daily stat generated: date={}, metrics={}", r.get("statDate"), r.get("metrics"));
        } catch (Exception e) {
            log.warn("[ADMIN-STAT] daily stat failed: {}", e.getMessage());
        }
    }
}
