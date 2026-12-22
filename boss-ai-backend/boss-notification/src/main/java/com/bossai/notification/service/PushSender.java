package com.bossai.notification.service;

import java.util.Map;

public interface PushSender {

    String provider();

    /** 通道降级开关，false 时业务侧跳过 Push 投递（降级为站内信） */
    default boolean enabled() {
        return true;
    }

    /** 最近一次实际使用的通道名（主备切换后可能不同于 provider()） */
    default String lastProvider() {
        return provider();
    }

    /** 单设备推送，返回供应商消息ID；失败抛异常 */
    String send(Long userId, String cid, String title, String content, Map<String, Object> payload);
}
