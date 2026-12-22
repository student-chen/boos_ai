package com.bossai.job.controller;

import com.bossai.common.result.Result;
import com.bossai.common.web.UserContext;
import com.bossai.job.dto.JobQuery;
import com.bossai.job.service.JobPublicService;
import com.bossai.job.vo.CategoryVO;
import com.bossai.job.vo.CompanyCardVO;
import com.bossai.job.vo.CompanySearchItemVO;
import com.bossai.job.vo.JobDetailVO;
import com.bossai.job.vo.JobListItemVO;
import com.bossai.job.vo.PageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/job/v1")
@RequiredArgsConstructor
public class JobController {

    private final JobPublicService publicService;

    @GetMapping("/categories/tree")
    public Result<List<CategoryVO>> categoryTree() {
        return Result.ok(publicService.getCategoryTree());
    }

    @GetMapping("/jobs/recommend-keywords")
    public Result<List<String>> recommendKeywords() {
        return Result.ok(publicService.recommendKeywords());
    }

    @GetMapping("/jobs")
    public Result<PageVO<JobListItemVO>> jobs(JobQuery query) {
        return Result.ok(publicService.pagePublicJobs(query));
    }

    @GetMapping("/jobs/{id}")
    public Result<JobDetailVO> jobDetail(@PathVariable Long id) {
        return Result.ok(publicService.getJobDetail(id));
    }

    @GetMapping("/companies/search")
    public Result<List<CompanySearchItemVO>> searchCompanies(@RequestParam(required = false) String keyword,
                                                             @RequestParam(required = false) Integer pageSize) {
        return Result.ok(publicService.searchCompanies(keyword, pageSize));
    }

    @GetMapping("/companies/{companyId}")
    public Result<CompanyCardVO> companyDetail(@PathVariable Long companyId) {
        return Result.ok(publicService.getCompany(companyId));
    }

    @GetMapping("/companies/{companyId}/jobs")
    public Result<PageVO<JobListItemVO>> companyJobs(@PathVariable Long companyId,
                                                     @RequestParam(required = false) Integer pageNum,
                                                     @RequestParam(required = false) Integer pageSize) {
        return Result.ok(publicService.pageCompanyJobs(companyId, pageNum, pageSize));
    }

    @PostMapping("/jobs/{id}/favorite")
    public Result<Map<String, Object>> favorite(@PathVariable Long id) {
        return Result.ok(publicService.favorite(UserContext.requireUserId(), id));
    }

    @DeleteMapping("/jobs/{id}/favorite")
    public Result<Map<String, Object>> unfavorite(@PathVariable Long id) {
        return Result.ok(publicService.unfavorite(UserContext.requireUserId(), id));
    }

    @GetMapping("/me/favorites/ids")
    public Result<List<Long>> favoriteIds() {
        return Result.ok(publicService.favoriteIds(UserContext.requireUserId()));
    }

    @GetMapping("/me/favorites")
    public Result<PageVO<JobListItemVO>> favorites(@RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize) {
        return Result.ok(publicService.pageFavorites(UserContext.requireUserId(), pageNum, pageSize));
    }

    @GetMapping("/me/browse-history")
    public Result<PageVO<JobListItemVO>> browseHistory(@RequestParam(required = false) Integer pageNum,
                                                       @RequestParam(required = false) Integer pageSize) {
        return Result.ok(publicService.pageBrowseHistory(UserContext.requireUserId(), pageNum, pageSize));
    }

    @DeleteMapping("/me/browse-history")
    public Result<Void> clearBrowseHistory() {
        publicService.clearBrowseHistory(UserContext.requireUserId());
        return Result.ok();
    }
}
