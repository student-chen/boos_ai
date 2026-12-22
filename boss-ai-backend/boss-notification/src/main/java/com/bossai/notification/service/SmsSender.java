package com.bossai.notification.service;

import java.util.Map;

public interface SmsSender {

    String provider();

    /** 通道降级开关，false 时业务侧跳过或拒绝短信投递 */
    default boolean enabled() {
        return true;
    }

    /** 最近一次实际使用的通道名（主备切换后可能不同于 provider()） */
    default String lastProvider() {
        return provider();
    }

    /** 发送短信，返回供应商消息ID；失败抛异常 */
    String send(String phone, String content, String thirdTplId, Map<String, Object> params);
}
