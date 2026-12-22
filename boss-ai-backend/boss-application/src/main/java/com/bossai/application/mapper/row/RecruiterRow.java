package com.bossai.application.mapper.row;

import lombok.Data;

@Data
public class RecruiterRow {
    private Long id;
    private Long userId;
    private Long companyId;
    private String realName;
    private String positionTitle;
    private String nickname;
    private String avatar;
}
