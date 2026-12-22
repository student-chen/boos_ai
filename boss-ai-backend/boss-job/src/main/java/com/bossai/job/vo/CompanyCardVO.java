package com.bossai.job.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class CompanyCardVO {
    private Long id;
    private String name;
    private String shortName;
    private String logo;
    private String industryCode;
    private String scaleCode;
    private String stageCode;
    private String cityCode;
    private String districtCode;
    private String address;
    private BigDecimal lng;
    private BigDecimal lat;
    private String intro;
    private Integer verifyStatus;
    @JsonIgnore
    private String benefitsRaw;
    private List<String> benefits;
    @JsonIgnore
    private String photoUrlsRaw;
    private List<String> photoUrls;
}
