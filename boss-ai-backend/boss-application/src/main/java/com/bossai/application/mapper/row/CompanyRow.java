package com.bossai.application.mapper.row;

import lombok.Data;

@Data
public class CompanyRow {
    private Long id;
    private String name;
    private String shortName;
    private String logo;
    private String industryCode;
    private String scaleCode;
    private String stageCode;
    private String cityCode;
    private String address;
    private Integer verifyStatus;
}
