package com.bossai.admin.service;

import com.bossai.admin.support.AdminSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/** T+1 指标汇总：按天把 6 项核心指标 upsert 到 boss_ops.sys_stat_daily */
@Service
@RequiredArgsConstructor
public class StatDailyService {

    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final String[][] METRICS = {
            {"newUsers", "admin.stat.periodNewUsers"},
            {"newJobs", "admin.stat.periodNewJobs"},
            {"applications", "admin.stat.periodApplications"},
            {"conversations", "admin.stat.periodConversations"},
            {"paidAmount", "admin.stat.periodPaidAmount"},
            {"orderCount", "admin.stat.periodOrderCount"}
    };

    private final AdminSupport support;

    public Map<String, Object> generate(LocalDate date) {
        LocalDate day = date == null ? LocalDate.now().minusDays(1) : date;
        String s = day.format(D);
        Map<String, Object> metrics = new LinkedHashMap<>();
        for (String[] def : METRICS) {
            Long v = support.xmlScalar(def[1], Long.class, s, s);
            long val = v == null ? 0L : v;
            support.xmlUpdate("admin.stat.upsertStatDaily", s, def[0], val);
            metrics.put(def[0], val);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("statDate", s);
        out.put("metrics", metrics);
        out.put("metricCount", metrics.size());
        return out;
    }
}
