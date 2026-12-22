package com.bossai.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.web.UserContext;
import com.bossai.user.dto.CompanyProfileRequest;
import com.bossai.user.dto.CompanyVerifyRequest;
import com.bossai.user.entity.CompanyEntity;
import com.bossai.user.entity.CompanyMemberEntity;
import com.bossai.user.entity.RecruiterEntity;
import com.bossai.user.mapper.CompanyMapper;
import com.bossai.user.mapper.CompanyMemberMapper;
import com.bossai.user.mapper.CompanyProfileMapper;
import com.bossai.user.mapper.RecruiterMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class CompanyProfileService {

    private static final int ROLE_ADMIN = 1;
    private static final int ROLE_HR = 2;
    private static final int VERIFY_DRAFT = 0;
    private static final int VERIFY_PENDING = 1;
    private static final int VERIFY_PASSED = 2;
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.of("Asia/Shanghai"));
    private static final Pattern LICENSE_NO = Pattern.compile("^[0-9A-Za-z\\-]{6,64}$");
    private static final Pattern PERSON_NAME = Pattern.compile("^[\\u4e00-\\u9fa5A-Za-z·]{2,32}$");
    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    private final CompanyProfileMapper profileMapper;
    private final CompanyMapper companyMapper;
    private final RecruiterMapper recruiterMapper;
    private final CompanyMemberMapper memberMapper;
    private final ObjectMapper objectMapper;

    public Map<String, Object> getProfile() {
        Long userId = UserContext.requireUserId();
        RecruiterEntity recruiter = selectRecruiter(userId);
        if (recruiter == null) {
            return emptyPayload(false);
        }
        if (recruiter.getCompanyId() == null) {
            return emptyPayload(true);
        }
        CompanyEntity company = companyMapper.selectById(recruiter.getCompanyId());
        if (company == null) {
            return emptyPayload(true);
        }
        ensureMember(company.getId(), userId);
        CompanyMemberEntity self = activeMember(company.getId(), userId);
        return buildPayload(company.getId(), self);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveProfile(CompanyProfileRequest req) {
        Long userId = UserContext.requireUserId();
        RecruiterEntity recruiter = requireRecruiterForWrite(userId);
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写企业信息");
        }
        String name = trim(req.getName());
        if (name != null) {
            if (name.length() < 2 || name.length() > 128) {
                throw new BizException(ErrorCode.BAD_REQUEST, "企业名称长度需为 2-128 个字符");
            }
        }
        String shortName = checkLen(trim(req.getShortName()), 64, "企业简称");
        String logo = checkLen(trim(req.getLogo()), 500, "Logo 地址");
        String industryCode = checkLen(trim(req.getIndustryCode()), 16, "行业");
        String scaleCode = checkLen(trim(req.getScaleCode()), 16, "人员规模");
        String stageCode = checkLen(trim(req.getStageCode()), 16, "融资阶段");
        String cityCode = checkLen(trim(req.getCityCode()), 16, "城市");
        String districtCode = checkLen(trim(req.getDistrictCode()), 16, "区县");
        String address = checkLen(trim(req.getAddress()), 255, "详细地址");
        String website = checkLen(trim(req.getWebsite()), 255, "官网地址");
        String intro = checkLen(trim(req.getIntro()), 5000, "企业简介");
        List<String> reqBenefits = req.getBenefits() == null ? null : cleanList(req.getBenefits(), 20, 30, "福利标签");
        List<String> reqPhotos = req.getPhotoUrls() == null ? null : cleanList(req.getPhotoUrls(), 20, 500, "企业照片");

        boolean reaudit = false;
        Long companyId = recruiter.getCompanyId();
        if (companyId == null) {
            if (name == null) {
                throw new BizException(ErrorCode.BAD_REQUEST, "请填写企业名称");
            }
            String benefitsJson = toJson(reqBenefits == null ? Collections.emptyList() : reqBenefits);
            String photosJson = toJson(reqPhotos == null ? Collections.emptyList() : reqPhotos);
            companyId = profileMapper.insertCompany(name, orEmpty(shortName), orEmpty(logo), orEmpty(industryCode),
                    orEmpty(scaleCode), orEmpty(stageCode), orEmpty(cityCode), orEmpty(districtCode),
                    orEmpty(address), orEmpty(intro), orEmpty(website), benefitsJson, photosJson,
                    VERIFY_DRAFT, userId);
            RecruiterEntity patch = new RecruiterEntity();
            patch.setId(recruiter.getId());
            patch.setCompanyId(companyId);
            patch.setVerifyStatus(VERIFY_DRAFT);
            patch.setUpdatedAt(OffsetDateTime.now());
            recruiterMapper.updateById(patch);
            ensureCreatorAdmin(companyId, userId);
        } else {
            CompanyEntity company = companyMapper.selectById(companyId);
            if (company == null) {
                throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "所属企业不存在");
            }
            ensureMember(companyId, userId);
            CompanyMemberEntity self = activeMember(companyId, userId);
            if (self == null || self.getMemberRole() == null || self.getMemberRole() != ROLE_ADMIN) {
                throw new BizException(ErrorCode.FORBIDDEN, "仅企业管理员可修改企业信息");
            }
            Map<String, Object> old = profileMapper.selectProfile(companyId);
            if (old == null) {
                throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "所属企业不存在");
            }
            String oldName = str(old.get("name"));
            String newName = name == null ? oldName : name;
            if (newName.isEmpty()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "请填写企业名称");
            }
            String newShort = pick(shortName, str(old.get("short_name")));
            String newLogo = pick(logo, str(old.get("logo")));
            String newIndustry = pick(industryCode, str(old.get("industry_code")));
            String newScale = pick(scaleCode, str(old.get("scale_code")));
            String newStage = pick(stageCode, str(old.get("stage_code")));
            String newCity = pick(cityCode, str(old.get("city_code")));
            String newDistrict = pick(districtCode, str(old.get("district_code")));
            String newAddress = pick(address, str(old.get("address")));
            String newWebsite = pick(website, str(old.get("website")));
            String newIntro = pick(intro, str(old.get("intro")));
            List<String> oldBenefits = parseList(old.get("benefits_raw"));
            List<String> oldPhotos = parseList(old.get("photo_urls_raw"));
            List<String> newBenefits = reqBenefits == null ? oldBenefits : reqBenefits;
            List<String> newPhotos = reqPhotos == null ? oldPhotos : reqPhotos;
            int vs = intOf(old.get("verify_status"), 0);
            boolean changed = !oldName.equals(newName) || !str(old.get("short_name")).equals(newShort)
                    || !str(old.get("logo")).equals(newLogo) || !str(old.get("industry_code")).equals(newIndustry)
                    || !str(old.get("scale_code")).equals(newScale) || !str(old.get("stage_code")).equals(newStage)
                    || !str(old.get("city_code")).equals(newCity) || !str(old.get("district_code")).equals(newDistrict)
                    || !str(old.get("address")).equals(newAddress) || !str(old.get("intro")).equals(newIntro)
                    || !str(old.get("website")).equals(newWebsite)
                    || !oldBenefits.equals(newBenefits) || !oldPhotos.equals(newPhotos);
            profileMapper.updateProfile(companyId, newName, newShort, newLogo, newIndustry, newScale, newStage,
                    newCity, newDistrict, newAddress, newIntro, newWebsite, toJson(newBenefits), toJson(newPhotos));
            if (changed && vs == VERIFY_PASSED) {
                profileMapper.updateCompanyVerifyStatus(companyId, VERIFY_PENDING, null);
                profileMapper.updateRecruiterVerify(companyId, VERIFY_PENDING);
                profileMapper.insertAudit(companyId, userId, snapshot(companyId));
                reaudit = true;
            } else if (changed && vs == VERIFY_PENDING) {
                String snap = snapshot(companyId);
                int n = profileMapper.updatePendingAuditSnapshot(companyId, snap);
                if (n == 0) {
                    profileMapper.insertAudit(companyId, userId, snap);
                }
            }
        }
        CompanyMemberEntity self = activeMember(companyId, userId);
        Map<String, Object> res = buildPayload(companyId, self);
        res.put("reaudit", reaudit);
        return res;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submitVerify(CompanyVerifyRequest req) {
        Long userId = UserContext.requireUserId();
        RecruiterEntity recruiter = requireRecruiterForWrite(userId);
        if (recruiter.getCompanyId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请先填写企业基本信息");
        }
        Long companyId = recruiter.getCompanyId();
        CompanyEntity company = companyMapper.selectById(companyId);
        if (company == null) {
            throw new BizException(ErrorCode.NOT_COMPANY_MEMBER, "所属企业不存在");
        }
        ensureMember(companyId, userId);
        CompanyMemberEntity self = activeMember(companyId, userId);
        if (self == null || self.getMemberRole() == null || self.getMemberRole() != ROLE_ADMIN) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅企业管理员可提交企业认证");
        }
        Map<String, Object> old = profileMapper.selectProfile(companyId);
        int vs = old == null ? 0 : intOf(old.get("verify_status"), 0);
        if (vs == VERIFY_PENDING) {
            throw new BizException(ErrorCode.BAD_REQUEST, "企业认证审核中，请勿重复提交");
        }
        if (vs == VERIFY_PASSED) {
            throw new BizException(ErrorCode.BAD_REQUEST, "企业已完成认证，无需重复提交");
        }
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写认证资料");
        }
        String licenseNo = trim(req.getBusinessLicenseNo());
        if (licenseNo == null || !LICENSE_NO.matcher(licenseNo).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写正确的营业执照号/统一社会信用代码（6-64位字母数字）");
        }
        String legalPerson = trim(req.getLegalPerson());
        if (legalPerson == null || !PERSON_NAME.matcher(legalPerson).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写正确的法人姓名（2-32位中文或字母）");
        }
        String licenseUrl = trim(req.getBusinessLicenseUrl());
        if (licenseUrl == null || licenseUrl.length() > 500) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请提供营业执照图片地址（不超过500字）");
        }
        String capital = trim(req.getRegisteredCapital());
        if (capital != null && capital.length() > 64) {
            throw new BizException(ErrorCode.BAD_REQUEST, "注册资本不超过64个字符");
        }
        String founded = trim(req.getFoundedDate());
        if (founded != null) {
            if (!DATE.matcher(founded).matches()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "成立日期格式应为 yyyy-MM-dd");
            }
            try {
                LocalDate.parse(founded);
            } catch (Exception e) {
                throw new BizException(ErrorCode.BAD_REQUEST, "成立日期不合法");
            }
        }
        profileMapper.updateVerifyMeta(companyId, licenseNo, licenseUrl, legalPerson, capital, founded,
                VERIFY_PENDING, null);
        profileMapper.updateRecruiterVerify(companyId, VERIFY_PENDING);
        profileMapper.insertAudit(companyId, userId, snapshot(companyId));
        Map<String, Object> res = buildPayload(companyId, self);
        res.put("reaudit", false);
        return res;
    }

    private Map<String, Object> emptyPayload(boolean isRecruiter) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("isRecruiter", isRecruiter);
        res.put("hasCompany", false);
        res.put("company", null);
        res.put("myRole", null);
        res.put("myRoleText", "");
        res.put("isAdmin", false);
        res.put("audits", Collections.emptyList());
        return res;
    }

    private Map<String, Object> buildPayload(Long companyId, CompanyMemberEntity self) {
        Map<String, Object> row = profileMapper.selectProfile(companyId);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("isRecruiter", true);
        res.put("hasCompany", row != null);
        res.put("company", row == null ? null : companyVO(row));
        res.put("myRole", self == null ? null : self.getMemberRole());
        res.put("myRoleText", roleText(self == null ? null : self.getMemberRole()));
        res.put("isAdmin", self != null && self.getMemberRole() != null && self.getMemberRole() == ROLE_ADMIN);
        res.put("audits", audits(companyId));
        return res;
    }

    private Map<String, Object> companyVO(Map<String, Object> row) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", row.get("id") == null ? null : String.valueOf(row.get("id")));
        m.put("name", str(row.get("name")));
        m.put("shortName", str(row.get("short_name")));
        m.put("logo", str(row.get("logo")));
        m.put("industryCode", str(row.get("industry_code")));
        m.put("scaleCode", str(row.get("scale_code")));
        m.put("stageCode", str(row.get("stage_code")));
        m.put("cityCode", str(row.get("city_code")));
        m.put("districtCode", str(row.get("district_code")));
        m.put("address", str(row.get("address")));
        m.put("intro", str(row.get("intro")));
        m.put("website", str(row.get("website")));
        m.put("businessLicenseNo", str(row.get("business_license_no")));
        m.put("businessLicenseUrl", str(row.get("business_license_url")));
        m.put("legalPerson", str(row.get("legal_person")));
        m.put("registeredCapital", str(row.get("registered_capital")));
        m.put("foundedDate", str(row.get("founded_date")));
        m.put("benefits", parseList(row.get("benefits_raw")));
        m.put("photoUrls", parseList(row.get("photo_urls_raw")));
        m.put("verifyStatus", intOf(row.get("verify_status"), 0));
        m.put("verifyRemark", str(row.get("verify_remark")));
        m.put("verifiedAt", fmtTime(row.get("verified_at")));
        m.put("status", intOf(row.get("status"), 0));
        m.put("createdAt", fmtTime(row.get("created_at")));
        m.put("updatedAt", fmtTime(row.get("updated_at")));
        return m;
    }

    private List<Map<String, Object>> audits(Long companyId) {
        List<Map<String, Object>> rows = profileMapper.selectAudits(companyId);
        List<Map<String, Object>> out = new ArrayList<>();
        if (rows == null) {
            return out;
        }
        for (Map<String, Object> r : rows) {
            int st = intOf(r.get("status"), 0);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.get("id") == null ? null : String.valueOf(r.get("id")));
            m.put("status", st);
            m.put("statusText", st == 1 ? "待审核" : st == 2 ? "已通过" : st == 3 ? "已驳回" : "");
            m.put("remark", str(r.get("remark")));
            m.put("createdAt", fmtTime(r.get("created_at")));
            m.put("reviewedAt", fmtTime(r.get("reviewed_at")));
            out.add(m);
        }
        return out;
    }

    private String snapshot(Long companyId) {
        Map<String, Object> row = profileMapper.selectProfile(companyId);
        Map<String, Object> snap = new LinkedHashMap<>();
        if (row != null) {
            snap.put("id", row.get("id") == null ? null : String.valueOf(row.get("id")));
            snap.put("name", str(row.get("name")));
            snap.put("shortName", str(row.get("short_name")));
            snap.put("logo", str(row.get("logo")));
            snap.put("industryCode", str(row.get("industry_code")));
            snap.put("scaleCode", str(row.get("scale_code")));
            snap.put("stageCode", str(row.get("stage_code")));
            snap.put("cityCode", str(row.get("city_code")));
            snap.put("districtCode", str(row.get("district_code")));
            snap.put("address", str(row.get("address")));
            snap.put("intro", str(row.get("intro")));
            snap.put("website", str(row.get("website")));
            snap.put("businessLicenseNo", str(row.get("business_license_no")));
            snap.put("businessLicenseUrl", str(row.get("business_license_url")));
            snap.put("legalPerson", str(row.get("legal_person")));
            snap.put("registeredCapital", str(row.get("registered_capital")));
            snap.put("foundedDate", str(row.get("founded_date")));
            snap.put("benefits", parseList(row.get("benefits_raw")));
            snap.put("photoUrls", parseList(row.get("photo_urls_raw")));
        }
        return toJson(snap);
    }

    private RecruiterEntity selectRecruiter(Long userId) {
        return recruiterMapper.selectOne(new LambdaQueryWrapper<RecruiterEntity>()
                .eq(RecruiterEntity::getUserId, userId).last("LIMIT 1"));
    }

    private RecruiterEntity requireRecruiterForWrite(Long userId) {
        RecruiterEntity recruiter = selectRecruiter(userId);
        if (recruiter == null) {
            if (!UserContext.hasRole("RECRUITER")) {
                throw new BizException(ErrorCode.FORBIDDEN, "仅招聘者可操作企业信息");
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
        return recruiter;
    }

    private CompanyMemberEntity activeMember(Long companyId, Long userId) {
        return memberMapper.selectOne(new LambdaQueryWrapper<CompanyMemberEntity>()
                .eq(CompanyMemberEntity::getCompanyId, companyId)
                .eq(CompanyMemberEntity::getUserId, userId)
                .eq(CompanyMemberEntity::getStatus, 0)
                .last("LIMIT 1"));
    }

    private void ensureMember(Long companyId, Long userId) {
        if (activeMember(companyId, userId) != null) {
            return;
        }
        Long activeCount = memberMapper.selectCount(new LambdaQueryWrapper<CompanyMemberEntity>()
                .eq(CompanyMemberEntity::getCompanyId, companyId)
                .eq(CompanyMemberEntity::getStatus, 0));
        CompanyMemberEntity existing = memberMapper.selectOne(new LambdaQueryWrapper<CompanyMemberEntity>()
                .eq(CompanyMemberEntity::getCompanyId, companyId)
                .eq(CompanyMemberEntity::getUserId, userId)
                .last("LIMIT 1"));
        int role = activeCount == null || activeCount == 0 ? ROLE_ADMIN : ROLE_HR;
        if (existing != null) {
            existing.setStatus(0);
            if (role == ROLE_ADMIN) {
                existing.setMemberRole(ROLE_ADMIN);
            }
            existing.setUpdatedAt(OffsetDateTime.now());
            memberMapper.updateById(existing);
            return;
        }
        CompanyMemberEntity m = new CompanyMemberEntity();
        m.setCompanyId(companyId);
        m.setUserId(userId);
        m.setMemberRole(role);
        m.setStatus(0);
        m.setJoinedAt(OffsetDateTime.now());
        m.setCreatedAt(OffsetDateTime.now());
        m.setUpdatedAt(OffsetDateTime.now());
        memberMapper.insert(m);
    }

    private void ensureCreatorAdmin(Long companyId, Long userId) {
        CompanyMemberEntity existing = memberMapper.selectOne(new LambdaQueryWrapper<CompanyMemberEntity>()
                .eq(CompanyMemberEntity::getCompanyId, companyId)
                .eq(CompanyMemberEntity::getUserId, userId)
                .last("LIMIT 1"));
        if (existing != null) {
            existing.setStatus(0);
            existing.setMemberRole(ROLE_ADMIN);
            existing.setUpdatedAt(OffsetDateTime.now());
            memberMapper.updateById(existing);
            return;
        }
        CompanyMemberEntity m = new CompanyMemberEntity();
        m.setCompanyId(companyId);
        m.setUserId(userId);
        m.setMemberRole(ROLE_ADMIN);
        m.setStatus(0);
        m.setJoinedAt(OffsetDateTime.now());
        m.setCreatedAt(OffsetDateTime.now());
        m.setUpdatedAt(OffsetDateTime.now());
        memberMapper.insert(m);
    }

    private String roleText(Integer role) {
        if (role == null) {
            return "";
        }
        switch (role) {
            case ROLE_ADMIN:
                return "企业管理员";
            case 2:
                return "HR";
            case 3:
                return "面试官";
            default:
                return "";
        }
    }

    private List<String> cleanList(List<String> raw, int maxItems, int maxLen, String label) {
        Set<String> set = new LinkedHashSet<>();
        for (String s : raw) {
            if (s == null) {
                continue;
            }
            String t = s.trim();
            if (t.isEmpty()) {
                continue;
            }
            if (t.length() > maxLen) {
                throw new BizException(ErrorCode.BAD_REQUEST, label + "单条不超过 " + maxLen + " 个字符");
            }
            set.add(t);
        }
        if (set.size() > maxItems) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "最多 " + maxItems + " 条");
        }
        return new ArrayList<>(set);
    }

    private String checkLen(String value, int max, String label) {
        if (value != null && value.length() > max) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "不超过 " + max + " 个字符");
        }
        return value;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<String> parseList(Object raw) {
        if (raw == null) {
            return new ArrayList<>();
        }
        String s = String.valueOf(raw);
        if (s.isEmpty() || "null".equals(s)) {
            return new ArrayList<>();
        }
        try {
            List<String> list = objectMapper.readValue(s, new TypeReference<List<String>>() {
            });
            return list == null ? new ArrayList<>() : list;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static String trim(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String orEmpty(String s) {
        return s == null ? "" : s;
    }

    private static String pick(String incoming, String old) {
        return incoming == null ? old : incoming;
    }

    private static int intOf(Object v, int def) {
        if (v instanceof Number) {
            return ((Number) v).intValue();
        }
        if (v != null) {
            try {
                return Integer.parseInt(String.valueOf(v));
            } catch (Exception ignore) {
                return def;
            }
        }
        return def;
    }

    private static String fmtTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof OffsetDateTime) {
            return DT.format((OffsetDateTime) value);
        }
        if (value instanceof Timestamp) {
            return DT.format(((Timestamp) value).toInstant());
        }
        if (value instanceof java.util.Date) {
            return DT.format(((java.util.Date) value).toInstant());
        }
        return String.valueOf(value);
    }
}
