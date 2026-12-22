package com.bossai.file.service;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 对象存储路由：boss.file.storage-provider 选择 local|http，默认 local。
 */
@Primary
@Component
public class StorageAdapterRouter implements StorageAdapter {

    private final FileStorage localAdapter;
    private final HttpStorageAdapter httpAdapter;

    @Value("${boss.file.storage-provider:local}")
    private String providerName;

    public StorageAdapterRouter(FileStorage localAdapter, HttpStorageAdapter httpAdapter) {
        this.localAdapter = localAdapter;
        this.httpAdapter = httpAdapter;
    }

    private String selectedName() {
        return StringUtils.hasText(providerName) ? providerName.trim().toLowerCase(Locale.ROOT) : "local";
    }

    private StorageAdapter active() {
        String name = selectedName();
        if ("local".equals(name)) {
            return localAdapter;
        }
        if ("http".equals(name)) {
            return httpAdapter;
        }
        throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "未知存储通道: " + name);
    }

    @Override
    public String provider() {
        return selectedName();
    }

    @Override
    public void checkKey(String objectKey) {
        active().checkKey(objectKey);
    }

    @Override
    public void put(String objectKey, byte[] data) {
        active().put(objectKey, data);
    }

    @Override
    public boolean exists(String objectKey) {
        return active().exists(objectKey);
    }

    @Override
    public long size(String objectKey) {
        return active().size(objectKey);
    }

    @Override
    public byte[] readHead(String objectKey, int max) {
        return active().readHead(objectKey, max);
    }

    @Override
    public Resource load(String objectKey) {
        return active().load(objectKey);
    }

    @Override
    public void delete(String objectKey) {
        active().delete(objectKey);
    }

    public Map<String, Object> status() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("provider", selectedName());
        List<Map<String, Object>> channels = new ArrayList<>();
        Map<String, Object> local = new LinkedHashMap<>();
        local.put("name", "local");
        local.put("configured", true);
        channels.add(local);
        Map<String, Object> http = new LinkedHashMap<>();
        http.put("name", "http");
        http.put("configured", httpAdapter.configured());
        channels.add(http);
        m.put("channels", channels);
        return m;
    }
}
