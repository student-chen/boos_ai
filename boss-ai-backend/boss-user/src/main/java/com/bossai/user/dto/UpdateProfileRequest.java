package com.bossai.user.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Size;

@Data
public class UpdateProfileRequest {
    @Size(max = 12, message = "城市编码不合法")
    private String currentCityCode;
    @Size(max = 8, message = "工作经验编码不合法")
    private String workYearsCode;
    @Size(max = 8, message = "学历编码不合法")
    private String highestDegreeCode;
    @Min(value = 0, message = "求职状态不合法")
    @Max(value = 3, message = "求职状态不合法")
    private Integer jobStatus;
    @Size(max = 1000, message = "自我介绍最多1000字")
    private String selfIntro;
    @Size(max = 1000, message = "个人优势最多1000字")
    private String advantage;
}
