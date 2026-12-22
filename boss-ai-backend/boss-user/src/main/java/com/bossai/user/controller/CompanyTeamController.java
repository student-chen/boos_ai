package com.bossai.user.controller;

import com.bossai.common.result.Result;
import com.bossai.user.dto.CompanyProfileRequest;
import com.bossai.user.dto.CompanyVerifyRequest;
import com.bossai.user.dto.TeamInviteRequest;
import com.bossai.user.dto.TeamRoleRequest;
import com.bossai.user.dto.TeamTransferRequest;
import com.bossai.user.service.CompanyProfileService;
import com.bossai.user.service.CompanyTeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/user/v1/companies/mine")
@RequiredArgsConstructor
public class CompanyTeamController {

    private final CompanyTeamService companyTeamService;
    private final CompanyProfileService companyProfileService;

    @GetMapping
    public Result<Map<String, Object>> mine() {
        return Result.ok(companyTeamService.mine());
    }

    @GetMapping("/profile")
    public Result<Map<String, Object>> profile() {
        return Result.ok(companyProfileService.getProfile());
    }

    @PutMapping("/profile")
    public Result<Map<String, Object>> saveProfile(@RequestBody(required = false) CompanyProfileRequest req) {
        return Result.ok(companyProfileService.saveProfile(req));
    }

    @PostMapping("/verify")
    public Result<Map<String, Object>> submitVerify(@RequestBody(required = false) CompanyVerifyRequest req) {
        return Result.ok(companyProfileService.submitVerify(req));
    }

    @GetMapping("/team")
    public Result<Map<String, Object>> team() {
        return Result.ok(companyTeamService.team());
    }

    @PostMapping("/members/invite")
    public Result<Map<String, Object>> invite(@RequestBody TeamInviteRequest req) {
        return Result.ok(companyTeamService.invite(req));
    }

    @PutMapping("/members/{memberId}")
    public Result<Map<String, Object>> updateRole(@PathVariable("memberId") Long memberId, @RequestBody TeamRoleRequest req) {
        return Result.ok(companyTeamService.updateRole(memberId, req));
    }

    @DeleteMapping("/members/{memberId}")
    public Result<Map<String, Object>> remove(@PathVariable("memberId") Long memberId) {
        return Result.ok(companyTeamService.remove(memberId));
    }

    @PostMapping("/transfer-admin")
    public Result<Map<String, Object>> transferAdmin(@RequestBody TeamTransferRequest req) {
        return Result.ok(companyTeamService.transferAdmin(req));
    }
}
