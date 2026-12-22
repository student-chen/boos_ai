package com.bossai.resume.vo;

import lombok.Data;

@Data
public class IntentionVO {
    private Long id;
    private String cityCode;
    private String cityName;
    private Long categoryId;
    private String categoryName;
    private Integer salaryMin;
    private Integer salaryMax;
    private String salaryText;
    private Integer jobType;
    private Integer isDefault;
}
