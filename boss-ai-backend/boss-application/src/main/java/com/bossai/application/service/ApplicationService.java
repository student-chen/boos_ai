package com.bossai.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.bossai.application.dto.ApplyRequest;
import com.bossai.application.dto.EnsureRequest;
import com.bossai.application.dto.StatusUpdateRequest;
import com.bossai.application.entity.ApplicationEntity;
import com.bossai.application.entity.InterviewEntity;
import com.bossai.application.entity.StatusLogEntity;
import com.bossai.application.mapper.ApplicationMapper;
import com.bossai.application.mapper.InterviewFeedbackMapper;
import com.bossai.application.mapper.InterviewMapper;
import com.bossai.application.mapper.LookupMapper;
import com.bossai.application.mapper.StatusLogMapper;
import com.bossai.application.mapper.row.*;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.web.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ApplicationService {

    public static final int ROLE_SEEKER = 1;
    public static final int ROLE_RECRUITER = 2;
    public static final int ROLE_SYSTEM = 3;

    private final ApplicationMapper applicationMapper;
    private final StatusLogMapper statusLogMapper;
    private final InterviewMapper interviewMapper;
    private final InterviewFeedbackMapper feedbackMapper;
    private final LookupMapper lookupMapper;
    private final AppSupport support;
    private final NotificationClient notificationClient;

    @Value("${boss.application.max-daily-apply:100}")
    private int maxDailyApply;
    @Value("${boss.application.withdraw-hours:24}")
    private int withdrawHours;

    // ---------------- 状态机 ----------------

    public static boolean recruiterTransitionAllowed(int from, int to) {
        if (to == 2) {
            return from == 0 || from == 1 || from == 2 || from == 3;
        }
        if (to == 4) {
            return from == 3;
        }
        if (to == 5) {
            return from == 0 || from == 1 || from == 2 || from == 3;
        }
        if (to == 6) {
            return from == 0 || from == 1 || from == 2;
        }
        return false;
    }

    public static boolean systemTransitionAllowed(int from, int to) {
        if (to == 2) {
            return from == 0 || from == 1 || from == 2 || from == 3;
        }
        if (to == 6) {
            return from == 0 || from == 1 || from == 2;
        }
        return false;
    }

    public void writeLog(Long applicationId, Integer from, Integer to, Long operatorId, int role, String remark) {
        StatusLogEntity log = new StatusLogEntity();
        log.setApplicationId(applicationId);
        log.setFromStatus(from);
        log.setToStatus(to);
        log.setOperatorId(operatorId);
        log.setOperatorRole(role);
        log.setRemark(remark);
        statusLogMapper.insert(log);
    }

    public void changeStatus(ApplicationEntity app, int to, Long operatorId, int role, String remark) {
        int from = app.getStatus();
        UpdateWrapper<ApplicationEntity> uw = new UpdateWrapper<>();
        uw.eq("id", app.getId()).set("status", to).set("status_updated_at", OffsetDateTime.now());
        if (app.getViewedAt() == null) {
            uw.set("viewed_at", OffsetDateTime.now());
        }
        applicationMapper.update(null, uw);
        writeLog(app.getId(), from, to, operatorId, role, remark);
        app.setStatus(to);
        if (app.getViewedAt() == null) {
            app.setViewedAt(OffsetDateTime.now());
        }
    }

    // ---------------- 求职者 ----------------

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> apply(ApplyRequest req) {
        Long userId = UserContext.requireUserId();
        if (req == null || req.getJobId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "职位ID不能为空");
        }
        String greeting = req.getGreeting() == null ? "" : req.getGreeting().trim();
        if (greeting.length() > 500) {
            throw new BizException(ErrorCode.BAD_REQUEST, "打招呼语不能超过500字");
        }
        JobRow job = lookupMapper.selectJob(req.getJobId());
        if (job == null || job.getStatus() == null || job.getStatus() != 2
                || (job.getExpireAt() != null && job.getExpireAt().isBefore(OffsetDateTime.now()))) {
            throw new BizException(ErrorCode.JOB_NOT_FOUND);
        }
        ResumeRow resume;
        if (req.getResumeId() != null) {
            resume = lookupMapper.selectResumeById(req.getResumeId());
            if (resume == null || !userId.equals(resume.getUserId())) {
                throw new BizException(ErrorCode.RESUME_NOT_FOUND, "指定的简历不存在");
            }
        } else {
            resume = lookupMapper.selectResumeByUserId(userId);
            if (resume == null) {
                throw new BizException(ErrorCode.RESUME_NOT_FOUND, "请先完善在线简历后再投递");
            }
        }
        ApplicationEntity existing = applicationMapper.selectByJobAndUser(job.getId(), userId);
        if (existing != null && existing.getStatus() != null && existing.getStatus() >= 0 && existing.getStatus() <= 3) {
            throw new BizException(ErrorCode.APP_DUPLICATE_APPLY);
        }
        if (lookupMapper.countTodayApplied(userId) >= maxDailyApply) {
            throw new BizException(ErrorCode.APP_DAILY_LIMIT);
        }
        OffsetDateTime now = OffsetDateTime.now();
        if (existing != null) {
            int old = existing.getStatus();
            UpdateWrapper<ApplicationEntity> uw = new UpdateWrapper<>();
            uw.eq("id", existing.getId())
                    .set("source", 1).set("status", 0).set("greeting", greeting).set("resume_id", resume.getId())
                    .set("applied_at", now).setSql("viewed_at = NULL").set("status_updated_at", now);
            applicationMapper.update(null, uw);
            writeLog(existing.getId(), old, 0, userId, ROLE_SEEKER, "重新投递");
            ApplicationEntity fresh = applicationMapper.selectById(existing.getId());
            notifyNewApplication(job, fresh, userId);
            return applyResult(fresh, true);
        }
        ApplicationEntity app = new ApplicationEntity();
        app.setApplicationNo(genNo("AP"));
        app.setJobId(job.getId());
        app.setCompanyId(job.getCompanyId());
        app.setRecruiterId(job.getRecruiterId());
        app.setUserId(userId);
        app.setResumeId(resume.getId());
        app.setSource(1);
        app.setStatus(0);
        app.setGreeting(greeting);
        app.setAppliedAt(now);
        app.setStatusUpdatedAt(now);
        applicationMapper.insert(app);
        writeLog(app.getId(), null, 0, userId, ROLE_SEEKER, "投递简历");
        lookupMapper.incrementJobApplyCount(job.getId());
        ApplicationEntity fresh = applicationMapper.selectById(app.getId());
        notifyNewApplication(job, fresh, userId);
        return applyResult(fresh, false);
    }

    private void notifyNewApplication(JobRow job, ApplicationEntity app, Long seekerUserId) {
        if (job == null || job.getRecruiterId() == null || app == null) {
            return;
        }
        RecruiterRow recruiter = lookupMapper.selectRecruiterById(job.getRecruiterId());
        if (recruiter == null || recruiter.getUserId() == null) {
            return;
        }
        UserRow user = lookupMapper.selectUser(seekerUserId);
        String candidateName = user != null && StringUtils.hasText(user.getNickname()) ? user.getNickname() : "求职者";
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("jobTitle", job.getTitle() == null ? "" : job.getTitle());
        vars.put("candidateName", candidateName);
        String appliedAt = app.getAppliedAt() == null ? String.valueOf(System.currentTimeMillis())
                : String.valueOf(app.getAppliedAt().toInstant().toEpochMilli());
        notificationClient.sendAfterCommit("NEW_APPLICATION", recruiter.getUserId(), ROLE_RECRUITER,
                Arrays.asList(1, 2), vars, "application", app.getId() + ":apply:" + appliedAt);
    }

    private void notifyApplicationStatus(ApplicationEntity app, int to) {
        if (app == null || app.getUserId() == null) {
            return;
        }
        JobRow job = lookupMapper.selectJob(app.getJobId());
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("jobTitle", job == null || job.getTitle() == null ? "" : job.getTitle());
        vars.put("statusText", AppSupport.appStatusText(to));
        List<Integer> channels = (to == 4 || to == 5) ? Arrays.asList(1, 2, 3) : Arrays.asList(1, 2);
        notificationClient.sendAfterCommit("APPLICATION_STATUS", app.getUserId(), ROLE_SEEKER, channels, vars,
                "application", app.getId() + ":" + to);
    }

    private Map<String, Object> applyResult(ApplicationEntity app, boolean reapplied) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(app.getId()));
        m.put("applicationId", String.valueOf(app.getId()));
        m.put("applicationNo", app.getApplicationNo());
        m.put("status", app.getStatus());
        m.put("statusText", AppSupport.appStatusText(app.getStatus()));
        m.put("appliedAt", AppSupport.fmt(app.getAppliedAt()));
        m.put("reapplied", reapplied);
        return m;
    }

    public Map<String, Object> myApplications(Integer status, Integer pageNum, Integer pageSize) {
        Long userId = UserContext.requireUserId();
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 50);
        QueryWrapper<ApplicationEntity> qw = new QueryWrapper<>();
        qw.eq("user_id", userId);
        if (status != null) {
            qw.eq("status", status);
        }
        long total = applicationMapper.selectCount(qw);
        QueryWrapper<ApplicationEntity> qw2 = new QueryWrapper<>();
        qw2.eq("user_id", userId);
        if (status != null) {
            qw2.eq("status", status);
        }
        qw2.orderByDesc("applied_at").orderByDesc("id").last("LIMIT " + ps + " OFFSET " + ((pn - 1) * ps));
        List<ApplicationEntity> rows = applicationMapper.selectList(qw2);

        Map<String, String> dict = support.dictMap();
        Map<Long, String> cats = support.categoryMap();
        Map<String, String> regions = support.regionMap(collectJobRegions(rows.stream().map(ApplicationEntity::getJobId).collect(java.util.stream.Collectors.toList())));
        Map<Long, JobRow> jobCache = new HashMap<>();
        Map<Long, CompanyRow> companyCache = new HashMap<>();
        List<Map<String, Object>> list = new ArrayList<>();
        for (ApplicationEntity a : rows) {
            JobRow job = jobCache.computeIfAbsent(a.getJobId(), lookupMapper::selectJob);
            CompanyRow company = companyCache.computeIfAbsent(a.getCompanyId(), lookupMapper::selectCompany);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(a.getId()));
            m.put("applicationId", String.valueOf(a.getId()));
            m.put("applicationNo", a.getApplicationNo());
            m.put("job", support.jobMap(job, dict, cats, regions));
            m.put("company", support.companyMap(company));
            m.put("source", a.getSource());
            m.put("sourceText", AppSupport.sourceText(a.getSource()));
            m.put("status", a.getStatus());
            m.put("statusText", AppSupport.appStatusText(a.getStatus()));
            m.put("greeting", a.getGreeting());
            m.put("appliedAt", AppSupport.fmt(a.getAppliedAt()));
            m.put("updatedAt", AppSupport.fmt(a.getUpdatedAt()));
            list.add(m);
        }
        return page(list, total, pn, ps);
    }

    public Map<String, Object> myApplicationDetail(Long id) {
        Long userId = UserContext.requireUserId();
        ApplicationEntity app = requireOwn(userId, id);
        return buildDetail(app, false);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> withdraw(Long id) {
        Long userId = UserContext.requireUserId();
        ApplicationEntity app = requireOwn(userId, id);
        if (app.getStatus() == null || app.getStatus() != 0) {
            throw new BizException(ErrorCode.APP_STATUS_INVALID, "当前进展状态不允许撤回");
        }
        if (app.getViewedAt() != null) {
            throw new BizException(ErrorCode.APP_STATUS_INVALID, "招聘者已查看，无法撤回");
        }
        if (app.getAppliedAt() != null && app.getAppliedAt().plusHours(withdrawHours).isBefore(OffsetDateTime.now())) {
            throw new BizException(ErrorCode.APP_STATUS_INVALID, "投递超过" + withdrawHours + "小时，无法撤回");
        }
        changeStatus(app, 7, userId, ROLE_SEEKER, "求职者撤回投递");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(app.getId()));
        m.put("status", 7);
        m.put("statusText", AppSupport.appStatusText(7));
        return m;
    }

    // ---------------- 招聘者 ----------------

    public RecruiterRow requireRecruiter() {
        Long userId = UserContext.requireUserId();
        if (!UserContext.hasRole("RECRUITER")) {
            throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "请先以招聘者身份注册/登录");
        }
        RecruiterRow r = lookupMapper.selectRecruiterByUserId(userId);
        if (r == null || r.getCompanyId() == null) {
            throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "尚未绑定企业，请先完成企业认证");
        }
        return r;
    }

    public Map<String, Object> recruiterApplications(Integer status, Long jobId, Integer source, String keyword,
                                                     String startDate, String endDate, Integer pageNum, Integer pageSize) {
        RecruiterRow r = requireRecruiter();
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 50);
        String kw = StringUtils.hasText(keyword) ? keyword.trim() : null;
        String sd = StringUtils.hasText(startDate) ? startDate.trim() : null;
        String ed = StringUtils.hasText(endDate) ? endDate.trim() : null;
        long total = applicationMapper.countRecruiterList(r.getCompanyId(), status, jobId, source, kw, sd, ed);
        List<ApplicationRow> rows = applicationMapper.selectRecruiterList(r.getCompanyId(), status, jobId, source, kw, sd, ed, (pn - 1) * ps, ps);
        List<Map<String, Object>> list = new ArrayList<>();
        if (!rows.isEmpty()) {
            Map<String, String> dict = support.dictMap();
            Map<Long, String> cats = support.categoryMap();
            Map<Long, JobRow> jobCache = new HashMap<>();
            List<String> cities = new ArrayList<>();
            for (ApplicationRow row : rows) {
                if (row.getJobCityCode() != null) cities.add(row.getJobCityCode());
            }
            Map<String, String> regions = support.regionMap(cities);
            for (ApplicationRow row : rows) {
                JobRow job = jobCache.computeIfAbsent(row.getJobId(), lookupMapper::selectJob);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", String.valueOf(row.getId()));
                m.put("applicationId", String.valueOf(row.getId()));
                m.put("applicationNo", row.getApplicationNo());
                Map<String, Object> jobBrief = new LinkedHashMap<>();
                jobBrief.put("id", String.valueOf(row.getJobId()));
                jobBrief.put("title", row.getJobTitle());
                jobBrief.put("cityCode", row.getJobCityCode());
                jobBrief.put("cityName", AppSupport.cityName(regions, row.getJobCityCode()));
                if (job != null) {
                    jobBrief.put("categoryId", job.getCategoryId() == null ? null : String.valueOf(job.getCategoryId()));
                    jobBrief.put("categoryName", cats.get(job.getCategoryId()));
                    jobBrief.put("salaryText", AppSupport.salaryText(job.getSalaryMin(), job.getSalaryMax(), job.getSalaryMonths()));
                }
                m.put("job", jobBrief);
                Map<String, Object> cand = new LinkedHashMap<>();
                cand.put("userId", String.valueOf(row.getUserId()));
                cand.put("nickname", row.getNickname());
                cand.put("avatar", row.getAvatar());
                cand.put("gender", row.getGender());
                cand.put("age", support.ageOf(row.getBirthYear()));
                cand.put("workYearsCode", row.getWorkYearsCode());
                cand.put("workYearsText", AppSupport.expText(dict, row.getWorkYearsCode()));
                cand.put("highestDegreeCode", row.getHighestDegreeCode());
                cand.put("degreeText", AppSupport.degreeText(dict, row.getHighestDegreeCode()));
                cand.put("cityCode", row.getCurrentCityCode());
                cand.put("cityName", AppSupport.cityName(regions, row.getCurrentCityCode()));
                cand.put("selfIntro", row.getSelfIntro());
                m.put("candidate", cand);
                m.put("userId", String.valueOf(row.getUserId()));
                m.put("resumeId", row.getResumeId() == null ? null : String.valueOf(row.getResumeId()));
                m.put("source", row.getSource());
                m.put("sourceText", AppSupport.sourceText(row.getSource()));
                m.put("status", row.getStatus());
                m.put("statusText", AppSupport.appStatusText(row.getStatus()));
                m.put("greeting", row.getGreeting());
                m.put("appliedAt", AppSupport.fmt(row.getAppliedAt()));
                m.put("viewedAt", AppSupport.fmt(row.getViewedAt()));
                m.put("updatedAt", AppSupport.fmt(row.getUpdatedAt()));
                m.put("lastChatAt", AppSupport.fmt(row.getLastChatAt()));
                List<String> reasons = new ArrayList<>();
                int score = 0;
                if (job != null) {
                    if (StringUtils.hasText(job.getCityCode()) && job.getCityCode().equals(row.getCurrentCityCode())) {
                        score += 20;
                        reasons.add("同城");
                    }
                    if (row.getResumeId() != null) {
                        List<String> skills = lookupMapper.selectSkillNames(row.getResumeId());
                        if (skills != null && !skills.isEmpty()) {
                            String title = job.getTitle() == null ? "" : job.getTitle().toLowerCase();
                            String cat = cats.getOrDefault(job.getCategoryId(), "");
                            for (String s : skills) {
                                if (s != null && (title.contains(s.toLowerCase()) || cat.contains(s))) {
                                    score += 20;
                                    reasons.add("技能匹配:" + s);
                                    break;
                                }
                            }
                        }
                    }
                }
                if (StringUtils.hasText(row.getWorkYearsCode()) && !"0".equals(row.getWorkYearsCode()) && !"1".equals(row.getWorkYearsCode())) {
                    score += 15;
                }
                if (StringUtils.hasText(row.getSelfIntro())) {
                    score += 10;
                }
                if (reasons.isEmpty()) {
                    reasons.add("候选人已投递");
                }
                m.put("matchScore", Math.min(100, score));
                m.put("matchReason", reasons);
                list.add(m);
            }
        }
        return page(list, total, pn, ps);
    }

    public Map<String, Object> recruiterStats() {
        RecruiterRow r = requireRecruiter();
        Map<Integer, Long> counts = new HashMap<>();
        for (Map<String, Object> row : applicationMapper.countByStatus(r.getCompanyId())) {
            Object st = row.get("status");
            Object cnt = row.get("cnt");
            if (st != null && cnt != null) {
                counts.put(((Number) st).intValue(), ((Number) cnt).longValue());
            }
        }
        List<Map<String, Object>> list = new ArrayList<>();
        long total = 0;
        for (int s = 0; s <= 7; s++) {
            long c = counts.getOrDefault(s, 0L);
            total += c;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("status", s);
            m.put("statusText", AppSupport.appStatusText(s));
            m.put("count", c);
            list.add(m);
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("list", list);
        res.put("total", total);
        res.put("todayNew", applicationMapper.countTodayNew(r.getCompanyId()));
        return res;
    }

    public Map<String, Object> recruiterTrend(Integer days) {
        RecruiterRow r = requireRecruiter();
        int d = days == null ? 7 : Math.max(1, Math.min(90, days));
        java.time.ZoneId zone = java.time.ZoneId.of("Asia/Shanghai");
        LocalDate end = LocalDate.now(zone);
        LocalDate start = end.minusDays(d - 1);
        Map<String, Long> applyMap = new HashMap<>();
        List<Map<String, Object>> applyRows = applicationMapper.countApplyTrend(r.getCompanyId(), start.toString());
        if (applyRows != null) {
            for (Map<String, Object> row : applyRows) {
                Object cnt = row.get("cnt");
                if (row.get("d") != null && cnt instanceof Number) {
                    applyMap.put(String.valueOf(row.get("d")), ((Number) cnt).longValue());
                }
            }
        }
        Map<String, Long> ivMap = new HashMap<>();
        List<Map<String, Object>> ivRows = applicationMapper.countInterviewTrend(r.getCompanyId(), start.toString());
        if (ivRows != null) {
            for (Map<String, Object> row : ivRows) {
                Object cnt = row.get("cnt");
                if (row.get("d") != null && cnt instanceof Number) {
                    ivMap.put(String.valueOf(row.get("d")), ((Number) cnt).longValue());
                }
            }
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (int i = 0; i < d; i++) {
            String date = start.plusDays(i).toString();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", date);
            m.put("applyCount", applyMap.getOrDefault(date, 0L));
            m.put("interviewCount", ivMap.getOrDefault(date, 0L));
            list.add(m);
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("days", d);
        res.put("startDate", start.toString());
        res.put("endDate", end.toString());
        res.put("list", list);
        return res;
    }

    public Map<String, Object> recruiterRanking() {
        RecruiterRow r = requireRecruiter();
        List<Map<String, Object>> rows = applicationMapper.rankingByRecruiter(r.getCompanyId());
        List<Map<String, Object>> list = new ArrayList<>();
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                Map<String, Object> m = new LinkedHashMap<>();
                Object rid = row.get("recruiter_id");
                m.put("recruiterId", rid == null ? null : String.valueOf(rid));
                m.put("name", row.get("name") == null ? "" : String.valueOf(row.get("name")));
                m.put("applyCount", row.get("apply_count") instanceof Number ? ((Number) row.get("apply_count")).longValue() : 0L);
                m.put("hireCount", row.get("hire_count") instanceof Number ? ((Number) row.get("hire_count")).longValue() : 0L);
                m.put("rejectCount", row.get("reject_count") instanceof Number ? ((Number) row.get("reject_count")).longValue() : 0L);
                list.add(m);
            }
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("list", list);
        res.put("total", list.size());
        return res;
    }

    public Map<String, Object> recruiterApplicationDetail(Long id) {        RecruiterRow r = requireRecruiter();
        ApplicationEntity app = requireCompany(r, id);
        return buildDetail(app, true);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> markViewed(Long id) {
        RecruiterRow r = requireRecruiter();
        ApplicationEntity app = requireCompany(r, id);
        if (app.getStatus() != null && app.getStatus() == 0) {
            changeStatus(app, 1, r.getId(), ROLE_RECRUITER, "招聘者查看投递");
        } else if (app.getViewedAt() == null) {
            UpdateWrapper<ApplicationEntity> uw = new UpdateWrapper<>();
            uw.eq("id", app.getId()).set("viewed_at", OffsetDateTime.now());
            applicationMapper.update(null, uw);
            app.setViewedAt(OffsetDateTime.now());
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(app.getId()));
        m.put("status", app.getStatus());
        m.put("statusText", AppSupport.appStatusText(app.getStatus()));
        m.put("viewedAt", AppSupport.fmt(app.getViewedAt()));
        return m;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateStatus(Long id, StatusUpdateRequest req) {
        RecruiterRow r = requireRecruiter();
        ApplicationEntity app = requireCompany(r, id);
        if (req == null || req.getToStatus() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "目标状态不能为空");
        }
        int to = req.getToStatus();
        if (to != 2 && to != 4 && to != 5 && to != 6) {
            throw new BizException(ErrorCode.APP_STATUS_INVALID, "仅支持变更为 2 沟通中 / 4 已录用 / 5 不合适 / 6 已关闭");
        }
        int from = app.getStatus();
        if (!recruiterTransitionAllowed(from, to)) {
            throw new BizException(ErrorCode.APP_STATUS_INVALID,
                    "当前状态[" + AppSupport.appStatusText(from) + "]不允许变更为[" + AppSupport.appStatusText(to) + "]");
        }
        String remark = req.getRemark() == null ? "招聘者变更状态" : req.getRemark().trim();
        if (remark.length() > 500) {
            remark = remark.substring(0, 500);
        }
        changeStatus(app, to, r.getId(), ROLE_RECRUITER, remark);
        notifyApplicationStatus(app, to);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(app.getId()));
        m.put("fromStatus", from);
        m.put("toStatus", to);
        m.put("status", app.getStatus());
        m.put("statusText", AppSupport.appStatusText(to));
        return m;
    }

    // ---------------- 内部接口 ----------------

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> ensure(EnsureRequest req) {
        if (req == null || req.getJobId() == null || req.getUserId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "jobId 和 userId 不能为空");
        }
        JobRow job = lookupMapper.selectJob(req.getJobId());
        if (job == null) {
            throw new BizException(ErrorCode.JOB_NOT_FOUND);
        }
        Long companyId = req.getCompanyId() != null ? req.getCompanyId() : job.getCompanyId();
        Long recruiterId = req.getRecruiterId() != null ? req.getRecruiterId() : job.getRecruiterId();
        int source = req.getSource() != null ? req.getSource() : 3;
        ApplicationEntity existing = applicationMapper.selectByJobAndUser(job.getId(), req.getUserId());
        boolean created = false;
        ApplicationEntity app;
        if (existing == null) {
            ResumeRow resume = lookupMapper.selectResumeByUserId(req.getUserId());
            app = new ApplicationEntity();
            app.setApplicationNo(genNo("AP"));
            app.setJobId(job.getId());
            app.setCompanyId(companyId);
            app.setRecruiterId(recruiterId);
            app.setUserId(req.getUserId());
            app.setResumeId(resume == null ? null : resume.getId());
            app.setSource(source);
            app.setStatus(0);
            app.setGreeting("");
            app.setAppliedAt(OffsetDateTime.now());
            app.setStatusUpdatedAt(OffsetDateTime.now());
            applicationMapper.insert(app);
            writeLog(app.getId(), null, 0, null, ROLE_SYSTEM, "会话建立创建求职进展");
            created = true;
            app = applicationMapper.selectById(app.getId());
        } else {
            app = existing;
            if (app.getStatus() != null && app.getStatus() >= 4) {
                int old = app.getStatus();
                UpdateWrapper<ApplicationEntity> uw = new UpdateWrapper<>();
                uw.eq("id", app.getId())
                        .set("status", 0).set("source", source).set("applied_at", OffsetDateTime.now())
                        .setSql("viewed_at = NULL").set("status_updated_at", OffsetDateTime.now());
                applicationMapper.update(null, uw);
                writeLog(app.getId(), old, 0, null, ROLE_SYSTEM, "重新建立沟通，重置进展");
                app = applicationMapper.selectById(app.getId());
            }
        }
        if (app.getStatus() != null && app.getStatus() >= 0 && app.getStatus() <= 3 && app.getStatus() != 2) {
            changeStatus(app, 2, null, ROLE_SYSTEM, "沟通建立");
            app = applicationMapper.selectById(app.getId());
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(app.getId()));
        m.put("applicationId", String.valueOf(app.getId()));
        m.put("applicationNo", app.getApplicationNo());
        m.put("status", app.getStatus());
        m.put("statusText", AppSupport.appStatusText(app.getStatus()));
        m.put("created", created);
        return m;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> systemUpdateStatus(Long id, StatusUpdateRequest req) {
        if (req == null || req.getToStatus() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "目标状态不能为空");
        }
        ApplicationEntity app = applicationMapper.selectById(id);
        if (app == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "求职进展不存在");
        }
        int from = app.getStatus();
        int to = req.getToStatus();
        if (!systemTransitionAllowed(from, to)) {
            throw new BizException(ErrorCode.APP_STATUS_INVALID,
                    "当前状态[" + AppSupport.appStatusText(from) + "]不允许系统变更为[" + AppSupport.appStatusText(to) + "]");
        }
        if (from == to) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(app.getId()));
            m.put("fromStatus", from);
            m.put("toStatus", to);
            m.put("status", app.getStatus());
            m.put("statusText", AppSupport.appStatusText(to));
            return m;
        }
        String remark = StringUtils.hasText(req.getRemark()) ? req.getRemark().trim() : "系统更新状态";
        changeStatus(app, to, null, ROLE_SYSTEM, remark);
        notifyApplicationStatus(app, to);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(app.getId()));
        m.put("fromStatus", from);
        m.put("toStatus", to);
        m.put("status", app.getStatus());
        m.put("statusText", AppSupport.appStatusText(to));
        return m;
    }

    public Map<String, Object> dailyStats(String date) {
        LocalDate d;
        try {
            d = StringUtils.hasText(date) ? LocalDate.parse(date.trim()) : LocalDate.now(AppSupport.ZONE);
        } catch (Exception e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "date 格式应为 yyyy-MM-dd");
        }
        OffsetDateTime start = d.atStartOfDay(AppSupport.ZONE).toOffsetDateTime();
        OffsetDateTime end = start.plusDays(1);
        String s = AppSupport.DT.format(start);
        String e = AppSupport.DT.format(end);
        QueryWrapper<ApplicationEntity> aq = new QueryWrapper<>();
        aq.apply("applied_at >= CAST({0} AS timestamptz) AND applied_at < CAST({1} AS timestamptz)", s, e);
        long appCount = applicationMapper.selectCount(aq);
        QueryWrapper<InterviewEntity> iq = new QueryWrapper<>();
        iq.apply("start_time >= CAST({0} AS timestamptz) AND start_time < CAST({1} AS timestamptz)", s, e);
        long ivCount = interviewMapper.selectCount(iq);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("date", d.toString());
        m.put("applicationCount", appCount);
        m.put("interviewCount", ivCount);
        return m;
    }

    // ---------------- 详情组装 ----------------

    private ApplicationEntity requireOwn(Long userId, Long id) {
        ApplicationEntity app = applicationMapper.selectById(id);
        if (app == null || !userId.equals(app.getUserId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "求职进展不存在");
        }
        return app;
    }

    private ApplicationEntity requireCompany(RecruiterRow r, Long id) {
        ApplicationEntity app = applicationMapper.selectById(id);
        if (app == null || !r.getCompanyId().equals(app.getCompanyId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "求职进展不存在");
        }
        return app;
    }

    private Map<String, Object> buildDetail(ApplicationEntity app, boolean recruiterView) {
        Map<String, String> dict = support.dictMap();
        Map<Long, String> cats = support.categoryMap();
        JobRow job = lookupMapper.selectJob(app.getJobId());
        CompanyRow company = lookupMapper.selectCompany(app.getCompanyId());
        RecruiterRow recruiter = lookupMapper.selectRecruiterById(app.getRecruiterId());
        UserRow user = lookupMapper.selectUser(app.getUserId());
        ProfileRow profile = lookupMapper.selectProfile(app.getUserId());
        Set<String> codes = new HashSet<>();
        if (job != null && job.getCityCode() != null) codes.add(job.getCityCode());
        if (profile != null && profile.getCurrentCityCode() != null) codes.add(profile.getCurrentCityCode());
        Map<String, String> regions = support.regionMap(codes);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(app.getId()));
        m.put("applicationId", String.valueOf(app.getId()));
        m.put("applicationNo", app.getApplicationNo());
        m.put("status", app.getStatus());
        m.put("statusText", AppSupport.appStatusText(app.getStatus()));
        m.put("source", app.getSource());
        m.put("sourceText", AppSupport.sourceText(app.getSource()));
        m.put("greeting", app.getGreeting());
        m.put("appliedAt", AppSupport.fmt(app.getAppliedAt()));
        m.put("viewedAt", AppSupport.fmt(app.getViewedAt()));
        m.put("statusUpdatedAt", AppSupport.fmt(app.getStatusUpdatedAt()));
        m.put("updatedAt", AppSupport.fmt(app.getUpdatedAt()));
        m.put("job", support.jobMap(job, dict, cats, regions));
        m.put("company", support.companyMap(company));
        if (recruiter != null) {
            Map<String, Object> rm = new LinkedHashMap<>();
            rm.put("id", String.valueOf(recruiter.getId()));
            rm.put("name", StringUtils.hasText(recruiter.getRealName()) ? recruiter.getRealName() : recruiter.getNickname());
            rm.put("positionTitle", recruiter.getPositionTitle());
            rm.put("avatar", recruiter.getAvatar());
            m.put("recruiter", rm);
        }
        if (recruiterView && user != null) {
            Map<String, Object> cand = support.candidateMap(user, profile, dict, regions);
            if (recruiterView) {
                cand.put("phone", support.safeDecrypt(user.getPhoneCipher()));
            }
            m.put("candidate", cand);
            m.put("resume", resumeDetail(app.getUserId(), app.getResumeId(), dict));
        }
        List<StatusLogEntity> logs = statusLogMapper.selectTimeline(app.getId());
        List<Map<String, Object>> timeline = new ArrayList<>();
        for (StatusLogEntity l : logs) {
            Map<String, Object> t = new LinkedHashMap<>();
            t.put("fromStatus", l.getFromStatus());
            t.put("status", l.getToStatus());
            t.put("toStatus", l.getToStatus());
            t.put("statusText", AppSupport.appStatusText(l.getToStatus()));
            t.put("remark", l.getRemark());
            t.put("operatorRole", l.getOperatorRole());
            t.put("operatorRoleText", AppSupport.operatorRoleText(l.getOperatorRole()));
            t.put("createdAt", AppSupport.fmt(l.getCreatedAt()));
            timeline.add(t);
        }
        m.put("timeline", timeline);
        List<Map<String, Object>> interviews = new ArrayList<>();
        for (InterviewEntity iv : interviewMapper.selectByApplication(app.getId())) {
            interviews.add(interviewBriefMap(iv, job, company, recruiter, recruiterView));
        }
        m.put("interviews", interviews);
        return m;
    }

    public Map<String, Object> interviewBriefMap(InterviewEntity iv, JobRow job, CompanyRow company, RecruiterRow recruiter, boolean includeContactPhone) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(iv.getId()));
        m.put("interviewId", String.valueOf(iv.getId()));
        m.put("interviewNo", iv.getInterviewNo());
        m.put("applicationId", String.valueOf(iv.getApplicationId()));
        m.put("jobId", String.valueOf(iv.getJobId()));
        m.put("jobTitle", job == null ? null : job.getTitle());
        m.put("companyName", company == null ? null : company.getName());
        if (recruiter != null) {
            m.put("recruiterName", StringUtils.hasText(recruiter.getRealName()) ? recruiter.getRealName() : recruiter.getNickname());
        }
        m.put("round", iv.getRound());
        m.put("interviewType", iv.getInterviewType());
        m.put("interviewTypeText", AppSupport.interviewTypeText(iv.getInterviewType()));
        m.put("startTime", AppSupport.fmt(iv.getStartTime()));
        m.put("durationMin", iv.getDurationMin());
        m.put("address", iv.getAddress());
        m.put("lng", iv.getLng());
        m.put("lat", iv.getLat());
        m.put("meetingUrl", iv.getMeetingUrl());
        m.put("contactName", iv.getContactName());
        if (includeContactPhone) {
            m.put("contactPhone", support.safeDecrypt(iv.getContactPhoneCipher()));
        }
        m.put("status", iv.getStatus());
        m.put("statusText", AppSupport.interviewStatusText(iv.getStatus()));
        m.put("declineReason", iv.getDeclineReason());
        m.put("rescheduleTime", AppSupport.fmt(iv.getRescheduleTime()));
        m.put("rescheduleRemark", iv.getRescheduleRemark());
        m.put("remark", iv.getRemark());
        m.put("createdAt", AppSupport.fmt(iv.getCreatedAt()));
        m.put("updatedAt", AppSupport.fmt(iv.getUpdatedAt()));
        return m;
    }

    public Map<String, Object> resumeDetail(Long userId, Long resumeId, Map<String, String> dict) {
        ResumeRow resume = resumeId == null ? lookupMapper.selectResumeByUserId(userId) : lookupMapper.selectResumeById(resumeId);
        if (resume == null) {
            resume = lookupMapper.selectResumeByUserId(userId);
        }
        if (resume == null) {
            return null;
        }
        UserRow user = lookupMapper.selectUser(userId);
        ProfileRow profile = lookupMapper.selectProfile(userId);
        Map<String, Object> basic = new LinkedHashMap<>();
        if (user != null) {
            String real = support.safeDecrypt(user.getRealNameCipher());
            basic.put("name", StringUtils.hasText(real) ? real : user.getNickname());
            basic.put("gender", user.getGender());
            basic.put("age", support.ageOf(user.getBirthYear()));
            basic.put("avatar", user.getAvatar());
            basic.put("phone", support.safeDecrypt(user.getPhoneCipher()));
        }
        if (profile != null) {
            basic.put("workYearsCode", profile.getWorkYearsCode());
            basic.put("workYearsText", AppSupport.expText(dict, profile.getWorkYearsCode()));
            basic.put("highestDegreeCode", profile.getHighestDegreeCode());
            basic.put("degreeText", AppSupport.degreeText(dict, profile.getHighestDegreeCode()));
            basic.put("currentCityCode", profile.getCurrentCityCode());
            basic.put("jobStatus", profile.getJobStatus());
            basic.put("jobStatusText", AppSupport.jobSeekStatusText(dict, profile.getJobStatus()));
            basic.put("selfIntro", profile.getSelfIntro());
            basic.put("advantage", profile.getAdvantage());
            Map<String, String> regions = support.regionMap(profile.getCurrentCityCode() == null ? Collections.emptyList() : Collections.singletonList(profile.getCurrentCityCode()));
            basic.put("currentCityName", AppSupport.cityName(regions, profile.getCurrentCityCode()));
        }
        Map<Long, String> cats = support.categoryMap();
        List<Map<String, Object>> intentions = new ArrayList<>();
        List<String> cityCodes = new ArrayList<>();
        for (Map<String, Object> it : lookupMapper.selectIntentions(resume.getId())) {
            Map<String, Object> x = new LinkedHashMap<>();
            String cityCode = str(it.get("city_code"));
            if (cityCode != null) cityCodes.add(cityCode);
            Object catId = it.get("category_id");
            Integer smin = intObj(it.get("salary_min"));
            Integer smax = intObj(it.get("salary_max"));
            Integer jt = intObj(it.get("job_type"));
            x.put("cityCode", cityCode);
            x.put("categoryId", catId == null ? null : String.valueOf(catId));
            x.put("categoryName", catId == null ? null : cats.get(((Number) catId).longValue()));
            x.put("salaryMin", smin);
            x.put("salaryMax", smax);
            x.put("salaryText", AppSupport.salaryText(smin, smax, 12).replaceAll("·12薪$", ""));
            x.put("jobType", jt);
            x.put("jobTypeText", jt == null ? "全职" : (jt == 2 ? "兼职" : jt == 3 ? "实习" : "全职"));
            x.put("isDefault", intObj(it.get("is_default")));
            intentions.add(x);
        }
        Map<String, String> regions = support.regionMap(cityCodes);
        for (Map<String, Object> it : intentions) {
            it.put("cityName", AppSupport.cityName(regions, (String) it.get("cityCode")));
        }
        List<Map<String, Object>> educations = new ArrayList<>();
        for (Map<String, Object> e : lookupMapper.selectEducations(resume.getId())) {
            Map<String, Object> x = new LinkedHashMap<>(e);
            Object dc = e.get("degreeCode");
            x.put("degreeText", AppSupport.degreeText(dict, dc == null ? null : String.valueOf(dc)));
            educations.add(x);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        Map<String, Object> rm = new LinkedHashMap<>();
        rm.put("id", String.valueOf(resume.getId()));
        rm.put("title", resume.getTitle());
        rm.put("completeness", resume.getCompleteness());
        rm.put("isOpen", resume.getIsOpen());
        rm.put("updatedAt", AppSupport.fmt(resume.getUpdatedAt()));
        out.put("resume", rm);
        out.put("basic", basic);
        out.put("intentions", intentions);
        out.put("educations", educations);
        out.put("works", lookupMapper.selectWorks(resume.getId()));
        out.put("projects", lookupMapper.selectProjects(resume.getId()));
        out.put("skills", lookupMapper.selectSkills(resume.getId()));
        out.put("attachments", lookupMapper.selectAttachments(resume.getId()));
        return out;
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static Integer intObj(Object o) {
        return o == null ? null : ((Number) o).intValue();
    }

    private List<String> collectJobRegions(List<Long> jobIds) {
        List<String> codes = new ArrayList<>();
        if (jobIds == null) return codes;
        for (Long jid : new HashSet<>(jobIds)) {
            if (jid == null) continue;
            JobRow j = lookupMapper.selectJob(jid);
            if (j != null && j.getCityCode() != null) codes.add(j.getCityCode());
        }
        return codes;
    }

    public static Map<String, Object> page(List<Map<String, Object>> list, long total, int pageNum, int pageSize) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("list", list);
        m.put("total", total);
        m.put("pageNum", pageNum);
        m.put("pageSize", pageSize);
        m.put("hasMore", (long) pageNum * pageSize < total);
        return m;
    }

    private static String genNo(String prefix) {
        return prefix + OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + String.format("%04d", new Random().nextInt(10000));
    }
}
