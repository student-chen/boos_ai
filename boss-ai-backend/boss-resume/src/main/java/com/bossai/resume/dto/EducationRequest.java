package com.bossai.resume.dto;

import lombok.Data;

@Data
public class EducationRequest {
    private String school;
    private String major;
    private String degreeCode;
    private String startYm;
    private String endYm;
    private String description;
}
