package com.bossai.im.dto;

import lombok.Data;

@Data
public class ConversationCreateRequest {
    private Long jobId;
    /** 招聘者发起沟通时必填：目标求职者 userId */
    private Long userId;
    private String greeting;
    private String clientMsgId;
    private Integer source;
}
