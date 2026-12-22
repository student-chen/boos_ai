package com.bossai.job.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class JobSaveRequest {
    private String title;
    private Long categoryId;
    private Integer salaryMin;
    private Integer salaryMax;
    private Integer salaryMonths;
    private String cityCode;
    private String districtCode;
    private String businessArea;
    private String address;
    private BigDecimal lng;
    private BigDecimal lat;
    private String experienceCode;
    private String degreeCode;
    private Integer jobType;
    private Integer headcount;
    private String description;
    private List<String> benefits;
    private Boolean submit;
}
