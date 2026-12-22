package com.bossai.search.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class SearchQuery {
    private String keyword;
    private String cityCode;
    private String districtCode;
    private Long categoryId;
    private Integer salaryMin;
    private Integer salaryMax;
    private String experienceCodes;
    private String degreeCodes;
    private Integer jobType;
    private String industryCodes;
    private String scaleCodes;
    private String stageCodes;
    private String benefits;
    private String pubTime;
    private String sort;
    private BigDecimal lng;
    private BigDecimal lat;
    private Double radiusKm;
    private Integer pageNum = 1;
    private Integer pageSize = 10;
}
