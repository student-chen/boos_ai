package com.bossai.auth.service;

import com.bossai.common.security.CryptoService;
import com.bossai.common.security.InternalAuthSigner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import javax.annotation.PostConstruct;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationSmsClient {

    private final InternalAuthSigner internalAuthSigner;

    @Value("${boss.auth.notification-url:http://127.0.0.1:8088}")
    private String baseUrl;

    @Value("${boss.auth.sms-via-notification:true}")
    private boolean enabled;

    private RestTemplate restTemplate;

    @PostConstruct
    public void init() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(factory);
    }

    /** 通过通知服务发送验证码短信（模板 SMS_LOGIN_CODE）；返回 true 表示已提交发送 */
    public boolean sendCode(String phone, String scene, String code) {
        if (!enabled) {
            return false;
        }
        try {
            Map<String, Object> vars = new LinkedHashMap<>();
            vars.put("code", code);
            vars.put("scene", scene);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("phone", phone);
            body.put("templateCode", "SMS_LOGIN_CODE");
            body.put("variables", vars);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            String url = baseUrl + "/internal/v1/sms/send";
            internalAuthSigner.sign(headers, "POST", url);
            ResponseEntity<Map> resp = restTemplate.postForEntity(url,
                    new HttpEntity<>(body, headers), Map.class);
            Map<?, ?> rb = resp.getBody();
            Object codeObj = rb == null ? null : rb.get("code");
            int respCode = codeObj instanceof Number ? ((Number) codeObj).intValue() : -1;
            if (respCode != 0 && respCode != 200) {
                log.warn("notification sms rejected, scene={}, phone={}, resp={}",
                        scene, CryptoService.maskPhone(phone), rb);
                return false;
            }
            return true;
        } catch (Exception e) {
            log.warn("notification sms failed, scene={}, phone={}, err={}",
                    scene, CryptoService.maskPhone(phone), e.getMessage());
            return false;
        }
    }
}
