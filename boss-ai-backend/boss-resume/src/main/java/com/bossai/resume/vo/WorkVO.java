package com.bossai.resume.vo;

import lombok.Data;

@Data
public class WorkVO {
    private Long id;
    private String companyName;
    private String positionTitle;
    private String department;
    private String startYm;
    private String endYm;
    private Integer isCurrent;
    private String description;
}
