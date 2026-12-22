package com.bossai.notification.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class SendNotificationRequest {
    private String templateCode;
    private Long userId;
    private Integer userRole;
    private Map<String, Object> variables;
    private List<Integer> channels;
    private String bizType;
    private String bizId;
    private Map<String, Object> extra;
    private Integer type;
}
