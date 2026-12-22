package com.bossai.notification.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bossai.common.cache.CacheStore;
import com.bossai.notification.entity.TemplateEntity;
import com.bossai.notification.mapper.TemplateMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 消息模板解析与缓存。模板 code 全局唯一，渠道由 code 前缀区分（IN_APP_ / PUSH_ / SMS_）。
 * 入参 templateCode 可传任意渠道的 code（如 SMS_APPLICATION_RESULT），按渠道剥离前缀后回查同渠道模板与别名。
 */
@Service
@RequiredArgsConstructor
public class TemplateService {

    private static final String CACHE_PREFIX = "ntc:tpl:";
    private static final Map<String, String> ALIASES = new HashMap<>();

    static {
        ALIASES.put("APPLICATION_STATUS:1", "IN_APP_APPLICATION_STATUS");
        ALIASES.put("APPLICATION_STATUS:2", "PUSH_APPLICATION_STATUS");
        ALIASES.put("APPLICATION_STATUS:3", "SMS_APPLICATION_RESULT");
        ALIASES.put("APPLICATION_RESULT:1", "IN_APP_APPLICATION_STATUS");
        ALIASES.put("APPLICATION_RESULT:2", "PUSH_APPLICATION_STATUS");
        ALIASES.put("APPLICATION_RESULT:3", "SMS_APPLICATION_RESULT");
        ALIASES.put("INTERVIEW_INVITE:3", "SMS_INTERVIEW_REMIND");
        ALIASES.put("INTERVIEW_REMIND:1", "IN_APP_INTERVIEW_REMIND");
        ALIASES.put("INTERVIEW_REMIND:2", "PUSH_INTERVIEW_REMIND");
        ALIASES.put("INTERVIEW_REMIND:3", "SMS_INTERVIEW_REMIND");
        ALIASES.put("PAY_SUCCESS:1", "IN_APP_PAY_SUCCESS");
    }

    private final TemplateMapper templateMapper;
    private final CacheStore cacheStore;

    @Value("${boss.notification.template-cache-seconds:300}")
    private long cacheSeconds;

    @Data
    public static class CachedTemplate {
        private Long id;
        private String code;
        private Integer channel;
        private String titleTpl;
        private String contentTpl;
        private String thirdTplId;
        private String remark;
    }

    /** 按 code 精确查模板（不限渠道） */
    public TemplateEntity findByCode(String templateCode) {
        if (!StringUtils.hasText(templateCode)) {
            return null;
        }
        List<CachedTemplate> all = loadByCode(templateCode.trim());
        return all.isEmpty() ? null : toEntity(all.get(0));
    }

    /** 按 code + channel 精确查模板 */
    public TemplateEntity findByCodeAndChannel(String templateCode, int channel) {
        if (!StringUtils.hasText(templateCode)) {
            return null;
        }
        for (CachedTemplate t : loadByCode(templateCode.trim())) {
            if (t.getChannel() != null && t.getChannel() == channel) {
                return toEntity(t);
            }
        }
        return null;
    }

    /**
     * 按渠道解析模板：1) 精确 code；2) 剥离渠道前缀后拼目标渠道前缀；3) 别名表。
     * 模板缺失返回 null（该渠道跳过）。
     */
    public TemplateEntity resolve(String templateCode, int channel) {
        if (!StringUtils.hasText(templateCode)) {
            return null;
        }
        String code = templateCode.trim();
        TemplateEntity t = findByCodeAndChannel(code, channel);
        if (t != null) {
            return t;
        }
        String base = NtcSupport.stripPrefix(code);
        String prefixed = NtcSupport.channelPrefix(channel) + base;
        if (!prefixed.equalsIgnoreCase(code)) {
            t = findByCodeAndChannel(prefixed, channel);
            if (t != null) {
                return t;
            }
        }
        String alias = ALIASES.get(base.toUpperCase() + ":" + channel);
        if (alias != null) {
            return findByCodeAndChannel(alias, channel);
        }
        return null;
    }

    /** 模板查询详情（内部接口用），不存在返回 null */
    public Map<String, Object> describe(String code) {
        TemplateEntity t = findByCode(code);
        if (t == null) {
            return null;
        }
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("id", String.valueOf(t.getId()));
        m.put("code", t.getCode());
        m.put("channel", t.getChannel());
        m.put("channelText", NtcSupport.channelText(t.getChannel()));
        m.put("titleTpl", t.getTitleTpl());
        m.put("contentTpl", t.getContentTpl());
        m.put("thirdTplId", t.getThirdTplId());
        m.put("status", t.getStatus());
        m.put("remark", t.getRemark());
        return m;
    }

    private List<CachedTemplate> loadByCode(String code) {
        String key = CACHE_PREFIX + code;
        String cached = cacheStore.get(key);
        if (cached != null) {
            try {
                List<CachedTemplate> list = NtcSupport.OM.readValue(cached, new TypeReference<List<CachedTemplate>>() {
                });
                return list == null ? Collections.emptyList() : list;
            } catch (Exception ignore) {
                // 缓存损坏时回源数据库
            }
        }
        List<TemplateEntity> rows = templateMapper.selectList(
                new LambdaQueryWrapper<TemplateEntity>().eq(TemplateEntity::getCode, code).eq(TemplateEntity::getStatus, 0));
        List<CachedTemplate> list = rows.stream().map(this::toCache).collect(Collectors.toList());
        if (!list.isEmpty()) {
            try {
                cacheStore.set(key, NtcSupport.OM.writeValueAsString(list), cacheSeconds);
            } catch (Exception ignore) {
                // 序列化失败不影响本次查询
            }
        }
        return list;
    }

    private CachedTemplate toCache(TemplateEntity e) {
        CachedTemplate c = new CachedTemplate();
        c.setId(e.getId());
        c.setCode(e.getCode());
        c.setChannel(e.getChannel());
        c.setTitleTpl(e.getTitleTpl());
        c.setContentTpl(e.getContentTpl());
        c.setThirdTplId(e.getThirdTplId());
        c.setRemark(e.getRemark());
        return c;
    }

    private TemplateEntity toEntity(CachedTemplate c) {
        TemplateEntity e = new TemplateEntity();
        e.setId(c.getId());
        e.setCode(c.getCode());
        e.setChannel(c.getChannel());
        e.setTitleTpl(c.getTitleTpl());
        e.setContentTpl(c.getContentTpl());
        e.setThirdTplId(c.getThirdTplId());
        e.setRemark(c.getRemark());
        e.setStatus(0);
        return e;
    }
}
