package com.bossai.application.controller;

import com.bossai.application.dto.*;
import com.bossai.application.service.ApplicationService;
import com.bossai.application.service.FavoriteService;
import com.bossai.application.service.InterviewService;
import com.bossai.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/application/v1/recruiter")
@RequiredArgsConstructor
public class RecruiterApplicationController {

    private final ApplicationService applicationService;
    private final InterviewService interviewService;
    private final FavoriteService favoriteService;

    @GetMapping("/applications")
    public Result<Map<String, Object>> applications(@RequestParam(required = false) Integer status,
                                                    @RequestParam(required = false) Long jobId,
                                                    @RequestParam(required = false) Integer source,
                                                    @RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) String startDate,
                                                    @RequestParam(required = false) String endDate,
                                                    @RequestParam(required = false) Integer pageNum,
                                                    @RequestParam(required = false) Integer pageSize) {
        return Result.ok(applicationService.recruiterApplications(status, jobId, source, keyword, startDate, endDate, pageNum, pageSize));
    }

    @GetMapping("/applications/stats")
    public Result<Map<String, Object>> stats() {
        return Result.ok(applicationService.recruiterStats());
    }

    @GetMapping("/stats/trend")
    public Result<Map<String, Object>> trend(@RequestParam(required = false) Integer days) {
        return Result.ok(applicationService.recruiterTrend(days));
    }

    @GetMapping("/stats/ranking")
    public Result<Map<String, Object>> ranking() {
        return Result.ok(applicationService.recruiterRanking());
    }

    @GetMapping("/applications/{id}")
    public Result<Map<String, Object>> applicationDetail(@PathVariable Long id) {
        return Result.ok(applicationService.recruiterApplicationDetail(id));
    }

    @PostMapping("/applications/{id}/view")
    public Result<Map<String, Object>> markViewed(@PathVariable Long id) {
        return Result.ok(applicationService.markViewed(id));
    }

    @PutMapping("/applications/{id}/status")
    public Result<Map<String, Object>> updateStatus(@PathVariable Long id, @RequestBody(required = false) StatusUpdateRequest req) {
        return Result.ok(applicationService.updateStatus(id, req));
    }

    @PostMapping("/interviews")
    public Result<Map<String, Object>> createInterview(@RequestBody(required = false) InterviewCreateRequest req) {
        return Result.ok(interviewService.create(req));
    }

    @GetMapping("/interviews")
    public Result<Map<String, Object>> interviews(@RequestParam(required = false) Integer status,
                                                  @RequestParam(required = false) Long jobId,
                                                  @RequestParam(required = false) String startDate,
                                                  @RequestParam(required = false) String endDate,
                                                  @RequestParam(required = false) Integer pageNum,
                                                  @RequestParam(required = false) Integer pageSize) {
        return Result.ok(interviewService.recruiterList(status, jobId, startDate, endDate, pageNum, pageSize));
    }

    @GetMapping("/interviews/{id}")
    public Result<Map<String, Object>> interviewDetail(@PathVariable Long id) {
        return Result.ok(interviewService.recruiterDetail(id));
    }

    @PutMapping("/interviews/{id}")
    public Result<Map<String, Object>> updateInterview(@PathVariable Long id, @RequestBody(required = false) InterviewUpdateRequest req) {
        return Result.ok(interviewService.update(id, req));
    }

    @PostMapping("/interviews/{id}/cancel")
    public Result<Map<String, Object>> cancelInterview(@PathVariable Long id, @RequestBody(required = false) CancelRequest req) {
        return Result.ok(interviewService.cancel(id, req));
    }

    @PostMapping("/interviews/{id}/complete")
    public Result<Map<String, Object>> completeInterview(@PathVariable Long id) {
        return Result.ok(interviewService.complete(id));
    }

    @PostMapping("/interviews/{id}/feedback")
    public Result<Map<String, Object>> interviewFeedback(@PathVariable Long id, @RequestBody(required = false) FeedbackRequest req) {
        return Result.ok(interviewService.feedback(id, req));
    }

    @GetMapping("/candidates/favorites")
    public Result<Map<String, Object>> favorites(@RequestParam(required = false) Integer pageNum,
                                                 @RequestParam(required = false) Integer pageSize) {
        return Result.ok(favoriteService.list(pageNum, pageSize));
    }

    @PostMapping("/candidates/favorites")
    public Result<Map<String, Object>> addFavorite(@RequestBody(required = false) FavoriteRequest req) {
        return Result.ok(favoriteService.add(req));
    }

    @PutMapping("/candidates/favorites/{userId}")
    public Result<Map<String, Object>> updateFavorite(@PathVariable Long userId, @RequestBody(required = false) FavoriteRequest req) {
        return Result.ok(favoriteService.update(userId, req));
    }

    @DeleteMapping("/candidates/favorites/{userId}")
    public Result<Map<String, Object>> removeFavorite(@PathVariable Long userId) {
        return Result.ok(favoriteService.remove(userId));
    }
}
