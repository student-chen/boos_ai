package com.bossai.user.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class MeVO {
    private Long id;
    private String userNo;
    private String phone;
    private String nickname;
    private String avatar;
    private Integer gender;
    private Integer birthYear;
    private Integer realNameStatus;
    private String cancelApplyAt;
    private String cancelEffectiveAt;
    private List<String> roles = new ArrayList<>();
    private ProfileVO profile;
    private SettingVO setting;
    private RecruiterVO recruiter;
    private CompanyBriefVO company;

    @Data
    public static class RecruiterVO {
        private Long id;
        private Long companyId;
        private String realName;
        private String positionTitle;
        private String workEmail;
        private Integer verifyStatus;
        private Integer status;
    }

    @Data
    public static class CompanyBriefVO {
        private Long id;
        private String name;
        private String shortName;
        private String logo;
        private Integer verifyStatus;
        private String verifyRemark;
    }
}
