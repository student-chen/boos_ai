package com.bossai.payment.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

/** 支付模块定时任务：待支付订单超时关单、会员每日赠送直豆 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentTasks {

    private final OrderService orderService;
    private final AssetService assetService;

    @Scheduled(fixedDelay = 60000, initialDelay = 30000)
    public void closeExpiredOrders() {
        try {
            int n = orderService.closeExpiredOrders();
            if (n > 0) {
                log.info("[PAY] closed {} expired unpaid orders", n);
            }
        } catch (Exception e) {
            log.warn("[PAY] close expired orders failed: {}", e.getMessage());
        }
    }

    @Scheduled(cron = "0 5 0 * * ?")
    public void dailyCoinGrant() {
        try {
            Map<String, Object> r = assetService.dailyCoinGrant(null);
            log.info("[PAY] daily coin grant done: date={}, granted={}", r.get("date"), r.get("granted"));
        } catch (Exception e) {
            log.warn("[PAY] daily coin grant failed: {}", e.getMessage());
        }
    }
}
