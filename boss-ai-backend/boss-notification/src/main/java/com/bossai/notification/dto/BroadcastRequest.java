package com.bossai.notification.dto;

import lombok.Data;

import java.util.List;

@Data
public class BroadcastRequest {
    private String title;
    private String content;
    private String templateCode;
    private java.util.Map<String, Object> variables;
    private Audience audience;
    private String scheduleAt;
    private List<Integer> channels;

    @Data
    public static class Audience {
        private String type;
        private List<Long> ids;
        private String tag;
        private Integer role;
    }
}
