package com.bossai.search.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@Data
public class SearchJobVO {
    private Long jobId;
    private String title;
    private Long categoryId;
    private String categoryName;
    private String salaryText;
    private Integer salaryMin;
    private Integer salaryMax;
    private Integer salaryMonths;
    private String cityCode;
    private String cityName;
    private String districtCode;
    private String districtName;
    private String businessArea;
    private String experienceCode;
    private String experienceText;
    private String degreeCode;
    private String degreeText;
    private Integer jobType;
    @JsonIgnore
    private String benefitsRaw;
    private List<String> benefits;
    private CompanyVO company;
    private RecruiterVO recruiter;
    private List<String> tags;
    private String refreshAt;
    private Double distanceKm;
    private HighlightVO highlight;

    @JsonIgnore
    private Long companyId;
    @JsonIgnore
    private String companyName;
    @JsonIgnore
    private String companyShortName;
    @JsonIgnore
    private String companyLogo;
    @JsonIgnore
    private String industryCode;
    @JsonIgnore
    private String scaleCode;
    @JsonIgnore
    private String stageCode;
    @JsonIgnore
    private String recruiterName;
    @JsonIgnore
    private String recruiterTitle;
    @JsonIgnore
    private String recruiterAvatar;
    @JsonIgnore
    private OffsetDateTime recruiterLastActive;
    @JsonIgnore
    private OffsetDateTime topUntil;
    @JsonIgnore
    private OffsetDateTime urgentUntil;
    @JsonIgnore
    private OffsetDateTime refreshAtTime;

    @Data
    public static class CompanyVO {
        private Long companyId;
        private String name;
        private String shortName;
        private String logo;
        private String industryText;
        private String scaleText;
        private String stageText;
    }

    @Data
    public static class RecruiterVO {
        private String name;
        private String title;
        private String avatar;
        private Boolean online;
        private String activeText;
    }

    @Data
    public static class HighlightVO {
        private String title;
    }
}
