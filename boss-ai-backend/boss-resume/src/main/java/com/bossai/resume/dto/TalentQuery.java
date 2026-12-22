package com.bossai.resume.dto;

import lombok.Data;

@Data
public class TalentQuery {
    private String keyword;
    private String cityCode;
    private String experienceCodes;
    private String degreeCodes;
    private Integer salaryMin;
    private Integer salaryMax;
    private Integer jobStatus;
    private Integer activeDays;
    private Integer gender;
    private Boolean hasAttachment;
    private Boolean hasWork;
    private String schoolKeyword;
    private String companyKeyword;
    private String majorKeyword;
    private String benefits;
    private Long categoryId;
    private Long jobId;
    private Integer pageNum;
    private Integer pageSize;
}
