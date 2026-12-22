package com.bossai.auth.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class UserInfoVO {
    private Long id;
    private String userNo;
    private String phone;
    private String nickname;
    private String avatar;
    private Integer gender;
    private Integer realNameStatus;
    private List<String> roles = new ArrayList<>();
    private Boolean hasRecruiterIdentity;
}
