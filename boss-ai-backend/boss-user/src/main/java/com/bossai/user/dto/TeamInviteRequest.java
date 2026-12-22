package com.bossai.user.dto;

import lombok.Data;

@Data
public class TeamInviteRequest {
    private String phone;
    private Integer memberRole;
    private String realName;
    private String positionTitle;
}
