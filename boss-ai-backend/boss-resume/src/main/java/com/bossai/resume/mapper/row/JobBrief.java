package com.bossai.resume.mapper.row;

import lombok.Data;

@Data
public class JobBrief {
    private Long id;
    private String title;
    private Long categoryId;
    private String cityCode;
    private String experienceCode;
    private String degreeCode;
    private Integer salaryMin;
    private Integer salaryMax;
}
