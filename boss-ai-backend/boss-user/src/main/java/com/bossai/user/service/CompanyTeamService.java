package com.bossai.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.security.CryptoService;
import com.bossai.common.web.UserContext;
import com.bossai.user.dto.TeamInviteRequest;
import com.bossai.user.dto.TeamRoleRequest;
import com.bossai.user.dto.TeamTransferRequest;
import com.bossai.user.entity.CompanyEntity;
import com.bossai.user.entity.CompanyMemberEntity;
import com.bossai.user.entity.RecruiterEntity;
import com.bossai.user.entity.UserEntity;
import com.bossai.user.mapper.CompanyMapper;
import com.bossai.user.mapper.CompanyMemberMapper;
import com.bossai.user.mapper.RecruiterMapper;
import com.bossai.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class CompanyTeamService {

    private static final int ROLE_ADMIN = 1;
    private static final int ROLE_HR = 2;
    private static final int ROLE_INTERVIEWER = 3;
    private static final int MAX_MEMBERS = 50;
    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final CompanyMemberMapper memberMapper;
    private final RecruiterMapper recruiterMapper;
    private final CompanyMapper companyMapper;
    private final UserMapper userMapper;
    private final CryptoService cryptoService;

    private static class Ctx {
        Long userId;
        RecruiterEntity recruiter;
        CompanyEntity company;
    }

    public Map<String, Object> mine() {
        Ctx ctx = requireCtx();
        syncMembers(ctx.company.getId());
        CompanyMemberEntity self = activeMember(ctx.company.getId(), ctx.userId);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("company", companyMap(ctx.company));
        res.put("myRole", self == null ? null : self.getMemberRole());
        res.put("myRoleText", roleText(self == null ? null : self.getMemberRole()));
        res.put("isAdmin", self != null && self.getMemberRole() != null && self.getMemberRole() == ROLE_ADMIN);
        return res;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> team() {
        Ctx ctx = requireCtx();
        syncMembers(ctx.company.getId());
        return teamPayload(ctx);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> invite(TeamInviteRequest req) {
        Ctx ctx = requireCtx();
        ensureAdmin(ctx);
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写邀请信息");
        }
        String phone = req.getPhone() == null ? "" : req.getPhone().trim();
        if (!PHONE.matcher(phone).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写正确的手机号");
        }
        int role = req.getMemberRole() == null ? ROLE_HR : req.getMemberRole();
        if (role != ROLE_HR && role != ROLE_INTERVIEWER) {
            throw new BizException(ErrorCode.BAD_REQUEST, "成员角色仅支持 HR 或面试官");
        }
        String realName = trimToNull(req.getRealName());
        if (realName == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写成员姓名");
        }
        if (realName.length() > 64) {
            realName = realName.substring(0, 64);
        }
        String positionTitle = trimToNull(req.getPositionTitle());
        if (positionTitle == null) {
            positionTitle = role == ROLE_INTERVIEWER ? "面试官" : "HR";
        }
        if (positionTitle.length() > 64) {
            positionTitle = positionTitle.substring(0, 64);
        }

        UserEntity target = userMapper.selectOne(new LambdaQueryWrapper<UserEntity>()
                .eq(UserEntity::getPhoneHash, cryptoService.hmacSha256(phone)).last("LIMIT 1"));
        if (target == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "该手机号尚未注册，请先引导对方注册");
        }
        if (target.getStatus() != null && target.getStatus() != 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该用户账号状态异常，无法加入团队");
        }
        Long companyId = ctx.company.getId();
        Long targetUserId = target.getId();

        CompanyMemberEntity existing = memberMapper.selectOne(new LambdaQueryWrapper<CompanyMemberEntity>()
                .eq(CompanyMemberEntity::getCompanyId, companyId)
                .eq(CompanyMemberEntity::getUserId, targetUserId).last("LIMIT 1"));
        if (existing != null && existing.getStatus() != null && existing.getStatus() == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该成员已在团队中");
        }

        RecruiterEntity recruiter = recruiterMapper.selectOne(new LambdaQueryWrapper<RecruiterEntity>()
                .eq(RecruiterEntity::getUserId, targetUserId).last("LIMIT 1"));
        boolean activeElsewhere = recruiter != null && recruiter.getCompanyId() != null
                && !companyId.equals(recruiter.getCompanyId())
                && (recruiter.getStatus() == null || recruiter.getStatus() == 0);
        if (activeElsewhere) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该用户已归属其他企业，无法重复邀请");
        }

        long activeCount = memberMapper.selectCount(new LambdaQueryWrapper<CompanyMemberEntity>()
                .eq(CompanyMemberEntity::getCompanyId, companyId)
                .eq(CompanyMemberEntity::getStatus, 0));
        if (activeCount >= MAX_MEMBERS) {
            throw new BizException(ErrorCode.COMPANY_MEMBER_LIMIT);
        }

        OffsetDateTime now = OffsetDateTime.now();
        if (recruiter != null) {
            LambdaUpdateWrapper<RecruiterEntity> ru = new LambdaUpdateWrapper<RecruiterEntity>()
                    .eq(RecruiterEntity::getId, recruiter.getId())
                    .set(RecruiterEntity::getCompanyId, companyId)
                    .set(RecruiterEntity::getRealName, realName)
                    .set(RecruiterEntity::getPositionTitle, positionTitle)
                    .set(RecruiterEntity::getStatus, 0)
                    .set(RecruiterEntity::getUpdatedAt, now);
            if (recruiter.getVerifyStatus() == null || recruiter.getVerifyStatus() < 1) {
                ru.set(RecruiterEntity::getVerifyStatus, 1);
            }
            recruiterMapper.update(null, ru);
        } else {
            RecruiterEntity created = new RecruiterEntity();
            created.setUserId(targetUserId);
            created.setCompanyId(companyId);
            created.setRealName(realName);
            created.setPositionTitle(positionTitle);
            created.setWorkEmailVerified(0);
            created.setVerifyStatus(1);
            created.setStatus(0);
            created.setCreatedAt(now);
            created.setUpdatedAt(now);
            recruiterMapper.insert(created);
        }

        if (existing != null) {
            existing.setMemberRole(role);
            existing.setStatus(0);
            existing.setJoinedAt(now);
            existing.setUpdatedAt(now);
            memberMapper.updateById(existing);
        } else {
            CompanyMemberEntity m = new CompanyMemberEntity();
            m.setCompanyId(companyId);
            m.setUserId(targetUserId);
            m.setMemberRole(role);
            m.setStatus(0);
            m.setJoinedAt(now);
            m.setCreatedAt(now);
            m.setUpdatedAt(now);
            memberMapper.insert(m);
        }
        return teamPayload(ctx);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateRole(Long memberId, TeamRoleRequest req) {
        Ctx ctx = requireCtx();
        ensureAdmin(ctx);
        if (req == null || req.getMemberRole() == null
                || (req.getMemberRole() != ROLE_HR && req.getMemberRole() != ROLE_INTERVIEWER)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "成员角色仅支持 HR 或面试官");
        }
        CompanyMemberEntity target = requireMember(ctx.company.getId(), memberId);
        if (target.getUserId().equals(ctx.userId)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不能修改自己的角色");
        }
        if (target.getMemberRole() != null && target.getMemberRole() == ROLE_ADMIN) {
            throw new BizException(ErrorCode.BAD_REQUEST, "企业管理员角色请通过转让管理员变更");
        }
        target.setMemberRole(req.getMemberRole());
        target.setUpdatedAt(OffsetDateTime.now());
        memberMapper.updateById(target);
        return teamPayload(ctx);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> remove(Long memberId) {
        Ctx ctx = requireCtx();
        ensureAdmin(ctx);
        CompanyMemberEntity target = requireMember(ctx.company.getId(), memberId);
        if (target.getUserId().equals(ctx.userId)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不能移除自己，请先转让管理员");
        }
        if (target.getMemberRole() != null && target.getMemberRole() == ROLE_ADMIN) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不能移除企业管理员");
        }
        OffsetDateTime now = OffsetDateTime.now();
        target.setStatus(1);
        target.setUpdatedAt(now);
        memberMapper.updateById(target);

        RecruiterEntity recruiter = recruiterMapper.selectOne(new LambdaQueryWrapper<RecruiterEntity>()
                .eq(RecruiterEntity::getUserId, target.getUserId()).last("LIMIT 1"));
        if (recruiter != null && ctx.company.getId().equals(recruiter.getCompanyId())) {
            recruiterMapper.update(null, new LambdaUpdateWrapper<RecruiterEntity>()
                    .eq(RecruiterEntity::getId, recruiter.getId())
                    .set(RecruiterEntity::getCompanyId, null)
                    .set(RecruiterEntity::getStatus, 1)
                    .set(RecruiterEntity::getUpdatedAt, now));
        }
        return teamPayload(ctx);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> transferAdmin(TeamTransferRequest req) {
        Ctx ctx = requireCtx();
        ensureAdmin(ctx);
        if (req == null || req.getUserId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择要接收管理员的成员");
        }
        Long companyId = ctx.company.getId();
        if (req.getUserId().equals(ctx.userId)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不能转让给自己");
        }
        CompanyMemberEntity self = activeMember(companyId, ctx.userId);
        CompanyMemberEntity target = activeMember(companyId, req.getUserId());
        if (target == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "成员不存在");
        }
        OffsetDateTime now = OffsetDateTime.now();
        self.setMemberRole(ROLE_HR);
        self.setUpdatedAt(now);
        memberMapper.updateById(self);
        target.setMemberRole(ROLE_ADMIN);
        target.setUpdatedAt(now);
        memberMapper.updateById(target);
        return teamPayload(ctx);
    }

    private Map<String, Object> teamPayload(Ctx ctx) {
        Long companyId = ctx.company.getId();
        List<CompanyMemberEntity> members = memberMapper.selectList(new LambdaQueryWrapper<CompanyMemberEntity>()
                .eq(CompanyMemberEntity::getCompanyId, companyId)
                .eq(CompanyMemberEntity::getStatus, 0));
        members.sort(Comparator
                .comparing((CompanyMemberEntity m) -> m.getMemberRole() != null && m.getMemberRole() == ROLE_ADMIN ? 0 : 1)
                .thenComparing(m -> m.getId() == null ? 0L : m.getId()));
        List<Map<String, Object>> out = new ArrayList<>();
        for (CompanyMemberEntity m : members) {
            out.add(memberMap(m, ctx.userId));
        }
        CompanyMemberEntity self = activeMember(companyId, ctx.userId);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("company", companyMap(ctx.company));
        res.put("myRole", self == null ? null : self.getMemberRole());
        res.put("myRoleText", roleText(self == null ? null : self.getMemberRole()));
        res.put("isAdmin", self != null && self.getMemberRole() != null && self.getMemberRole() == ROLE_ADMIN);
        res.put("members", out);
        res.put("total", out.size());
        return res;
    }

    private Map<String, Object> companyMap(CompanyEntity c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(c.getId()));
        m.put("name", c.getName() == null ? "" : c.getName());
        m.put("shortName", c.getShortName() == null ? "" : c.getShortName());
        m.put("logo", c.getLogo() == null ? "" : c.getLogo());
        m.put("industryCode", c.getIndustryCode() == null ? "" : c.getIndustryCode());
        m.put("scaleCode", c.getScaleCode() == null ? "" : c.getScaleCode());
        m.put("stageCode", c.getStageCode() == null ? "" : c.getStageCode());
        m.put("cityCode", c.getCityCode() == null ? "" : c.getCityCode());
        m.put("address", c.getAddress() == null ? "" : c.getAddress());
        m.put("intro", c.getIntro() == null ? "" : c.getIntro());
        m.put("verifyStatus", c.getVerifyStatus());
        m.put("verifyRemark", c.getVerifyRemark() == null ? "" : c.getVerifyRemark());
        m.put("verifiedAt", c.getVerifiedAt() == null ? null : FMT.format(c.getVerifiedAt()));
        return m;
    }

    private Map<String, Object> memberMap(CompanyMemberEntity m, Long selfUserId) {
        UserEntity user = userMapper.selectById(m.getUserId());
        RecruiterEntity recruiter = recruiterMapper.selectOne(new LambdaQueryWrapper<RecruiterEntity>()
                .eq(RecruiterEntity::getUserId, m.getUserId()).last("LIMIT 1"));
        Map<String, Object> vo = new LinkedHashMap<>();
        vo.put("memberId", String.valueOf(m.getId()));
        vo.put("userId", String.valueOf(m.getUserId()));
        vo.put("nickname", user == null || user.getNickname() == null ? "" : user.getNickname());
        vo.put("avatar", user == null || user.getAvatar() == null ? "" : user.getAvatar());
        vo.put("realName", recruiter == null || recruiter.getRealName() == null ? "" : recruiter.getRealName());
        vo.put("positionTitle", recruiter == null || recruiter.getPositionTitle() == null ? "" : recruiter.getPositionTitle());
        vo.put("phone", maskPhone(user));
        vo.put("memberRole", m.getMemberRole());
        vo.put("memberRoleText", roleText(m.getMemberRole()));
        vo.put("isAdmin", m.getMemberRole() != null && m.getMemberRole() == ROLE_ADMIN);
        vo.put("isSelf", m.getUserId().equals(selfUserId));
        vo.put("joinedAt", m.getJoinedAt() == null ? null : FMT.format(m.getJoinedAt()));
        vo.put("status", m.getStatus());
        return vo;
    }

    private String maskPhone(UserEntity user) {
        if (user == null || user.getPhoneCipher() == null) {
            return "";
        }
        try {
            return CryptoService.maskPhone(cryptoService.decrypt(user.getPhoneCipher()));
        } catch (Exception e) {
            return "";
        }
    }

    private String roleText(Integer role) {
        if (role == null) {
            return "";
        }
        switch (role) {
            case ROLE_ADMIN:
                return "企业管理员";
            case ROLE_HR:
                return "HR";
            case ROLE_INTERVIEWER:
                return "面试官";
            default:
                return "";
        }
    }

    private String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private Ctx requireCtx() {
        Long userId = UserContext.requireUserId();
        RecruiterEntity recruiter = recruiterMapper.selectOne(new LambdaQueryWrapper<RecruiterEntity>()
                .eq(RecruiterEntity::getUserId, userId).last("LIMIT 1"));
        if (recruiter == null || recruiter.getCompanyId() == null) {
            throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "尚未绑定企业，请先完成企业认证");
        }
        if (recruiter.getStatus() != null && recruiter.getStatus() != 0) {
            throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "招聘者身份已失效");
        }
        CompanyEntity company = companyMapper.selectById(recruiter.getCompanyId());
        if (company == null) {
            throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "所属企业不存在");
        }
        if (company.getStatus() != null && company.getStatus() != 0) {
            throw new BizException(ErrorCode.COMPANY_STATUS_INVALID);
        }
        Ctx ctx = new Ctx();
        ctx.userId = userId;
        ctx.recruiter = recruiter;
        ctx.company = company;
        return ctx;
    }

    private CompanyMemberEntity activeMember(Long companyId, Long userId) {
        return memberMapper.selectOne(new LambdaQueryWrapper<CompanyMemberEntity>()
                .eq(CompanyMemberEntity::getCompanyId, companyId)
                .eq(CompanyMemberEntity::getUserId, userId)
                .eq(CompanyMemberEntity::getStatus, 0)
                .last("LIMIT 1"));
    }

    private CompanyMemberEntity requireMember(Long companyId, Long memberId) {
        CompanyMemberEntity target = memberMapper.selectById(memberId);
        if (target == null || !companyId.equals(target.getCompanyId())
                || target.getStatus() == null || target.getStatus() != 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "成员不存在");
        }
        return target;
    }

    private void ensureAdmin(Ctx ctx) {
        syncMembers(ctx.company.getId());
        CompanyMemberEntity self = activeMember(ctx.company.getId(), ctx.userId);
        if (self == null || self.getMemberRole() == null || self.getMemberRole() != ROLE_ADMIN) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅企业管理员可操作团队成员");
        }
    }

    /**
     * 将企业下在职招聘者同步为团队成员：首个成员自动成为企业管理员。
     */
    private void syncMembers(Long companyId) {
        List<RecruiterEntity> recruiters = recruiterMapper.selectList(new LambdaQueryWrapper<RecruiterEntity>()
                .eq(RecruiterEntity::getCompanyId, companyId)
                .eq(RecruiterEntity::getStatus, 0)
                .orderByAsc(RecruiterEntity::getId));
        List<CompanyMemberEntity> members = memberMapper.selectList(new LambdaQueryWrapper<CompanyMemberEntity>()
                .eq(CompanyMemberEntity::getCompanyId, companyId)
                .orderByAsc(CompanyMemberEntity::getId));
        Map<Long, CompanyMemberEntity> byUser = new HashMap<>();
        for (CompanyMemberEntity m : members) {
            byUser.put(m.getUserId(), m);
        }
        boolean hasAdmin = false;
        for (CompanyMemberEntity m : members) {
            if (m.getStatus() != null && m.getStatus() == 0 && m.getMemberRole() != null && m.getMemberRole() == ROLE_ADMIN) {
                hasAdmin = true;
                break;
            }
        }
        Set<Long> recruiterUsers = new HashSet<>();
        OffsetDateTime now = OffsetDateTime.now();
        for (RecruiterEntity r : recruiters) {
            recruiterUsers.add(r.getUserId());
            CompanyMemberEntity m = byUser.get(r.getUserId());
            if (m == null) {
                m = new CompanyMemberEntity();
                m.setCompanyId(companyId);
                m.setUserId(r.getUserId());
                m.setMemberRole(hasAdmin ? ROLE_HR : ROLE_ADMIN);
                m.setStatus(0);
                m.setJoinedAt(r.getCreatedAt() == null ? now : r.getCreatedAt());
                m.setCreatedAt(now);
                m.setUpdatedAt(now);
                memberMapper.insert(m);
                byUser.put(m.getUserId(), m);
                members.add(m);
                hasAdmin = true;
            } else if (m.getStatus() == null || m.getStatus() != 0) {
                m.setStatus(0);
                m.setMemberRole(hasAdmin ? ROLE_HR : ROLE_ADMIN);
                m.setJoinedAt(now);
                m.setUpdatedAt(now);
                memberMapper.updateById(m);
                hasAdmin = true;
            } else if (!hasAdmin) {
                m.setMemberRole(ROLE_ADMIN);
                m.setUpdatedAt(now);
                memberMapper.updateById(m);
                hasAdmin = true;
            }
        }
        for (CompanyMemberEntity m : members) {
            if (m.getStatus() != null && m.getStatus() == 0 && !recruiterUsers.contains(m.getUserId())) {
                m.setStatus(1);
                m.setUpdatedAt(now);
                memberMapper.updateById(m);
            }
        }
    }
}
