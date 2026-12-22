package com.bossai.notification.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_notification.ntc_send_record")
public class SendRecordEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String templateCode;
    private Integer channel;
    private Long userId;
    private String target;
    private String title;
    private String content;
    private Integer status;
    private String providerMsgId;
    private String errorMsg;
    private String bizType;
    private String bizId;
    private Integer retryCount;
    private OffsetDateTime createdAt;
    private OffsetDateTime sentAt;
}
