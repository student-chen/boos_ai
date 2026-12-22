package com.bossai.admin.controller;

import com.bossai.admin.security.RequirePerm;
import com.bossai.admin.service.StatDailyService;
import com.bossai.admin.support.AdminSupport;
import com.bossai.admin.support.ExportSupport;
import com.bossai.admin.support.XlsxWriter;
import com.bossai.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/v1")
@RequiredArgsConstructor
public class AdminStatController {

    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AdminSupport support;
    private final StatDailyService statDailyService;

    private static final Map<String, String> METRIC_NAMES = new LinkedHashMap<>();

    static {
        METRIC_NAMES.put("newUsers", "新增用户");
        METRIC_NAMES.put("newJobs", "新增职位");
        METRIC_NAMES.put("applications", "投递量");
        METRIC_NAMES.put("conversations", "沟通会话");
        METRIC_NAMES.put("paidAmount", "支付金额(分)");
        METRIC_NAMES.put("orderCount", "支付订单数");
    }

    @GetMapping("/dashboard/summary")
    @RequirePerm("dashboard:view")
    public Result<Map<String, Object>> summary() {
        Map<String, Object> todos = new LinkedHashMap<>();
        todos.put("companyAudits", support.xmlCount("admin.stat.summary_10"));
        todos.put("jobAudits", support.xmlCount("admin.stat.summary_9"));
        todos.put("reports", support.xmlCount("admin.stat.summary_8"));
        todos.put("refunds", support.xmlCount("admin.stat.summary_7"));
        todos.put("feedbacks", support.xmlCount("admin.stat.summary_6"));

        Map<String, Object> today = todayMetrics();

        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("users", support.xmlCount("admin.stat.summary_5"));
        totals.put("recruiters", support.xmlCount("admin.stat.summary_4"));
        totals.put("companies", support.xmlCount("admin.stat.summary_3"));
        totals.put("onlineJobs", support.xmlCount("admin.stat.summary_2"));
        totals.put("totalPaidAmount", scalarLong("admin.stat.totalPaidAmount"));
        totals.put("totalPaidOrders", support.xmlCount("admin.stat.summary_1"));
        totals.put("totalRefundAmount", scalarLong("admin.stat.totalRefundAmount"));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("todos", todos);
        out.put("today", today);
        out.put("totals", totals);
        out.put("generatedAt", LocalDateTime.now().format(DT));
        return Result.ok(out);
    }

    @GetMapping("/dashboard/trend")
    @RequirePerm("dashboard:view")
    public Result<Map<String, Object>> trend(@RequestParam Map<String, Object> q) {
        int days = AdminSupport.intVal(q, "days", 7);
        if (days < 1) {
            days = 7;
        }
        if (days > 90) {
            days = 90;
        }
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(days - 1L);
        List<Map<String, Object>> series = series(start, end, true);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("days", days);
        out.put("startDate", start.format(D));
        out.put("endDate", end.format(D));
        out.put("series", series);
        return Result.ok(out);
    }

    @GetMapping("/stat/dashboard")
    @RequirePerm("stat:dashboard:view")
    public Result<Map<String, Object>> statDashboard(@RequestParam Map<String, Object> q) {
        LocalDate end = parseDate(AdminSupport.str(q, "endDate"), LocalDate.now());
        LocalDate start = parseDate(AdminSupport.str(q, "startDate"), end.minusDays(6));
        if (start.isAfter(end)) {
            LocalDate t = start;
            start = end;
            end = t;
        }
        long length = java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1;
        LocalDate prevEnd = start.minusDays(1);
        LocalDate prevStart = prevEnd.minusDays(length - 1);

        List<String> metrics = new ArrayList<>();
        String raw = AdminSupport.str(q, "metrics");
        if (raw != null) {
            for (String m : raw.split(",")) {
                String key = m.trim();
                if (METRIC_NAMES.containsKey(key)) {
                    metrics.add(key);
                }
            }
        }
        if (metrics.isEmpty()) {
            metrics.addAll(METRIC_NAMES.keySet());
        }
        Map<String, Long> cur = periodTotals(start, end);
        Map<String, Long> prev = periodTotals(prevStart, prevEnd);

        List<Map<String, Object>> metricRows = new ArrayList<>();
        for (String key : metrics) {
            long c = cur.getOrDefault(key, 0L);
            long p = prev.getOrDefault(key, 0L);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("key", key);
            m.put("name", METRIC_NAMES.get(key));
            m.put("value", c);
            m.put("previous", p);
            m.put("change", c - p);
            m.put("growthRate", p == 0 ? (c == 0 ? 0.0 : 100.0) : Math.round((c - p) * 10000.0 / p) / 100.0);
            metricRows.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("startDate", start.format(D));
        out.put("endDate", end.format(D));
        out.put("prevStartDate", prevStart.format(D));
        out.put("prevEndDate", prevEnd.format(D));
        out.put("metrics", metricRows);
        out.put("series", series(start, end, true));
        return Result.ok(out);
    }

    @GetMapping("/stat/export")
    @RequirePerm("stat:export")
    public ResponseEntity<byte[]> statExport(@RequestParam Map<String, Object> q) {
        LocalDate end = parseDate(AdminSupport.str(q, "endDate"), LocalDate.now());
        LocalDate start = parseDate(AdminSupport.str(q, "startDate"), end.minusDays(6));
        if (start.isAfter(end)) {
            LocalDate t = start;
            start = end;
            end = t;
        }
        long length = java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1;
        LocalDate prevEnd = start.minusDays(1);
        LocalDate prevStart = prevEnd.minusDays(length - 1);

        List<String> metrics = new ArrayList<>();
        String raw = AdminSupport.str(q, "metrics");
        if (raw != null) {
            for (String m : raw.split(",")) {
                String key = m.trim();
                if (METRIC_NAMES.containsKey(key) && !metrics.contains(key)) {
                    metrics.add(key);
                }
            }
        }
        if (metrics.isEmpty()) {
            metrics.addAll(METRIC_NAMES.keySet());
        }
        Map<String, Long> cur = periodTotals(start, end);
        Map<String, Long> prev = periodTotals(prevStart, prevEnd);

        List<List<Object>> metricRows = new ArrayList<>();
        for (String key : metrics) {
            long c = cur.getOrDefault(key, 0L);
            long p = prev.getOrDefault(key, 0L);
            double rate = p == 0 ? (c == 0 ? 0.0 : 100.0) : Math.round((c - p) * 10000.0 / p) / 100.0;
            List<Object> r = new ArrayList<>();
            r.add(key);
            r.add(METRIC_NAMES.get(key));
            r.add(c);
            r.add(p);
            r.add(c - p);
            r.add(rate);
            metricRows.add(r);
        }
        List<List<Object>> detailRows = new ArrayList<>();
        for (Map<String, Object> row : series(start, end, true)) {
            List<Object> r = new ArrayList<>();
            r.add(row.get("date"));
            r.add(row.get("newUsers"));
            r.add(row.get("newJobs"));
            r.add(row.get("applications"));
            r.add(row.get("conversations"));
            r.add(row.get("paidAmount"));
            r.add(row.get("orderCount"));
            detailRows.add(r);
        }
        byte[] data = XlsxWriter.write(Arrays.asList(
                XlsxWriter.sheet("核心指标",
                        Arrays.asList("指标键", "指标名称", "当前值", "上期值", "变化量", "增长率(%)"), metricRows),
                XlsxWriter.sheet("每日明细",
                        Arrays.asList("日期", "新增用户", "新增职位", "投递数", "沟通会话数", "支付金额(分)", "支付订单数"), detailRows)));
        support.audit("stat_export", "导出数据看板 " + start.format(D) + "~" + end.format(D) + " metrics=" + String.join(",", metrics));
        return ExportSupport.xlsx("stat_export_" + start.format(D) + "_" + end.format(D) + ".xlsx",
                "数据看板_" + start.format(D) + "_" + end.format(D) + ".xlsx", data);
    }

    @GetMapping("/stat/daily")
    @RequirePerm("stat:dashboard:view")
    public Result<Map<String, Object>> statDaily(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        params.put("metricKey", AdminSupport.str(q, "metricKey"));
        return Result.ok(support.pageXml("admin.stat.statDaily_count", "admin.stat.statDaily_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/stat/daily/generate")
    @RequirePerm("stat:dashboard:view")
    public Result<Map<String, Object>> generateStatDaily(@RequestBody(required = false) Map<String, Object> b) {
        LocalDate date = parseDate(AdminSupport.str(b, "date"), LocalDate.now().minusDays(1));
        return Result.ok(statDailyService.generate(date));
    }

    // ------------------------------------------------------------------ 内部统计

    private Map<String, Object> todayMetrics() {
        LocalDate now = LocalDate.now();
        Map<String, Object> today = new LinkedHashMap<>();
        today.put("newUsers", countBetween("admin.stat.todayNewUsers", now));
        today.put("newJobs", countBetween("admin.stat.todayNewJobs", now));
        today.put("applications", countBetween("admin.stat.todayApplications", now));
        today.put("conversations", countBetween("admin.stat.todayConversations", now));
        today.put("paidAmount", sumBetween("admin.stat.todayPaidAmount", now));
        today.put("orderCount", countBetween("admin.stat.todayOrderCount", now));
        return today;
    }

    private Map<String, Long> periodTotals(LocalDate start, LocalDate end) {
        Map<String, Long> m = new LinkedHashMap<>();
        String s = start.format(D);
        String e = end.format(D);
        m.put("newUsers", scalarLong("admin.stat.periodNewUsers", s, e));
        m.put("newJobs", scalarLong("admin.stat.periodNewJobs", s, e));
        m.put("applications", scalarLong("admin.stat.periodApplications", s, e));
        m.put("conversations", scalarLong("admin.stat.periodConversations", s, e));
        m.put("paidAmount", scalarLong("admin.stat.periodPaidAmount", s, e));
        m.put("orderCount", scalarLong("admin.stat.periodOrderCount", s, e));
        return m;
    }

    private List<Map<String, Object>> series(LocalDate start, LocalDate end, boolean includeAll) {
        String s = start.format(D);
        String e = end.format(D);
        Map<String, Long> users = groupedSeries("admin.stat.seriesNewUsers", s, e);
        Map<String, Long> jobs = groupedSeries("admin.stat.seriesNewJobs", s, e);
        Map<String, Long> apps = groupedSeries("admin.stat.seriesApplications", s, e);
        Map<String, Long> convs = groupedSeries("admin.stat.seriesConversations", s, e);
        Map<String, Long> paid = groupedSeries("admin.stat.seriesPaidAmount", s, e);
        Map<String, Long> orders = groupedSeries("admin.stat.seriesOrderCount", s, e);
        List<Map<String, Object>> out = new ArrayList<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            String key = d.format(D);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", key);
            row.put("newUsers", users.getOrDefault(key, 0L));
            row.put("newJobs", jobs.getOrDefault(key, 0L));
            row.put("applications", apps.getOrDefault(key, 0L));
            row.put("conversations", convs.getOrDefault(key, 0L));
            row.put("paidAmount", paid.getOrDefault(key, 0L));
            row.put("orderCount", orders.getOrDefault(key, 0L));
            out.add(row);
        }
        return out;
    }

    private Map<String, Long> groupedSeries(String statement, String start, String end) {
        Map<String, Long> m = new LinkedHashMap<>();
        for (Map<String, Object> row : support.xmlList(statement, start, end)) {
            Object d = row.get("d");
            Object c = row.get("c");
            m.put(String.valueOf(d), c instanceof Number ? ((Number) c).longValue() : 0L);
        }
        return m;
    }

    private long countBetween(String statement, LocalDate day) {
        String s = day.format(D);
        return scalarLong(statement, s, s);
    }

    private long sumBetween(String statement, LocalDate day) {
        String s = day.format(D);
        return scalarLong(statement, s, s);
    }

    private long scalarLong(String statement, Object... args) {
        Long n = support.xmlScalar(statement, Long.class, args);
        return n == null ? 0L : n;
    }

    private static LocalDate parseDate(String s, LocalDate fallback) {
        if (s == null) {
            return fallback;
        }
        try {
            return LocalDate.parse(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
