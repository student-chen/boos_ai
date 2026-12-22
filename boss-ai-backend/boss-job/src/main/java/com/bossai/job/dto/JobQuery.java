package com.bossai.job.dto;

import lombok.Data;

@Data
public class JobQuery {
    private String keyword;
    private Long companyId;
    private String cityCode;
    private Long categoryId;
    private Integer salaryMin;
    private Integer salaryMax;
    private String experienceCode;
    private String degreeCode;
    private Integer jobType;
    private String sort;
    private Integer pageNum = 1;
    private Integer pageSize = 10;
}
