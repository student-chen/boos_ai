package com.bossai.im.mapper.row;

import lombok.Data;

@Data
public class CompanyRow {
    private Long id;
    private String name;
    private String shortName;
    private String logo;
    private Integer verifyStatus;
    private String cityCode;
}
