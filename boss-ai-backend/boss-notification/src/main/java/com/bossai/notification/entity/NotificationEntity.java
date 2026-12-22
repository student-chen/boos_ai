package com.bossai.notification.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_notification.ntc_notification")
public class NotificationEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Integer userRole;
    private Integer type;
    private String title;
    private String content;
    private String bizType;
    private String bizId;
    private String extra;
    private Integer isRead;
    private OffsetDateTime readAt;
    private OffsetDateTime createdAt;
}
