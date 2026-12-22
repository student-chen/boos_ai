package com.bossai.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_user.u_user_profile")
public class UserProfileEntity {
    @TableId(value = "user_id", type = IdType.INPUT)
    private Long userId;
    private String currentCityCode;
    private String workYearsCode;
    private String highestDegreeCode;
    private Integer jobStatus;
    private OffsetDateTime jobStatusUpdatedAt;
    private String selfIntro;
    private String advantage;
    private OffsetDateTime updatedAt;
}
