package com.bossai.application.service;

import com.bossai.application.mapper.LookupMapper;
import com.bossai.application.mapper.row.*;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.security.CryptoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

@Component
@RequiredArgsConstructor
public class AppSupport {

    public static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.of("Asia/Shanghai"));
    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private static final String[] APP_STATUS = {"已投递", "已查看", "沟通中", "面试中", "已录用", "不合适", "已关闭", "已撤回"};
    private static final String[] APP_SOURCE = {"未知", "主动投递", "推荐投递", "搜索沟通", "推荐沟通", "面试邀请"};
    private static final String[] IV_STATUS = {"待确认", "已接受", "已拒绝", "改期申请中", "已取消", "已完成", "已爽约"};
    private static final String[] IV_TYPE = {"未知", "现场", "视频", "电话"};
    private static final String[] OPERATOR_ROLE = {"未知", "求职者", "招聘者", "系统"};
    private static final String[] DEGREE = {"学历不限", "初中及以下", "中专/中技", "大专", "本科", "硕士", "博士"};
    private static final String[] EXP = {"经验不限", "在校/应届", "1年以内", "1-3年", "3-5年", "5-10年", "10年以上"};
    private static final String[] JOB_STATUS = {"离职-随时到岗", "在职-月内到岗", "在职-考虑机会", "在职-暂不考虑"};

    private static final DateTimeFormatter[] TIME_FORMATS = {
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
    };

    private final LookupMapper lookupMapper;
    private final CryptoService cryptoService;

    public static String fmt(OffsetDateTime t) {
        return t == null ? null : DT.format(t);
    }

    public static String appStatusText(Integer s) {
        return s == null || s < 0 || s >= APP_STATUS.length ? "未知" : APP_STATUS[s];
    }

    public static String sourceText(Integer s) {
        return s == null || s < 0 || s >= APP_SOURCE.length ? "未知" : APP_SOURCE[s];
    }

    public static String interviewStatusText(Integer s) {
        return s == null || s < 0 || s >= IV_STATUS.length ? "未知" : IV_STATUS[s];
    }

    public static String interviewTypeText(Integer t) {
        return t == null || t < 0 || t >= IV_TYPE.length ? "未知" : IV_TYPE[t];
    }

    public static String operatorRoleText(Integer r) {
        return r == null || r < 0 || r >= OPERATOR_ROLE.length ? "未知" : OPERATOR_ROLE[r];
    }

    public static String salaryText(Integer min, Integer max, Integer months) {
        if (min == null || max == null || (min <= 0 && max <= 0)) {
            return "面议";
        }
        int m = months == null || months <= 0 ? 12 : months;
        return fmtK(min) + "-" + fmtK(max) + "·" + m + "薪";
    }

    private static String fmtK(int n) {
        return n >= 1000 ? Math.round(n / 1000.0) + "K" : n + "元";
    }

    /** 解析时间字符串，失败或非未来时间抛 24005 */
    public OffsetDateTime parseFutureTime(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new BizException(ErrorCode.INTERVIEW_TIME_INVALID, "面试时间不能为空");
        }
        String s = raw.trim();
        OffsetDateTime t = null;
        try {
            t = OffsetDateTime.parse(s);
        } catch (DateTimeParseException ignore) {
        }
        if (t == null) {
            for (DateTimeFormatter f : TIME_FORMATS) {
                try {
                    LocalDateTime ldt = LocalDateTime.parse(s, f);
                    t = ldt.atZone(ZONE).toOffsetDateTime();
                    break;
                } catch (DateTimeParseException ignore) {
                }
            }
        }
        if (t == null && s.length() == 10) {
            try {
                t = LocalDate.parse(s).atStartOfDay(ZONE).toOffsetDateTime();
            } catch (DateTimeParseException ignore) {
            }
        }
        if (t == null) {
            throw new BizException(ErrorCode.INTERVIEW_TIME_INVALID, "面试时间格式不正确");
        }
        if (!t.isAfter(OffsetDateTime.now())) {
            throw new BizException(ErrorCode.INTERVIEW_TIME_INVALID, "面试时间必须晚于当前时间");
        }
        return t;
    }

    public Map<String, String> dictMap() {
        Map<String, String> map = new HashMap<>();
        for (DictRow d : lookupMapper.selectDictItems()) {
            map.put(d.getDictType() + ":" + d.getDictValue(), d.getDictLabel());
        }
        return map;
    }

    public Map<Long, String> categoryMap() {
        Map<Long, String> map = new HashMap<>();
        for (CategoryRow c : lookupMapper.selectCategories()) {
            map.put(c.getId(), c.getName());
        }
        return map;
    }

    public Map<String, String> regionMap(Collection<String> codes) {
        Map<String, String> map = new HashMap<>();
        if (codes == null) {
            return map;
        }
        List<String> list = new ArrayList<>(new LinkedHashSet<>(codes));
        list.removeIf(c -> !StringUtils.hasText(c));
        if (list.isEmpty()) {
            return map;
        }
        for (Map<String, Object> row : lookupMapper.selectRegionNames(list)) {
            map.put(String.valueOf(row.get("code")), String.valueOf(row.get("name")));
        }
        return map;
    }

    public static String cityName(Map<String, String> regions, String code) {
        if (!StringUtils.hasText(code)) {
            return null;
        }
        return regions.getOrDefault(code, code);
    }

    public static String expText(Map<String, String> dict, String code) {
        if (code != null && dict.containsKey("experience:" + code)) {
            return dict.get("experience:" + code);
        }
        int i = parseIntSafe(code);
        return i >= 0 && i < EXP.length ? EXP[i] : "经验不限";
    }

    public static String degreeText(Map<String, String> dict, String code) {
        if (code != null && dict.containsKey("degree:" + code)) {
            return dict.get("degree:" + code);
        }
        int i = parseIntSafe(code);
        return i >= 0 && i < DEGREE.length ? DEGREE[i] : "学历不限";
    }

    public static String jobSeekStatusText(Map<String, String> dict, Integer code) {
        if (code != null) {
            String lbl = dict.get("job_status:" + code);
            if (lbl != null) {
                return lbl;
            }
        }
        return code == null || code < 0 || code >= JOB_STATUS.length ? "未知" : JOB_STATUS[code];
    }

    private static int parseIntSafe(String s) {
        try {
            return s == null ? -1 : Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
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

    public String encrypt(String plain) {
        if (!StringUtils.hasText(plain)) {
            return null;
        }
        try {
            return cryptoService.encrypt(plain);
        } catch (Exception e) {
            return plain;
        }
    }

    public Integer ageOf(Integer birthYear) {
        if (birthYear == null || birthYear <= 0) {
            return null;
        }
        return Math.max(0, LocalDate.now(ZONE).getYear() - birthYear);
    }

    public Map<String, Object> jobMap(JobRow j, Map<String, String> dict, Map<Long, String> cats, Map<String, String> regions) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (j == null) {
            return m;
        }
        m.put("id", String.valueOf(j.getId()));
        m.put("jobId", String.valueOf(j.getId()));
        m.put("title", j.getTitle());
        m.put("companyId", String.valueOf(j.getCompanyId()));
        m.put("recruiterId", String.valueOf(j.getRecruiterId()));
        m.put("categoryId", j.getCategoryId() == null ? null : String.valueOf(j.getCategoryId()));
        m.put("categoryName", cats.get(j.getCategoryId()));
        m.put("salaryMin", j.getSalaryMin());
        m.put("salaryMax", j.getSalaryMax());
        m.put("salaryMonths", j.getSalaryMonths());
        m.put("salaryText", salaryText(j.getSalaryMin(), j.getSalaryMax(), j.getSalaryMonths()));
        m.put("cityCode", j.getCityCode());
        m.put("cityName", cityName(regions, j.getCityCode()));
        m.put("districtCode", j.getDistrictCode());
        m.put("businessArea", j.getBusinessArea());
        m.put("address", j.getAddress());
        m.put("experienceCode", j.getExperienceCode());
        m.put("experienceText", expText(dict, j.getExperienceCode()));
        m.put("degreeCode", j.getDegreeCode());
        m.put("degreeText", degreeText(dict, j.getDegreeCode()));
        m.put("jobType", j.getJobType());
        m.put("status", j.getStatus());
        return m;
    }

    public Map<String, Object> companyMap(CompanyRow c) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (c == null) {
            return m;
        }
        m.put("id", String.valueOf(c.getId()));
        m.put("name", c.getName());
        m.put("shortName", c.getShortName());
        m.put("logo", c.getLogo());
        m.put("industryCode", c.getIndustryCode());
        m.put("scaleCode", c.getScaleCode());
        m.put("stageCode", c.getStageCode());
        m.put("cityCode", c.getCityCode());
        m.put("address", c.getAddress());
        m.put("verifyStatus", c.getVerifyStatus());
        return m;
    }

    public Map<String, Object> candidateMap(UserRow u, ProfileRow p, Map<String, String> dict, Map<String, String> regions) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", String.valueOf(u.getId()));
        String real = safeDecrypt(u.getRealNameCipher());
        m.put("name", StringUtils.hasText(real) ? real : u.getNickname());
        m.put("nickname", u.getNickname());
        m.put("avatar", u.getAvatar());
        m.put("gender", u.getGender());
        m.put("age", ageOf(u.getBirthYear()));
        if (p != null) {
            m.put("workYearsCode", p.getWorkYearsCode());
            m.put("workYearsText", expText(dict, p.getWorkYearsCode()));
            m.put("highestDegreeCode", p.getHighestDegreeCode());
            m.put("degreeText", degreeText(dict, p.getHighestDegreeCode()));
            m.put("jobStatus", p.getJobStatus());
            m.put("jobStatusText", jobSeekStatusText(dict, p.getJobStatus()));
            m.put("cityCode", p.getCurrentCityCode());
            m.put("cityName", cityName(regions, p.getCurrentCityCode()));
            m.put("selfIntro", p.getSelfIntro());
            m.put("advantage", p.getAdvantage());
        }
        return m;
    }
}
