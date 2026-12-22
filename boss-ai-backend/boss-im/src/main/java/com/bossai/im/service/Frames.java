package com.bossai.im.service;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Frames {

    /** WS 帧专用序列化器：不套用 HTTP 的 Long->String 规则，保证 seq 等为数字 */
    public static final ObjectMapper WS_MAPPER = new ObjectMapper();

    private Frames() {
    }

    public static Map<String, Object> of(String cmd, Object data) {
        return of(cmd, data, null);
    }

    public static Map<String, Object> of(String cmd, Object data, String requestId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("cmd", cmd);
        if (requestId != null && !requestId.isEmpty()) {
            m.put("requestId", requestId);
        }
        m.put("data", data);
        return m;
    }

    public static String json(Object o) {
        try {
            return WS_MAPPER.writeValueAsString(o);
        } catch (Exception e) {
            throw new IllegalStateException("json serialize failed", e);
        }
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseMap(String json) {
        if (json == null || json.isEmpty()) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> m = WS_MAPPER.readValue(json, Map.class);
            return m == null ? new LinkedHashMap<>() : m;
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }
}
