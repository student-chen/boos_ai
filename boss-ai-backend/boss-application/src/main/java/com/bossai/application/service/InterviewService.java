package com.bossai.application.service;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.bossai.application.dto.*;
import com.bossai.application.entity.ApplicationEntity;
import com.bossai.application.entity.InterviewEntity;
import com.bossai.application.entity.InterviewFeedbackEntity;
import com.bossai.application.mapper.ApplicationMapper;
import com.bossai.application.mapper.InterviewFeedbackMapper;
import com.bossai.application.mapper.InterviewMapper;
import com.bossai.application.mapper.LookupMapper;
import com.bossai.application.mapper.row.*;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.web.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class InterviewService {

    private final InterviewMapper interviewMapper;
    private final InterviewFeedbackMapper feedbackMapper;
    private final ApplicationMapper applicationMapper;
    private final LookupMapper lookupMapper;
    private final ApplicationService applicationService;
    private final AppSupport support;
    private final NotificationClient notificationClient;

    private static final String[] RESULT_TEXT = {"未知", "通过", "待定", "不通过"};

    private static String resultText(Integer r) {
        return r == null || r < 0 || r >= RESULT_TEXT.length ? "未知" : RESULT_TEXT[r];
    }

    // ---------------- 求职者 ----------------

    public Map<String, Object> myInterviews(Integer status, Integer pageNum, Integer pageSize) {
        Long userId = UserContext.requireUserId();
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 50);
        long total = interviewMapper.countUserList(userId, status);
        List<InterviewEntity> rows = interviewMapper.selectUserList(userId, status, (pn - 1) * ps, ps);
        List<Map<String, Object>> list = new ArrayList<>();
        for (InterviewEntity iv : rows) {
            JobRow job = lookupMapper.selectJob(iv.getJobId());
            CompanyRow company = lookupMapper.selectCompany(iv.getCompanyId());
            RecruiterRow recruiter = iv.getRecruiterId() == null ? null : lookupMapper.selectRecruiterById(iv.getRecruiterId());
            Map<String, Object> m = applicationService.interviewBriefMap(iv, job, company, recruiter, false);
            attachAppFields(m, iv.getApplicationId());
            list.add(m);
        }
        return ApplicationService.page(list, total, pn, ps);
    }

    public Map<String, Object> myInterviewDetail(Long id) {
        Long userId = UserContext.requireUserId();
        InterviewEntity iv = interviewMapper.selectById(id);
        if (iv == null || !userId.equals(iv.getUserId())) {
            throw new BizException(ErrorCode.INTERVIEW_NOT_FOUND);
        }
        return seekerDetail(iv);
    }

    private Map<String, Object> seekerDetail(InterviewEntity iv) {
        JobRow job = lookupMapper.selectJob(iv.getJobId());
        CompanyRow company = lookupMapper.selectCompany(iv.getCompanyId());
        RecruiterRow recruiter = iv.getRecruiterId() == null ? null : lookupMapper.selectRecruiterById(iv.getRecruiterId());
        Map<String, Object> m = applicationService.interviewBriefMap(iv, job, company, recruiter, true);
        attachAppFields(m, iv.getApplicationId());
        return m;
    }

    private void attachAppFields(Map<String, Object> m, Long applicationId) {
        ApplicationEntity app = applicationId == null ? null : applicationMapper.selectById(applicationId);
        if (app != null) {
            m.put("applicationStatus", app.getStatus());
            m.put("applicationStatusText", AppSupport.appStatusText(app.getStatus()));
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> accept(Long id) {
        Long userId = UserContext.requireUserId();
        InterviewEntity iv = requireOwn(userId, id);
        if (iv.getStatus() != null && iv.getStatus() == 1) {
            return seekerDetail(iv);
        }
        if (iv.getStatus() == null || iv.getStatus() != 0) {
            throw new BizException(ErrorCode.APP_STATUS_INVALID, "当前面试状态[" + AppSupport.interviewStatusText(iv.getStatus()) + "]不允许接受");
        }
        UpdateWrapper<InterviewEntity> uw = new UpdateWrapper<>();
        uw.eq("id", iv.getId()).set("status", 1);
        interviewMapper.update(null, uw);
        InterviewEntity updated = interviewMapper.selectById(id);
        notifyInterviewReply(updated, "已接受面试邀请", "accept");
        return seekerDetail(updated);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> decline(Long id, DeclineRequest req) {
        Long userId = UserContext.requireUserId();
        InterviewEntity iv = requireOwn(userId, id);
        int st = iv.getStatus() == null ? -1 : iv.getStatus();
        if (st != 0 && st != 3) {
            throw new BizException(ErrorCode.APP_STATUS_INVALID, "当前面试状态[" + AppSupport.interviewStatusText(st) + "]不允许拒绝");
        }
        String reason = req == null || req.getReason() == null ? "" : req.getReason().trim();
        if (reason.length() > 255) {
            reason = reason.substring(0, 255);
        }
        UpdateWrapper<InterviewEntity> uw = new UpdateWrapper<>();
        uw.eq("id", iv.getId()).set("status", 2).set("decline_reason", reason);
        interviewMapper.update(null, uw);
        InterviewEntity updated = interviewMapper.selectById(id);
        notifyInterviewReply(updated, "已拒绝面试邀请" + (reason.isEmpty() ? "" : "：" + reason), "decline");
        return seekerDetail(updated);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> reschedule(Long id, RescheduleRequest req) {
        Long userId = UserContext.requireUserId();
        InterviewEntity iv = requireOwn(userId, id);
        int st = iv.getStatus() == null ? -1 : iv.getStatus();
        if (st != 0 && st != 1) {
            throw new BizException(ErrorCode.APP_STATUS_INVALID, "当前面试状态[" + AppSupport.interviewStatusText(st) + "]不允许申请改期");
        }
        if (req == null) {
            throw new BizException(ErrorCode.INTERVIEW_TIME_INVALID, "请填写期望改期时间");
        }
        OffsetDateTime t = support.parseFutureTime(req.getRescheduleTime());
        String remark = req.getRescheduleRemark() == null ? "" : req.getRescheduleRemark().trim();
        if (remark.length() > 255) {
            remark = remark.substring(0, 255);
        }
        UpdateWrapper<InterviewEntity> uw = new UpdateWrapper<>();
        uw.eq("id", iv.getId()).set("status", 3).set("reschedule_time", t).set("reschedule_remark", remark);
        interviewMapper.update(null, uw);
        InterviewEntity updated = interviewMapper.selectById(id);
        String action = "申请改期至 " + AppSupport.fmt(t) + (remark.isEmpty() ? "" : "（" + remark + "）");
        notifyInterviewReply(updated, action, "reschedule");
        return seekerDetail(updated);
    }

    // ---------------- 招聘者 ----------------

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(InterviewCreateRequest req) {
        RecruiterRow r = applicationService.requireRecruiter();
        if (req == null || req.getApplicationId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "applicationId 不能为空");
        }
        ApplicationEntity app = applicationMapper.selectById(req.getApplicationId());
        if (app == null || !r.getCompanyId().equals(app.getCompanyId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "求职进展不存在");
        }
        if (app.getStatus() != null && app.getStatus() >= 4) {
            throw new BizException(ErrorCode.APP_STATUS_INVALID, "当前进展状态[" + AppSupport.appStatusText(app.getStatus()) + "]不允许发起面试");
        }
        OffsetDateTime start = support.parseFutureTime(req.getStartTime());
        int duration = req.getDurationMin() == null ? 60 : req.getDurationMin();
        if (duration < 15 || duration > 480) {
            throw new BizException(ErrorCode.INTERVIEW_TIME_INVALID, "面试时长应在 15-480 分钟之间");
        }
        int type = req.getInterviewType() == null ? 1 : req.getInterviewType();
        if (type < 1 || type > 3) {
            throw new BizException(ErrorCode.BAD_REQUEST, "面试形式仅支持 1 现场 / 2 视频 / 3 电话");
        }
        if (!StringUtils.hasText(req.getContactName()) || !StringUtils.hasText(req.getContactPhone())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写面试联系人及联系电话");
        }
        List<InterviewEntity> existing = interviewMapper.selectByApplication(app.getId());
        int round = req.getRound() == null ? existing.size() + 1 : req.getRound();
        if (round < 1 || round > 10) {
            throw new BizException(ErrorCode.BAD_REQUEST, "面试轮次应在 1-10 之间");
        }
        InterviewEntity iv = new InterviewEntity();
        iv.setInterviewNo(genNo("IV"));
        iv.setApplicationId(app.getId());
        iv.setJobId(app.getJobId());
        iv.setCompanyId(app.getCompanyId());
        iv.setRecruiterId(r.getId());
        iv.setUserId(app.getUserId());
        iv.setInterviewerId(req.getInterviewerId());
        iv.setRound(round);
        iv.setInterviewType(type);
        iv.setStartTime(start);
        iv.setDurationMin(duration);
        iv.setAddress(trimTo(req.getAddress(), 255));
        iv.setLng(req.getLng());
        iv.setLat(req.getLat());
        iv.setMeetingUrl(trimTo(req.getMeetingUrl(), 500));
        iv.setContactName(trimTo(req.getContactName(), 64));
        iv.setContactPhoneCipher(support.encrypt(req.getContactPhone().trim()));
        iv.setStatus(0);
        iv.setRemark(trimTo(req.getRemark(), 500));
        interviewMapper.insert(iv);
        ApplicationEntity freshApp = applicationMapper.selectById(app.getId());
        if (freshApp.getStatus() != null && freshApp.getStatus() != 3 && freshApp.getStatus() <= 3) {
            applicationService.changeStatus(freshApp, 3, r.getId(), ApplicationService.ROLE_RECRUITER, "发起面试（第" + round + "轮）");
        }
        notifyInterviewInvite(interviewMapper.selectById(iv.getId()));
        return recruiterDetail(interviewMapper.selectById(iv.getId()));
    }

    public Map<String, Object> recruiterList(Integer status, Long jobId, String startDate, String endDate, Integer pageNum, Integer pageSize) {
        RecruiterRow r = applicationService.requireRecruiter();
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 50);
        String sd = StringUtils.hasText(startDate) ? startDate.trim() : null;
        String ed = StringUtils.hasText(endDate) ? endDate.trim() : null;
        long total = interviewMapper.countRecruiterList(r.getCompanyId(), status, jobId, sd, ed);
        List<InterviewEntity> rows = interviewMapper.selectRecruiterList(r.getCompanyId(), status, jobId, sd, ed, (pn - 1) * ps, ps);
        List<Map<String, Object>> list = new ArrayList<>();
        for (InterviewEntity iv : rows) {
            Map<String, Object> m = recruiterDetail(iv);
            list.add(m);
        }
        return ApplicationService.page(list, total, pn, ps);
    }

    public Map<String, Object> recruiterDetail(Long id) {
        RecruiterRow r = applicationService.requireRecruiter();
        InterviewEntity iv = interviewMapper.selectById(id);
        if (iv == null || !r.getCompanyId().equals(iv.getCompanyId())) {
            throw new BizException(ErrorCode.INTERVIEW_NOT_FOUND);
        }
        return recruiterDetail(iv);
    }

    private Map<String, Object> recruiterDetail(InterviewEntity iv) {
        JobRow job = lookupMapper.selectJob(iv.getJobId());
        CompanyRow company = lookupMapper.selectCompany(iv.getCompanyId());
        RecruiterRow recruiter = iv.getRecruiterId() == null ? null : lookupMapper.selectRecruiterById(iv.getRecruiterId());
        Map<String, Object> m = applicationService.interviewBriefMap(iv, job, company, recruiter, true);
        attachAppFields(m, iv.getApplicationId());
        UserRow user = lookupMapper.selectUser(iv.getUserId());
        if (user != null) {
            Map<String, Object> cand = new LinkedHashMap<>();
            cand.put("userId", String.valueOf(user.getId()));
            cand.put("nickname", user.getNickname());
            cand.put("avatar", user.getAvatar());
            cand.put("phone", support.safeDecrypt(user.getPhoneCipher()));
            m.put("candidate", cand);
        }
        List<Map<String, Object>> feedbacks = new ArrayList<>();
        for (InterviewFeedbackEntity f : feedbackMapper.selectByInterview(iv.getId())) {
            feedbacks.add(feedbackMap(f));
        }
        m.put("feedbacks", feedbacks);
        return m;
    }

    private Map<String, Object> feedbackMap(InterviewFeedbackEntity f) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(f.getId()));
        m.put("interviewId", String.valueOf(f.getInterviewId()));
        m.put("interviewerId", String.valueOf(f.getInterviewerId()));
        RecruiterRow ir = f.getInterviewerId() == null ? null : lookupMapper.selectRecruiterById(f.getInterviewerId());
        if (ir != null) {
            m.put("interviewerName", StringUtils.hasText(ir.getRealName()) ? ir.getRealName() : ir.getNickname());
        }
        m.put("result", f.getResult());
        m.put("resultText", resultText(f.getResult()));
        m.put("rating", f.getRating());
        m.put("comment", f.getComment());
        m.put("createdAt", AppSupport.fmt(f.getCreatedAt()));
        return m;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> update(Long id, InterviewUpdateRequest req) {
        RecruiterRow r = applicationService.requireRecruiter();
        InterviewEntity iv = interviewMapper.selectById(id);
        if (iv == null || !r.getCompanyId().equals(iv.getCompanyId())) {
            throw new BizException(ErrorCode.INTERVIEW_NOT_FOUND);
        }
        int st = iv.getStatus() == null ? -1 : iv.getStatus();
        if (st != 0 && st != 1 && st != 3) {
            throw new BizException(ErrorCode.INTERVIEW_NOT_FOUND, "面试已取消、已完成或不可修改");
        }
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        UpdateWrapper<InterviewEntity> uw = new UpdateWrapper<>();
        uw.eq("id", iv.getId()).set("status", 0).setSql("decline_reason = NULL, reschedule_time = NULL, reschedule_remark = NULL");
        if (StringUtils.hasText(req.getStartTime())) {
            uw.set("start_time", support.parseFutureTime(req.getStartTime()));
        }
        if (req.getDurationMin() != null) {
            if (req.getDurationMin() < 15 || req.getDurationMin() > 480) {
                throw new BizException(ErrorCode.INTERVIEW_TIME_INVALID, "面试时长应在 15-480 分钟之间");
            }
            uw.set("duration_min", req.getDurationMin());
        }
        if (req.getInterviewType() != null) {
            if (req.getInterviewType() < 1 || req.getInterviewType() > 3) {
                throw new BizException(ErrorCode.BAD_REQUEST, "面试形式仅支持 1 现场 / 2 视频 / 3 电话");
            }
            uw.set("interview_type", req.getInterviewType());
        }
        if (req.getRound() != null) {
            if (req.getRound() < 1 || req.getRound() > 10) {
                throw new BizException(ErrorCode.BAD_REQUEST, "面试轮次应在 1-10 之间");
            }
            uw.set("round", req.getRound());
        }
        if (req.getAddress() != null) uw.set("address", trimTo(req.getAddress(), 255));
        if (req.getLng() != null) uw.set("lng", req.getLng());
        if (req.getLat() != null) uw.set("lat", req.getLat());
        if (req.getMeetingUrl() != null) uw.set("meeting_url", trimTo(req.getMeetingUrl(), 500));
        if (req.getContactName() != null) uw.set("contact_name", trimTo(req.getContactName(), 64));
        if (req.getContactPhone() != null && StringUtils.hasText(req.getContactPhone())) {
            uw.set("contact_phone_cipher", support.encrypt(req.getContactPhone().trim()));
        }
        if (req.getInterviewerId() != null) uw.set("interviewer_id", req.getInterviewerId());
        if (req.getRemark() != null) uw.set("remark", trimTo(req.getRemark(), 500));
        interviewMapper.update(null, uw);
        InterviewEntity updated = interviewMapper.selectById(id);
        notifyInterviewUpdate(updated, "面试信息已更新，请重新确认", updated.getId() + ":update:" + System.currentTimeMillis());
        return recruiterDetail(updated);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> cancel(Long id, CancelRequest req) {
        RecruiterRow r = applicationService.requireRecruiter();
        InterviewEntity iv = interviewMapper.selectById(id);
        if (iv == null || !r.getCompanyId().equals(iv.getCompanyId())) {
            throw new BizException(ErrorCode.INTERVIEW_NOT_FOUND);
        }
        int st = iv.getStatus() == null ? -1 : iv.getStatus();
        if (st == 4 || st == 5) {
            throw new BizException(ErrorCode.INTERVIEW_NOT_FOUND, "面试已取消或已完成");
        }
        String reason = req == null || req.getReason() == null ? "" : req.getReason().trim();
        if (reason.length() > 255) {
            reason = reason.substring(0, 255);
        }
        UpdateWrapper<InterviewEntity> uw = new UpdateWrapper<>();
        uw.eq("id", iv.getId()).set("status", 4).set("decline_reason", reason.isEmpty() ? "招聘者取消面试" : reason);
        interviewMapper.update(null, uw);
        ApplicationEntity app = applicationMapper.selectById(iv.getApplicationId());
        if (app != null && app.getStatus() != null && app.getStatus() == 3) {
            applicationService.changeStatus(app, 2, r.getId(), ApplicationService.ROLE_RECRUITER, "面试取消，进展回到沟通中");
        }
        InterviewEntity updated = interviewMapper.selectById(id);
        String action = "已被取消" + (reason.isEmpty() ? "" : "：" + reason);
        notifyInterviewUpdate(updated, action, updated.getId() + ":cancel");
        return recruiterDetail(updated);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> complete(Long id) {
        RecruiterRow r = applicationService.requireRecruiter();
        InterviewEntity iv = interviewMapper.selectById(id);
        if (iv == null || !r.getCompanyId().equals(iv.getCompanyId())) {
            throw new BizException(ErrorCode.INTERVIEW_NOT_FOUND);
        }
        int st = iv.getStatus() == null ? -1 : iv.getStatus();
        if (st == 5) {
            return recruiterDetail(iv);
        }
        if (st != 1) {
            throw new BizException(ErrorCode.INTERVIEW_NOT_FOUND, "仅已接受的面试可标记完成");
        }
        UpdateWrapper<InterviewEntity> uw = new UpdateWrapper<>();
        uw.eq("id", iv.getId()).set("status", 5);
        interviewMapper.update(null, uw);
        return recruiterDetail(interviewMapper.selectById(id));
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> feedback(Long id, FeedbackRequest req) {
        RecruiterRow r = applicationService.requireRecruiter();
        InterviewEntity iv = interviewMapper.selectById(id);
        if (iv == null || !r.getCompanyId().equals(iv.getCompanyId())) {
            throw new BizException(ErrorCode.INTERVIEW_NOT_FOUND);
        }
        if (req == null || req.getResult() == null || req.getResult() < 1 || req.getResult() > 3) {
            throw new BizException(ErrorCode.BAD_REQUEST, "面试结果仅支持 1 通过 / 2 待定 / 3 不通过");
        }
        if (req.getRating() != null && (req.getRating() < 1 || req.getRating() > 5)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "评分应在 1-5 之间");
        }
        InterviewFeedbackEntity existing = feedbackMapper.selectOneBy(iv.getId(), r.getId());
        if (existing != null) {
            throw new BizException(ErrorCode.INTERVIEW_FEEDBACK_DUPLICATE);
        }
        InterviewFeedbackEntity f = new InterviewFeedbackEntity();
        f.setInterviewId(iv.getId());
        f.setInterviewerId(r.getId());
        f.setResult(req.getResult());
        f.setRating(req.getRating());
        f.setComment(req.getComment() == null ? "" : trimTo(req.getComment(), 1000));
        feedbackMapper.insert(f);
        return feedbackMap(feedbackMapper.selectById(f.getId()));
    }

    // ---------------- 通知触发 ----------------

    private void notifyInterviewInvite(InterviewEntity iv) {
        if (iv == null || iv.getUserId() == null) {
            return;
        }
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("companyName", companyName(iv));
        vars.put("jobTitle", jobTitle(iv));
        vars.put("time", AppSupport.fmt(iv.getStartTime()));
        notificationClient.sendAfterCommit("INTERVIEW_INVITE", iv.getUserId(), ApplicationService.ROLE_SEEKER,
                Arrays.asList(1, 2, 3), vars, "interview", iv.getId() + ":invite");
    }

    private void notifyInterviewReply(InterviewEntity iv, String action, String bizTag) {
        if (iv == null || iv.getRecruiterId() == null) {
            return;
        }
        RecruiterRow recruiter = lookupMapper.selectRecruiterById(iv.getRecruiterId());
        if (recruiter == null || recruiter.getUserId() == null) {
            return;
        }
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("candidateName", candidateName(iv));
        vars.put("jobTitle", jobTitle(iv));
        vars.put("time", AppSupport.fmt(iv.getStartTime()));
        vars.put("action", action);
        notificationClient.sendAfterCommit("INTERVIEW_REPLY", recruiter.getUserId(), ApplicationService.ROLE_RECRUITER,
                Arrays.asList(1, 2), vars, "interview", iv.getId() + ":" + bizTag);
    }

    private void notifyInterviewUpdate(InterviewEntity iv, String action, String bizId) {
        if (iv == null || iv.getUserId() == null) {
            return;
        }
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("companyName", companyName(iv));
        vars.put("jobTitle", jobTitle(iv));
        vars.put("time", AppSupport.fmt(iv.getStartTime()));
        vars.put("action", action);
        notificationClient.sendAfterCommit("INTERVIEW_UPDATE", iv.getUserId(), ApplicationService.ROLE_SEEKER,
                Arrays.asList(1, 2), vars, "interview", bizId);
    }

    private String jobTitle(InterviewEntity iv) {
        JobRow job = iv.getJobId() == null ? null : lookupMapper.selectJob(iv.getJobId());
        return job == null || job.getTitle() == null ? "" : job.getTitle();
    }

    private String companyName(InterviewEntity iv) {
        CompanyRow company = iv.getCompanyId() == null ? null : lookupMapper.selectCompany(iv.getCompanyId());
        return company == null || company.getName() == null ? "" : company.getName();
    }

    private String candidateName(InterviewEntity iv) {
        UserRow user = iv.getUserId() == null ? null : lookupMapper.selectUser(iv.getUserId());
        return user == null || !StringUtils.hasText(user.getNickname()) ? "求职者" : user.getNickname();
    }

    // ---------------- helpers ----------------

    private InterviewEntity requireOwn(Long userId, Long id) {
        InterviewEntity iv = interviewMapper.selectById(id);
        if (iv == null || !userId.equals(iv.getUserId())) {
            throw new BizException(ErrorCode.INTERVIEW_NOT_FOUND);
        }
        return iv;
    }

    private static String trimTo(String s, int max) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static String genNo(String prefix) {
        return prefix + OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + String.format("%04d", new Random().nextInt(10000));
    }
}
