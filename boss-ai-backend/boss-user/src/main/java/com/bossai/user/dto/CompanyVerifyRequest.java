package com.bossai.user.dto;

import lombok.Data;

@Data
public class CompanyVerifyRequest {
    private String businessLicenseNo;
    private String businessLicenseUrl;
    private String legalPerson;
    private String registeredCapital;
    private String foundedDate;
}
