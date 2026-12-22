package com.bossai.user.dto;

import lombok.Data;

import java.util.List;

@Data
public class CompanyProfileRequest {
    private String name;
    private String shortName;
    private String logo;
    private String industryCode;
    private String scaleCode;
    private String stageCode;
    private String cityCode;
    private String districtCode;
    private String address;
    private String intro;
    private String website;
    private List<String> benefits;
    private List<String> photoUrls;
}
