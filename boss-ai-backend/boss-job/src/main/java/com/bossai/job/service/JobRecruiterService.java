package com.bossai.job.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.web.UserContext;
import com.bossai.job.dto.JobSaveRequest;
import com.bossai.job.dto.RecruiterJobQuery;
import com.bossai.job.dto.UseCardRequest;
import com.bossai.job.entity.*;
import com.bossai.job.mapper.*;
import com.bossai.job.vo.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class JobRecruiterService {

    public static final int STATUS_DRAFT = 0;
    public static final int STATUS_PENDING = 1;
    public static final int STATUS_ONLINE = 2;
    public static final int STATUS_REJECTED = 3;
    public static final int STATUS_OFFLINE = 4;
    public static final int STATUS_CLOSED = 5;
    public static final int STATUS_EXPIRED = 6;

    private final JobMapper jobMapper;
    private final JobCategoryMapper categoryMapper;
    private final JobCompanyMapper companyMapper;
    private final JobRecruiterMapper recruiterMapper;
    private final JobAuditLogMapper auditLogMapper;
    private final JobRefreshLogMapper refreshLogMapper;
    private final JobBrowseHistoryMapper browseMapper;
    private final JobPublicService publicService;
    private final ObjectMapper objectMapper;
    private final PaymentClient paymentClient;

    @Value("${boss.job.online-limit:20}")
    private int onlineLimit;
    @Value("${boss.job.sensitive-words:}")
    private String sensitiveWords;

    public static class RecruiterCtx {
        public Long userId;
        public Long recruiterId;
        public Long companyId;
    }

    public RecruiterCtx requireCtx() {
        Long userId = UserContext.requireUserId();
        if (!UserContext.hasRole("RECRUITER")) {
            throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "请先以招聘者身份注册/登录");
        }
        JobRecruiterEntity recruiter = recruiterMapper.selectOne(new QueryWrapper<JobRecruiterEntity>()
                .eq("user_id", userId).last("LIMIT 1"));
        if (recruiter == null) {
            throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "请先完善招聘者资料并提交企业认证");
        }
        if (recruiter.getCompanyId() == null) {
            throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "尚未绑定企业，请先完成企业认证");
        }
        JobCompanyEntity company = companyMapper.selectById(recruiter.getCompanyId());
        if (company == null) {
            throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "所属企业不存在");
        }
        if (company.getVerifyStatus() == null || company.getVerifyStatus() != 2) {
            throw new BizException(ErrorCode.COMPANY_NOT_VERIFIED, "企业未完成认证或认证审核中，请先完成企业认证");
        }
        RecruiterCtx ctx = new RecruiterCtx();
        ctx.userId = userId;
        ctx.recruiterId = recruiter.getId();
        ctx.companyId = recruiter.getCompanyId();
        return ctx;
    }

    @Transactional(readOnly = true)
    public PageVO<JobListItemVO> pageJobs(RecruiterJobQuery q) {
        RecruiterCtx ctx = requireCtx();
        boolean mine = q.getScope() == null || !"company".equals(q.getScope());
        int pn = JobPublicService.normalizePageNum(q.getPageNum());
        int ps = JobPublicService.normalizePageSize(q.getPageSize());
        List<Long> categoryIds = publicService.expandCategoryIds(q.getCategoryId());
        if (StringUtils.hasText(q.getKeyword())) {
            q.setKeyword(q.getKeyword().trim());
        }
        List<JobListItemVO> list = jobMapper.selectRecruiterPage(q, categoryIds, ctx.companyId, ctx.recruiterId, mine, (pn - 1) * ps, ps);
        long total = jobMapper.countRecruiter(q, categoryIds, ctx.companyId, ctx.recruiterId, mine);
        publicService.enrichList(list);
        return PageVO.of(list, total, pn, ps);
    }

    @Transactional(readOnly = true)
    public JobQuotaVO quota() {
        RecruiterCtx ctx = requireCtx();
        JobQuotaVO vo = new JobQuotaVO();
        Map<String, Object> benefits = paymentClient.resolveBenefits(ctx.userId, 2);
        int quota = benefitInt(benefits, "jobQuota", onlineLimit);
        int daily = benefitInt(benefits, "refreshDaily", 1);
        int used = refreshLogMapper.countToday(ctx.recruiterId);
        vo.setOnlineCount(countCompanyJobs(ctx.companyId, STATUS_ONLINE));
        vo.setOnlineLimit(quota);
        Long draftCnt = jobMapper.selectCount(new QueryWrapper<JobEntity>()
                .eq("recruiter_id", ctx.recruiterId).eq("status", STATUS_DRAFT));
        vo.setDraftCount(draftCnt == null ? 0 : draftCnt.intValue());
        vo.setRefreshUsedToday(used);
        vo.setRefreshDaily(daily);
        vo.setRefreshRemaining(Math.max(0, daily - used));
        vo.setCanRefreshFree(used < daily);
        vo.setVip(benefitBool(benefits, "vip", false));
        vo.setAdvancedSearch(benefitBool(benefits, "advancedSearch", false));
        return vo;
    }

    @Transactional
    public Map<String, Object> create(JobSaveRequest req) {
        RecruiterCtx ctx = requireCtx();
        Normalized n = validate(req);
        boolean submit = Boolean.TRUE.equals(req.getSubmit());
        int status = STATUS_DRAFT;
        OffsetDateTime now = OffsetDateTime.now();
        JobEntity job = new JobEntity();
        applyFields(job, n);
        job.setCompanyId(ctx.companyId);
        job.setRecruiterId(ctx.recruiterId);
        job.setPublisherId(ctx.userId);
        job.setJobNo(nextJobNo());
        job.setViewCount(0);
        job.setChatCount(0);
        job.setApplyCount(0);
        job.setFavoriteCount(0);
        job.setRefreshAt(now);
        job.setCreatedAt(now);
        job.setUpdatedAt(now);
        job.setDeleted(0);
        if (submit) {
            checkOnlineLimit(ctx);
            status = STATUS_PENDING;
        }
        job.setStatus(status);
        jobMapper.insert(job);
        log(job.getId(), "CREATE", ctx.userId, null);
        if (submit) {
            log(job.getId(), "SUBMIT", ctx.userId, null);
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("id", job.getId());
        res.put("jobNo", job.getJobNo());
        res.put("status", job.getStatus());
        return res;
    }

    @Transactional
    public JobDetailVO detail(Long id) {
        RecruiterCtx ctx = requireCtx();
        JobEntity job = requireOwned(id, ctx);
        JobDetailVO vo = jobMapper.selectJobDetail(job.getId(), false);
        if (vo == null) {
            throw new BizException(ErrorCode.JOB_NOT_FOUND);
        }
        publicService.enrichList(Collections.singletonList(vo));
        vo.setAuditLogs(auditLogMapper.selectList(new QueryWrapper<JobAuditLogEntity>()
                .eq("job_id", id).orderByDesc("created_at", "id").last("LIMIT 20")));
        return vo;
    }

    @Transactional
    public Map<String, Object> update(Long id, JobSaveRequest req) {
        RecruiterCtx ctx = requireCtx();
        JobEntity job = requireOwned(id, ctx);
        if (job.getStatus() == STATUS_CLOSED) {
            throw new BizException(ErrorCode.JOB_STATUS_INVALID, "已关闭的职位不可编辑");
        }
        Normalized n = validate(req);
        applyFields(job, n);
        boolean submitted = false;
        if (Boolean.TRUE.equals(req.getSubmit())
                && (job.getStatus() == STATUS_DRAFT || job.getStatus() == STATUS_REJECTED
                || job.getStatus() == STATUS_OFFLINE || job.getStatus() == STATUS_EXPIRED)) {
            OffsetDateTime now = OffsetDateTime.now();
            job.setAuditRemark(null);
            job.setRefreshAt(now);
            submitted = true;
            checkOnlineLimit(ctx);
            job.setStatus(STATUS_PENDING);
        } else if (job.getStatus() == STATUS_ONLINE && job.getExpireAt() != null && job.getExpireAt().isBefore(OffsetDateTime.now())) {
            job.setStatus(STATUS_EXPIRED);
        }
        job.setUpdatedAt(OffsetDateTime.now());
        jobMapper.updateById(job);
        log(id, "UPDATE", ctx.userId, null);
        if (submitted) {
            log(id, "SUBMIT", ctx.userId, null);
        }
        return result(id, job.getJobNo(), job.getStatus());
    }

    @Transactional
    public Map<String, Object> submit(Long id) {
        RecruiterCtx ctx = requireCtx();
        JobEntity job = requireOwned(id, ctx);
        int st = job.getStatus();
        if (st != STATUS_DRAFT && st != STATUS_REJECTED && st != STATUS_OFFLINE && st != STATUS_EXPIRED) {
            throw new BizException(ErrorCode.JOB_STATUS_INVALID, "当前状态不可提交审核");
        }
        OffsetDateTime now = OffsetDateTime.now();
        job.setAuditRemark(null);
        job.setRefreshAt(now);
        checkOnlineLimit(ctx);
        job.setStatus(STATUS_PENDING);
        jobMapper.updateById(job);
        log(id, "SUBMIT", ctx.userId, null);
        return result(id, job.getJobNo(), job.getStatus());
    }

    @Transactional
    public Map<String, Object> offline(Long id) {
        RecruiterCtx ctx = requireCtx();
        JobEntity job = requireOwned(id, ctx);
        if (job.getStatus() != STATUS_ONLINE) {
            throw new BizException(ErrorCode.JOB_STATUS_INVALID, "仅招聘中的职位可下线");
        }
        job.setStatus(STATUS_OFFLINE);
        jobMapper.updateById(job);
        log(id, "OFFLINE", ctx.userId, null);
        return result(id, job.getJobNo(), job.getStatus());
    }

    @Transactional
    public Map<String, Object> online(Long id) {
        RecruiterCtx ctx = requireCtx();
        JobEntity job = requireOwned(id, ctx);
        if (job.getStatus() != STATUS_OFFLINE && job.getStatus() != STATUS_EXPIRED) {
            throw new BizException(ErrorCode.JOB_STATUS_INVALID, "仅已下线的职位可重新上线");
        }
        OffsetDateTime now = OffsetDateTime.now();
        job.setRefreshAt(now);
        checkOnlineLimit(ctx);
        job.setStatus(STATUS_PENDING);
        job.setAuditRemark(null);
        jobMapper.updateById(job);
        log(id, "SUBMIT", ctx.userId, null);
        return result(id, job.getJobNo(), job.getStatus());
    }

    @Transactional
    public Map<String, Object> close(Long id) {
        RecruiterCtx ctx = requireCtx();
        JobEntity job = requireOwned(id, ctx);
        int st = job.getStatus();
        if (st != STATUS_PENDING && st != STATUS_ONLINE && st != STATUS_OFFLINE) {
            throw new BizException(ErrorCode.JOB_STATUS_INVALID, "当前状态不可关闭");
        }
        job.setStatus(STATUS_CLOSED);
        jobMapper.updateById(job);
        log(id, "CLOSE", ctx.userId, null);
        return result(id, job.getJobNo(), job.getStatus());
    }

    @Transactional
    public void delete(Long id) {
        RecruiterCtx ctx = requireCtx();
        JobEntity job = requireOwned(id, ctx);
        if (job.getStatus() != STATUS_DRAFT && job.getStatus() != STATUS_CLOSED) {
            throw new BizException(ErrorCode.JOB_STATUS_INVALID, "仅草稿或已关闭的职位可删除");
        }
        jobMapper.deleteById(id);
    }

    @Transactional
    public Map<String, Object> copy(Long id) {
        RecruiterCtx ctx = requireCtx();
        JobEntity src = requireOwned(id, ctx);
        OffsetDateTime now = OffsetDateTime.now();
        JobEntity job = new JobEntity();
        job.setJobNo(nextJobNo());
        job.setCompanyId(src.getCompanyId());
        job.setRecruiterId(ctx.recruiterId);
        job.setPublisherId(ctx.userId);
        String title = src.getTitle() + "（副本）";
        job.setTitle(title.length() > 100 ? title.substring(0, 100) : title);
        job.setCategoryId(src.getCategoryId());
        job.setSalaryMin(src.getSalaryMin());
        job.setSalaryMax(src.getSalaryMax());
        job.setSalaryMonths(src.getSalaryMonths());
        job.setCityCode(src.getCityCode());
        job.setDistrictCode(src.getDistrictCode());
        job.setBusinessArea(src.getBusinessArea());
        job.setAddress(src.getAddress());
        job.setLng(src.getLng());
        job.setLat(src.getLat());
        job.setExperienceCode(src.getExperienceCode());
        job.setDegreeCode(src.getDegreeCode());
        job.setJobType(src.getJobType());
        job.setHeadcount(src.getHeadcount());
        job.setDescription(src.getDescription());
        job.setBenefits(src.getBenefits());
        job.setStatus(STATUS_DRAFT);
        job.setViewCount(0);
        job.setChatCount(0);
        job.setApplyCount(0);
        job.setFavoriteCount(0);
        job.setRefreshAt(now);
        job.setCreatedAt(now);
        job.setUpdatedAt(now);
        job.setDeleted(0);
        jobMapper.insert(job);
        log(job.getId(), "COPY", ctx.userId, "复制自职位#" + src.getId());
        return result(job.getId(), job.getJobNo(), job.getStatus());
    }

    @Transactional
    public Map<String, Object> refresh(Long id) {
        RecruiterCtx ctx = requireCtx();
        JobEntity job = requireOwned(id, ctx);
        if (job.getStatus() != STATUS_ONLINE) {
            throw new BizException(ErrorCode.JOB_STATUS_INVALID, "仅招聘中的职位可刷新");
        }
        int used = refreshLogMapper.countToday(ctx.recruiterId);
        int daily = benefitInt(paymentClient.resolveBenefits(ctx.userId, 2), "refreshDaily", 1);
        if (used >= daily) {
            throw new BizException(ErrorCode.JOB_REFRESH_LIMIT, "今日刷新次数已用完（每日 " + daily + " 次），可使用刷新卡");
        }
        OffsetDateTime now = OffsetDateTime.now();
        job.setRefreshAt(now);
        jobMapper.updateById(job);
        JobRefreshLogEntity logEntity = new JobRefreshLogEntity();
        logEntity.setJobId(id);
        logEntity.setRecruiterId(ctx.recruiterId);
        logEntity.setRefreshType(1);
        refreshLogMapper.insert(logEntity);
        Map<String, Object> res = result(id, job.getJobNo(), job.getStatus());
        res.put("refreshAt", now);
        res.put("refreshUsedToday", used + 1);
        res.put("refreshDaily", daily);
        return res;
    }

    @Transactional
    public Map<String, Object> useCard(Long id, UseCardRequest req, String idemKey) {
        RecruiterCtx ctx = requireCtx();
        JobEntity job = requireOwned(id, ctx);
        if (job.getStatus() != STATUS_ONLINE) {


            throw new BizException(ErrorCode.JOB_STATUS_INVALID, "仅招聘中的职位可使用道具卡");
        }
        String raw = req == null || req.getCardType() == null ? "" : req.getCardType().trim().toLowerCase();
        int assetType;
        String cardType;
        String assetName;
        if ("top".equals(raw) || "3".equals(raw)) {
            assetType = 3;
            cardType = "top";
            assetName = "置顶卡";
        } else if ("urgent".equals(raw) || "4".equals(raw)) {
            assetType = 4;
            cardType = "urgent";
            assetName = "加急卡";
        } else if ("refresh".equals(raw) || "5".equals(raw)) {
            assetType = 5;
            cardType = "refresh";
            assetName = "刷新卡";
        } else {
            throw new BizException(ErrorCode.BAD_REQUEST, "cardType 仅支持 top/urgent/refresh");
        }
        String bizId = StringUtils.hasText(idemKey)
                ? truncate("job:" + id + ":" + cardType + ":" + idemKey.trim(), 64)
                : "job:" + id + ":" + cardType + ":" + System.currentTimeMillis();
        PaymentClient.DeductResult dr = paymentClient.deduct(ctx.userId, 2, assetType, 1,
                "job_card", bizId, "职位#" + id + "使用" + assetName);
        if (!dr.available || (!dr.success && !dr.insufficient)) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "支付/权益服务暂不可用，请稍后重试");
        }
        if (dr.insufficient || !dr.success) {
            throw new BizException(ErrorCode.INSUFFICIENT_BALANCE, assetName + "不足，请先购买");
        }
        OffsetDateTime now = OffsetDateTime.now();
        Map<String, Object> res = result(id, job.getJobNo(), job.getStatus());
        res.put("cardType", cardType);
        res.put("assetType", assetType);
        if (dr.data != null && dr.data.get("balanceAfter") != null) {
            res.put("assetBalance", dr.data.get("balanceAfter"));
        }
        boolean deduped = dr.data != null && Boolean.TRUE.equals(dr.data.get("deduped"));
        res.put("deduped", deduped);
        if (deduped) {
            res.put("topUntil", job.getTopUntil());
            res.put("urgentUntil", job.getUrgentUntil());
            res.put("refreshAt", job.getRefreshAt());
            return res;
        }
        if ("top".equals(cardType)) {
            OffsetDateTime base = job.getTopUntil() != null && job.getTopUntil().isAfter(now) ? job.getTopUntil() : now;
            OffsetDateTime until = base.plusHours(24);
            job.setTopUntil(until);
            job.setUpdatedAt(now);
            jobMapper.updateById(job);
            log(id, "USE_CARD_TOP", ctx.userId, "使用置顶卡1张，置顶24小时");
            res.put("topUntil", until);
        } else if ("urgent".equals(cardType)) {
            OffsetDateTime base = job.getUrgentUntil() != null && job.getUrgentUntil().isAfter(now) ? job.getUrgentUntil() : now;
            OffsetDateTime until = base.plusHours(24);
            job.setUrgentUntil(until);
            job.setUpdatedAt(now);
            jobMapper.updateById(job);
            log(id, "USE_CARD_URGENT", ctx.userId, "使用加急卡1张，加急24小时");
            res.put("urgentUntil", until);
        } else {
            job.setRefreshAt(now);
            job.setUpdatedAt(now);
            jobMapper.updateById(job);
            JobRefreshLogEntity refreshLog = new JobRefreshLogEntity();
            refreshLog.setJobId(id);
            refreshLog.setRecruiterId(ctx.recruiterId);
            refreshLog.setRefreshType(2);
            refreshLogMapper.insert(refreshLog);
            log(id, "USE_CARD_REFRESH", ctx.userId, "使用刷新卡1张");
            res.put("refreshAt", now);
        }
        return res;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> jobStats(Long id) {
        RecruiterCtx ctx = requireCtx();
        JobEntity job = requireOwned(id, ctx);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("jobId", job.getId());
        res.put("viewCount", job.getViewCount());
        res.put("chatCount", job.getChatCount());
        res.put("applyCount", job.getApplyCount());
        res.put("favoriteCount", job.getFavoriteCount());
        res.put("todayView", browseMapper.countToday(id));
        int view = job.getViewCount() == null ? 0 : job.getViewCount();
        int apply = job.getApplyCount() == null ? 0 : job.getApplyCount();
        BigDecimal rate = view == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(apply * 100.0 / view).setScale(2, RoundingMode.HALF_UP);
        res.put("applyRate", rate);
        return res;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> overviewStats() {
        RecruiterCtx ctx = requireCtx();
        List<JobEntity> jobs = jobMapper.selectList(new QueryWrapper<JobEntity>().eq("company_id", ctx.companyId));
        int online = 0, pending = 0, offline = 0, view = 0, chat = 0, apply = 0, fav = 0;
        for (JobEntity j : jobs) {
            if (j.getStatus() != null) {
                if (j.getStatus() == STATUS_ONLINE) online++;
                else if (j.getStatus() == STATUS_PENDING) pending++;
                else if (j.getStatus() == STATUS_OFFLINE) offline++;
            }
            view += j.getViewCount() == null ? 0 : j.getViewCount();
            chat += j.getChatCount() == null ? 0 : j.getChatCount();
            apply += j.getApplyCount() == null ? 0 : j.getApplyCount();
            fav += j.getFavoriteCount() == null ? 0 : j.getFavoriteCount();
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("totalJobs", jobs.size());
        res.put("onlineCount", online);
        res.put("pendingCount", pending);
        res.put("offlineCount", offline);
        res.put("totalView", view);
        res.put("totalChat", chat);
        res.put("totalApply", apply);
        res.put("totalFavorite", fav);
        res.put("refreshUsedToday", refreshLogMapper.countToday(ctx.recruiterId));
        Map<String, Object> benefits = paymentClient.resolveBenefits(ctx.userId, 2);
        res.put("onlineLimit", benefitInt(benefits, "jobQuota", onlineLimit));
        res.put("refreshDaily", benefitInt(benefits, "refreshDaily", 1));
        res.put("vip", benefitBool(benefits, "vip", false));
        return res;
    }

    private int countCompanyJobs(Long companyId, int status) {
        Long cnt = jobMapper.selectCount(new QueryWrapper<JobEntity>()
                .eq("company_id", companyId).eq("status", status));
        return cnt == null ? 0 : cnt.intValue();
    }

    private void checkOnlineLimit(RecruiterCtx ctx) {
        int quota = benefitInt(paymentClient.resolveBenefits(ctx.userId, 2), "jobQuota", onlineLimit);
        if (countCompanyJobs(ctx.companyId, STATUS_ONLINE) >= quota) {
            throw new BizException(ErrorCode.JOB_ONLINE_LIMIT, "在线职位数量已达上限（" + quota + "）");
        }
    }

    /** 内部调用（如招聘会员全额退款被终止后）：按企业最新在线额度，自动下线超额职位（保留最早在线者，下线较新的） */
    @Transactional
    public Map<String, Object> offlineExcessByQuota(Long userId, Integer limit) {
        if (userId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "userId 不能为空");
        }
        int cap = limit == null ? onlineLimit : Math.max(0, limit);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("userId", userId);
        res.put("limit", cap);
        JobRecruiterEntity recruiter = recruiterMapper.selectByUserId(userId);
        if (recruiter == null || recruiter.getCompanyId() == null) {
            res.put("recruiterId", recruiter == null ? null : recruiter.getId());
            res.put("companyId", null);
            res.put("onlineBefore", 0);
            res.put("onlineAfter", 0);
            res.put("offlined", 0);
            res.put("offlineJobIds", Collections.emptyList());
            return res;
        }
        List<Long> onlineIds = jobMapper.selectOnlineIdsByCompany(recruiter.getCompanyId());
        int before = onlineIds.size();
        List<Long> offlinedIds = new ArrayList<>();
        for (int i = cap; i < onlineIds.size(); i++) {
            Long jobId = onlineIds.get(i);
            if (jobMapper.offlineExcess(jobId) > 0) {
                log(jobId, "AUTO_OFFLINE_EXCESS", 0L,
                        "招聘会员权益终止后在线职位超出额度（上限 " + cap + "），系统自动下线");
                offlinedIds.add(jobId);
            }
        }
        res.put("recruiterId", recruiter.getId());
        res.put("companyId", recruiter.getCompanyId());
        res.put("onlineBefore", before);
        res.put("onlineAfter", before - offlinedIds.size());
        res.put("offlined", offlinedIds.size());
        res.put("offlineJobIds", offlinedIds);
        return res;
    }

    private static int benefitInt(Map<String, Object> benefits, String key, int fallback) {
        if (benefits == null) {
            return fallback;
        }
        Object v = benefits.get(key);
        return v instanceof Number ? ((Number) v).intValue() : fallback;
    }

    private static boolean benefitBool(Map<String, Object> benefits, String key, boolean fallback) {
        if (benefits == null) {
            return fallback;
        }
        Object v = benefits.get(key);
        if (v instanceof Boolean) {
            return (Boolean) v;
        }
        if (v instanceof String) {
            return Boolean.parseBoolean((String) v);
        }
        return fallback;
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    private JobEntity requireOwned(Long id, RecruiterCtx ctx) {
        JobEntity job = jobMapper.selectById(id);
        if (job == null) {
            throw new BizException(ErrorCode.JOB_NOT_FOUND);
        }
        if (!ctx.companyId.equals(job.getCompanyId())) {
            throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "无权操作该职位");
        }
        return job;
    }

    private Map<String, Object> result(Long id, String jobNo, Integer status) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("id", id);
        res.put("jobNo", jobNo);
        res.put("status", status);
        return res;
    }

    private void log(Long jobId, String action, Long operatorId, String remark) {
        JobAuditLogEntity log = new JobAuditLogEntity();
        log.setJobId(jobId);
        log.setAction(action);
        log.setOperatorType(operatorId != null && operatorId == 0L ? 2 : 1);
        log.setOperatorId(operatorId);
        log.setRemark(remark);
        auditLogMapper.insert(log);
    }

    private String nextJobNo() {
        return "J" + OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    private static class Normalized {
        String title;
        Long categoryId;
        Integer salaryMin;
        Integer salaryMax;
        Integer salaryMonths;
        String cityCode;
        String districtCode;
        String businessArea;
        String address;
        BigDecimal lng;
        BigDecimal lat;
        String experienceCode;
        String degreeCode;
        Integer jobType;
        Integer headcount;
        String description;
        List<String> benefits;
    }

    private Normalized validate(JobSaveRequest req) {
        if (req == null) {
            throw new BizException(ErrorCode.JOB_INVALID_PARAM, "请求体不能为空");
        }
        Normalized n = new Normalized();
        n.title = trim(req.getTitle());
        if (!StringUtils.hasText(n.title)) {
            throw new BizException(ErrorCode.JOB_INVALID_PARAM, "职位名称不能为空");
        }
        if (n.title.length() > 100) {
            throw new BizException(ErrorCode.JOB_INVALID_PARAM, "职位名称不能超过100字");
        }
        if (req.getCategoryId() == null) {
            throw new BizException(ErrorCode.JOB_INVALID_PARAM, "请选择职位分类");
        }
        JobCategoryEntity cat = categoryMapper.selectById(req.getCategoryId());
        if (cat == null || cat.getStatus() == null || cat.getStatus() != 0) {
            throw new BizException(ErrorCode.JOB_INVALID_PARAM, "职位分类不存在或已停用");
        }
        n.categoryId = cat.getId();
        if (req.getSalaryMin() == null || req.getSalaryMax() == null || req.getSalaryMin() <= 0
                || req.getSalaryMax() <= 0 || req.getSalaryMax() < req.getSalaryMin() || req.getSalaryMax() > 1000000) {
            throw new BizException(ErrorCode.JOB_INVALID_PARAM, "薪资范围不合法（单位：元/月，最低不超过最高）");
        }
        n.salaryMin = req.getSalaryMin();
        n.salaryMax = req.getSalaryMax();
        int months = req.getSalaryMonths() == null ? 12 : req.getSalaryMonths();
        if (months < 12 || months > 24) {
            throw new BizException(ErrorCode.JOB_INVALID_PARAM, "薪资月数需在12-24之间");
        }
        n.salaryMonths = months;
        n.cityCode = trim(req.getCityCode());
        if (!StringUtils.hasText(n.cityCode)) {
            throw new BizException(ErrorCode.JOB_INVALID_PARAM, "请选择工作城市");
        }
        n.districtCode = trim(req.getDistrictCode());
        n.businessArea = trim(req.getBusinessArea());
        n.address = req.getAddress() == null ? "" : req.getAddress().trim();
        if (n.address.length() > 255) {
            throw new BizException(ErrorCode.JOB_INVALID_PARAM, "工作地址过长");
        }
        n.lng = req.getLng();
        n.lat = req.getLat();
        n.experienceCode = StringUtils.hasText(req.getExperienceCode()) ? req.getExperienceCode().trim() : "0";
        n.degreeCode = StringUtils.hasText(req.getDegreeCode()) ? req.getDegreeCode().trim() : "0";
        int jobType = req.getJobType() == null ? 1 : req.getJobType();
        if (jobType < 1 || jobType > 3) {
            throw new BizException(ErrorCode.JOB_INVALID_PARAM, "工作性质不合法");
        }
        n.jobType = jobType;
        int headcount = req.getHeadcount() == null ? 1 : req.getHeadcount();
        if (headcount < 1 || headcount > 999) {
            throw new BizException(ErrorCode.JOB_INVALID_PARAM, "招聘人数需在1-999之间");
        }
        n.headcount = headcount;
        n.description = req.getDescription() == null ? "" : req.getDescription().trim();
        if (!StringUtils.hasText(n.description)) {
            throw new BizException(ErrorCode.JOB_INVALID_PARAM, "职位描述不能为空");
        }
        if (n.description.length() > 20000) {
            throw new BizException(ErrorCode.JOB_INVALID_PARAM, "职位描述过长（最多20000字）");
        }
        List<String> benefits = new ArrayList<>();
        if (req.getBenefits() != null) {
            for (String b : req.getBenefits()) {
                if (StringUtils.hasText(b)) {
                    String t = b.trim();
                    if (t.length() > 30) {
                        throw new BizException(ErrorCode.JOB_INVALID_PARAM, "福利标签过长");
                    }
                    if (!benefits.contains(t)) {
                        benefits.add(t);
                    }
                }
            }
        }
        if (benefits.size() > 20) {
            throw new BizException(ErrorCode.JOB_INVALID_PARAM, "福利标签最多20个");
        }
        n.benefits = benefits;
        checkSensitive(n.title + "," + n.description + "," + n.address + "," + String.join(",", benefits));
        return n;
    }

    private void checkSensitive(String text) {
        if (!StringUtils.hasText(sensitiveWords) || !StringUtils.hasText(text)) {
            return;
        }
        for (String w : sensitiveWords.split("[,，]")) {
            if (StringUtils.hasText(w) && text.contains(w.trim())) {
                throw new BizException(ErrorCode.JOB_SENSITIVE_WORD, "内容包含违规敏感词：" + w.trim());
            }
        }
    }

    private void applyFields(JobEntity job, Normalized n) {
        job.setTitle(n.title);
        job.setCategoryId(n.categoryId);
        job.setSalaryMin(n.salaryMin);
        job.setSalaryMax(n.salaryMax);
        job.setSalaryMonths(n.salaryMonths);
        job.setCityCode(n.cityCode);
        job.setDistrictCode(n.districtCode);
        job.setBusinessArea(n.businessArea);
        job.setAddress(n.address);
        job.setLng(n.lng);
        job.setLat(n.lat);
        job.setExperienceCode(n.experienceCode);
        job.setDegreeCode(n.degreeCode);
        job.setJobType(n.jobType);
        job.setHeadcount(n.headcount);
        job.setDescription(n.description);
        try {
            job.setBenefits(objectMapper.writeValueAsString(n.benefits));
        } catch (Exception e) {
            job.setBenefits("[]");
        }
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }
}
