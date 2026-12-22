package com.bossai.job.controller;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import com.bossai.job.dto.JobSaveRequest;
import com.bossai.job.dto.RecruiterJobQuery;
import com.bossai.job.dto.UseCardRequest;
import com.bossai.job.service.JobRecruiterService;
import com.bossai.job.vo.JobDetailVO;
import com.bossai.job.vo.JobListItemVO;
import com.bossai.job.vo.JobQuotaVO;
import com.bossai.job.vo.PageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/job/v1/recruiter/jobs")
@RequiredArgsConstructor
public class RecruiterJobController {

    private final JobRecruiterService recruiterService;

    @GetMapping
    public Result<PageVO<JobListItemVO>> page(RecruiterJobQuery query) {
        return Result.ok(recruiterService.pageJobs(query));
    }

    @GetMapping("/quota")
    public Result<JobQuotaVO> quota() {
        return Result.ok(recruiterService.quota());
    }

    @GetMapping("/stats/overview")
    public Result<Map<String, Object>> overviewStats() {
        return Result.ok(recruiterService.overviewStats());
    }

    @PostMapping
    public Result<Map<String, Object>> create(@RequestBody JobSaveRequest req) {
        return Result.ok(recruiterService.create(req));
    }

    @GetMapping("/{id}")
    public Result<JobDetailVO> detail(@PathVariable Long id) {
        return Result.ok(recruiterService.detail(id));
    }

    @PutMapping("/{id}")
    public Result<Map<String, Object>> update(@PathVariable Long id, @RequestBody JobSaveRequest req) {
        return Result.ok(recruiterService.update(id, req));
    }

    @DeleteMapping("/{id}")
    public Result<Map<String, Object>> delete(@PathVariable Long id) {
        recruiterService.delete(id);
        return Result.ok(java.util.Collections.singletonMap("deleted", true));
    }

    @PostMapping("/{id}/submit")
    public Result<Map<String, Object>> submit(@PathVariable Long id) {
        return Result.ok(recruiterService.submit(id));
    }

    @PostMapping("/{id}/offline")
    public Result<Map<String, Object>> offline(@PathVariable Long id) {
        return Result.ok(recruiterService.offline(id));
    }

    @PostMapping("/{id}/online")
    public Result<Map<String, Object>> online(@PathVariable Long id) {
        return Result.ok(recruiterService.online(id));
    }

    @PostMapping("/{id}/close")
    public Result<Map<String, Object>> close(@PathVariable Long id) {
        return Result.ok(recruiterService.close(id));
    }

    @PostMapping("/{id}/copy")
    public Result<Map<String, Object>> copy(@PathVariable Long id) {
        return Result.ok(recruiterService.copy(id));
    }

    @PostMapping("/{id}/refresh")
    public Result<Map<String, Object>> refresh(@PathVariable Long id) {
        return Result.ok(recruiterService.refresh(id));
    }

    @PostMapping("/{id}/use-card")
    public Result<Map<String, Object>> useCard(@PathVariable Long id,
                                               @RequestBody(required = false) UseCardRequest req,
                                               @RequestHeader(value = "Idempotency-Key", required = false) String idemKey) {
        return Result.ok(recruiterService.useCard(id, req, idemKey));
    }

    @GetMapping("/{id}/stats")
    public Result<Map<String, Object>> stats(@PathVariable Long id) {
        return Result.ok(recruiterService.jobStats(id));
    }
}
