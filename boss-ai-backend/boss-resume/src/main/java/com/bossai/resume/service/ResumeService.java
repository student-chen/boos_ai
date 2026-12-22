package com.bossai.resume.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.bossai.common.cache.CacheStore;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.security.CryptoService;
import com.bossai.common.web.UserContext;
import com.bossai.resume.dto.AttachmentRequest;
import com.bossai.resume.dto.EducationRequest;
import com.bossai.resume.dto.IntentionRequest;
import com.bossai.resume.dto.ProjectRequest;
import com.bossai.resume.dto.SkillItem;
import com.bossai.resume.dto.SkillsRequest;
import com.bossai.resume.dto.TitleRequest;
import com.bossai.resume.dto.VisibilityRequest;
import com.bossai.resume.dto.WorkRequest;
import com.bossai.resume.entity.ResumeAttachmentEntity;
import com.bossai.resume.entity.ResumeEducationEntity;
import com.bossai.resume.entity.ResumeEntity;
import com.bossai.resume.entity.ResumeIntentionEntity;
import com.bossai.resume.entity.ResumeProjectEntity;
import com.bossai.resume.entity.ResumeSkillEntity;
import com.bossai.resume.entity.ResumeWorkEntity;
import com.bossai.resume.mapper.AttachmentMapper;
import com.bossai.resume.mapper.EducationMapper;
import com.bossai.resume.mapper.IntentionMapper;
import com.bossai.resume.mapper.ProjectMapper;
import com.bossai.resume.mapper.ResumeMapper;
import com.bossai.resume.mapper.SkillMapper;
import com.bossai.resume.mapper.WorkMapper;
import com.bossai.resume.mapper.UserInfoMapper;
import com.bossai.resume.mapper.ViewLogMapper;
import com.bossai.resume.mapper.row.CategoryRow;
import com.bossai.resume.mapper.row.DictRow;
import com.bossai.resume.mapper.row.ProfileRow;
import com.bossai.resume.mapper.row.UserRow;
import com.bossai.resume.mapper.row.ViewLogRow;
import com.bossai.resume.vo.AttachmentVO;
import com.bossai.resume.vo.BasicVO;
import com.bossai.resume.vo.EducationVO;
import com.bossai.resume.vo.IntentionVO;
import com.bossai.resume.vo.ProjectVO;
import com.bossai.resume.vo.ResumeAggVO;
import com.bossai.resume.vo.SkillVO;
import com.bossai.resume.vo.WorkVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ResumeService {

    public static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.of("Asia/Shanghai"));

    private final ResumeMapper resumeMapper;
    private final IntentionMapper intentionMapper;
    private final EducationMapper educationMapper;
    private final WorkMapper workMapper;
    private final ProjectMapper projectMapper;
    private final SkillMapper skillMapper;
    private final AttachmentMapper attachmentMapper;
    private final ViewLogMapper viewLogMapper;
    private final UserInfoMapper userInfoMapper;
    private final CacheStore cacheStore;
    private final CryptoService cryptoService;
    private final PaymentClient paymentClient;

    @Value("${boss.resume.max-intentions:3}")
    private int maxIntentions;
    @Value("${boss.resume.max-educations:10}")
    private int maxEducations;
    @Value("${boss.resume.max-works:20}")
    private int maxWorks;
    @Value("${boss.resume.max-projects:20}")
    private int maxProjects;
    @Value("${boss.resume.max-skills:20}")
    private int maxSkills;
    @Value("${boss.resume.max-attachments:5}")
    private int maxAttachments;
    @Value("${boss.resume.max-attachment-size:20971520}")
    private long maxAttachmentSize;
    @Value("${boss.resume.top-days:1}")
    private int topDays;
    @Value("${boss.resume.vip-top-monthly:3}")
    private int defaultVipTopMonthly;

    private static final ZoneId CN_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int TOP_TYPE_CARD = 1;
    private static final int TOP_TYPE_MEMBERSHIP = 2;

    private static final Pattern YM = Pattern.compile("^\\d{4}-(0[1-9]|1[0-2])$");
    private static final Set<String> ALLOWED_FILE_TYPES = new HashSet<>(Arrays.asList("pdf", "doc", "docx"));

    public ResumeEntity requireResume() {
        Long userId = UserContext.requireUserId();
        return getOrCreate(userId);
    }

    public ResumeEntity getOrCreate(Long userId) {
        ResumeEntity resume = resumeMapper.selectByUserId(userId);
        if (resume == null) {
            resume = new ResumeEntity();
            resume.setUserId(userId);
            resume.setTitle("我的简历");
            resume.setCompleteness(0);
            resume.setIsOpen(1);
            resumeMapper.insert(resume);
            resume = resumeMapper.selectById(resume.getId());
        }
        return resume;
    }

    @Transactional
    public ResumeAggVO getMyResume() {
        ResumeEntity resume = requireResume();
        recomputeCompleteness(resume);
        return buildAgg(resume);
    }

    @Transactional
    public ResumeAggVO updateTitle(TitleRequest req) {
        ResumeEntity resume = requireResume();
        String title = req == null ? null : req.getTitle();
        if (!StringUtils.hasText(title)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "简历名称不能为空");
        }
        title = title.trim();
        if (title.length() > 100) {
            throw new BizException(ErrorCode.BAD_REQUEST, "简历名称不能超过100字");
        }
        resume.setTitle(title);
        resumeMapper.updateById(resume);
        recomputeCompleteness(resume);
        return buildAgg(resume);
    }

    @Transactional
    public Map<String, Object> updateVisibility(VisibilityRequest req) {
        ResumeEntity resume = requireResume();
        if (req == null || req.getIsOpen() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "isOpen 不能为空");
        }
        int isOpen = req.getIsOpen() ? 1 : 0;
        resume.setIsOpen(isOpen);
        resumeMapper.updateById(resume);
        userInfoMapper.upsertVisibility(resume.getUserId(), isOpen);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("isOpen", isOpen);
        return out;
    }

    // ---------------- intentions ----------------

    @Transactional
    public ResumeAggVO addIntention(IntentionRequest req) {
        ResumeEntity resume = requireResume();
        normalizeIntention(req);
        Long cnt = intentionMapper.selectCount(new QueryWrapper<ResumeIntentionEntity>().eq("resume_id", resume.getId()));
        if (cnt != null && cnt >= maxIntentions) {
            throw new BizException(ErrorCode.BAD_REQUEST, "求职意向最多 " + maxIntentions + " 条");
        }
        ResumeIntentionEntity e = new ResumeIntentionEntity();
        e.setResumeId(resume.getId());
        applyIntention(e, req);
        boolean makeDefault = (cnt == null || cnt == 0) || Integer.valueOf(1).equals(req.getIsDefault());
        if (makeDefault) {
            intentionMapper.clearDefault(resume.getId());
            e.setIsDefault(1);
        } else {
            e.setIsDefault(0);
        }
        intentionMapper.insert(e);
        recomputeCompleteness(resume);
        return buildAgg(resume);
    }

    @Transactional
    public ResumeAggVO updateIntention(Long id, IntentionRequest req) {
        ResumeEntity resume = requireResume();
        ResumeIntentionEntity e = requireOwnedIntention(id, resume.getId());
        normalizeIntention(req);
        applyIntention(e, req);
        if (Integer.valueOf(1).equals(req.getIsDefault())) {
            intentionMapper.clearDefault(resume.getId());
            e.setIsDefault(1);
        } else if (req.getIsDefault() != null && req.getIsDefault() == 0 && e.getIsDefault() == 1) {
            e.setIsDefault(0);
        }
        intentionMapper.updateById(e);
        ensureDefaultIntention(resume.getId());
        return buildAgg(resume);
    }

    @Transactional
    public ResumeAggVO deleteIntention(Long id) {
        ResumeEntity resume = requireResume();
        ResumeIntentionEntity e = requireOwnedIntention(id, resume.getId());
        intentionMapper.deleteById(e.getId());
        ensureDefaultIntention(resume.getId());
        recomputeCompleteness(resume);
        return buildAgg(resume);
    }

    private void ensureDefaultIntention(Long resumeId) {
        List<ResumeIntentionEntity> all = intentionMapper.selectList(new QueryWrapper<ResumeIntentionEntity>()
                .eq("resume_id", resumeId).orderByAsc("id"));
        if (all.isEmpty()) {
            return;
        }
        boolean hasDefault = all.stream().anyMatch(x -> x.getIsDefault() != null && x.getIsDefault() == 1);
        if (!hasDefault) {
            ResumeIntentionEntity first = all.get(0);
            first.setIsDefault(1);
            intentionMapper.updateById(first);
        }
    }

    private void normalizeIntention(IntentionRequest req) {
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "参数不能为空");
        }
        if (!StringUtils.hasText(req.getCityCode())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "期望城市不能为空");
        }
        if (req.getCategoryId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "期望职位分类不能为空");
        }
        if (req.getSalaryMin() == null) {
            req.setSalaryMin(0);
        }
        if (req.getSalaryMax() == null) {
            req.setSalaryMax(0);
        }
        if (req.getSalaryMin() < 0 || req.getSalaryMax() < 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "薪资范围不合法");
        }
        if (req.getSalaryMin() > 0 && req.getSalaryMax() > 0 && req.getSalaryMin() > req.getSalaryMax()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "薪资下限不能大于上限");
        }
        if (req.getJobType() == null) {
            req.setJobType(1);
        }
        if (req.getJobType() < 1 || req.getJobType() > 3) {
            throw new BizException(ErrorCode.BAD_REQUEST, "求职类型不合法");
        }
        if (req.getIsDefault() != null && req.getIsDefault() != 0 && req.getIsDefault() != 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, "isDefault 不合法");
        }
    }

    private void applyIntention(ResumeIntentionEntity e, IntentionRequest req) {
        e.setCityCode(req.getCityCode().trim());
        e.setCategoryId(req.getCategoryId());
        e.setSalaryMin(req.getSalaryMin());
        e.setSalaryMax(req.getSalaryMax());
        e.setJobType(req.getJobType());
    }

    private ResumeIntentionEntity requireOwnedIntention(Long id, Long resumeId) {
        ResumeIntentionEntity e = intentionMapper.selectById(id);
        if (e == null || !resumeId.equals(e.getResumeId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "求职意向不存在");
        }
        return e;
    }

    // ---------------- educations ----------------

    @Transactional
    public ResumeAggVO addEducation(EducationRequest req) {
        ResumeEntity resume = requireResume();
        normalizeEducation(req);
        Long cnt = educationMapper.selectCount(new QueryWrapper<ResumeEducationEntity>().eq("resume_id", resume.getId()));
        if (cnt != null && cnt >= maxEducations) {
            throw new BizException(ErrorCode.BAD_REQUEST, "教育经历最多 " + maxEducations + " 条");
        }
        ResumeEducationEntity e = new ResumeEducationEntity();
        e.setResumeId(resume.getId());
        e.setSort(cnt == null ? 0 : cnt.intValue());
        applyEducation(e, req);
        educationMapper.insert(e);
        recomputeCompleteness(resume);
        return buildAgg(resume);
    }

    @Transactional
    public ResumeAggVO updateEducation(Long id, EducationRequest req) {
        ResumeEntity resume = requireResume();
        ResumeEducationEntity e = educationMapper.selectById(id);
        if (e == null || !resume.getId().equals(e.getResumeId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "教育经历不存在");
        }
        normalizeEducation(req);
        applyEducation(e, req);
        String endYm = e.getEndYm();
        e.setEndYm(null);
        educationMapper.update(e, new UpdateWrapper<ResumeEducationEntity>().eq("id", e.getId()).set("end_ym", endYm));
        return buildAgg(resume);
    }

    @Transactional
    public ResumeAggVO deleteEducation(Long id) {
        ResumeEntity resume = requireResume();
        ResumeEducationEntity e = educationMapper.selectById(id);
        if (e == null || !resume.getId().equals(e.getResumeId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "教育经历不存在");
        }
        educationMapper.deleteById(id);
        recomputeCompleteness(resume);
        return buildAgg(resume);
    }

    private void normalizeEducation(EducationRequest req) {
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "参数不能为空");
        }
        req.setSchool(trim(req.getSchool()));
        if (!StringUtils.hasText(req.getSchool())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "学校名称不能为空");
        }
        if (req.getSchool().length() > 128) {
            throw new BizException(ErrorCode.BAD_REQUEST, "学校名称过长");
        }
        req.setMajor(req.getMajor() == null ? "" : req.getMajor().trim());
        if (req.getMajor().length() > 100) {
            throw new BizException(ErrorCode.BAD_REQUEST, "专业名称过长");
        }
        if (!StringUtils.hasText(req.getDegreeCode())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "学历不能为空");
        }
        req.setDegreeCode(req.getDegreeCode().trim());
        if (!StringUtils.hasText(req.getStartYm()) || !YM.matcher(req.getStartYm().trim()).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "入学时间格式应为 YYYY-MM");
        }
        req.setStartYm(req.getStartYm().trim());
        if (StringUtils.hasText(req.getEndYm())) {
            if (!YM.matcher(req.getEndYm().trim()).matches()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "毕业时间格式应为 YYYY-MM");
            }
            req.setEndYm(req.getEndYm().trim());
        } else {
            req.setEndYm(null);
        }
        req.setDescription(req.getDescription() == null ? "" : req.getDescription().trim());
        if (req.getDescription().length() > 1000) {
            throw new BizException(ErrorCode.BAD_REQUEST, "在校经历不能超过1000字");
        }
    }

    private void applyEducation(ResumeEducationEntity e, EducationRequest req) {
        e.setSchool(req.getSchool());
        e.setMajor(req.getMajor());
        e.setDegreeCode(req.getDegreeCode());
        e.setStartYm(req.getStartYm());
        e.setEndYm(req.getEndYm());
        e.setDescription(req.getDescription());
    }

    // ---------------- works ----------------

    @Transactional
    public ResumeAggVO addWork(WorkRequest req) {
        ResumeEntity resume = requireResume();
        normalizeWork(req);
        Long cnt = workMapper.selectCount(new QueryWrapper<ResumeWorkEntity>().eq("resume_id", resume.getId()));
        if (cnt != null && cnt >= maxWorks) {
            throw new BizException(ErrorCode.BAD_REQUEST, "工作经历最多 " + maxWorks + " 条");
        }
        ResumeWorkEntity e = new ResumeWorkEntity();
        e.setResumeId(resume.getId());
        e.setSort(cnt == null ? 0 : cnt.intValue());
        applyWork(e, req);
        workMapper.insert(e);
        recomputeCompleteness(resume);
        return buildAgg(resume);
    }

    @Transactional
    public ResumeAggVO updateWork(Long id, WorkRequest req) {
        ResumeEntity resume = requireResume();
        ResumeWorkEntity e = workMapper.selectById(id);
        if (e == null || !resume.getId().equals(e.getResumeId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "工作经历不存在");
        }
        normalizeWork(req);
        applyWork(e, req);
        String endYm = e.getEndYm();
        e.setEndYm(null);
        workMapper.update(e, new UpdateWrapper<ResumeWorkEntity>().eq("id", e.getId()).set("end_ym", endYm));
        return buildAgg(resume);
    }

    @Transactional
    public ResumeAggVO deleteWork(Long id) {
        ResumeEntity resume = requireResume();
        ResumeWorkEntity e = workMapper.selectById(id);
        if (e == null || !resume.getId().equals(e.getResumeId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "工作经历不存在");
        }
        workMapper.deleteById(id);
        recomputeCompleteness(resume);
        return buildAgg(resume);
    }

    private void normalizeWork(WorkRequest req) {
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "参数不能为空");
        }
        req.setCompanyName(trim(req.getCompanyName()));
        req.setPositionTitle(trim(req.getPositionTitle()));
        if (!StringUtils.hasText(req.getCompanyName())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "公司名称不能为空");
        }
        if (req.getCompanyName().length() > 128) {
            throw new BizException(ErrorCode.BAD_REQUEST, "公司名称过长");
        }
        if (!StringUtils.hasText(req.getPositionTitle())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "职位名称不能为空");
        }
        if (req.getPositionTitle().length() > 100) {
            throw new BizException(ErrorCode.BAD_REQUEST, "职位名称过长");
        }
        req.setDepartment(req.getDepartment() == null ? "" : req.getDepartment().trim());
        if (!StringUtils.hasText(req.getStartYm()) || !YM.matcher(req.getStartYm().trim()).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "入职时间格式应为 YYYY-MM");
        }
        req.setStartYm(req.getStartYm().trim());
        if (Integer.valueOf(1).equals(req.getIsCurrent())) {
            req.setEndYm(null);
        } else if (StringUtils.hasText(req.getEndYm())) {
            if (!YM.matcher(req.getEndYm().trim()).matches()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "离职时间格式应为 YYYY-MM");
            }
            req.setEndYm(req.getEndYm().trim());
        } else {
            req.setEndYm(null);
        }
        req.setIsCurrent(Integer.valueOf(1).equals(req.getIsCurrent()) ? 1 : 0);
        req.setDescription(req.getDescription() == null ? "" : req.getDescription().trim());
        if (req.getDescription().length() > 5000) {
            throw new BizException(ErrorCode.BAD_REQUEST, "工作描述不能超过5000字");
        }
    }

    private void applyWork(ResumeWorkEntity e, WorkRequest req) {
        e.setCompanyName(req.getCompanyName());
        e.setPositionTitle(req.getPositionTitle());
        e.setDepartment(req.getDepartment());
        e.setStartYm(req.getStartYm());
        e.setEndYm(req.getEndYm());
        e.setIsCurrent(req.getIsCurrent());
        e.setDescription(req.getDescription());
    }

    // ---------------- projects ----------------

    @Transactional
    public ResumeAggVO addProject(ProjectRequest req) {
        ResumeEntity resume = requireResume();
        normalizeProject(req);
        Long cnt = projectMapper.selectCount(new QueryWrapper<ResumeProjectEntity>().eq("resume_id", resume.getId()));
        if (cnt != null && cnt >= maxProjects) {
            throw new BizException(ErrorCode.BAD_REQUEST, "项目经历最多 " + maxProjects + " 条");
        }
        ResumeProjectEntity e = new ResumeProjectEntity();
        e.setResumeId(resume.getId());
        e.setSort(cnt == null ? 0 : cnt.intValue());
        applyProject(e, req);
        projectMapper.insert(e);
        recomputeCompleteness(resume);
        return buildAgg(resume);
    }

    @Transactional
    public ResumeAggVO updateProject(Long id, ProjectRequest req) {
        ResumeEntity resume = requireResume();
        ResumeProjectEntity e = projectMapper.selectById(id);
        if (e == null || !resume.getId().equals(e.getResumeId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "项目经历不存在");
        }
        normalizeProject(req);
        applyProject(e, req);
        String endYm = e.getEndYm();
        e.setEndYm(null);
        projectMapper.update(e, new UpdateWrapper<ResumeProjectEntity>().eq("id", e.getId()).set("end_ym", endYm));
        return buildAgg(resume);
    }

    @Transactional
    public ResumeAggVO deleteProject(Long id) {
        ResumeEntity resume = requireResume();
        ResumeProjectEntity e = projectMapper.selectById(id);
        if (e == null || !resume.getId().equals(e.getResumeId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "项目经历不存在");
        }
        projectMapper.deleteById(id);
        recomputeCompleteness(resume);
        return buildAgg(resume);
    }

    private void normalizeProject(ProjectRequest req) {
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "参数不能为空");
        }
        req.setProjectName(trim(req.getProjectName()));
        if (!StringUtils.hasText(req.getProjectName())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "项目名称不能为空");
        }
        if (req.getProjectName().length() > 128) {
            throw new BizException(ErrorCode.BAD_REQUEST, "项目名称过长");
        }
        req.setRoleName(req.getRoleName() == null ? "" : req.getRoleName().trim());
        if (!StringUtils.hasText(req.getStartYm()) || !YM.matcher(req.getStartYm().trim()).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "项目开始时间格式应为 YYYY-MM");
        }
        req.setStartYm(req.getStartYm().trim());
        if (StringUtils.hasText(req.getEndYm())) {
            if (!YM.matcher(req.getEndYm().trim()).matches()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "项目结束时间格式应为 YYYY-MM");
            }
            req.setEndYm(req.getEndYm().trim());
        } else {
            req.setEndYm(null);
        }
        req.setDescription(req.getDescription() == null ? "" : req.getDescription().trim());
        if (req.getDescription().length() > 5000) {
            throw new BizException(ErrorCode.BAD_REQUEST, "项目描述不能超过5000字");
        }
    }

    private void applyProject(ResumeProjectEntity e, ProjectRequest req) {
        e.setProjectName(req.getProjectName());
        e.setRoleName(req.getRoleName());
        e.setStartYm(req.getStartYm());
        e.setEndYm(req.getEndYm());
        e.setDescription(req.getDescription());
    }

    // ---------------- skills ----------------

    @Transactional
    public ResumeAggVO saveSkills(SkillsRequest req) {
        ResumeEntity resume = requireResume();
        List<SkillItem> items = req == null ? null : req.getSkills();
        if (items == null) {
            items = new ArrayList<>();
        }
        if (items.size() > maxSkills) {
            throw new BizException(ErrorCode.BAD_REQUEST, "技能标签最多 " + maxSkills + " 个");
        }
        Map<String, SkillItem> dedup = new LinkedHashMap<>();
        for (SkillItem it : items) {
            if (it == null || !StringUtils.hasText(it.getSkillName())) {
                continue;
            }
            String name = it.getSkillName().trim();
            if (name.length() > 50) {
                throw new BizException(ErrorCode.BAD_REQUEST, "技能名称不能超过50字");
            }
            int level = it.getLevel() == null ? 3 : it.getLevel();
            if (level < 1 || level > 5) {
                throw new BizException(ErrorCode.BAD_REQUEST, "技能熟练度取值 1-5");
            }
            it.setSkillName(name);
            it.setLevel(level);
            dedup.putIfAbsent(name.toLowerCase(), it);
        }
        if (dedup.size() > maxSkills) {
            throw new BizException(ErrorCode.BAD_REQUEST, "技能标签最多 " + maxSkills + " 个");
        }
        skillMapper.delete(new QueryWrapper<ResumeSkillEntity>().eq("resume_id", resume.getId()));
        int sort = 0;
        for (SkillItem it : dedup.values()) {
            ResumeSkillEntity e = new ResumeSkillEntity();
            e.setResumeId(resume.getId());
            e.setSkillName(it.getSkillName());
            e.setLevel(it.getLevel());
            e.setSort(sort++);
            skillMapper.insert(e);
        }
        recomputeCompleteness(resume);
        return buildAgg(resume);
    }

    // ---------------- refresh / top ----------------

    public Map<String, Object> refresh() {
        ResumeEntity resume = requireResume();
        Long userId = resume.getUserId();
        int daily = paymentClient.benefitInt(userId, 1, "refreshDaily", 1);
        if (daily <= 0) {
            daily = 1;
        }
        ZonedDateTime now = ZonedDateTime.now(CN_ZONE);
        String day = now.toLocalDate().format(DateTimeFormatter.BASIC_ISO_DATE);
        String key = "boss:resume:refresh:" + userId + ":" + day;
        long ttl = Math.max(60L, Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay(CN_ZONE)).getSeconds());
        long used = cacheStore.increment(key, ttl);
        if (used > daily) {
            throw new BizException(ErrorCode.TOO_MANY_REQUESTS, "今日刷新次数已用完（每日 " + daily + " 次），请明天再试");
        }
        resumeMapper.touchRefreshed(resume.getId());
        ResumeEntity fresh = resumeMapper.selectById(resume.getId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("refreshedAt", fresh.getRefreshedAt() == null ? null : DT.format(fresh.getRefreshedAt()));
        out.put("free", true);
        out.put("refreshDaily", daily);
        out.put("refreshUsedToday", used);
        out.put("refreshRemaining", Math.max(0L, daily - used));
        return out;
    }

    @Transactional
    public Map<String, Object> top() {
        ResumeEntity resume = requireResume();
        Long userId = resume.getUserId();
        Map<String, Object> benefits = paymentClient.resolveBenefits(userId, 1);
        Boolean payVip = benefitBoolOf(benefits, "vip");
        boolean vip = payVip != null ? payVip : userInfoMapper.countActiveMembership(userId, 1) > 0;
        Integer payTop = benefitIntOf(benefits, "resumeTop");
        int resumeTopLimit = payTop != null ? payTop : (vip ? defaultVipTopMonthly : 0);
        OffsetDateTime monthStart = ZonedDateTime.now(CN_ZONE).toLocalDate().withDayOfMonth(1)
                .atStartOfDay(CN_ZONE).toOffsetDateTime();
        int used = resumeMapper.countTopByTypeSince(userId, TOP_TYPE_MEMBERSHIP, monthStart);

        boolean byMembership = false;
        boolean byCard = false;
        String bizId = "resume_top:" + userId + ":" + System.currentTimeMillis();
        PaymentClient.DeductResult dr = paymentClient.deduct(userId, 1, 3, 1, "resume_top", bizId, "简历置顶卡");
        if (dr.available) {
            if (dr.insufficient) {
                if (!vip) {
                    throw new BizException(ErrorCode.INSUFFICIENT_BALANCE, "简历置顶需有效的求职会员或置顶卡");
                }
                checkMembershipTopQuota(resumeTopLimit, used);
                byMembership = true;
            } else if (!dr.success) {
                throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "资产服务异常，请稍后重试");
            } else {
                byCard = true;
            }
        } else {
            int cardDeducted = userInfoMapper.deductAsset(userId, 1, 3, 1);
            if (cardDeducted > 0) {
                Integer bal = userInfoMapper.selectBalance(userId, 1, 3);
                userInfoMapper.insertAssetLog(userId, 1, 3, -1, bal == null ? 0 : bal, "resume_top", bizId, "简历置顶卡");
                byCard = true;
            } else if (vip) {
                checkMembershipTopQuota(resumeTopLimit, used);
                byMembership = true;
            } else {
                throw new BizException(ErrorCode.INSUFFICIENT_BALANCE, "简历置顶需有效的求职会员或置顶卡");
            }
        }
        resumeMapper.extendTop(resume.getId(), topDays);
        ResumeEntity fresh = resumeMapper.selectById(resume.getId());
        if (byMembership) {
            used++;
            resumeMapper.insertTopLog(resume.getId(), userId, TOP_TYPE_MEMBERSHIP, fresh.getTopUntil());
        } else if (byCard) {
            resumeMapper.insertTopLog(resume.getId(), userId, TOP_TYPE_CARD, fresh.getTopUntil());
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("topUntil", fresh.getTopUntil() == null ? null : DT.format(fresh.getTopUntil()));
        out.put("byMembership", byMembership);
        out.put("byCard", byCard);
        out.put("resumeTopLimit", resumeTopLimit);
        out.put("resumeTopUsed", used);
        out.put("resumeTopRemaining", Math.max(0, resumeTopLimit - used));
        return out;
    }

    private void checkMembershipTopQuota(int limit, int used) {
        if (limit <= 0) {
            throw new BizException(ErrorCode.INSUFFICIENT_BALANCE, "当前会员套餐不包含简历置顶次数，可使用置顶卡或升级套餐");
        }
        if (used >= limit) {
            throw new BizException(ErrorCode.VIP_BENEFIT_QUOTA_EXCEEDED,
                    "本月会员简历置顶次数已用完（" + limit + " 次/月），可使用置顶卡或续费会员");
        }
    }

    private static Boolean benefitBoolOf(Map<String, Object> benefits, String key) {
        if (benefits == null) {
            return null;
        }
        Object v = benefits.get(key);
        if (v instanceof Boolean) {
            return (Boolean) v;
        }
        if (v instanceof String) {
            return Boolean.parseBoolean((String) v);
        }
        return null;
    }

    private static Integer benefitIntOf(Map<String, Object> benefits, String key) {
        if (benefits == null) {
            return null;
        }
        Object v = benefits.get(key);
        return v instanceof Number ? ((Number) v).intValue() : null;
    }

    // ---------------- attachments ----------------

    @Transactional
    public Map<String, Object> addAttachment(AttachmentRequest req) {
        ResumeEntity resume = requireResume();
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "参数不能为空");
        }
        if (!StringUtils.hasText(req.getFileName()) || !StringUtils.hasText(req.getObjectKey())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "附件信息不完整");
        }
        String type = req.getFileType() == null ? "" : req.getFileType().trim().toLowerCase();
        if (StringUtils.hasText(type) && type.startsWith(".")) {
            type = type.substring(1);
        }
        if (!ALLOWED_FILE_TYPES.contains(type)) {
            throw new BizException(ErrorCode.RESUME_FILE_TYPE, "仅支持 pdf/doc/docx 格式的简历附件");
        }
        int size = req.getFileSize() == null ? 0 : req.getFileSize();
        if (size <= 0 || size > maxAttachmentSize) {
            throw new BizException(ErrorCode.RESUME_FILE_TYPE, "附件大小需在 20MB 以内");
        }
        Long cnt = attachmentMapper.selectCount(new QueryWrapper<ResumeAttachmentEntity>().eq("resume_id", resume.getId()));
        if (cnt != null && cnt >= maxAttachments) {
            throw new BizException(ErrorCode.RESUME_ATTACHMENT_LIMIT);
        }
        ResumeAttachmentEntity e = new ResumeAttachmentEntity();
        e.setResumeId(resume.getId());
        e.setUserId(resume.getUserId());
        e.setFileId(req.getFileId() == null ? 0L : req.getFileId());
        e.setFileName(req.getFileName().trim());
        e.setObjectKey(req.getObjectKey().trim());
        e.setFileType(type);
        e.setFileSize(size);
        e.setParseStatus(1);
        e.setIsDefault(cnt == null || cnt == 0 ? 1 : 0);
        e.setDeleted(0);
        attachmentMapper.insert(e);
        String parsed = buildParsedText(resume, e.getFileName());
        attachmentMapper.updateParse(e.getId(), 1, parsed);
        recomputeCompleteness(resume);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", e.getId());
        out.put("parseStatus", 1);
        return out;
    }

    @Transactional
    public void setDefaultAttachment(Long id) {
        ResumeEntity resume = requireResume();
        ResumeAttachmentEntity e = requireOwnedAttachment(id, resume.getId());
        attachmentMapper.clearDefault(resume.getId());
        attachmentMapper.setDefault(e.getId());
    }

    @Transactional
    public void deleteAttachment(Long id) {
        ResumeEntity resume = requireResume();
        ResumeAttachmentEntity e = requireOwnedAttachment(id, resume.getId());
        attachmentMapper.deleteById(e.getId());
        if (Integer.valueOf(1).equals(e.getIsDefault())) {
            List<ResumeAttachmentEntity> rest = attachmentMapper.selectList(new QueryWrapper<ResumeAttachmentEntity>()
                    .eq("resume_id", resume.getId()).orderByDesc("id").last("LIMIT 1"));
            if (!rest.isEmpty()) {
                attachmentMapper.setDefault(rest.get(0).getId());
            }
        }
        recomputeCompleteness(resume);
    }

    @Transactional
    public Map<String, Object> reparseAttachment(Long id) {
        ResumeEntity resume = requireResume();
        ResumeAttachmentEntity e = requireOwnedAttachment(id, resume.getId());
        String parsed = buildParsedText(resume, e.getFileName());
        attachmentMapper.updateParse(e.getId(), 1, parsed);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", e.getId());
        out.put("parseStatus", 1);
        return out;
    }

    private ResumeAttachmentEntity requireOwnedAttachment(Long id, Long resumeId) {
        ResumeAttachmentEntity e = attachmentMapper.selectById(id);
        if (e == null || !resumeId.equals(e.getResumeId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "附件不存在");
        }
        return e;
    }

    private String buildParsedText(ResumeEntity resume, String fileName) {
        StringBuilder sb = new StringBuilder();
        sb.append(resume.getTitle() == null ? "" : resume.getTitle()).append(' ');
        sb.append(fileName == null ? "" : fileName.replaceAll("\\.[a-zA-Z0-9]+$", "").replace('_', ' ')).append(' ');
        ProfileRow p = userInfoMapper.selectProfile(resume.getUserId());
        if (p != null) {
            sb.append(p.getSelfIntro() == null ? "" : p.getSelfIntro()).append(' ');
            sb.append(p.getAdvantage() == null ? "" : p.getAdvantage()).append(' ');
        }
        for (ResumeSkillEntity s : skillMapper.selectList(new QueryWrapper<ResumeSkillEntity>().eq("resume_id", resume.getId()))) {
            sb.append(s.getSkillName()).append(' ');
        }
        for (ResumeWorkEntity w : workMapper.selectList(new QueryWrapper<ResumeWorkEntity>().eq("resume_id", resume.getId()))) {
            sb.append(w.getCompanyName()).append(' ').append(w.getPositionTitle()).append(' ').append(w.getDescription() == null ? "" : w.getDescription()).append(' ');
        }
        for (ResumeProjectEntity pj : projectMapper.selectList(new QueryWrapper<ResumeProjectEntity>().eq("resume_id", resume.getId()))) {
            sb.append(pj.getProjectName()).append(' ').append(pj.getRoleName() == null ? "" : pj.getRoleName()).append(' ').append(pj.getDescription() == null ? "" : pj.getDescription()).append(' ');
        }
        for (ResumeEducationEntity ed : educationMapper.selectList(new QueryWrapper<ResumeEducationEntity>().eq("resume_id", resume.getId()))) {
            sb.append(ed.getSchool()).append(' ').append(ed.getMajor() == null ? "" : ed.getMajor()).append(' ');
        }
        return sb.toString().trim();
    }

    // ---------------- views (谁看过我) ----------------

    public Map<String, Object> pageViews(Integer pageNum, Integer pageSize) {
        Long userId = UserContext.requireUserId();
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 50);
        List<ViewLogRow> rows = viewLogMapper.selectViews(userId, (pn - 1) * ps, ps);
        long total = viewLogMapper.countViews(userId);
        List<Map<String, Object>> list = new ArrayList<>();
        for (ViewLogRow r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("viewerName", r.getViewerName());
            m.put("companyName", r.getCompanyName());
            m.put("jobTitle", r.getJobTitle());
            m.put("viewType", r.getViewType());
            m.put("viewTypeText", viewTypeText(r.getViewType()));
            m.put("createdAt", r.getCreatedAt() == null ? null : DT.format(r.getCreatedAt()));
            list.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("list", list);
        out.put("total", total);
        out.put("pageNum", pn);
        out.put("pageSize", ps);
        out.put("hasMore", (long) pn * ps < total);
        return out;
    }

    private static String viewTypeText(Integer t) {
        if (t == null) {
            return "查看简历";
        }
        switch (t) {
            case 2:
                return "查看了在线简历";
            case 3:
                return "查看了附件简历";
            case 4:
                return "下载了附件简历";
            default:
                return "查看了简历";
        }
    }

    // ---------------- aggregate ----------------

    public void recomputeCompleteness(ResumeEntity resume) {
        int score = 0;
        ProfileRow p = userInfoMapper.selectProfile(resume.getUserId());
        if (p != null) {
            score += StringUtils.hasText(p.getCurrentCityCode()) ? 20 : 10;
        } else {
            score += 10;
        }
        Long resumeId = resume.getId();
        Long intentions = intentionMapper.selectCount(new QueryWrapper<ResumeIntentionEntity>().eq("resume_id", resumeId));
        if (intentions != null && intentions > 0) {
            score += 15;
        }
        Long edus = educationMapper.selectCount(new QueryWrapper<ResumeEducationEntity>().eq("resume_id", resumeId));
        if (edus != null && edus > 0) {
            score += 15;
        }
        Long works = workMapper.selectCount(new QueryWrapper<ResumeWorkEntity>().eq("resume_id", resumeId));
        if (works != null && works > 0) {
            score += 20;
        }
        Long projects = projectMapper.selectCount(new QueryWrapper<ResumeProjectEntity>().eq("resume_id", resumeId));
        if (projects != null && projects > 0) {
            score += 10;
        }
        Long skills = skillMapper.selectCount(new QueryWrapper<ResumeSkillEntity>().eq("resume_id", resumeId));
        if (skills != null && skills > 0) {
            score += 10;
        }
        Long atts = attachmentMapper.selectCount(new QueryWrapper<ResumeAttachmentEntity>().eq("resume_id", resumeId));
        if (atts != null && atts > 0) {
            score += 10;
        }
        if (score > 100) {
            score = 100;
        }
        if (resume.getCompleteness() == null || resume.getCompleteness() != score) {
            resume.setCompleteness(score);
            resumeMapper.updateCompleteness(resume.getId(), score);
        }
    }

    public ResumeAggVO buildAgg(ResumeEntity resume) {
        ProfileRow profile = userInfoMapper.selectProfile(resume.getUserId());
        UserRow user = userInfoMapper.selectUser(resume.getUserId());
        List<ResumeIntentionEntity> intentions = intentionMapper.selectList(new QueryWrapper<ResumeIntentionEntity>()
                .eq("resume_id", resume.getId()).orderByDesc("is_default").orderByAsc("id"));
        List<ResumeEducationEntity> educations = educationMapper.selectList(new QueryWrapper<ResumeEducationEntity>()
                .eq("resume_id", resume.getId()).orderByAsc("sort").orderByAsc("id"));
        List<ResumeWorkEntity> works = workMapper.selectList(new QueryWrapper<ResumeWorkEntity>()
                .eq("resume_id", resume.getId()).orderByAsc("sort").orderByAsc("id"));
        List<ResumeProjectEntity> projects = projectMapper.selectList(new QueryWrapper<ResumeProjectEntity>()
                .eq("resume_id", resume.getId()).orderByAsc("sort").orderByAsc("id"));
        List<ResumeSkillEntity> skills = skillMapper.selectList(new QueryWrapper<ResumeSkillEntity>()
                .eq("resume_id", resume.getId()).orderByAsc("sort").orderByAsc("id"));
        List<ResumeAttachmentEntity> attachments = attachmentMapper.selectList(new QueryWrapper<ResumeAttachmentEntity>()
                .eq("resume_id", resume.getId()).orderByDesc("is_default").orderByDesc("id"));

        Map<String, String> dict = dictMap();
        Map<Long, String> categoryNames = categoryNameMap();
        Set<String> cityCodes = new HashSet<>();
        if (profile != null && StringUtils.hasText(profile.getCurrentCityCode())) {
            cityCodes.add(profile.getCurrentCityCode());
        }
        for (ResumeIntentionEntity i : intentions) {
            if (StringUtils.hasText(i.getCityCode())) {
                cityCodes.add(i.getCityCode());
            }
        }
        Map<String, String> regionMap = regionMap(cityCodes);

        ResumeAggVO vo = new ResumeAggVO();
        Map<String, Object> rm = new LinkedHashMap<>();
        rm.put("id", resume.getId());
        rm.put("title", resume.getTitle());
        rm.put("completeness", resume.getCompleteness());
        rm.put("isOpen", resume.getIsOpen());
        rm.put("topUntil", resume.getTopUntil() == null ? null : DT.format(resume.getTopUntil()));
        rm.put("refreshedAt", resume.getRefreshedAt() == null ? null : DT.format(resume.getRefreshedAt()));
        rm.put("updatedAt", resume.getUpdatedAt() == null ? null : DT.format(resume.getUpdatedAt()));
        vo.setResume(rm);

        BasicVO basic = new BasicVO();
        if (user != null) {
            String real = safeDecrypt(user.getRealNameCipher());
            basic.setName(StringUtils.hasText(real) ? real : user.getNickname());
            basic.setGender(user.getGender());
            basic.setBirthYear(user.getBirthYear());
            if (user.getBirthYear() != null) {
                basic.setAge(Math.max(0, LocalDate.now().getYear() - user.getBirthYear()));
            }
            basic.setAvatar(user.getAvatar());
            if (user != null) {
                basic.setPhone(safeDecrypt(user.getPhoneCipher()));
            }
        }
        if (profile != null) {
            basic.setWorkYearsCode(profile.getWorkYearsCode());
            basic.setHighestDegreeCode(profile.getHighestDegreeCode());
            basic.setCurrentCityCode(profile.getCurrentCityCode());
            basic.setCurrentCityName(regionMap.get(profile.getCurrentCityCode()));
            basic.setJobStatus(profile.getJobStatus());
            basic.setSelfIntro(profile.getSelfIntro());
            basic.setAdvantage(profile.getAdvantage());
        }
        vo.setBasic(basic);

        List<IntentionVO> intentionVOs = new ArrayList<>();
        for (ResumeIntentionEntity i : intentions) {
            IntentionVO iv = new IntentionVO();
            iv.setId(i.getId());
            iv.setCityCode(i.getCityCode());
            iv.setCityName(regionMap.get(i.getCityCode()));
            iv.setCategoryId(i.getCategoryId());
            iv.setCategoryName(categoryNames.get(i.getCategoryId()));
            iv.setSalaryMin(i.getSalaryMin());
            iv.setSalaryMax(i.getSalaryMax());
            iv.setSalaryText(salaryText(i.getSalaryMin(), i.getSalaryMax()));
            iv.setJobType(i.getJobType());
            iv.setIsDefault(i.getIsDefault());
            intentionVOs.add(iv);
        }
        vo.setIntentions(intentionVOs);

        List<EducationVO> eduVOs = new ArrayList<>();
        for (ResumeEducationEntity e : educations) {
            EducationVO ev = new EducationVO();
            ev.setId(e.getId());
            ev.setSchool(e.getSchool());
            ev.setMajor(e.getMajor());
            ev.setDegreeCode(e.getDegreeCode());
            ev.setDegreeText(dictLabel(dict, "degree", e.getDegreeCode(), e.getDegreeCode()));
            ev.setStartYm(e.getStartYm());
            ev.setEndYm(e.getEndYm());
            ev.setDescription(e.getDescription());
            eduVOs.add(ev);
        }
        vo.setEducations(eduVOs);

        List<WorkVO> workVOs = new ArrayList<>();
        for (ResumeWorkEntity w : works) {
            WorkVO wv = new WorkVO();
            wv.setId(w.getId());
            wv.setCompanyName(w.getCompanyName());
            wv.setPositionTitle(w.getPositionTitle());
            wv.setDepartment(w.getDepartment());
            wv.setStartYm(w.getStartYm());
            wv.setEndYm(w.getEndYm());
            wv.setIsCurrent(w.getIsCurrent());
            wv.setDescription(w.getDescription());
            workVOs.add(wv);
        }
        vo.setWorks(workVOs);

        List<ProjectVO> projectVOs = new ArrayList<>();
        for (ResumeProjectEntity pj : projects) {
            ProjectVO pv = new ProjectVO();
            pv.setId(pj.getId());
            pv.setProjectName(pj.getProjectName());
            pv.setRoleName(pj.getRoleName());
            pv.setStartYm(pj.getStartYm());
            pv.setEndYm(pj.getEndYm());
            pv.setDescription(pj.getDescription());
            projectVOs.add(pv);
        }
        vo.setProjects(projectVOs);

        List<SkillVO> skillVOs = new ArrayList<>();
        for (ResumeSkillEntity s : skills) {
            SkillVO sv = new SkillVO();
            sv.setId(s.getId());
            sv.setSkillName(s.getSkillName());
            sv.setLevel(s.getLevel());
            skillVOs.add(sv);
        }
        vo.setSkills(skillVOs);

        List<AttachmentVO> attVOs = new ArrayList<>();
        for (ResumeAttachmentEntity a : attachments) {
            attVOs.add(toAttachmentVO(a));
        }
        vo.setAttachments(attVOs);
        return vo;
    }

    public static AttachmentVO toAttachmentVO(ResumeAttachmentEntity a) {
        AttachmentVO av = new AttachmentVO();
        av.setId(a.getId());
        av.setFileId(a.getFileId());
        av.setFileName(a.getFileName());
        av.setFileType(a.getFileType());
        av.setFileSize(a.getFileSize());
        av.setParseStatus(a.getParseStatus());
        av.setIsDefault(a.getIsDefault());
        av.setCreatedAt(a.getCreatedAt() == null ? null : DT.format(a.getCreatedAt()));
        return av;
    }

    // ---------------- shared lookups ----------------

    public Map<String, String> dictMap() {
        Map<String, String> map = new HashMap<>();
        for (DictRow d : userInfoMapper.selectDictItems()) {
            map.put(d.getDictType() + ":" + d.getDictValue(), d.getDictLabel());
        }
        return map;
    }

    public Map<Long, String> categoryNameMap() {
        Map<Long, String> map = new HashMap<>();
        for (CategoryRow c : userInfoMapper.selectCategories()) {
            map.put(c.getId(), c.getName());
        }
        return map;
    }

    public Map<String, String> regionMap(Set<String> codes) {
        Map<String, String> map = new HashMap<>();
        if (codes == null || codes.isEmpty()) {
            return map;
        }
        List<String> list = new ArrayList<>(codes);
        for (Map<String, Object> row : userInfoMapper.selectRegionNames(list)) {
            map.put(String.valueOf(row.get("code")), String.valueOf(row.get("name")));
        }
        return map;
    }

    public static String dictLabel(Map<String, String> dict, String type, String code, String fallback) {
        if (code == null || code.isEmpty()) {
            return fallback;
        }
        String v = dict.get(type + ":" + code);
        return v == null ? fallback : v;
    }

    public static String salaryText(Integer min, Integer max) {
        if (min == null || max == null || (min <= 0 && max <= 0)) {
            return "面议";
        }
        return fmtK(min) + "-" + fmtK(max);
    }

    private static String fmtK(int n) {
        return n >= 1000 ? Math.round(n / 1000.0) + "K" : n + "元";
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }

    public String safeDecrypt(String cipher) {
        if (!StringUtils.hasText(cipher)) {
            return null;
        }
        try {
            return cryptoService.decrypt(cipher);
        } catch (Exception e) {
            return null;
        }
    }

    public String safeDecryptPhone(Long userId) {
        return null;
    }
}
