package com.bossai.resume.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.util.List;

@Data
public class TalentCardVO {
    private Long userId;
    private Long resumeId;
    private String maskedName;
    private String nickname;
    private String avatar;
    private Integer gender;
    private Integer age;
    private String workYearsCode;
    private String workYearsText;
    private String highestDegreeCode;
    private String degreeText;
    private Integer jobStatus;
    private String jobStatusText;
    private String currentCityCode;
    private String cityName;
    private String activeText;
    private String refreshedAt;
    private Boolean top;
    private IntentionVO expected;
    private List<String> skills;
    private Boolean hasAttachment;
    private String selfIntro;
    private String advantage;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer matchScore;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<String> matchReason;
}
