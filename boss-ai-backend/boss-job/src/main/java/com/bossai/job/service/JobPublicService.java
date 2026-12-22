package com.bossai.job.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.bossai.common.cache.CacheStore;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.web.UserContext;
import com.bossai.job.dto.JobQuery;
import com.bossai.job.entity.JobCategoryEntity;
import com.bossai.job.entity.JobFavoriteEntity;
import com.bossai.job.mapper.*;
import com.bossai.job.vo.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class JobPublicService {

    private static final String CATEGORY_CACHE_KEY = "boss:job:categories:tree";
    private static final int PUBLIC_PAGE_MAX = 50;

    private final JobMapper jobMapper;
    private final JobCategoryMapper categoryMapper;
    private final JobFavoriteMapper favoriteMapper;
    private final JobBrowseHistoryMapper browseMapper;
    private final JobRecruiterMapper recruiterMapper;
    private final CacheStore cacheStore;
    private final ObjectMapper objectMapper;

    public List<CategoryVO> getCategoryTree() {
        String cached = cacheStore.get(CATEGORY_CACHE_KEY);
        if (StringUtils.hasText(cached)) {
            try {
                return objectMapper.readValue(cached, new TypeReference<List<CategoryVO>>() {});
            } catch (Exception ignored) {
            }
        }
        List<JobCategoryEntity> all = categoryMapper.selectList(new QueryWrapper<JobCategoryEntity>()
                .eq("status", 0).orderByAsc("level", "sort", "id"));
        Map<Long, CategoryVO> map = new LinkedHashMap<>();
        for (JobCategoryEntity e : all) {
            CategoryVO vo = new CategoryVO();
            vo.setId(e.getId());
            vo.setParentId(e.getParentId());
            vo.setCode(e.getCode());
            vo.setName(e.getName());
            vo.setLevel(e.getLevel());
            vo.setIcon(e.getIcon());
            vo.setSort(e.getSort());
            vo.setChildren(new ArrayList<>());
            map.put(e.getId(), vo);
        }
        List<CategoryVO> roots = new ArrayList<>();
        for (CategoryVO vo : map.values()) {
            if (vo.getParentId() != null && vo.getParentId() != 0L && map.containsKey(vo.getParentId())) {
                map.get(vo.getParentId()).getChildren().add(vo);
            } else {
                roots.add(vo);
            }
        }
        try {
            cacheStore.set(CATEGORY_CACHE_KEY, objectMapper.writeValueAsString(roots), 300);
        } catch (Exception ignored) {
        }
        return roots;
    }

    public List<Long> expandCategoryIds(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        JobCategoryEntity cat = categoryMapper.selectById(categoryId);
        if (cat == null) {
            throw new BizException(ErrorCode.JOB_INVALID_PARAM, "职位分类不存在");
        }
        List<Long> ids = new ArrayList<>();
        ids.add(categoryId);
        if (cat.getLevel() != null && cat.getLevel() == 1) {
            List<JobCategoryEntity> children = categoryMapper.selectList(new QueryWrapper<JobCategoryEntity>()
                    .eq("parent_id", categoryId).eq("status", 0));
            for (JobCategoryEntity c : children) {
                ids.add(c.getId());
            }
        }
        return ids;
    }

    public PageVO<JobListItemVO> pagePublicJobs(JobQuery q) {
        int pageNum = normalizePageNum(q.getPageNum());
        int pageSize = normalizePageSize(q.getPageSize());
        List<Long> categoryIds = expandCategoryIds(q.getCategoryId());
        if (StringUtils.hasText(q.getKeyword())) {
            q.setKeyword(q.getKeyword().trim());
        }
        List<JobListItemVO> list = jobMapper.selectPublicPage(q, categoryIds, (pageNum - 1) * pageSize, pageSize);
        long total = jobMapper.countPublic(q, categoryIds);
        enrichList(list);
        Long userId = UserContext.getUserId();
        if (userId != null && !list.isEmpty()) {
            List<Long> ids = list.stream().map(JobListItemVO::getId).collect(Collectors.toList());
            Set<Long> favIds = new HashSet<>();
            for (JobFavoriteEntity f : favoriteMapper.selectList(new QueryWrapper<JobFavoriteEntity>()
                    .eq("user_id", userId).in("job_id", ids))) {
                favIds.add(f.getJobId());
            }
            for (JobListItemVO vo : list) {
                vo.setFavorite(favIds.contains(vo.getId()));
            }
        }
        return PageVO.of(list, total, pageNum, pageSize);
    }

    public PageVO<JobListItemVO> pageCompanyJobs(Long companyId, Integer pageNum, Integer pageSize) {
        JobQuery q = new JobQuery();
        q.setCompanyId(companyId);
        q.setPageNum(pageNum);
        q.setPageSize(pageSize);
        int pn = normalizePageNum(pageNum);
        int ps = Math.min(normalizePageSize(pageSize), PUBLIC_PAGE_MAX);
        q.setPageNum(pn);
        q.setPageSize(ps);
        List<JobListItemVO> list = jobMapper.selectPublicPage(q, null, (pn - 1) * ps, ps);
        long total = jobMapper.countPublic(q, null);
        enrichList(list);
        return PageVO.of(list, total, pn, ps);
    }

    @Transactional
    public JobDetailVO getJobDetail(Long id) {
        JobDetailVO vo = jobMapper.selectJobDetail(id, true);
        if (vo == null) {
            throw new BizException(ErrorCode.JOB_NOT_FOUND);
        }
        enrichList(Collections.singletonList(vo));
        vo.setExpired(false);
        CompanyCardVO company = jobMapper.selectCompanyCard(vo.getCompanyId());
        if (company != null) {
            company.setBenefits(parseList(company.getBenefitsRaw()));
            company.setPhotoUrls(parseList(company.getPhotoUrlsRaw()));
        }
        vo.setCompany(company);
        vo.setRecruiter(recruiterMapper.selectCard(vo.getRecruiterId()));
        jobMapper.incrView(id);
        vo.setViewCount((vo.getViewCount() == null ? 0 : vo.getViewCount()) + 1);
        Long userId = UserContext.getUserId();
        if (userId != null) {
            browseMapper.upsert(userId, id);
            Long cnt = favoriteMapper.selectCount(new QueryWrapper<JobFavoriteEntity>()
                    .eq("user_id", userId).eq("job_id", id));
            vo.setFavorite(cnt != null && cnt > 0);
        }
        return vo;
    }

    public CompanyCardVO getCompany(Long companyId) {
        CompanyCardVO company = jobMapper.selectCompanyCard(companyId);
        if (company == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "企业不存在");
        }
        company.setBenefits(parseList(company.getBenefitsRaw()));
        company.setPhotoUrls(parseList(company.getPhotoUrlsRaw()));
        return company;
    }

    public List<CompanySearchItemVO> searchCompanies(String keyword, Integer pageSize) {
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 20);
        String kw = keyword == null ? null : keyword.trim();
        List<CompanySearchItemVO> list = jobMapper.searchCompanies(kw, ps);
        return list == null ? new ArrayList<>() : list;
    }

    public List<String> recommendKeywords() {
        return Arrays.asList("Java", "前端", "产品经理", "UI设计师", "运营", "测试工程师", "算法工程师", "销售");
    }

    @Transactional
    public Map<String, Object> favorite(Long userId, Long jobId) {
        assertJobOnline(jobId);
        int rows = favoriteMapper.insertIgnore(userId, jobId);
        if (rows == 0) {
            throw new BizException(ErrorCode.JOB_REPEAT_OPERATION);
        }
        jobMapper.addFavoriteCount(jobId, 1);
        Map<String, Object> res = new HashMap<>();
        res.put("jobId", jobId);
        res.put("favorite", true);
        return res;
    }

    @Transactional
    public Map<String, Object> unfavorite(Long userId, Long jobId) {
        int rows = favoriteMapper.delete(new QueryWrapper<JobFavoriteEntity>()
                .eq("user_id", userId).eq("job_id", jobId));
        if (rows > 0) {
            jobMapper.addFavoriteCount(jobId, -1);
        }
        Map<String, Object> res = new HashMap<>();
        res.put("jobId", jobId);
        res.put("favorite", false);
        return res;
    }

    public List<Long> favoriteIds(Long userId) {
        return favoriteMapper.selectJobIds(userId);
    }

    @Transactional(readOnly = true)
    public PageVO<JobListItemVO> pageFavorites(Long userId, Integer pageNum, Integer pageSize) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        List<JobListItemVO> list = jobMapper.selectFavoritePage(userId, (pn - 1) * ps, ps);
        long total = jobMapper.countFavorites(userId);
        enrichList(list);
        for (JobListItemVO vo : list) {
            vo.setFavorite(true);
        }
        return PageVO.of(list, total, pn, ps);
    }

    @Transactional(readOnly = true)
    public PageVO<JobListItemVO> pageBrowseHistory(Long userId, Integer pageNum, Integer pageSize) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        List<JobListItemVO> list = jobMapper.selectBrowsePage(userId, (pn - 1) * ps, ps);
        long total = jobMapper.countBrowse(userId);
        enrichList(list);
        return PageVO.of(list, total, pn, ps);
    }

    public void clearBrowseHistory(Long userId) {
        browseMapper.delete(new QueryWrapper<com.bossai.job.entity.JobBrowseHistoryEntity>().eq("user_id", userId));
    }

    private void assertJobOnline(Long jobId) {
        JobDetailVO job = jobMapper.selectJobDetail(jobId, true);
        if (job == null) {
            throw new BizException(ErrorCode.JOB_NOT_FOUND);
        }
    }

    public void enrichList(List<JobListItemVO> list) {
        for (JobListItemVO vo : list) {
            vo.setBenefits(parseList(vo.getBenefitsRaw()));
            if (vo.getExpired() == null) {
                vo.setExpired(vo.getExpireAt() != null && vo.getExpireAt().isBefore(java.time.OffsetDateTime.now()));
            }
        }
    }

    private List<String> parseList(String raw) {
        if (!StringUtils.hasText(raw)) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(raw, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    static int normalizePageNum(Integer pageNum) {
        return pageNum == null || pageNum < 1 ? 1 : pageNum;
    }

    static int normalizePageSize(Integer pageSize) {
        if (pageSize == null || pageSize < 1) {
            return 10;
        }
        return Math.min(pageSize, PUBLIC_PAGE_MAX);
    }
}
