package com.bossai.notification.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Push 通道 Mock 实现：仅写日志并返回模拟消息ID，由 PushSenderRouter 按配置选用。
 */
@Slf4j
@Component
public class MockPushSender implements PushSender {

    @Override
    public String provider() {
        return "mock";
    }

    @Override
    public String send(Long userId, String cid, String title, String content, Map<String, Object> payload) {
        log.debug("[NTC-PUSH-MOCK] userId={} cid={} title={} content={}", userId, cid, title, content);
        return "MOCKPUSH-" + Long.toString(System.currentTimeMillis(), 36)
                + "-" + ThreadLocalRandom.current().nextInt(1000, 10000);
    }
}
