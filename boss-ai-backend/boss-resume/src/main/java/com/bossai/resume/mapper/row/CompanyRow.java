package com.bossai.resume.mapper.row;

import lombok.Data;

@Data
public class CompanyRow {
    private Long id;
    private String name;
    private String shortName;
    private Integer verifyStatus;
    private Integer status;
}
