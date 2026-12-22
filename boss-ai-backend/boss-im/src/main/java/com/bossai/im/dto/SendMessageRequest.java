package com.bossai.im.dto;

import lombok.Data;

import java.util.Map;

@Data
public class SendMessageRequest {
    private String clientMsgId;
    private Integer msgType;
    private Map<String, Object> content;
}
