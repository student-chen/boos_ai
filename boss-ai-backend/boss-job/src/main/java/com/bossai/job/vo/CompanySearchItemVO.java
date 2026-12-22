package com.bossai.job.vo;

import lombok.Data;

@Data
public class CompanySearchItemVO {
    private Long id;
    private String name;
    private String shortName;
    private String logo;
    private String industryCode;
    private String scaleCode;
    private String cityCode;
    private Integer verifyStatus;
}
