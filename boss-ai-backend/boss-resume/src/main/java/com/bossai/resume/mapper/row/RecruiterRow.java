package com.bossai.resume.mapper.row;

import lombok.Data;

@Data
public class RecruiterRow {
    private Long id;
    private Long userId;
    private Long companyId;
    private String realName;
    private String positionTitle;
    private String workEmail;
    private Integer verifyStatus;
    private Integer status;
}
