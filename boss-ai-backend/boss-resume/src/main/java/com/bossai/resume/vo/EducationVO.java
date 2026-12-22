package com.bossai.resume.vo;

import lombok.Data;

@Data
public class EducationVO {
    private Long id;
    private String school;
    private String major;
    private String degreeCode;
    private String degreeText;
    private String startYm;
    private String endYm;
    private String description;
}
