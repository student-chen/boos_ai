package com.bossai.im.mapper.row;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class JobRow {
    private Long id;
    private Long companyId;
    private Long recruiterId;
    private String title;
    private Integer salaryMin;
    private Integer salaryMax;
    private Integer salaryMonths;
    private String cityCode;
    private Integer status;
    private OffsetDateTime expireAt;
}
