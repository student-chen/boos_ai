package com.bossai.application.service;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.bossai.application.dto.FavoriteRequest;
import com.bossai.application.entity.CandidateFavoriteEntity;
import com.bossai.application.mapper.CandidateFavoriteMapper;
import com.bossai.application.mapper.LookupMapper;
import com.bossai.application.mapper.row.FavoriteRow;
import com.bossai.application.mapper.row.JobRow;
import com.bossai.application.mapper.row.RecruiterRow;
import com.bossai.application.mapper.row.UserRow;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;

@Service
@RequiredArgsConstructor
public class FavoriteService {

    private final CandidateFavoriteMapper favoriteMapper;
    private final LookupMapper lookupMapper;
    private final ApplicationService applicationService;
    private final AppSupport support;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public Map<String, Object> list(Integer pageNum, Integer pageSize) {
        RecruiterRow r = applicationService.requireRecruiter();
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 50);
        long total = favoriteMapper.countByRecruiter(r.getId());
        List<FavoriteRow> rows = favoriteMapper.selectList(r.getId(), (pn - 1) * ps, ps);
        Map<String, String> dict = support.dictMap();
        List<Map<String, Object>> list = new ArrayList<>();
        for (FavoriteRow row : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(row.getId()));
            m.put("userId", String.valueOf(row.getUserId()));
            m.put("jobId", row.getJobId() == null ? null : String.valueOf(row.getJobId()));
            m.put("jobTitle", row.getJobTitle());
            m.put("note", row.getNote());
            m.put("tags", parseTags(row.getTags()));
            m.put("createdAt", AppSupport.fmt(row.getCreatedAt()));
            m.put("updatedAt", AppSupport.fmt(row.getUpdatedAt()));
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
            m.put("candidate", cand);
            list.add(m);
        }
        return ApplicationService.page(list, total, pn, ps);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> add(FavoriteRequest req) {
        RecruiterRow r = applicationService.requireRecruiter();
        if (req == null || req.getUserId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "候选人 userId 不能为空");
        }
        UserRow u = lookupMapper.selectUser(req.getUserId());
        if (u == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "候选人不存在");
        }
        if (req.getJobId() != null) {
            JobRow job = lookupMapper.selectJob(req.getJobId());
            if (job == null || !r.getCompanyId().equals(job.getCompanyId())) {
                throw new BizException(ErrorCode.JOB_NOT_FOUND, "关联职位不存在或不属于本企业");
            }
        }
        String note = req.getNote() == null ? "" : trimTo(req.getNote(), 500);
        String tags = writeTags(normalizeTags(req.getTags()));
        CandidateFavoriteEntity existing = favoriteMapper.selectByRecruiterAndUser(r.getId(), req.getUserId());
        if (existing != null) {
            UpdateWrapper<CandidateFavoriteEntity> uw = new UpdateWrapper<>();
            uw.eq("id", existing.getId());
            if (req.getNote() != null) {
                uw.set("note", note);
            }
            if (req.getTags() != null) {
                uw.set("tags", tags);
            }
            if (req.getJobId() != null) {
                uw.set("job_id", req.getJobId());
            }
            favoriteMapper.update(null, uw);
            return toMap(favoriteMapper.selectById(existing.getId()));
        }
        CandidateFavoriteEntity f = new CandidateFavoriteEntity();
        f.setCompanyId(r.getCompanyId());
        f.setRecruiterId(r.getId());
        f.setUserId(req.getUserId());
        f.setJobId(req.getJobId());
        f.setNote(note);
        f.setTags(tags);
        favoriteMapper.insert(f);
        return toMap(favoriteMapper.selectById(f.getId()));
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> update(Long userId, FavoriteRequest req) {
        RecruiterRow r = applicationService.requireRecruiter();
        CandidateFavoriteEntity existing = favoriteMapper.selectByRecruiterAndUser(r.getId(), userId);
        if (existing == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "未收藏该候选人");
        }
        UpdateWrapper<CandidateFavoriteEntity> uw = new UpdateWrapper<>();
        uw.eq("id", existing.getId());
        if (req != null && req.getNote() != null) {
            uw.set("note", trimTo(req.getNote(), 500));
        }
        if (req != null && req.getTags() != null) {
            uw.set("tags", writeTags(normalizeTags(req.getTags())));
        }
        favoriteMapper.update(null, uw);
        return toMap(favoriteMapper.selectById(existing.getId()));
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> remove(Long userId) {
        RecruiterRow r = applicationService.requireRecruiter();
        CandidateFavoriteEntity existing = favoriteMapper.selectByRecruiterAndUser(r.getId(), userId);
        if (existing == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "未收藏该候选人");
        }
        favoriteMapper.deleteById(existing.getId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", String.valueOf(userId));
        m.put("removed", true);
        return m;
    }

    private Map<String, Object> toMap(CandidateFavoriteEntity f) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(f.getId()));
        m.put("userId", String.valueOf(f.getUserId()));
        m.put("jobId", f.getJobId() == null ? null : String.valueOf(f.getJobId()));
        m.put("note", f.getNote());
        m.put("tags", parseTags(f.getTags()));
        m.put("createdAt", AppSupport.fmt(f.getCreatedAt()));
        m.put("updatedAt", AppSupport.fmt(f.getUpdatedAt()));
        return m;
    }

    private List<String> normalizeTags(List<String> tags) {
        List<String> out = new ArrayList<>();
        if (tags == null) {
            return out;
        }
        for (String t : tags) {
            if (t == null) continue;
            String s = t.trim();
            if (s.isEmpty()) continue;
            if (s.length() > 20) s = s.substring(0, 20);
            if (!out.contains(s)) out.add(s);
            if (out.size() >= 10) break;
        }
        return out;
    }

    private String writeTags(List<String> tags) {
        try {
            return objectMapper.writeValueAsString(tags);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<String> parseTags(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private static String trimTo(String s, int max) {
        String t = s == null ? "" : s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }
}
