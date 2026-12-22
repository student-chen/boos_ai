package com.bossai.job.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.OffsetDateTime;
import java.util.List;

@Data
public class JobListItemVO {
    private Long id;
    private String jobNo;
    private String title;
    private Long categoryId;
    private String categoryName;
    private Long companyId;
    private String companyName;
    private String companyShortName;
    private String companyLogo;
    private String industryCode;
    private String scaleCode;
    private String stageCode;
    private Integer companyVerifyStatus;
    private Integer salaryMin;
    private Integer salaryMax;
    private Integer salaryMonths;
    private String cityCode;
    private String districtCode;
    private String businessArea;
    private String experienceCode;
    private String degreeCode;
    private Integer jobType;
    private Integer headcount;
    private Integer status;
    @JsonIgnore
    private String benefitsRaw;
    private List<String> benefits;
    private Integer viewCount;
    private Integer chatCount;
    private Integer applyCount;
    private Integer favoriteCount;
    private OffsetDateTime refreshAt;
    private OffsetDateTime expireAt;
    private OffsetDateTime topUntil;
    private OffsetDateTime urgentUntil;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    private OffsetDateTime actionAt;
    private Boolean favorite;
    private Boolean expired;
    private Long recruiterId;
}
