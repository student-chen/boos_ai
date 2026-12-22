package com.bossai.payment.service;

import com.bossai.payment.mapper.LookupMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/** 读取 boss_ops.sys_config 运行参数（每次直查，便于后台修改即时生效） */
@Service
@RequiredArgsConstructor
public class ConfigService {

    private final LookupMapper lookupMapper;

    public String str(String key, String fallback) {
        try {
            String v = lookupMapper.selectConfig(key);
            return StringUtils.hasText(v) ? v.trim() : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    public int intVal(String key, int fallback) {
        try {
            return Integer.parseInt(str(key, null));
        } catch (Exception e) {
            return fallback;
        }
    }

    public boolean boolVal(String key, boolean fallback) {
        String v = str(key, null);
        if (v == null) {
            return fallback;
        }
        return "true".equalsIgnoreCase(v) || "1".equals(v);
    }
}
