package com.bossai.resume.mapper.row;

import lombok.Data;

@Data
public class IntentionBrief {
    private Long resumeId;
    private String cityCode;
    private Long categoryId;
    private Integer salaryMin;
    private Integer salaryMax;
    private Integer jobType;
    private String cityName;
    private String categoryName;
}
