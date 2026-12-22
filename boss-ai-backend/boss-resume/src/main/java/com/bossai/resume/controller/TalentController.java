package com.bossai.resume.controller;

import com.bossai.common.result.Result;
import com.bossai.resume.dto.TalentQuery;
import com.bossai.resume.dto.ViewRequest;
import com.bossai.resume.service.TalentService;
import com.bossai.resume.vo.ResumeAggVO;
import com.bossai.resume.vo.TalentCardVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/resume/v1")
@RequiredArgsConstructor
public class TalentController {

    private final TalentService talentService;

    @GetMapping("/resumes/{userId}/micro")
    public Result<TalentCardVO> micro(@PathVariable Long userId) {
        return Result.ok(talentService.micro(userId));
    }

    @PostMapping("/resumes/{userId}/view")
    public Result<ResumeAggVO> view(@PathVariable Long userId, @RequestBody(required = false) ViewRequest req) {
        return Result.ok(talentService.view(userId, req));
    }

    @PostMapping("/resumes/{userId}/attachments/{attachmentId}/access")
    public Result<Map<String, Object>> attachmentAccess(@PathVariable Long userId, @PathVariable Long attachmentId) {
        return Result.ok(talentService.attachmentAccess(userId, attachmentId));
    }

    @PostMapping("/resumes/attachments/{attachmentId}/download")
    public Result<Map<String, Object>> download(@PathVariable Long attachmentId) {
        return Result.ok(talentService.downloadAttachment(attachmentId));
    }

    @GetMapping("/talent/search")
    public Result<Map<String, Object>> search(TalentQuery query) {
        return Result.ok(talentService.search(query));
    }

    @GetMapping("/talent/recommend")
    public Result<Map<String, Object>> recommend(@RequestParam(required = false) Long jobId,
                                                @RequestParam(required = false) Integer pageNum,
                                                @RequestParam(required = false) Integer pageSize) {
        return Result.ok(talentService.recommend(jobId, pageNum, pageSize));
    }

    @GetMapping("/me/talent/views-quota")
    public Result<Map<String, Object>> viewsQuota() {
        return Result.ok(talentService.viewsQuota());
    }
}
