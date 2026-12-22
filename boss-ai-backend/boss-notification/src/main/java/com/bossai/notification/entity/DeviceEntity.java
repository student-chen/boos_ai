package com.bossai.notification.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_notification.ntc_device")
public class DeviceEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Integer userRole;
    private String platform;
    private String pushChannel;
    private String cid;
    private String deviceId;
    private String appVersion;
    private OffsetDateTime activeAt;
    private OffsetDateTime createdAt;
}
