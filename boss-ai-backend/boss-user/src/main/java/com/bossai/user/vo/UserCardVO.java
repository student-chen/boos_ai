package com.bossai.user.vo;

import lombok.Data;

@Data
public class UserCardVO {
    private Long id;
    private String nickname;
    private String avatar;
    private Integer gender;
    private Integer age;
    private String workYearsCode;
    private String highestDegreeCode;
    private Integer jobStatus;
    private Boolean active;
    private String activeText;
}
