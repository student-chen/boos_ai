package com.bossai.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_user.u_user_setting")
public class UserSettingEntity {
    @TableId(value = "user_id", type = IdType.INPUT)
    private Long userId;
    private Integer hideOnline;
    private Integer resumeVisibility;
    private Integer notifyIm;
    private Integer notifyPush;
    private Integer notifySms;
    private Integer notifyMarketing;
    private String blockedCompanyIds;
    private OffsetDateTime updatedAt;
}
