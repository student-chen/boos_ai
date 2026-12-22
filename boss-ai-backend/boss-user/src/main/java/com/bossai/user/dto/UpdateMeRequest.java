package com.bossai.user.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Size;

@Data
public class UpdateMeRequest {
    @Size(max = 64, message = "昵称最多64个字符")
    private String nickname;
    @Size(max = 500, message = "头像地址过长")
    private String avatar;
    @Min(value = 0, message = "性别参数不合法")
    @Max(value = 2, message = "性别参数不合法")
    private Integer gender;
    @Min(value = 1940, message = "出生年份不合法")
    @Max(value = 2015, message = "出生年份不合法")
    private Integer birthYear;
}
