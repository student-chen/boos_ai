package com.bossai.im.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_im.im_contact_exchange")
public class ContactExchangeEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long convId;
    private Long requesterId;
    private Integer requesterRole;
    private String phoneCipher;
    private String wechatCipher;
    private Integer status;
    private String remark;
    private OffsetDateTime createdAt;
    private OffsetDateTime respondedAt;
    private OffsetDateTime expireAt;
}
