package com.bossai.resume.mapper.row;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class CandidateRow {
    private Long resumeId;
    private Long userId;
    private String resumeTitle;
    private Integer isOpen;
    private OffsetDateTime topUntil;
    private OffsetDateTime refreshedAt;
    private OffsetDateTime resumeUpdatedAt;
    private String nickname;
    private Integer gender;
    private Integer birthYear;
    private String avatar;
    private OffsetDateTime lastActiveAt;
    private String realNameCipher;
    private String workYearsCode;
    private String highestDegreeCode;
    private String currentCityCode;
    private Integer jobStatus;
    private String selfIntro;
    private String advantage;
}
