package com.bossai.notification.service;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.notification.dto.DeviceRegisterRequest;
import com.bossai.notification.dto.ReadRequest;
import com.bossai.notification.entity.DeviceEntity;
import com.bossai.notification.entity.NotificationEntity;
import com.bossai.notification.mapper.DeviceMapper;
import com.bossai.notification.mapper.NotificationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationMapper notificationMapper;
    private final DeviceMapper deviceMapper;

    public Map<String, Object> list(Long userId, Integer userRole, Integer type, Integer isRead, Integer pageNum, Integer pageSize) {
        if (type != null && (type < 1 || type > 7)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "type 仅支持 1-7");
        }
        if (isRead != null && isRead != 0 && isRead != 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, "isRead 仅支持 0/1");
        }
        validateUserRole(userRole);
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 100);
        long total = notificationMapper.countByFilter(userId, userRole, type, isRead);
        List<NotificationEntity> rows = total == 0 ? Collections.emptyList()
                : notificationMapper.selectListByFilter(userId, userRole, type, isRead, ps, (pn - 1) * ps);
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (NotificationEntity e : rows) {
            list.add(toItem(e));
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("list", list);
        m.put("total", (int) total);
        m.put("pageNum", pn);
        m.put("pageSize", ps);
        m.put("hasMore", (long) pn * ps < total);
        return m;
    }

    public Map<String, Object> unreadCount(Long userId, Integer userRole) {
        validateUserRole(userRole);
        List<Map<String, Object>> rows = notificationMapper.countUnreadByType(userId, userRole);
        Map<String, Integer> byType = new LinkedHashMap<>();
        for (int i = 1; i <= 7; i++) {
            byType.put(String.valueOf(i), 0);
        }
        int total = 0;
        for (Map<String, Object> row : rows) {
            int t = toInt(getIgnoreCase(row, "type"));
            int c = toInt(getIgnoreCase(row, "cnt"));
            if (t >= 1 && t <= 7) {
                byType.put(String.valueOf(t), c);
            }
            total += c;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", total);
        m.put("byType", byType);
        return m;
    }

    public Map<String, Object> markRead(Long userId, ReadRequest req) {
        ReadRequest r = req == null ? new ReadRequest() : req;
        validateUserRole(r.getUserRole());
        int updated;
        if (r.getIds() != null && !r.getIds().isEmpty()) {
            List<Long> ids = r.getIds().stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
            updated = ids.isEmpty() ? 0 : notificationMapper.markReadByIds(userId, ids);
        } else {
            if (r.getType() != null && (r.getType() < 1 || r.getType() > 7)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "type 仅支持 1-7");
            }
            updated = notificationMapper.markReadAll(userId, r.getUserRole(), r.getType());
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("updated", updated);
        return m;
    }

    public Map<String, Object> registerDevice(Long userId, DeviceRegisterRequest req) {
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        String platform = req.getPlatform() == null ? "" : req.getPlatform().trim().toLowerCase();
        if (!"android".equals(platform) && !"ios".equals(platform)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "platform 仅支持 android/ios");
        }
        String deviceId = NtcSupport.trimToNull(req.getDeviceId());
        if (deviceId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "deviceId 不能为空");
        }
        if (deviceId.length() > 128) {
            throw new BizException(ErrorCode.BAD_REQUEST, "deviceId 长度不能超过 128");
        }
        String cid = NtcSupport.trimToNull(req.getCid());
        if (cid != null && cid.length() > 128) {
            throw new BizException(ErrorCode.BAD_REQUEST, "cid 长度不能超过 128");
        }
        String appVersion = NtcSupport.trimToNull(req.getAppVersion());
        if (appVersion != null && appVersion.length() > 32) {
            appVersion = appVersion.substring(0, 32);
        }
        int userRole = req.getUserRole() != null && req.getUserRole() == 2 ? 2 : 1;
        DeviceEntity existing = deviceMapper.selectByUserAndDevice(userId, deviceId);
        boolean updated;
        if (existing != null) {
            deviceMapper.updateOnRegister(existing.getId(), userRole, platform, cid, appVersion);
            updated = true;
        } else {
            DeviceEntity d = new DeviceEntity();
            d.setUserId(userId);
            d.setUserRole(userRole);
            d.setPlatform(platform);
            d.setPushChannel("unipush");
            d.setCid(cid);
            d.setDeviceId(deviceId);
            d.setAppVersion(appVersion);
            deviceMapper.insert(d);
            updated = false;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("deviceId", deviceId);
        m.put("platform", platform);
        m.put("cid", cid);
        m.put("userRole", userRole);
        m.put("updated", updated);
        return m;
    }

    public Map<String, Object> unbindDevice(Long userId, String deviceId) {
        String did = NtcSupport.trimToNull(deviceId);
        if (did == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "deviceId 不能为空");
        }
        int n = deviceMapper.deleteByUserAndDevice(userId, did);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("deviceId", did);
        m.put("removed", n > 0);
        return m;
    }

    private Map<String, Object> toItem(NotificationEntity e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(e.getId()));
        m.put("type", e.getType());
        m.put("typeText", NtcSupport.typeText(e.getType()));
        m.put("userRole", e.getUserRole());
        m.put("title", e.getTitle());
        m.put("content", e.getContent());
        m.put("bizType", e.getBizType());
        m.put("bizId", e.getBizId());
        m.put("extra", NtcSupport.parseJson(e.getExtra()));
        m.put("isRead", e.getIsRead() != null && e.getIsRead() == 1);
        m.put("readAt", NtcSupport.fmt(e.getReadAt()));
        m.put("createdAt", NtcSupport.fmt(e.getCreatedAt()));
        return m;
    }

    private static void validateUserRole(Integer userRole) {
        if (userRole != null && userRole != 1 && userRole != 2) {
            throw new BizException(ErrorCode.BAD_REQUEST, "userRole 仅支持 1(求职者)/2(招聘者)");
        }
    }

    private static Object getIgnoreCase(Map<String, Object> row, String key) {
        if (row == null) {
            return null;
        }
        if (row.containsKey(key)) {
            return row.get(key);
        }
        for (Map.Entry<String, Object> en : row.entrySet()) {
            if (en.getKey() != null && en.getKey().equalsIgnoreCase(key)) {
                return en.getValue();
            }
        }
        return null;
    }

    private static int toInt(Object o) {
        if (o == null) {
            return 0;
        }
        if (o instanceof Number) {
            return ((Number) o).intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(o).trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
