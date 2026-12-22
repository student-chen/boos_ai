package com.bossai.im.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_im.im_conversation")
public class ConversationEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String convKey;
    private Long jobId;
    private Long companyId;
    private Long recruiterId;
    private Long userId;
    private Integer source;
    private Long lastMsgId;
    private Integer lastMsgType;
    private String lastMsgPreview;
    private OffsetDateTime lastMsgAt;
    private Long userLastReadSeq;
    private Long recruiterLastReadSeq;
    private Integer userUnread;
    private Integer recruiterUnread;
    private Integer contactStatus;
    private Integer status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
