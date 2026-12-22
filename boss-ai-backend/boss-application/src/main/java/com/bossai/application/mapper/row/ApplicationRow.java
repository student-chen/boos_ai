package com.bossai.application.mapper.row;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class ApplicationRow {
    private Long id;
    private String applicationNo;
    private Long jobId;
    private String jobTitle;
    private String jobCityCode;
    private Long companyId;
    private Long recruiterId;
    private Long userId;
    private Long resumeId;
    private Integer source;
    private Integer status;
    private String greeting;
    private OffsetDateTime appliedAt;
    private OffsetDateTime viewedAt;
    private OffsetDateTime statusUpdatedAt;
    private OffsetDateTime updatedAt;
    private String nickname;
    private String avatar;
    private Integer gender;
    private Integer birthYear;
    private String workYearsCode;
    private String highestDegreeCode;
    private String currentCityCode;
    private String selfIntro;
    private OffsetDateTime lastChatAt;
}
