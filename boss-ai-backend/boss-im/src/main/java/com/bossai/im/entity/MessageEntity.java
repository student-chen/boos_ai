package com.bossai.im.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_im.im_message")
public class MessageEntity {
    @TableId(type = IdType.INPUT)
    private Long id;
    private Long convId;
    private Long seq;
    private Long senderId;
    private Integer senderRole;
    private Integer msgType;
    private String content;
    private String clientMsgId;
    private Integer status;
    private OffsetDateTime createdAt;
}
