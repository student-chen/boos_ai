package com.bossai.application.mapper.row;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class JobRow {
    private Long id;
    private Long companyId;
    private Long recruiterId;
    private String title;
    private Long categoryId;
    private Integer salaryMin;
    private Integer salaryMax;
    private Integer salaryMonths;
    private String cityCode;
    private String districtCode;
    private String businessArea;
    private String address;
    private String experienceCode;
    private String degreeCode;
    private Integer jobType;
    private Integer status;
    private OffsetDateTime expireAt;
    private OffsetDateTime onlineAt;
    private OffsetDateTime refreshAt;
}
