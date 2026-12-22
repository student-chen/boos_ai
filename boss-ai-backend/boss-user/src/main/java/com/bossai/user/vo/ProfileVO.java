package com.bossai.user.vo;

import lombok.Data;

@Data
public class ProfileVO {
    private String currentCityCode;
    private String workYearsCode;
    private String highestDegreeCode;
    private Integer jobStatus;
    private String selfIntro;
    private String advantage;
}
