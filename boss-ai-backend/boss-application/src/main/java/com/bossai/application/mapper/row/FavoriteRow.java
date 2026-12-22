package com.bossai.application.mapper.row;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class FavoriteRow {
    private Long id;
    private Long companyId;
    private Long recruiterId;
    private Long userId;
    private Long jobId;
    private String jobTitle;
    private String note;
    private String tags;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    private String nickname;
    private String avatar;
    private Integer gender;
    private Integer birthYear;
    private String workYearsCode;
    private String highestDegreeCode;
}
