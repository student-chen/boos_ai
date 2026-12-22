package com.bossai.admin.service;

import com.bossai.admin.support.AdminSupport;
import com.bossai.admin.support.RemoteClient;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.web.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 运营推送任务：落库 boss_ops.sys_push_task，立即/定时调用通知服务广播并回写送达统计 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PushTaskService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int DUE_BATCH = 20;

    private final AdminSupport support;
    private final RemoteClient remoteClient;

    public static String statusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        switch (status) {
            case 0: return "待发送";
            case 1: return "已发送";
            case 2: return "发送失败";
            case 3: return "发送中";
            case 4: return "已取消";
            default: return "未知";
        }
    }

    public Map<String, Object> detail(Long id) {
        Map<String, Object> row = support.xmlOne("admin.content.pushTaskDetail_1", id);
        if (row == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "推送任务不存在");
        }
        return decorate(row);
    }

    private Map<String, Object> decorate(Map<String, Object> row) {
        if (row != null) {
            row.put("statusText", statusText(intOf(row.get("status"))));
        }
        return row;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> create(Map<String, Object> b) {
        String title = AdminSupport.truncate(AdminSupport.require(b, "title", "推送标题"), 100);
        String content = AdminSupport.truncate(AdminSupport.require(b, "content", "推送内容"), 1000);

        Map<String, Object> rawAud = b.get("audience") instanceof Map ? (Map<String, Object>) b.get("audience") : new LinkedHashMap<>();
        String audienceType = AdminSupport.strOr(rawAud, "type", "all").toLowerCase();
        Map<String, Object> audience = normalizeAudience(audienceType, rawAud);
        List<Integer> channels = normalizeChannels(b.get("channels"));
        OffsetDateTime schedule = parseSchedule(AdminSupport.str(b, "scheduleAt"));

        Long id = support.xmlInsert("admin.content.createPushTask_2", title, content, audienceType,
                AdminSupport.toJson(audience), AdminSupport.toJson(channels),
                schedule == null ? null : Timestamp.from(schedule.toInstant()), UserContext.requireUserId());

        if (schedule != null && schedule.isAfter(OffsetDateTime.now())) {
            Map<String, Object> row = detail(id);
            row.put("scheduled", true);
            return row;
        }
        Map<String, Object> row = dispatch(id);
        if (row != null && Integer.valueOf(2).equals(intOf(row.get("status")))) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE,
                    "推送发送失败: " + (row.get("errorMsg") == null ? "通知服务不可用" : row.get("errorMsg")));
        }
        if (row == null) {
            row = detail(id);
        }
        row.put("scheduled", false);
        return row;
    }

    public Map<String, Object> cancel(Long id) {
        detail(id);
        int n = support.xmlUpdate("admin.content.cancelPushTask", id);
        if (n == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "仅待发送状态的推送任务可取消");
        }
        return detail(id);
    }

    /** 领取并执行单个推送任务；返回最新任务行，领取失败（非待发送）时直接返回当前行 */
    @SuppressWarnings("unchecked")
    public Map<String, Object> dispatch(Long id) {
        int claimed = support.xmlUpdate("admin.content.claimPushTask", id);
        if (claimed == 0) {
            return decorate(support.xmlOne("admin.content.pushTaskDetail_1", id));
        }
        Map<String, Object> task = support.xmlOne("admin.content.pushTaskDetail_1", id);
        if (task == null) {
            return null;
        }
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("title", task.get("title"));
        req.put("content", task.get("content"));
        Object aud = task.get("audience");
        req.put("audience", aud instanceof Map ? aud : new LinkedHashMap<>());
        Object ch = task.get("channels");
        req.put("channels", ch instanceof List ? ch : Arrays.asList(1, 2));
        try {
            Object data = remoteClient.notificationPost("/internal/v1/push/broadcast", req);
            if (!(data instanceof Map)) {
                throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "通知服务返回结果为空");
            }
            Map<String, Object> result = (Map<String, Object>) data;
            support.xmlUpdate("admin.content.pushTaskMarkSent", id,
                    AdminSupport.truncate(str(result.get("broadcastId")), 64),
                    intOf(result.get("audienceCount")),
                    intOf(result.get("inAppCount")),
                    intOf(result.get("pushCount")),
                    intOf(result.get("pushSkippedCount")),
                    AdminSupport.toJson(result));
            return decorate(support.xmlOne("admin.content.pushTaskDetail_1", id));
        } catch (Exception e) {
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            log.warn("[ADMIN-PUSH] task {} dispatch failed: {}", id, msg);
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("error", msg);
            support.xmlUpdate("admin.content.pushTaskMarkFailed", id,
                    AdminSupport.truncate(msg, 500), AdminSupport.toJson(err));
            return decorate(support.xmlOne("admin.content.pushTaskDetail_1", id));
        }
    }

    public int dispatchDue() {
        List<Map<String, Object>> rows = support.xmlList("admin.content.pushTaskDueIds");
        int n = 0;
        for (Map<String, Object> row : rows) {
            Long id = AdminSupport.longVal(row.get("id"));
            if (id == null) {
                continue;
            }
            try {
                dispatch(id);
                n++;
            } catch (Exception e) {
                log.warn("[ADMIN-PUSH] due task {} failed: {}", id, e.getMessage());
            }
        }
        if (n > 0) {
            log.info("[ADMIN-PUSH] dispatched {} due push tasks", n);
        }
        return n;
    }

    private static Map<String, Object> normalizeAudience(String type, Map<String, Object> raw) {
        Map<String, Object> aud = new LinkedHashMap<>();
        aud.put("type", type);
        switch (type) {
            case "all":
            case "user":
            case "recruiter": {
                Object roleObj = raw.get("role");
                if (roleObj != null && StringUtils.hasText(String.valueOf(roleObj))) {
                    Long role = AdminSupport.longVal(roleObj);
                    if (role == null || (role != 1L && role != 2L)) {
                        throw new BizException(ErrorCode.BAD_REQUEST, "role 仅支持 1(求职者)/2(招聘者)");
                    }
                    aud.put("role", role.intValue());
                }
                break;
            }
            case "ids": {
                Set<Long> ids = new LinkedHashSet<>();
                if (raw.get("ids") instanceof List) {
                    for (Object o : (List<?>) raw.get("ids")) {
                        Long uid = AdminSupport.longVal(o);
                        if (uid != null && uid > 0) {
                            ids.add(uid);
                        }
                    }
                }
                if (ids.isEmpty()) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "audience.ids 不能为空");
                }
                aud.put("ids", new ArrayList<>(ids));
                if (raw.get("role") != null && StringUtils.hasText(String.valueOf(raw.get("role")))) {
                    Long role = AdminSupport.longVal(raw.get("role"));
                    aud.put("role", role != null && role == 2L ? 2 : 1);
                }
                break;
            }
            case "tag":
                throw new BizException(ErrorCode.BAD_REQUEST, "暂不支持按标签圈选人群(audience.type=tag)");
            default:
                throw new BizException(ErrorCode.BAD_REQUEST, "不支持的 audience.type: " + type);
        }
        return aud;
    }

    private static List<Integer> normalizeChannels(Object raw) {
        List<Integer> out = new ArrayList<>();
        if (raw instanceof List) {
            for (Object o : (List<?>) raw) {
                Long c = AdminSupport.longVal(o);
                if (c == null || (c != 1L && c != 2L)) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "channels 仅支持 1(站内信)/2(Push)");
                }
                if (!out.contains(c.intValue())) {
                    out.add(c.intValue());
                }
            }
        }
        if (out.isEmpty()) {
            out.add(1);
            out.add(2);
        }
        return out;
    }

    private static OffsetDateTime parseSchedule(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String s = raw.trim();
        try {
            return OffsetDateTime.parse(s);
        } catch (DateTimeParseException ignore) {
            // 本地时间格式
        }
        try {
            String v = s.replace('T', ' ');
            if (v.length() == 10) {
                v = v + " 00:00:00";
            } else if (v.length() == 16) {
                v = v + ":00";
            }
            return LocalDateTime.parse(v, DT).atZone(ZONE).toOffsetDateTime();
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "scheduleAt 时间格式不合法，应为 yyyy-MM-dd HH:mm:ss");
        }
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static int intOf(Object o) {
        if (o instanceof Number) {
            return ((Number) o).intValue();
        }
        if (o != null) {
            try {
                return Integer.parseInt(String.valueOf(o).trim());
            } catch (NumberFormatException ignore) {
                return 0;
            }
        }
        return 0;
    }
}
