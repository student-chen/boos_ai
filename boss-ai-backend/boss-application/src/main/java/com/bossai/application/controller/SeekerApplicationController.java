package com.bossai.application.controller;

import com.bossai.application.dto.ApplyRequest;
import com.bossai.application.dto.DeclineRequest;
import com.bossai.application.dto.RescheduleRequest;
import com.bossai.application.service.ApplicationService;
import com.bossai.application.service.InterviewService;
import com.bossai.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/application/v1")
@RequiredArgsConstructor
public class SeekerApplicationController {

    private final ApplicationService applicationService;
    private final InterviewService interviewService;

    @PostMapping("/applications")
    public Result<Map<String, Object>> apply(@RequestBody(required = false) ApplyRequest req) {
        return Result.ok(applicationService.apply(req));
    }

    @GetMapping("/me/applications")
    public Result<Map<String, Object>> myApplications(@RequestParam(required = false) Integer status,
                                                      @RequestParam(required = false) Integer pageNum,
                                                      @RequestParam(required = false) Integer pageSize) {
        return Result.ok(applicationService.myApplications(status, pageNum, pageSize));
    }

    @GetMapping("/me/applications/{id}")
    public Result<Map<String, Object>> myApplicationDetail(@PathVariable Long id) {
        return Result.ok(applicationService.myApplicationDetail(id));
    }

    @PostMapping("/me/applications/{id}/withdraw")
    public Result<Map<String, Object>> withdraw(@PathVariable Long id) {
        return Result.ok(applicationService.withdraw(id));
    }

    @GetMapping("/me/interviews")
    public Result<Map<String, Object>> myInterviews(@RequestParam(required = false) Integer status,
                                                    @RequestParam(required = false) Integer pageNum,
                                                    @RequestParam(required = false) Integer pageSize) {
        return Result.ok(interviewService.myInterviews(status, pageNum, pageSize));
    }

    @GetMapping("/me/interviews/{id}")
    public Result<Map<String, Object>> myInterviewDetail(@PathVariable Long id) {
        return Result.ok(interviewService.myInterviewDetail(id));
    }

    @PostMapping("/me/interviews/{id}/accept")
    public Result<Map<String, Object>> accept(@PathVariable Long id) {
        return Result.ok(interviewService.accept(id));
    }

    @PostMapping("/me/interviews/{id}/decline")
    public Result<Map<String, Object>> decline(@PathVariable Long id, @RequestBody(required = false) DeclineRequest req) {
        return Result.ok(interviewService.decline(id, req));
    }

    @PostMapping("/me/interviews/{id}/reschedule")
    public Result<Map<String, Object>> reschedule(@PathVariable Long id, @RequestBody(required = false) RescheduleRequest req) {
        return Result.ok(interviewService.reschedule(id, req));
    }
}
