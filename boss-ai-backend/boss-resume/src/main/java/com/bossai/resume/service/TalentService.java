package com.bossai.resume.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.security.CryptoService;
import com.bossai.common.web.UserContext;
import com.bossai.resume.dto.TalentQuery;
import com.bossai.resume.dto.ViewRequest;
import com.bossai.resume.entity.ResumeAttachmentEntity;
import com.bossai.resume.entity.ResumeEntity;
import com.bossai.resume.entity.ResumeViewLogEntity;
import com.bossai.resume.mapper.AttachmentMapper;
import com.bossai.resume.mapper.IntentionMapper;
import com.bossai.resume.mapper.ResumeMapper;
import com.bossai.resume.mapper.SkillMapper;
import com.bossai.resume.mapper.TalentMapper;
import com.bossai.resume.mapper.UserInfoMapper;
import com.bossai.resume.mapper.ViewLogMapper;
import com.bossai.resume.mapper.row.CandidateRow;
import com.bossai.resume.mapper.row.CategoryRow;
import com.bossai.resume.mapper.row.CompanyRow;
import com.bossai.resume.mapper.row.IntentionBrief;
import com.bossai.resume.mapper.row.JobBrief;
import com.bossai.resume.mapper.row.RecruiterRow;
import com.bossai.resume.mapper.row.SkillBrief;
import com.bossai.resume.mapper.row.UserRow;
import com.bossai.resume.vo.IntentionVO;
import com.bossai.resume.vo.ResumeAggVO;
import com.bossai.resume.vo.TalentCardVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class TalentService {

    private final ResumeMapper resumeMapper;
    private final IntentionMapper intentionMapper;
    private final SkillMapper skillMapper;
    private final AttachmentMapper attachmentMapper;
    private final ViewLogMapper viewLogMapper;
    private final UserInfoMapper userInfoMapper;
    private final TalentMapper talentMapper;
    private final ResumeService resumeService;
    private final CryptoService cryptoService;
    private final PaymentClient paymentClient;

    @Value("${boss.resume.view-coin-cost:1}")
    private int viewCoinCost;
    @Value("${boss.resume.view-free-days:7}")
    private int viewFreeDays;
    @Value("${boss.resume.attachment-url-expire-seconds:300}")
    private int urlExpireSeconds;
    @Value("${boss.resume.file-base-url:http://127.0.0.1:8080/api/file/v1/oss}")
    private String fileBaseUrl;

    private static final int USER_ROLE_RECRUITER = 2;
    private static final int ASSET_COIN = 1;
    private static final int ASSET_DOWNLOAD_COUPON = 2;

    public static class RecruiterCtx {
        public Long userId;
        public Long recruiterId;
        public Long companyId;
        public RecruiterRow recruiter;
        public CompanyRow company;
    }

    public RecruiterCtx requireRecruiter(boolean requireVerified) {
        Long userId = UserContext.requireUserId();
        if (!UserContext.hasRole("RECRUITER")) {
            throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "请先以招聘者身份注册/登录");
        }
        RecruiterRow recruiter = userInfoMapper.selectRecruiter(userId);
        if (recruiter == null || recruiter.getCompanyId() == null) {
            throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "尚未绑定企业，请先完成企业认证");
        }
        CompanyRow company = userInfoMapper.selectCompany(recruiter.getCompanyId());
        if (company == null) {
            throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "所属企业不存在");
        }
        if (requireVerified && (company.getVerifyStatus() == null || company.getVerifyStatus() != 2)) {
            throw new BizException(ErrorCode.COMPANY_NOT_VERIFIED);
        }
        RecruiterCtx ctx = new RecruiterCtx();
        ctx.userId = userId;
        ctx.recruiterId = recruiter.getId();
        ctx.companyId = recruiter.getCompanyId();
        ctx.recruiter = recruiter;
        ctx.company = company;
        return ctx;
    }

    private String blockedJson(Long companyId) {
        return "[" + companyId + "]";
    }

    private boolean isBlocked(Long candidateUserId, Long companyId) {
        Map<String, Object> setting = userInfoMapper.selectSetting(candidateUserId);
        if (setting == null || setting.get("blocked_company_ids") == null) {
            return false;
        }
        String raw = String.valueOf(setting.get("blocked_company_ids"));
        return raw.contains(String.valueOf(companyId));
    }

    // ---------------- micro resume ----------------

    public TalentCardVO micro(Long userId) {
        RecruiterCtx ctx = requireRecruiter(false);
        ResumeEntity resume = resumeMapper.selectByUserId(userId);
        if (resume == null || isBlocked(userId, ctx.companyId)) {
            throw new BizException(ErrorCode.RESUME_NOT_FOUND);
        }
        CandidateRow row = new CandidateRow();
        row.setResumeId(resume.getId());
        row.setUserId(userId);
        row.setResumeTitle(resume.getTitle());
        row.setIsOpen(resume.getIsOpen());
        row.setTopUntil(resume.getTopUntil());
        row.setRefreshedAt(resume.getRefreshedAt());
        row.setResumeUpdatedAt(resume.getUpdatedAt());
        UserRow u = userInfoMapper.selectUser(userId);
        if (u != null) {
            row.setNickname(u.getNickname());
            row.setGender(u.getGender());
            row.setBirthYear(u.getBirthYear());
            row.setAvatar(u.getAvatar());
            row.setLastActiveAt(u.getLastActiveAt());
            row.setRealNameCipher(u.getRealNameCipher());
        }
        com.bossai.resume.mapper.row.ProfileRow p = userInfoMapper.selectProfile(userId);
        if (p != null) {
            row.setWorkYearsCode(p.getWorkYearsCode());
            row.setHighestDegreeCode(p.getHighestDegreeCode());
            row.setCurrentCityCode(p.getCurrentCityCode());
            row.setJobStatus(p.getJobStatus());
            row.setSelfIntro(p.getSelfIntro());
            row.setAdvantage(p.getAdvantage());
        }
        return toCards(Collections.singletonList(row)).get(0);
    }

    // ---------------- full online resume + billing ----------------

    @Transactional
    public ResumeAggVO view(Long userId, ViewRequest req) {
        RecruiterCtx ctx = requireRecruiter(true);
        ResumeEntity resume = resumeMapper.selectByUserId(userId);
        if (resume == null || isBlocked(userId, ctx.companyId)) {
            throw new BizException(ErrorCode.RESUME_NOT_FOUND);
        }
        if (resume.getIsOpen() == null || resume.getIsOpen() != 1) {
            throw new BizException(ErrorCode.RESUME_NOT_FOUND, "该候选人简历未公开");
        }
        boolean coinCharged = false;
        if (viewLogMapper.countRecent(userId, ctx.userId, 2, viewFreeDays) == 0) {
            int cost = Math.max(1, viewCoinCost);
            String bizId = "resume_view:" + ctx.userId + ":" + userId + ":" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
            PaymentClient.DeductResult dr = paymentClient.deduct(ctx.userId, USER_ROLE_RECRUITER, ASSET_COIN, cost,
                    "resume_view", bizId, "查看在线简历");
            if (dr.available) {
                if (dr.insufficient) {
                    throw new BizException(ErrorCode.INSUFFICIENT_BALANCE, "直豆余额不足，请先充值后再查看完整简历");
                }
                if (!dr.success) {
                    throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "资产服务异常，请稍后重试");
                }
            } else {
                int updated = userInfoMapper.deductAsset(ctx.userId, USER_ROLE_RECRUITER, ASSET_COIN, cost);
                if (updated == 0) {
                    throw new BizException(ErrorCode.INSUFFICIENT_BALANCE, "直豆余额不足，请先充值后再查看完整简历");
                }
                Integer balanceAfter = userInfoMapper.selectBalance(ctx.userId, USER_ROLE_RECRUITER, ASSET_COIN);
                userInfoMapper.insertAssetLog(ctx.userId, USER_ROLE_RECRUITER, ASSET_COIN, -cost,
                        balanceAfter == null ? 0 : balanceAfter, "resume_view", bizId, "查看在线简历");
            }
            coinCharged = true;
        }
        ResumeViewLogEntity log = new ResumeViewLogEntity();
        log.setResumeId(resume.getId());
        log.setUserId(userId);
        log.setViewerId(ctx.userId);
        log.setCompanyId(ctx.companyId);
        log.setJobId(req == null ? null : req.getJobId());
        log.setViewType(2);
        viewLogMapper.insert(log);
        ResumeAggVO agg = resumeService.buildAgg(resume);
        agg.setCoinCharged(coinCharged);
        return agg;
    }

    // ---------------- attachments access / download ----------------

    @Transactional
    public Map<String, Object> attachmentAccess(Long userId, Long attachmentId) {
        RecruiterCtx ctx = requireRecruiter(true);
        ResumeAttachmentEntity att = attachmentMapper.selectById(attachmentId);
        if (att == null || !userId.equals(att.getUserId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "附件不存在");
        }
        checkRelation(userId, ctx);
        String url = signedUrl(att.getObjectKey(), urlExpireSeconds);
        ResumeViewLogEntity log = new ResumeViewLogEntity();
        log.setResumeId(att.getResumeId());
        log.setUserId(userId);
        log.setViewerId(ctx.userId);
        log.setCompanyId(ctx.companyId);
        log.setViewType(3);
        viewLogMapper.insert(log);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("attachmentId", att.getId());
        out.put("fileName", att.getFileName());
        out.put("url", url);
        out.put("expireSeconds", urlExpireSeconds);
        return out;
    }

    @Transactional
    public Map<String, Object> downloadAttachment(Long attachmentId) {
        RecruiterCtx ctx = requireRecruiter(true);
        ResumeAttachmentEntity att = attachmentMapper.selectById(attachmentId);
        if (att == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "附件不存在");
        }
        Long candidateId = att.getUserId();
        checkRelation(candidateId, ctx);
        String bizId = "resume_download:" + ctx.userId + ":" + attachmentId + ":" + System.currentTimeMillis();
        PaymentClient.DeductResult dr = paymentClient.deduct(ctx.userId, USER_ROLE_RECRUITER, ASSET_DOWNLOAD_COUPON, 1,
                "resume_download", bizId, "下载附件简历");
        if (dr.available) {
            if (dr.insufficient) {
                throw new BizException(ErrorCode.INSUFFICIENT_BALANCE, "简历下载券不足，请先购买");
            }
            if (!dr.success) {
                throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "资产服务异常，请稍后重试");
            }
        } else {
            int updated = userInfoMapper.deductAsset(ctx.userId, USER_ROLE_RECRUITER, ASSET_DOWNLOAD_COUPON, 1);
            if (updated == 0) {
                throw new BizException(ErrorCode.INSUFFICIENT_BALANCE, "简历下载券不足，请先购买");
            }
            Integer balanceAfter = userInfoMapper.selectBalance(ctx.userId, USER_ROLE_RECRUITER, ASSET_DOWNLOAD_COUPON);
            userInfoMapper.insertAssetLog(ctx.userId, USER_ROLE_RECRUITER, ASSET_DOWNLOAD_COUPON, -1,
                    balanceAfter == null ? 0 : balanceAfter, "resume_download", bizId, "下载附件简历");
        }
        ResumeViewLogEntity log = new ResumeViewLogEntity();
        log.setResumeId(att.getResumeId());
        log.setUserId(candidateId);
        log.setViewerId(ctx.userId);
        log.setCompanyId(ctx.companyId);
        log.setViewType(4);
        viewLogMapper.insert(log);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("attachmentId", att.getId());
        out.put("fileName", att.getFileName());
        out.put("downloadUrl", signedUrl(att.getObjectKey(), urlExpireSeconds));
        out.put("couponDeducted", true);
        return out;
    }

    private void checkRelation(Long candidateUserId, RecruiterCtx ctx) {
        boolean related = userInfoMapper.countConversation(candidateUserId, ctx.recruiterId) > 0
                || userInfoMapper.countApplication(candidateUserId, ctx.companyId) > 0
                || userInfoMapper.countContactAgreed(candidateUserId, ctx.recruiterId) > 0;
        if (!related) {
            throw new BizException(ErrorCode.FORBIDDEN, "需先与候选人建立沟通或收到投递后才能查看/下载附件");
        }
    }

    private String signedUrl(String objectKey, int expireSeconds) {
        long expireAt = System.currentTimeMillis() / 1000 + expireSeconds;
        String sign = cryptoService.hmacSha256(objectKey + ":" + expireAt);
        String base = fileBaseUrl == null ? "" : fileBaseUrl.replaceAll("/+$", "");
        return base + "/" + objectKey + "?e=" + expireAt + "&s=" + sign;
    }

    // ---------------- talent search ----------------

    public Map<String, Object> search(TalentQuery q) {
        RecruiterCtx ctx = requireRecruiter(true);
        boolean advancedRequested = StringUtils.hasText(q.getSchoolKeyword()) || StringUtils.hasText(q.getCompanyKeyword())
                || StringUtils.hasText(q.getMajorKeyword()) || q.getCategoryId() != null;
        if (advancedRequested && !advancedSearchEnabled(ctx)) {
            throw new BizException(ErrorCode.VIP_BENEFIT_REQUIRED,
                    "高级筛选（院校/公司/专业/职位类别）为招聘会员专属权益，请先开通招聘会员");
        }
        int pn = q.getPageNum() == null || q.getPageNum() < 1 ? 1 : q.getPageNum();
        int ps = q.getPageSize() == null || q.getPageSize() < 1 ? 10 : Math.min(q.getPageSize(), 50);
        String keyword = StringUtils.hasText(q.getKeyword()) ? q.getKeyword().trim() : null;
        List<String> expCodes = splitCsv(q.getExperienceCodes());
        List<String> degCodes = splitCsv(q.getDegreeCodes());
        List<Long> categoryIds = expandCategoryIds(q.getCategoryId());
        String blocked = blockedJson(ctx.companyId);
        List<CandidateRow> rows = talentMapper.search(ctx.userId, blocked, keyword, trimToNull(q.getCityCode()),
                expCodes, degCodes, q.getSalaryMin(), q.getSalaryMax(), q.getJobStatus(), q.getActiveDays(),
                q.getGender(), q.getHasAttachment(), q.getHasWork(), trimToNull(q.getSchoolKeyword()),
                trimToNull(q.getCompanyKeyword()), trimToNull(q.getMajorKeyword()), categoryIds, (pn - 1) * ps, ps);
        long total = talentMapper.count(ctx.userId, blocked, keyword, trimToNull(q.getCityCode()),
                expCodes, degCodes, q.getSalaryMin(), q.getSalaryMax(), q.getJobStatus(), q.getActiveDays(),
                q.getGender(), q.getHasAttachment(), q.getHasWork(), trimToNull(q.getSchoolKeyword()),
                trimToNull(q.getCompanyKeyword()), trimToNull(q.getMajorKeyword()), categoryIds);
        List<TalentCardVO> list = toCards(rows);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("list", list);
        out.put("total", total);
        out.put("pageNum", pn);
        out.put("pageSize", ps);
        out.put("hasNext", (long) pn * ps < total);
        return out;
    }

    // ---------------- talent recommend ----------------

    public Map<String, Object> recommend(Long jobId, Integer pageNum, Integer pageSize) {
        RecruiterCtx ctx = requireRecruiter(true);
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 50);
        JobBrief job;
        if (jobId != null) {
            job = userInfoMapper.selectOnlineJob(jobId, ctx.companyId);
            if (job == null) {
                throw new BizException(ErrorCode.JOB_NOT_FOUND);
            }
        } else {
            List<JobBrief> jobs = userInfoMapper.selectOnlineJobs(ctx.companyId);
            job = jobs.isEmpty() ? null : jobs.get(0);
        }
        List<CandidateRow> pool = talentMapper.selectPool(ctx.userId, blockedJson(ctx.companyId), 200);
        List<TalentCardVO> cards = toCards(pool);
        Map<Long, CandidateRow> rowByResume = new HashMap<>();
        for (CandidateRow r : pool) {
            rowByResume.put(r.getResumeId(), r);
        }
        Map<Long, CategoryRow> catMap = categoryMap();
        Map<Long, String> catNames = new HashMap<>();
        for (CategoryRow c : catMap.values()) {
            catNames.put(c.getId(), c.getName());
        }
        List<TalentCardVO> scored = new ArrayList<>();
        for (TalentCardVO card : cards) {
            int score = 0;
            List<String> reasons = new ArrayList<>();
            if (job != null) {
                IntentionVO exp = card.getExpected();
                if (exp != null && exp.getCategoryId() != null && matchCategory(catMap, exp.getCategoryId(), job.getCategoryId())) {
                    score += 50;
                    reasons.add("期望职位匹配");
                }
                String city = exp != null && StringUtils.hasText(exp.getCityCode()) ? exp.getCityCode() : card.getCurrentCityCode();
                if (StringUtils.hasText(job.getCityCode()) && job.getCityCode().equals(city)) {
                    score += 20;
                    reasons.add("同城");
                }
                if (exp != null && salaryOverlap(exp.getSalaryMin(), exp.getSalaryMax(), job.getSalaryMin(), job.getSalaryMax())) {
                    score += 15;
                    reasons.add("薪资期望匹配");
                }
                if (card.getSkills() != null && !card.getSkills().isEmpty()) {
                    String title = job.getTitle() == null ? "" : job.getTitle().toLowerCase();
                    String catName = catNames.getOrDefault(job.getCategoryId(), "");
                    boolean hit = false;
                    for (String sk : card.getSkills()) {
                        if (StringUtils.hasText(sk) && (title.contains(sk.toLowerCase()) || (!catName.isEmpty() && catName.contains(sk)))) {
                            hit = true;
                            break;
                        }
                    }
                    if (hit) {
                        score += 15;
                        reasons.add("技能匹配");
                    }
                }
            }
            if (reasons.isEmpty()) {
                reasons.add("活跃候选人");
            }
            card.setMatchScore(Math.min(100, score));
            card.setMatchReason(reasons);
            scored.add(card);
        }
        scored.sort((a, b) -> {
            int c = Integer.compare(b.getMatchScore() == null ? 0 : b.getMatchScore(), a.getMatchScore() == null ? 0 : a.getMatchScore());
            if (c != 0) {
                return c;
            }
            boolean at = Boolean.TRUE.equals(a.getTop());
            boolean bt = Boolean.TRUE.equals(b.getTop());
            if (at != bt) {
                return bt ? 1 : -1;
            }
            return Long.compare(b.getUserId() == null ? 0 : b.getUserId(), a.getUserId() == null ? 0 : a.getUserId());
        });
        int from = Math.min((pn - 1) * ps, scored.size());
        int to = Math.min(from + ps, scored.size());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("list", scored.subList(from, to));
        out.put("total", scored.size());
        out.put("pageNum", pn);
        out.put("pageSize", ps);
        out.put("hasNext", to < scored.size());
        if (job != null) {
            Map<String, Object> jm = new LinkedHashMap<>();
            jm.put("jobId", job.getId());
            jm.put("title", job.getTitle());
            out.put("job", jm);
        }
        return out;
    }

    private Map<Long, CategoryRow> categoryMap() {
        Map<Long, CategoryRow> map = new HashMap<>();
        for (CategoryRow c : userInfoMapper.selectCategories()) {
            map.put(c.getId(), c);
        }
        return map;
    }

    private boolean matchCategory(Map<Long, CategoryRow> map, Long a, Long b) {
        if (a == null || b == null) {
            return false;
        }
        if (a.equals(b)) {
            return true;
        }
        CategoryRow ca = map.get(a);
        CategoryRow cb = map.get(b);
        if (ca != null && b.equals(ca.getParentId())) {
            return true;
        }
        if (cb != null && a.equals(cb.getParentId())) {
            return true;
        }
        return ca != null && cb != null && ca.getParentId() != null && ca.getParentId().equals(cb.getParentId())
                && ca.getParentId() != 0;
    }

    private boolean salaryOverlap(Integer iMin, Integer iMax, Integer jMin, Integer jMax) {
        boolean iOpen = iMin == null || iMax == null || (iMin <= 0 && iMax <= 0);
        boolean jOpen = jMin == null || jMax == null || (jMin <= 0 && jMax <= 0);
        if (iOpen || jOpen) {
            return !jOpen && !iOpen;
        }
        return iMin <= jMax && jMin <= iMax;
    }

    private List<Long> expandCategoryIds(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        List<Long> ids = new ArrayList<>();
        ids.add(categoryId);
        for (CategoryRow c : userInfoMapper.selectCategories()) {
            if (categoryId.equals(c.getParentId())) {
                ids.add(c.getId());
            }
        }
        return ids;
    }

    private static List<String> splitCsv(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        List<String> out = new ArrayList<>();
        for (String s : raw.split(",")) {
            if (StringUtils.hasText(s)) {
                out.add(s.trim());
            }
        }
        return out.isEmpty() ? null : out;
    }

    private static String trimToNull(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }

    // ---------------- views quota ----------------

    public Map<String, Object> viewsQuota() {
        RecruiterCtx ctx = requireRecruiter(false);
        Integer coin = userInfoMapper.selectBalance(ctx.userId, USER_ROLE_RECRUITER, ASSET_COIN);
        Integer coupons = userInfoMapper.selectBalance(ctx.userId, USER_ROLE_RECRUITER, ASSET_DOWNLOAD_COUPON);
        Map<String, Object> benefits = paymentClient.resolveBenefits(ctx.userId, USER_ROLE_RECRUITER);
        boolean vip;
        boolean advancedSearch;
        if (benefits != null) {
            vip = flagOf(benefits.get("vip"));
            advancedSearch = flagOf(benefits.get("advancedSearch"));
        } else {
            vip = userInfoMapper.countActiveMembership(ctx.userId, USER_ROLE_RECRUITER) > 0;
            advancedSearch = vip;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("coinBalance", coin == null ? 0 : coin);
        out.put("todayViewedCount", viewLogMapper.countTodayViewed(ctx.userId));
        out.put("downloadCoupons", coupons == null ? 0 : coupons);
        out.put("vip", vip);
        out.put("advancedSearch", advancedSearch);
        return out;
    }

    private boolean advancedSearchEnabled(RecruiterCtx ctx) {
        Map<String, Object> benefits = paymentClient.resolveBenefits(ctx.userId, USER_ROLE_RECRUITER);
        if (benefits != null) {
            return flagOf(benefits.get("advancedSearch"));
        }
        return userInfoMapper.countActiveMembership(ctx.userId, USER_ROLE_RECRUITER) > 0;
    }

    private static boolean flagOf(Object v) {
        if (v instanceof Boolean) {
            return (Boolean) v;
        }
        if (v instanceof Number) {
            return ((Number) v).intValue() != 0;
        }
        return v instanceof String && ("true".equalsIgnoreCase((String) v) || "1".equals(v));
    }

    // ---------------- card enrichment ----------------

    private List<TalentCardVO> toCards(List<CandidateRow> rows) {
        List<TalentCardVO> out = new ArrayList<>();
        if (rows == null || rows.isEmpty()) {
            return out;
        }
        List<Long> resumeIds = new ArrayList<>();
        for (CandidateRow r : rows) {
            resumeIds.add(r.getResumeId());
        }
        Map<Long, IntentionBrief> intentionByResume = new HashMap<>();
        for (IntentionBrief b : intentionMapper.selectDefaultBriefs(resumeIds)) {
            intentionByResume.put(b.getResumeId(), b);
        }
        Map<Long, List<String>> skillsByResume = new HashMap<>();
        for (SkillBrief s : skillMapper.selectBriefs(resumeIds)) {
            skillsByResume.computeIfAbsent(s.getResumeId(), k -> new ArrayList<>()).add(s.getSkillName());
        }
        Set<Long> hasAttachment = new HashSet<>(attachmentMapper.selectResumeIdsWithAttachment(resumeIds));
        Set<String> cityCodes = new HashSet<>();
        for (CandidateRow r : rows) {
            if (StringUtils.hasText(r.getCurrentCityCode())) {
                cityCodes.add(r.getCurrentCityCode());
            }
        }
        for (IntentionBrief b : intentionByResume.values()) {
            if (StringUtils.hasText(b.getCityCode())) {
                cityCodes.add(b.getCityCode());
            }
        }
        Map<String, String> regionMap = resumeService.regionMap(cityCodes);
        Map<String, String> dict = resumeService.dictMap();
        OffsetDateTime now = OffsetDateTime.now();
        for (CandidateRow r : rows) {
            TalentCardVO c = new TalentCardVO();
            c.setUserId(r.getUserId());
            c.setResumeId(r.getResumeId());
            String real = resumeService.safeDecrypt(r.getRealNameCipher());
            if (StringUtils.hasText(real)) {
                String surname = real.trim().substring(0, 1);
                String title = r.getGender() != null && r.getGender() == 2 ? "女士" : (r.getGender() != null && r.getGender() == 1 ? "先生" : "先生/女士");
                c.setMaskedName(surname + title);
            } else {
                c.setMaskedName(StringUtils.hasText(r.getNickname()) ? r.getNickname() : "候选人");
            }
            c.setAvatar(r.getAvatar());
            c.setGender(r.getGender());
            if (r.getBirthYear() != null) {
                c.setAge(Math.max(0, LocalDate.now().getYear() - r.getBirthYear()));
            }
            c.setWorkYearsCode(r.getWorkYearsCode());
            c.setWorkYearsText(ResumeService.dictLabel(dict, "experience", r.getWorkYearsCode(), "经验不限"));
            c.setHighestDegreeCode(r.getHighestDegreeCode());
            c.setDegreeText(ResumeService.dictLabel(dict, "degree", r.getHighestDegreeCode(), "学历不限"));
            c.setJobStatus(r.getJobStatus() == null ? 0 : r.getJobStatus());
            c.setJobStatusText(ResumeService.dictLabel(dict, "job_status", String.valueOf(c.getJobStatus()), "离职-随时到岗"));
            c.setCurrentCityCode(r.getCurrentCityCode());
            c.setCityName(regionMap.get(r.getCurrentCityCode()));
            OffsetDateTime active = r.getLastActiveAt() != null ? r.getLastActiveAt()
                    : (r.getRefreshedAt() != null ? r.getRefreshedAt() : r.getResumeUpdatedAt());
            c.setActiveText(activeText(active, now));
            c.setRefreshedAt(r.getRefreshedAt() == null ? null : ResumeService.DT.format(r.getRefreshedAt()));
            c.setTop(r.getTopUntil() != null && r.getTopUntil().isAfter(now));
            IntentionBrief ib = intentionByResume.get(r.getResumeId());
            if (ib != null) {
                IntentionVO iv = new IntentionVO();
                iv.setCityCode(ib.getCityCode());
                iv.setCityName(StringUtils.hasText(ib.getCityName()) ? ib.getCityName() : regionMap.get(ib.getCityCode()));
                iv.setCategoryId(ib.getCategoryId());
                iv.setCategoryName(ib.getCategoryName());
                iv.setSalaryMin(ib.getSalaryMin());
                iv.setSalaryMax(ib.getSalaryMax());
                iv.setSalaryText(ResumeService.salaryText(ib.getSalaryMin(), ib.getSalaryMax()));
                iv.setJobType(ib.getJobType());
                c.setExpected(iv);
            }
            c.setSkills(skillsByResume.getOrDefault(r.getResumeId(), new ArrayList<>()));
            c.setHasAttachment(hasAttachment.contains(r.getResumeId()));
            c.setSelfIntro(r.getSelfIntro());
            c.setAdvantage(r.getAdvantage());
            out.add(c);
        }
        return out;
    }

    private static String activeText(OffsetDateTime last, OffsetDateTime now) {
        if (last == null) {
            return "未知";
        }
        long minutes = java.time.Duration.between(last, now).toMinutes();
        if (minutes < 10) {
            return "刚刚活跃";
        }
        if (minutes < 60) {
            return minutes + "分钟前活跃";
        }
        long hours = minutes / 60;
        if (hours < 24) {
            return hours + "小时前活跃";
        }
        long days = hours / 24;
        if (days <= 7) {
            return days + "天前活跃";
        }
        return "长期未活跃";
    }
}
