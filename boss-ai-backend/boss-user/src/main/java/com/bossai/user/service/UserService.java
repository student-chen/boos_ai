package com.bossai.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.security.CryptoService;
import com.bossai.common.web.UserContext;
import com.bossai.user.dto.RealNameRequest;
import com.bossai.user.dto.RecruiterProfileRequest;
import com.bossai.user.dto.UpdateMeRequest;
import com.bossai.user.dto.UpdateProfileRequest;
import com.bossai.user.dto.UpdateSettingRequest;
import com.bossai.user.entity.CompanyEntity;
import com.bossai.user.entity.RecruiterEntity;
import com.bossai.user.entity.UserEntity;
import com.bossai.user.entity.UserProfileEntity;
import com.bossai.user.entity.UserSettingEntity;
import com.bossai.user.mapper.CompanyMapper;
import com.bossai.user.mapper.RecruiterMapper;
import com.bossai.user.mapper.UserMapper;
import com.bossai.user.mapper.UserProfileMapper;
import com.bossai.user.mapper.UserSettingMapper;
import com.bossai.user.vo.MeVO;
import com.bossai.user.vo.ProfileVO;
import com.bossai.user.vo.SettingVO;
import com.bossai.user.vo.UserCardVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.Year;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.of("Asia/Shanghai"));
    private static final Pattern REAL_NAME_PATTERN = Pattern.compile("^[\\u4e00-\\u9fa5A-Za-z·]{2,32}$");
    private static final Pattern ID_CARD_PATTERN = Pattern.compile("^\\d{17}[\\dXx]$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int CANCEL_COOLING_DAYS = 7;

    private final UserMapper userMapper;
    private final UserProfileMapper userProfileMapper;
    private final UserSettingMapper userSettingMapper;
    private final RecruiterMapper recruiterMapper;
    private final CompanyMapper companyMapper;
    private final CryptoService cryptoService;
    private final ObjectMapper objectMapper;

    public MeVO me() {
        Long userId = UserContext.requireUserId();
        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        UserProfileEntity profile = userProfileMapper.selectById(userId);
        UserSettingEntity setting = userSettingMapper.selectById(userId);
        RecruiterEntity recruiter = recruiterMapper.selectOne(new LambdaQueryWrapper<RecruiterEntity>()
                .eq(RecruiterEntity::getUserId, userId).last("LIMIT 1"));
        CompanyEntity company = null;
        if (recruiter != null && recruiter.getCompanyId() != null) {
            company = companyMapper.selectById(recruiter.getCompanyId());
        }

        MeVO vo = new MeVO();
        vo.setId(user.getId());
        vo.setUserNo(user.getUserNo());
        vo.setPhone(maskPhoneOf(user));
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setGender(user.getGender());
        vo.setBirthYear(user.getBirthYear());
        vo.setRealNameStatus(user.getRealNameStatus());
        vo.setCancelApplyAt(user.getCancelApplyAt() == null ? null : DT.format(user.getCancelApplyAt()));
        vo.setCancelEffectiveAt(user.getCancelEffectiveAt() == null ? null : DT.format(user.getCancelEffectiveAt()));
        List<String> roles = new ArrayList<>();
        roles.add("USER");
        if (recruiter != null && (recruiter.getStatus() == null || recruiter.getStatus() == 0)) {
            roles.add("RECRUITER");
        }
        vo.setRoles(roles);
        vo.setProfile(toProfileVO(profile));
        vo.setSetting(toSettingVO(setting));
        if (recruiter != null) {
            MeVO.RecruiterVO r = new MeVO.RecruiterVO();
            r.setId(recruiter.getId());
            r.setCompanyId(recruiter.getCompanyId());
            r.setRealName(recruiter.getRealName());
            r.setPositionTitle(recruiter.getPositionTitle());
            r.setWorkEmail(recruiter.getWorkEmail());
            r.setVerifyStatus(recruiter.getVerifyStatus());
            r.setStatus(recruiter.getStatus());
            vo.setRecruiter(r);
        }
        if (company != null) {
            MeVO.CompanyBriefVO c = new MeVO.CompanyBriefVO();
            c.setId(company.getId());
            c.setName(company.getName());
            c.setShortName(company.getShortName());
            c.setLogo(company.getLogo());
            c.setVerifyStatus(company.getVerifyStatus());
            c.setVerifyRemark(company.getVerifyRemark());
            vo.setCompany(c);
        }
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public MeVO updateMe(UpdateMeRequest req) {
        Long userId = UserContext.requireUserId();
        UserEntity patch = new UserEntity();
        patch.setId(userId);
        patch.setUpdatedAt(OffsetDateTime.now());
        if (req.getNickname() != null && !req.getNickname().trim().isEmpty()) {
            patch.setNickname(req.getNickname().trim());
        }
        if (req.getAvatar() != null) {
            patch.setAvatar(req.getAvatar());
        }
        if (req.getGender() != null) {
            patch.setGender(req.getGender());
        }
        if (req.getBirthYear() != null) {
            patch.setBirthYear(req.getBirthYear());
        }
        userMapper.updateById(patch);
        return me();
    }

    public ProfileVO getProfile() {
        Long userId = UserContext.requireUserId();
        return toProfileVO(userProfileMapper.selectById(userId));
    }

    @Transactional(rollbackFor = Exception.class)
    public ProfileVO updateProfile(UpdateProfileRequest req) {
        Long userId = UserContext.requireUserId();
        UserProfileEntity patch = new UserProfileEntity();
        patch.setUserId(userId);
        patch.setUpdatedAt(OffsetDateTime.now());
        if (req.getCurrentCityCode() != null) {
            patch.setCurrentCityCode(req.getCurrentCityCode());
        }
        if (req.getWorkYearsCode() != null) {
            patch.setWorkYearsCode(req.getWorkYearsCode());
        }
        if (req.getHighestDegreeCode() != null) {
            patch.setHighestDegreeCode(req.getHighestDegreeCode());
        }
        if (req.getJobStatus() != null) {
            patch.setJobStatus(req.getJobStatus());
            patch.setJobStatusUpdatedAt(OffsetDateTime.now());
        }
        if (req.getSelfIntro() != null) {
            patch.setSelfIntro(req.getSelfIntro());
        }
        if (req.getAdvantage() != null) {
            patch.setAdvantage(req.getAdvantage());
        }
        userProfileMapper.updateById(patch);
        return toProfileVO(userProfileMapper.selectById(userId));
    }

    public SettingVO getSetting() {
        Long userId = UserContext.requireUserId();
        return toSettingVO(userSettingMapper.selectById(userId));
    }

    @Transactional(rollbackFor = Exception.class)
    public SettingVO updateSetting(UpdateSettingRequest req) {
        Long userId = UserContext.requireUserId();
        checkFlag(req.getHideOnline(), "hideOnline");
        checkFlag(req.getResumeVisibility(), "resumeVisibility");
        checkFlag(req.getNotifyIm(), "notifyIm");
        checkFlag(req.getNotifyPush(), "notifyPush");
        checkFlag(req.getNotifySms(), "notifySms");
        checkFlag(req.getNotifyMarketing(), "notifyMarketing");

        UserSettingEntity patch = new UserSettingEntity();
        patch.setUserId(userId);
        patch.setUpdatedAt(OffsetDateTime.now());
        if (req.getHideOnline() != null) {
            patch.setHideOnline(req.getHideOnline());
        }
        if (req.getResumeVisibility() != null) {
            patch.setResumeVisibility(req.getResumeVisibility());
        }
        if (req.getNotifyIm() != null) {
            patch.setNotifyIm(req.getNotifyIm());
        }
        if (req.getNotifyPush() != null) {
            patch.setNotifyPush(req.getNotifyPush());
        }
        if (req.getNotifySms() != null) {
            patch.setNotifySms(req.getNotifySms());
        }
        if (req.getNotifyMarketing() != null) {
            patch.setNotifyMarketing(req.getNotifyMarketing());
        }
        if (req.getBlockedCompanyIds() != null) {
            try {
                patch.setBlockedCompanyIds(objectMapper.writeValueAsString(req.getBlockedCompanyIds()));
            } catch (Exception e) {
                throw new BizException(ErrorCode.BAD_REQUEST, "blockedCompanyIds 格式错误");
            }
        }
        userSettingMapper.updateById(patch);
        return toSettingVO(userSettingMapper.selectById(userId));
    }

    public UserCardVO userCard(Long userId) {
        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        UserProfileEntity profile = userProfileMapper.selectById(userId);
        UserSettingEntity setting = userSettingMapper.selectById(userId);

        UserCardVO vo = new UserCardVO();
        vo.setId(user.getId());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setGender(user.getGender());
        if (user.getBirthYear() != null && user.getBirthYear() > 0) {
            vo.setAge(Year.now().getValue() - user.getBirthYear());
        }
        if (profile != null) {
            vo.setWorkYearsCode(profile.getWorkYearsCode());
            vo.setHighestDegreeCode(profile.getHighestDegreeCode());
            vo.setJobStatus(profile.getJobStatus());
        }
        boolean hideOnline = setting != null && setting.getHideOnline() != null && setting.getHideOnline() == 1;
        boolean recentlyActive = user.getLastActiveAt() != null
                && user.getLastActiveAt().isAfter(OffsetDateTime.now().minusDays(7));
        boolean active = !hideOnline && recentlyActive;
        vo.setActive(active);
        vo.setActiveText(active ? "近期活跃" : "暂不活跃");
        return vo;
    }

    // ---------------------------------------------------------------- realname / cancel

    @Transactional(rollbackFor = Exception.class)
    public MeVO submitRealName(RealNameRequest req) {
        Long userId = UserContext.requireUserId();
        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (user.getRealNameStatus() != null && user.getRealNameStatus() == 1) {
            return me();
        }
        if (user.getRealNameStatus() != null && user.getRealNameStatus() == 2) {
            throw new BizException(ErrorCode.BAD_REQUEST, "实名认证审核中，请勿重复提交");
        }
        String realName = req.getRealName() == null ? "" : req.getRealName().trim();
        String idCard = req.getIdCard() == null ? "" : req.getIdCard().trim().toUpperCase();
        if (!REAL_NAME_PATTERN.matcher(realName).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "姓名须为 2-32 位中文或字母");
        }
        if (!ID_CARD_PATTERN.matcher(idCard).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "身份证号格式不正确");
        }
        String idCardHash = cryptoService.hmacSha256(idCard);
        UserEntity other = userMapper.selectOne(new LambdaQueryWrapper<UserEntity>()
                .eq(UserEntity::getIdCardHash, idCardHash)
                .ne(UserEntity::getId, userId)
                .last("LIMIT 1"));
        if (other != null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该身份证号已绑定其他账号");
        }
        UserEntity patch = new UserEntity();
        patch.setId(userId);
        patch.setRealNameCipher(cryptoService.encrypt(realName));
        patch.setIdCardCipher(cryptoService.encrypt(idCard));
        patch.setIdCardHash(idCardHash);
        patch.setRealNameStatus(1);
        patch.setUpdatedAt(OffsetDateTime.now());
        userMapper.updateById(patch);
        return me();
    }

    @Transactional(rollbackFor = Exception.class)
    public MeVO applyCancel() {
        Long userId = UserContext.requireUserId();
        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime effective = user.getCancelEffectiveAt();
        if (effective != null && !effective.isAfter(now)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "账号注销申请已生效");
        }
        if (user.getCancelApplyAt() != null && effective != null) {
            return me();
        }
        userMapper.update(null, new LambdaUpdateWrapper<UserEntity>()
                .eq(UserEntity::getId, userId)
                .set(UserEntity::getCancelApplyAt, now)
                .set(UserEntity::getCancelEffectiveAt, now.plusDays(CANCEL_COOLING_DAYS))
                .set(UserEntity::getUpdatedAt, now));
        return me();
    }

    @Transactional(rollbackFor = Exception.class)
    public MeVO revokeCancel() {
        Long userId = UserContext.requireUserId();
        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (user.getCancelApplyAt() == null && user.getCancelEffectiveAt() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "当前没有注销申请");
        }
        if (user.getCancelEffectiveAt() != null && !user.getCancelEffectiveAt().isAfter(OffsetDateTime.now())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "账号注销已生效，无法撤销");
        }
        userMapper.update(null, new LambdaUpdateWrapper<UserEntity>()
                .eq(UserEntity::getId, userId)
                .set(UserEntity::getCancelApplyAt, null)
                .set(UserEntity::getCancelEffectiveAt, null)
                .set(UserEntity::getUpdatedAt, OffsetDateTime.now()));
        return me();
    }

    // ---------------------------------------------------------------- helpers

    private void checkFlag(Integer flag, String field) {
        if (flag != null && flag != 0 && flag != 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, field + " 仅支持 0/1");
        }
    }

    private ProfileVO toProfileVO(UserProfileEntity p) {
        ProfileVO vo = new ProfileVO();
        if (p == null) {
            vo.setWorkYearsCode("0");
            vo.setHighestDegreeCode("0");
            vo.setJobStatus(0);
            vo.setSelfIntro("");
            vo.setAdvantage("");
            return vo;
        }
        vo.setCurrentCityCode(p.getCurrentCityCode());
        vo.setWorkYearsCode(p.getWorkYearsCode());
        vo.setHighestDegreeCode(p.getHighestDegreeCode());
        vo.setJobStatus(p.getJobStatus());
        vo.setSelfIntro(p.getSelfIntro());
        vo.setAdvantage(p.getAdvantage());
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public MeVO updateRecruiterProfile(RecruiterProfileRequest req) {
        Long userId = UserContext.requireUserId();
        RecruiterEntity recruiter = recruiterMapper.selectOne(new LambdaQueryWrapper<RecruiterEntity>()
                .eq(RecruiterEntity::getUserId, userId).last("LIMIT 1"));
        if (recruiter == null) {
            if (!UserContext.hasRole("RECRUITER")) {
                throw new BizException(ErrorCode.FORBIDDEN, "当前账号没有招聘者身份");
            }
            recruiter = new RecruiterEntity();
            recruiter.setUserId(userId);
            recruiter.setRealName("");
            recruiter.setPositionTitle("HR");
            recruiter.setVerifyStatus(0);
            recruiter.setStatus(0);
            recruiter.setCreatedAt(OffsetDateTime.now());
            recruiter.setUpdatedAt(OffsetDateTime.now());
            recruiterMapper.insert(recruiter);
        }
        if (recruiter.getStatus() != null && recruiter.getStatus() != 0) {
            throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "招聘者身份已失效");
        }
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写招聘者资料");
        }
        String realName = req.getRealName() == null ? "" : req.getRealName().trim();
        if (!REAL_NAME_PATTERN.matcher(realName).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写2-32位真实姓名（中文或字母）");
        }
        String positionTitle = req.getPositionTitle() == null ? "" : req.getPositionTitle().trim();
        if (positionTitle.isEmpty() || positionTitle.length() > 64) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写职位头衔（不超过64字）");
        }
        String workEmail = req.getWorkEmail() == null ? "" : req.getWorkEmail().trim();
        if (workEmail.length() > 128 || (!workEmail.isEmpty() && !EMAIL_PATTERN.matcher(workEmail).matches())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "工作邮箱格式不正确");
        }
        RecruiterEntity patch = new RecruiterEntity();
        patch.setId(recruiter.getId());
        patch.setRealName(realName);
        patch.setPositionTitle(positionTitle);
        patch.setWorkEmail(workEmail);
        patch.setUpdatedAt(OffsetDateTime.now());
        recruiterMapper.updateById(patch);
        return me();
    }

    private SettingVO toSettingVO(UserSettingEntity s) {
        SettingVO vo = new SettingVO();
        if (s == null) {
            vo.setHideOnline(0);
            vo.setResumeVisibility(1);
            vo.setNotifyIm(1);
            vo.setNotifyPush(1);
            vo.setNotifySms(1);
            vo.setNotifyMarketing(0);
            return vo;
        }
        vo.setHideOnline(s.getHideOnline());
        vo.setResumeVisibility(s.getResumeVisibility());
        vo.setNotifyIm(s.getNotifyIm());
        vo.setNotifyPush(s.getNotifyPush());
        vo.setNotifySms(s.getNotifySms());
        vo.setNotifyMarketing(s.getNotifyMarketing());
        if (s.getBlockedCompanyIds() != null && !s.getBlockedCompanyIds().trim().isEmpty()) {
            try {
                List<Long> ids = objectMapper.readValue(s.getBlockedCompanyIds(), new TypeReference<List<Long>>() {
                });
                vo.setBlockedCompanyIds(ids == null ? new ArrayList<>() : ids);
            } catch (Exception ignored) {
                vo.setBlockedCompanyIds(new ArrayList<>());
            }
        }
        return vo;
    }

    private String maskPhoneOf(UserEntity user) {
        try {
            return CryptoService.maskPhone(cryptoService.decrypt(user.getPhoneCipher()));
        } catch (Exception e) {
            return "";
        }
    }
}
