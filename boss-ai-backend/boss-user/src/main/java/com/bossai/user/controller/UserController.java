package com.bossai.user.controller;

import com.bossai.common.result.Result;
import com.bossai.user.dto.RealNameRequest;
import com.bossai.user.dto.RecruiterProfileRequest;
import com.bossai.user.dto.UpdateMeRequest;
import com.bossai.user.dto.UpdateProfileRequest;
import com.bossai.user.dto.UpdateSettingRequest;
import com.bossai.user.dto.UserFeedbackRequest;
import com.bossai.user.dto.UserReportRequest;
import com.bossai.user.service.FeedbackService;
import com.bossai.user.service.ReportService;
import com.bossai.user.service.UserService;
import com.bossai.user.vo.MeVO;
import com.bossai.user.vo.ProfileVO;
import com.bossai.user.vo.SettingVO;
import com.bossai.user.vo.UserCardVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.Map;

@RestController
@RequestMapping("/api/user/v1")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final FeedbackService feedbackService;
    private final ReportService reportService;

    @GetMapping("/me")
    public Result<MeVO> me() {
        return Result.ok(userService.me());
    }

    @PutMapping("/me")
    public Result<MeVO> updateMe(@Valid @RequestBody UpdateMeRequest req) {
        return Result.ok(userService.updateMe(req));
    }

    @GetMapping("/me/profile")
    public Result<ProfileVO> getProfile() {
        return Result.ok(userService.getProfile());
    }

    @PutMapping("/me/profile")
    public Result<ProfileVO> updateProfile(@Valid @RequestBody UpdateProfileRequest req) {
        return Result.ok(userService.updateProfile(req));
    }

    @GetMapping("/me/setting")
    public Result<SettingVO> getSetting() {
        return Result.ok(userService.getSetting());
    }

    @PutMapping("/me/setting")
    public Result<SettingVO> updateSetting(@Valid @RequestBody UpdateSettingRequest req) {
        return Result.ok(userService.updateSetting(req));
    }

    @GetMapping("/users/{userId}/card")
    public Result<UserCardVO> userCard(@PathVariable("userId") Long userId) {
        return Result.ok(userService.userCard(userId));
    }

    @PostMapping("/me/realname")
    public Result<MeVO> realName(@Valid @RequestBody RealNameRequest req) {
        return Result.ok(userService.submitRealName(req));
    }

    @PostMapping("/me/cancel")
    public Result<MeVO> applyCancel() {
        return Result.ok(userService.applyCancel());
    }

    @PostMapping("/me/cancel/revoke")
    public Result<MeVO> revokeCancel() {
        return Result.ok(userService.revokeCancel());
    }

    @GetMapping("/me/feedback")
    public Result<Map<String, Object>> myFeedback(@RequestParam(required = false) Integer pageNum,
                                                  @RequestParam(required = false) Integer pageSize) {
        return Result.ok(feedbackService.myFeedback(pageNum, pageSize));
    }

    @PostMapping("/me/feedback")
    public Result<Map<String, Object>> submitFeedback(@Valid @RequestBody UserFeedbackRequest req) {
        return Result.ok(feedbackService.submit(req));
    }

    @PutMapping("/recruiter/me")
    public Result<MeVO> updateRecruiterProfile(@RequestBody(required = false) RecruiterProfileRequest req) {
        return Result.ok(userService.updateRecruiterProfile(req));
    }

    @PostMapping("/reports")
    public Result<Map<String, Object>> submitReport(@Valid @RequestBody UserReportRequest req) {
        return Result.ok(reportService.submit(req));
    }
}
