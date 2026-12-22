package com.bossai.notification.dto;

import lombok.Data;

import java.util.Map;

@Data
public class SmsSendRequest {
    private String phone;
    private String templateCode;
    private Map<String, Object> variables;
}
