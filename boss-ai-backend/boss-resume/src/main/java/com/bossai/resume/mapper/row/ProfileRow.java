package com.bossai.resume.mapper.row;

import lombok.Data;

@Data
public class ProfileRow {
    private Long userId;
    private String currentCityCode;
    private String workYearsCode;
    private String highestDegreeCode;
    private Integer jobStatus;
    private String selfIntro;
    private String advantage;
}
