package com.bossai.notification.service;

import com.bossai.common.security.CryptoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 短信通道 Mock 实现：仅写日志并返回模拟消息ID，真实短信供应商适配器待接入。
 */
@Slf4j
@Component
public class MockSmsSender implements SmsSender {

    @Override
    public String provider() {
        return "mock";
    }

    @Override
    public String send(String phone, String content, String thirdTplId, Map<String, Object> params) {
        log.info("[NTC-SMS-MOCK] phone={} content={}", CryptoService.maskPhone(phone), content);
        return "MOCKSMS-" + Long.toString(System.currentTimeMillis(), 36)
                + "-" + ThreadLocalRandom.current().nextInt(1000, 10000);
    }
}
