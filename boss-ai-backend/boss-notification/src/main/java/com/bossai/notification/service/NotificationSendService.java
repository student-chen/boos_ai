package com.bossai.notification.service;

import com.bossai.common.cache.CacheStore;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.security.CryptoService;
import com.bossai.notification.dto.BroadcastRequest;
import com.bossai.notification.dto.SendNotificationRequest;
import com.bossai.notification.dto.SmsSendRequest;
import com.bossai.notification.entity.DeviceEntity;
import com.bossai.notification.entity.NotificationEntity;
import com.bossai.notification.entity.SendRecordEntity;
import com.bossai.notification.entity.TemplateEntity;
import com.bossai.notification.mapper.DeviceMapper;
import com.bossai.notification.mapper.LookupMapper;
import com.bossai.notification.mapper.NotificationMapper;
import com.bossai.notification.mapper.SendRecordMapper;
import com.bossai.notification.mapper.row.UserSettingRow;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.PreDestroy;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationSendService {

    private final TemplateService templateService;
    private final NotificationMapper notificationMapper;
    private final DeviceMapper deviceMapper;
    private final SendRecordMapper sendRecordMapper;
    private final LookupMapper lookupMapper;
    private final PushSender pushSender;
    private final SmsSender smsSender;
    private final CryptoService cryptoService;
    private final CacheStore cacheStore;

    @Value("${boss.notification.chat-merge-seconds:300}")
    private long chatMergeSeconds;
    @Value("${boss.notification.broadcast-max-audience:5000}")
    private int broadcastMaxAudience;

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "ntc-broadcast-scheduler");
        t.setDaemon(true);
        return t;
    });

    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
    }

    // ------------------------------------------------------------------ 模板渲染发送

    public Map<String, Object> send(SendNotificationRequest req) {
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        String templateCode = NtcSupport.trimToNull(req.getTemplateCode());
        if (templateCode == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "templateCode 不能为空");
        }
        if (req.getUserId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "userId 不能为空");
        }
        Long userId = req.getUserId();
        int userRole = req.getUserRole() == null ? 1 : req.getUserRole();
        if (userRole != 1 && userRole != 2) {
            throw new BizException(ErrorCode.BAD_REQUEST, "userRole 仅支持 1(求职者)/2(招聘者)");
        }
        List<Integer> channels = normalizeSendChannels(req.getChannels());
        Map<String, Object> vars = req.getVariables() == null ? Collections.emptyMap() : req.getVariables();
        Map<Integer, TemplateEntity> tpls = new LinkedHashMap<>();
        for (Integer ch : channels) {
            tpls.put(ch, templateService.resolve(templateCode, ch));
        }
        if (tpls.values().stream().allMatch(Objects::isNull)) {
            throw new BizException(ErrorCode.NTC_TEMPLATE_NOT_FOUND, "通知模板不存在: " + templateCode);
        }
        String bizType = NtcSupport.trimToNull(req.getBizType());
        String bizId = NtcSupport.trimToNull(req.getBizId());
        if (bizType != null && bizId != null && sendRecordMapper.countByBiz(templateCode, bizType, bizId) > 0) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("templateCode", templateCode);
            m.put("userId", String.valueOf(userId));
            m.put("userRole", userRole);
            m.put("deduped", true);
            m.put("channels", Collections.emptyList());
            return m;
        }
        int type = req.getType() != null && req.getType() >= 1 && req.getType() <= 7
                ? req.getType() : NtcSupport.resolveType(templateCode, bizType);
        UserSettingRow setting = lookupMapper.selectUserSetting(userId);
        Map<String, Object> extra = req.getExtra() == null ? new LinkedHashMap<>() : req.getExtra();
        String extraJson = NtcSupport.toJson(extra);
        boolean marketing = type == 7 && (templateCode.toUpperCase().contains("MARKETING") || "marketing".equalsIgnoreCase(bizType));
        List<Map<String, Object>> results = new ArrayList<>();
        for (Integer ch : channels) {
            TemplateEntity tpl = tpls.get(ch);
            if (tpl == null) {
                results.add(skip(ch, "no_template"));
                continue;
            }
            if (ch == 2 && !pushSender.enabled()) {
                results.add(skip(2, "push_disabled"));
                continue;
            }
            if (ch == 3 && !smsSender.enabled()) {
                results.add(skip(3, "sms_disabled"));
                continue;
            }
            if (ch == 2 && setting != null && isOff(setting.getNotifyPush())) {
                results.add(skip(ch, "user_disabled"));
                continue;
            }
            if (ch == 3 && setting != null && isOff(setting.getNotifySms())) {
                results.add(skip(ch, "user_disabled"));
                continue;
            }
            if (ch == 2 && marketing && setting != null && isOff(setting.getNotifyMarketing())) {
                results.add(skip(ch, "user_disabled"));
                continue;
            }
            String rawTitle = NtcSupport.render(tpl.getTitleTpl(), vars);
            String rawContent = NtcSupport.render(tpl.getContentTpl(), vars);
            if (ch == 1) {
                String title = NtcSupport.trimToNull(rawTitle);
                if (title == null) {
                    title = "系统通知";
                }
                title = NtcSupport.truncate(title, 100);
                String content = NtcSupport.truncate(rawContent == null ? "" : rawContent, 1000);
                results.add(deliverInApp(userId, userRole, type, title, content, templateCode, bizType, bizId, extraJson));
            } else if (ch == 2) {
                String title = NtcSupport.trimToNull(rawTitle);
                title = NtcSupport.truncate(title == null ? "新消息通知" : title, 100);
                String content = NtcSupport.truncate(rawContent == null ? "" : rawContent.trim(), 500);
                boolean chat = NtcSupport.isChatTemplate(templateCode);
                String mergeKey = "ntc:chatpush:" + userId;
                if (chat && chatMergeSeconds > 0 && cacheStore.exists(mergeKey)) {
                    results.add(skip(2, "merged"));
                    continue;
                }
                Map<String, Object> r = deliverPush(userId, templateCode, title, content, bizType, bizId, extra);
                if (chat && chatMergeSeconds > 0 && Integer.valueOf(1).equals(r.get("status"))) {
                    cacheStore.set(mergeKey, "1", chatMergeSeconds);
                }
                results.add(r);
            } else {
                String title = NtcSupport.truncate(NtcSupport.trimToNull(rawTitle), 200);
                String content = NtcSupport.truncate(rawContent == null ? "" : rawContent.trim(), 500);
                results.add(deliverSms(userId, templateCode, title, content, bizType, bizId));
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("templateCode", templateCode);
        m.put("userId", String.valueOf(userId));
        m.put("userRole", userRole);
        m.put("type", type);
        m.put("deduped", false);
        m.put("channels", results);
        return m;
    }

    // ------------------------------------------------------------------ 短信透传

    public Map<String, Object> smsSend(SmsSendRequest req) {
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        String phone = NtcSupport.trimToNull(req.getPhone());
        if (phone == null || !NtcSupport.isPhone(phone)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "手机号格式不正确");
        }
        String templateCode = NtcSupport.trimToNull(req.getTemplateCode());
        if (templateCode == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "templateCode 不能为空");
        }
        if (!smsSender.enabled()) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "短信通道已降级关闭");
        }
        TemplateEntity tpl = templateService.findByCodeAndChannel(templateCode, 3);
        if (tpl == null) {
            throw new BizException(ErrorCode.NTC_TEMPLATE_NOT_FOUND, "短信模板不存在: " + templateCode);
        }
        Map<String, Object> vars = req.getVariables() == null ? Collections.emptyMap() : req.getVariables();
        String content = NtcSupport.truncate(NtcSupport.render(tpl.getContentTpl(), vars), 500);
        String providerMsgId;
        try {
            providerMsgId = smsSender.send(phone, content, tpl.getThirdTplId(), vars);
        } catch (Exception e) {
            String err = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            record(templateCode, 3, null, CryptoService.maskPhone(phone), tpl.getTitleTpl(), content, 2, null, NtcSupport.truncate(err, 255), null, null);
            if (e instanceof BizException) {
                throw (BizException) e;
            }
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "短信发送失败");
        }
        SendRecordEntity rec = record(templateCode, 3, null, CryptoService.maskPhone(phone), tpl.getTitleTpl(), content,
                1, NtcSupport.truncate(providerMsgId, 128), null, null, null);
        Map<String, Object> m = new LinkedHashMap<>();
        boolean mockProvider = "mock".equalsIgnoreCase(smsSender.lastProvider());
        m.put("sent", true);
        m.put("templateCode", templateCode);
        m.put("providerMsgId", providerMsgId);
        m.put("recordId", String.valueOf(rec.getId()));
        m.put("provider", smsSender.lastProvider());
        m.put("mock", mockProvider);
        if (mockProvider && vars.get("code") != null) {
            m.put("mockCode", String.valueOf(vars.get("code")));
        }
        return m;
    }

    // ------------------------------------------------------------------ 运营批量推送

    public Map<String, Object> broadcast(BroadcastRequest req) {
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        BroadcastRequest.Audience aud = req.getAudience();
        if (aud == null || NtcSupport.trimToNull(aud.getType()) == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "audience.type 不能为空");
        }
        String audType = aud.getType().trim().toLowerCase();
        List<Integer> channels = normalizeBroadcastChannels(req.getChannels());
        Map<String, Object> vars = req.getVariables() == null ? Collections.emptyMap() : req.getVariables();
        String templateCode = NtcSupport.trimToNull(req.getTemplateCode());
        String explicitTitle = NtcSupport.trimToNull(req.getTitle());
        String explicitContent = NtcSupport.trimToNull(req.getContent());
        boolean hasExplicit = explicitTitle != null || explicitContent != null;

        Map<Integer, TemplateEntity> tpls = new LinkedHashMap<>();
        if (templateCode != null) {
            for (Integer ch : channels) {
                tpls.put(ch, templateService.resolve(templateCode, ch));
            }
            if (tpls.values().stream().allMatch(Objects::isNull) && !hasExplicit) {
                throw new BizException(ErrorCode.NTC_TEMPLATE_NOT_FOUND, "通知模板不存在: " + templateCode);
            }
        }
        if (templateCode == null && !hasExplicit) {
            throw new BizException(ErrorCode.BAD_REQUEST, "templateCode 与 title/content 不能同时为空");
        }

        Map<Integer, Rendered> rendered = new LinkedHashMap<>();
        for (Integer ch : channels) {
            TemplateEntity tpl = tpls.get(ch);
            if (tpl == null && !hasExplicit) {
                continue;
            }
            String rawTitle = tpl == null ? null : NtcSupport.render(tpl.getTitleTpl(), vars);
            String rawContent = tpl == null ? null : NtcSupport.render(tpl.getContentTpl(), vars);
            String title = NtcSupport.trimToNull(rawTitle);
            if (title == null) {
                title = explicitTitle;
            }
            String content = NtcSupport.trimToNull(rawContent);
            if (content == null) {
                content = explicitContent;
            }
            if (content == null) {
                continue;
            }
            if (ch == 1) {
                rendered.put(ch, new Rendered(templateCode == null ? "BROADCAST" : templateCode,
                        NtcSupport.truncate(title == null ? "系统公告" : title, 100), NtcSupport.truncate(content, 1000)));
            } else {
                rendered.put(ch, new Rendered(templateCode == null ? "BROADCAST" : templateCode,
                        NtcSupport.truncate(title == null ? "系统公告" : title, 100), NtcSupport.truncate(content, 500)));
            }
        }
        if (rendered.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "广播内容不能为空或模板不存在");
        }

        List<Long> userIds;
        int userRole = 1;
        switch (audType) {
            case "ids": {
                Set<Long> set = new LinkedHashSet<>();
                if (aud.getIds() != null) {
                    for (Long id : aud.getIds()) {
                        if (id != null) {
                            set.add(id);
                        }
                    }
                }
                userIds = new ArrayList<>(set);
                userRole = aud.getRole() != null && aud.getRole() == 2 ? 2 : 1;
                break;
            }
            case "recruiter":
                userIds = lookupMapper.selectRecruiterUserIds();
                userRole = 2;
                break;
            case "all":
                if (aud.getRole() != null && aud.getRole() == 2) {
                    userIds = lookupMapper.selectRecruiterUserIds();
                    userRole = 2;
                } else {
                    userIds = lookupMapper.selectNormalUserIds();
                }
                break;
            case "user":
                userIds = lookupMapper.selectNormalUserIds();
                break;
            case "tag":
                throw new BizException(ErrorCode.BAD_REQUEST, "暂不支持按标签圈选人群(audience.type=tag)");
            default:
                throw new BizException(ErrorCode.BAD_REQUEST, "不支持的 audience.type: " + audType);
        }
        if (userIds == null || userIds.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "推送目标人群为空");
        }
        if (userIds.size() > broadcastMaxAudience) {
            throw new BizException(ErrorCode.NTC_BROADCAST_TOO_LARGE,
                    "推送目标人数 " + userIds.size() + " 超过单次上限 " + broadcastMaxAudience);
        }
        String broadcastId = "bcast-" + Long.toString(System.currentTimeMillis(), 36)
                + "-" + ThreadLocalRandom.current().nextInt(1000, 10000);
        BroadcastTask task = new BroadcastTask(broadcastId, userIds, userRole, rendered);
        OffsetDateTime schedule = NtcSupport.parseTime(req.getScheduleAt());
        if (schedule != null && schedule.isAfter(OffsetDateTime.now())) {
            long delay = Duration.between(OffsetDateTime.now(), schedule).toMillis();
            scheduler.schedule(() -> {
                try {
                    Map<String, Object> r = runBroadcast(task);
                    log.info("[NTC-BROADCAST] scheduled done id={} result={}", broadcastId, r);
                } catch (Exception e) {
                    log.warn("[NTC-BROADCAST] scheduled failed id={} err={}", broadcastId, e.getMessage());
                }
            }, delay, TimeUnit.MILLISECONDS);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("scheduled", true);
            m.put("broadcastId", broadcastId);
            m.put("audienceType", audType);
            m.put("audienceCount", userIds.size());
            m.put("scheduleAt", NtcSupport.fmt(schedule));
            m.put("channels", new ArrayList<>(rendered.keySet()));
            m.put("inAppCount", 0);
            m.put("pushCount", 0);
            m.put("pushSkippedCount", 0);
            return m;
        }
        Map<String, Object> m = runBroadcast(task);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("scheduled", false);
        out.put("broadcastId", broadcastId);
        out.put("audienceType", audType);
        out.put("userRole", userRole);
        out.put("audienceCount", m.get("audienceCount"));
        out.put("channels", new ArrayList<>(rendered.keySet()));
        out.put("inAppCount", m.get("inAppCount"));
        out.put("pushCount", m.get("pushCount"));
        out.put("pushSkippedCount", m.get("pushSkippedCount"));
        out.put("durationMs", m.get("durationMs"));
        return out;
    }

    private Map<String, Object> runBroadcast(BroadcastTask task) {
        long start = System.currentTimeMillis();
        int inAppCount = 0;
        int pushCount = 0;
        int pushSkipped = 0;
        Rendered inApp = task.rendered.get(1);
        Rendered push = task.rendered.get(2);
        String extraJson = "{\"broadcastId\":\"" + task.broadcastId + "\"}";
        Map<String, Object> extra = Collections.singletonMap("broadcastId", task.broadcastId);
        for (Long uid : task.userIds) {
            if (inApp != null) {
                deliverInApp(uid, task.userRole, 7, inApp.title, inApp.content, inApp.templateCode, "broadcast", task.broadcastId, extraJson);
                inAppCount++;
            }
            if (push != null) {
                if (!pushSender.enabled()) {
                    pushSkipped++;
                    continue;
                }
                UserSettingRow setting = lookupMapper.selectUserSetting(uid);
                if (setting != null && isOff(setting.getNotifyPush())) {
                    pushSkipped++;
                    continue;
                }
                Map<String, Object> r = deliverPush(uid, push.templateCode, push.title, push.content, "broadcast", task.broadcastId, extra);
                if (Integer.valueOf(1).equals(r.get("status"))) {
                    pushCount++;
                }
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("audienceCount", task.userIds.size());
        m.put("inAppCount", inAppCount);
        m.put("pushCount", pushCount);
        m.put("pushSkippedCount", pushSkipped);
        m.put("durationMs", System.currentTimeMillis() - start);
        return m;
    }

    // ------------------------------------------------------------------ 渠道投递

    private Map<String, Object> deliverInApp(Long userId, int userRole, int type, String title, String content,
                                             String templateCode, String bizType, String bizId, String extraJson) {
        NotificationEntity n = new NotificationEntity();
        n.setUserId(userId);
        n.setUserRole(userRole);
        n.setType(type);
        n.setTitle(NtcSupport.truncate(title, 100));
        n.setContent(NtcSupport.truncate(content, 1000));
        n.setBizType(NtcSupport.truncate(bizType, 32));
        n.setBizId(NtcSupport.truncate(bizId, 64));
        n.setExtra(extraJson == null ? "{}" : extraJson);
        n.setIsRead(0);
        notificationMapper.insert(n);
        SendRecordEntity rec = record(templateCode, 1, userId, String.valueOf(userId), title, content, 1,
                "IN_APP:" + n.getId(), null, bizType, bizId);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("channel", 1);
        r.put("channelText", NtcSupport.channelText(1));
        r.put("status", 1);
        r.put("notificationId", String.valueOf(n.getId()));
        r.put("recordId", String.valueOf(rec.getId()));
        r.put("providerMsgId", rec.getProviderMsgId());
        return r;
    }

    private Map<String, Object> deliverPush(Long userId, String templateCode, String title, String content,
                                            String bizType, String bizId, Map<String, Object> extra) {
        List<DeviceEntity> devices = deviceMapper.selectPushableByUser(userId);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("channel", 2);
        r.put("channelText", NtcSupport.channelText(2));
        if (devices.isEmpty()) {
            SendRecordEntity rec = record(templateCode, 2, userId, null, title, content, 2, null, "no_device", bizType, bizId);
            r.put("status", 2);
            r.put("error", "no_device");
            r.put("recordId", String.valueOf(rec.getId()));
            return r;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("templateCode", templateCode);
        payload.put("bizType", bizType);
        payload.put("bizId", bizId);
        if (extra != null && !extra.isEmpty()) {
            payload.put("extra", extra);
        }
        int ok = 0;
        String lastErr = null;
        String providerMsgId = null;
        List<String> msgIds = new ArrayList<>();
        for (DeviceEntity d : devices) {
            String target = NtcSupport.truncate(d.getCid(), 128);
            try {
                String pid = pushSender.send(userId, d.getCid(), title, content, payload);
                record(templateCode, 2, userId, target, title, content, 1, NtcSupport.truncate(pid, 128), null, bizType, bizId);
                ok++;
                providerMsgId = pid;
                msgIds.add(pid);
            } catch (Exception e) {
                lastErr = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                record(templateCode, 2, userId, target, title, content, 2, null, NtcSupport.truncate(lastErr, 255), bizType, bizId);
            }
        }
        r.put("status", ok > 0 ? 1 : 2);
        r.put("provider", ok > 0 ? pushSender.lastProvider() : pushSender.provider());
        r.put("devices", devices.size());
        r.put("sentCount", ok);
        r.put("providerMsgId", providerMsgId);
        r.put("providerMsgIds", msgIds);
        if (ok == 0 && lastErr != null) {
            r.put("error", lastErr);
        }
        return r;
    }

    private Map<String, Object> deliverSms(Long userId, String templateCode, String title, String content, String bizType, String bizId) {
        String phone = null;
        String cipher = lookupMapper.selectUserPhoneCipher(userId);
        if (cipher != null && !cipher.trim().isEmpty()) {
            try {
                phone = cryptoService.decrypt(cipher);
            } catch (Exception ignore) {
                phone = null;
            }
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("channel", 3);
        r.put("channelText", NtcSupport.channelText(3));
        if (phone == null || phone.trim().isEmpty()) {
            SendRecordEntity rec = record(templateCode, 3, userId, null, title, content, 2, null, "no_phone", bizType, bizId);
            r.put("status", 2);
            r.put("error", "no_phone");
            r.put("recordId", String.valueOf(rec.getId()));
            return r;
        }
        String phoneTrim = phone.trim();
        String masked = CryptoService.maskPhone(phoneTrim);
        try {
            String pid = smsSender.send(phoneTrim, content, null, null);
            SendRecordEntity rec = record(templateCode, 3, userId, masked, title, content, 1,
                    NtcSupport.truncate(pid, 128), null, bizType, bizId);
            r.put("status", 1);
            r.put("provider", smsSender.lastProvider());
            r.put("target", masked);
            r.put("providerMsgId", pid);
            r.put("recordId", String.valueOf(rec.getId()));
        } catch (Exception e) {
            String err = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            SendRecordEntity rec = record(templateCode, 3, userId, masked, title, content, 2, null, NtcSupport.truncate(err, 255), bizType, bizId);
            r.put("status", 2);
            r.put("error", NtcSupport.truncate(err, 255));
            r.put("recordId", String.valueOf(rec.getId()));
        }
        return r;
    }

    private SendRecordEntity record(String templateCode, int channel, Long userId, String target, String title, String content,
                                    int status, String providerMsgId, String errorMsg, String bizType, String bizId) {
        SendRecordEntity rec = new SendRecordEntity();
        rec.setTemplateCode(NtcSupport.truncate(templateCode, 64));
        rec.setChannel(channel);
        rec.setUserId(userId);
        rec.setTarget(NtcSupport.truncate(target, 128));
        rec.setTitle(NtcSupport.truncate(title, 200));
        rec.setContent(NtcSupport.truncate(content, 1000));
        rec.setStatus(status);
        rec.setProviderMsgId(NtcSupport.truncate(providerMsgId, 128));
        rec.setErrorMsg(errorMsg);
        rec.setBizType(NtcSupport.truncate(bizType, 32));
        rec.setBizId(NtcSupport.truncate(bizId, 64));
        rec.setSentAt(status == 1 ? OffsetDateTime.now() : null);
        sendRecordMapper.insert(rec);
        return rec;
    }

    private static Map<String, Object> skip(int channel, String reason) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("channel", channel);
        r.put("channelText", NtcSupport.channelText(channel));
        r.put("status", 0);
        r.put("skipped", true);
        r.put("reason", reason);
        return r;
    }

    private static boolean isOff(Integer v) {
        return v != null && v == 0;
    }

    private static List<Integer> normalizeSendChannels(List<Integer> raw) {
        List<Integer> src = raw == null || raw.isEmpty() ? Arrays.asList(1, 2) : raw;
        Set<Integer> set = new LinkedHashSet<>();
        for (Integer ch : src) {
            if (ch == null || ch < 1 || ch > 3) {
                throw new BizException(ErrorCode.BAD_REQUEST, "不支持的发送渠道: " + ch + "（仅支持 1站内信/2Push/3短信）");
            }
            set.add(ch);
        }
        return new ArrayList<>(set);
    }

    private static List<Integer> normalizeBroadcastChannels(List<Integer> raw) {
        List<Integer> src = raw == null || raw.isEmpty() ? Arrays.asList(1, 2) : raw;
        Set<Integer> set = new LinkedHashSet<>();
        for (Integer ch : src) {
            if (ch == null || (ch != 1 && ch != 2)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "广播推送仅支持站内信(1)与 Push(2)");
            }
            set.add(ch);
        }
        return new ArrayList<>(set);
    }

    private static class Rendered {
        final String templateCode;
        final String title;
        final String content;

        Rendered(String templateCode, String title, String content) {
            this.templateCode = templateCode;
            this.title = title;
            this.content = content;
        }
    }

    private static class BroadcastTask {
        final String broadcastId;
        final List<Long> userIds;
        final int userRole;
        final Map<Integer, Rendered> rendered;

        BroadcastTask(String broadcastId, List<Long> userIds, int userRole, Map<Integer, Rendered> rendered) {
            this.broadcastId = broadcastId;
            this.userIds = userIds;
            this.userRole = userRole;
            this.rendered = rendered;
        }
    }
}
