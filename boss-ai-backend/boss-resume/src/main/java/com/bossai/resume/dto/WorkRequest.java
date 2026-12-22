package com.bossai.resume.dto;

import lombok.Data;

@Data
public class WorkRequest {
    private String companyName;
    private String positionTitle;
    private String department;
    private String startYm;
    private String endYm;
    private Integer isCurrent;
    private String description;
}
