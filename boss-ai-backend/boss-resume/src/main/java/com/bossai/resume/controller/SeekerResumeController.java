package com.bossai.resume.controller;

import com.bossai.common.result.Result;
import com.bossai.resume.dto.AttachmentRequest;
import com.bossai.resume.dto.EducationRequest;
import com.bossai.resume.dto.IntentionRequest;
import com.bossai.resume.dto.ProjectRequest;
import com.bossai.resume.dto.SkillsRequest;
import com.bossai.resume.dto.TitleRequest;
import com.bossai.resume.dto.VisibilityRequest;
import com.bossai.resume.dto.WorkRequest;
import com.bossai.resume.service.ResumeService;
import com.bossai.resume.vo.ResumeAggVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/resume/v1/me/resume")
@RequiredArgsConstructor
public class SeekerResumeController {

    private final ResumeService resumeService;

    @GetMapping
    public Result<ResumeAggVO> getMyResume() {
        return Result.ok(resumeService.getMyResume());
    }

    @PutMapping("/title")
    public Result<ResumeAggVO> updateTitle(@RequestBody TitleRequest req) {
        return Result.ok(resumeService.updateTitle(req));
    }

    @PutMapping("/visibility")
    public Result<Map<String, Object>> updateVisibility(@RequestBody VisibilityRequest req) {
        return Result.ok(resumeService.updateVisibility(req));
    }

    @PostMapping("/intentions")
    public Result<ResumeAggVO> addIntention(@RequestBody IntentionRequest req) {
        return Result.ok(resumeService.addIntention(req));
    }

    @PutMapping("/intentions/{id}")
    public Result<ResumeAggVO> updateIntention(@PathVariable Long id, @RequestBody IntentionRequest req) {
        return Result.ok(resumeService.updateIntention(id, req));
    }

    @DeleteMapping("/intentions/{id}")
    public Result<ResumeAggVO> deleteIntention(@PathVariable Long id) {
        return Result.ok(resumeService.deleteIntention(id));
    }

    @PostMapping("/educations")
    public Result<ResumeAggVO> addEducation(@RequestBody EducationRequest req) {
        return Result.ok(resumeService.addEducation(req));
    }

    @PutMapping("/educations/{id}")
    public Result<ResumeAggVO> updateEducation(@PathVariable Long id, @RequestBody EducationRequest req) {
        return Result.ok(resumeService.updateEducation(id, req));
    }

    @DeleteMapping("/educations/{id}")
    public Result<ResumeAggVO> deleteEducation(@PathVariable Long id) {
        return Result.ok(resumeService.deleteEducation(id));
    }

    @PostMapping("/works")
    public Result<ResumeAggVO> addWork(@RequestBody WorkRequest req) {
        return Result.ok(resumeService.addWork(req));
    }

    @PutMapping("/works/{id}")
    public Result<ResumeAggVO> updateWork(@PathVariable Long id, @RequestBody WorkRequest req) {
        return Result.ok(resumeService.updateWork(id, req));
    }

    @DeleteMapping("/works/{id}")
    public Result<ResumeAggVO> deleteWork(@PathVariable Long id) {
        return Result.ok(resumeService.deleteWork(id));
    }

    @PostMapping("/projects")
    public Result<ResumeAggVO> addProject(@RequestBody ProjectRequest req) {
        return Result.ok(resumeService.addProject(req));
    }

    @PutMapping("/projects/{id}")
    public Result<ResumeAggVO> updateProject(@PathVariable Long id, @RequestBody ProjectRequest req) {
        return Result.ok(resumeService.updateProject(id, req));
    }

    @DeleteMapping("/projects/{id}")
    public Result<ResumeAggVO> deleteProject(@PathVariable Long id) {
        return Result.ok(resumeService.deleteProject(id));
    }

    @PutMapping("/skills")
    public Result<ResumeAggVO> saveSkills(@RequestBody SkillsRequest req) {
        return Result.ok(resumeService.saveSkills(req));
    }

    @PostMapping("/refresh")
    public Result<Map<String, Object>> refresh() {
        return Result.ok(resumeService.refresh());
    }

    @PostMapping("/top")
    public Result<Map<String, Object>> top() {
        return Result.ok(resumeService.top());
    }

    @PostMapping("/attachments")
    public Result<Map<String, Object>> addAttachment(@RequestBody AttachmentRequest req) {
        return Result.ok(resumeService.addAttachment(req));
    }

    @PutMapping("/attachments/{id}/default")
    public Result<Void> setDefaultAttachment(@PathVariable Long id) {
        resumeService.setDefaultAttachment(id);
        return Result.ok();
    }

    @DeleteMapping("/attachments/{id}")
    public Result<Void> deleteAttachment(@PathVariable Long id) {
        resumeService.deleteAttachment(id);
        return Result.ok();
    }

    @PostMapping("/attachments/{id}/reparse")
    public Result<Map<String, Object>> reparseAttachment(@PathVariable Long id) {
        return Result.ok(resumeService.reparseAttachment(id));
    }

    @GetMapping("/views")
    public Result<Map<String, Object>> views(@RequestParam(required = false) Integer pageNum,
                                             @RequestParam(required = false) Integer pageSize) {
        return Result.ok(resumeService.pageViews(pageNum, pageSize));
    }
}
