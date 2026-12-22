package com.bossai.user.service;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.web.UserContext;
import com.bossai.user.dto.UserFeedbackRequest;
import com.bossai.user.mapper.FeedbackMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FeedbackService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZONE);

    private final FeedbackMapper feedbackMapper;
    private final ObjectMapper objectMapper;

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submit(UserFeedbackRequest req) {
        Long userId = UserContext.requireUserId();
        String content = req.getContent() == null ? "" : req.getContent().trim();
        if (content.isEmpty() || content.length() > 1000) {
            throw new BizException(ErrorCode.BAD_REQUEST, "反馈内容需为 1-1000 字");
        }
        List<String> images = req.getImages() == null ? new ArrayList<>() : req.getImages();
        if (images.size() > 6) {
            throw new BizException(ErrorCode.BAD_REQUEST, "图片最多 6 张");
        }
        List<String> cleaned = new ArrayList<>();
        for (String img : images) {
            if (img == null) {
                continue;
            }
            String s = img.trim();
            if (s.isEmpty()) {
                continue;
            }
            if (s.length() > 500) {
                throw new BizException(ErrorCode.BAD_REQUEST, "图片地址过长");
            }
            cleaned.add(s);
        }
        String contact = req.getContact() == null ? "" : req.getContact().trim();
        if (contact.length() > 100) {
            throw new BizException(ErrorCode.BAD_REQUEST, "联系方式最多 100 字");
        }
        String imagesJson;
        try {
            imagesJson = objectMapper.writeValueAsString(cleaned);
        } catch (Exception e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "images 格式错误");
        }
        int userRole = UserContext.hasRole("RECRUITER") ? 2 : 1;
        Long id = feedbackMapper.insertFeedback(userId, userRole, content, imagesJson, contact);
        return toVO(feedbackMapper.selectById(id));
    }

    public Map<String, Object> myFeedback(Integer pageNum, Integer pageSize) {
        Long userId = UserContext.requireUserId();
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 50);
        long total = feedbackMapper.countByUser(userId);
        List<Map<String, Object>> rows = feedbackMapper.selectByUser(userId, (pn - 1) * ps, ps);
        List<Map<String, Object>> list = new ArrayList<>();
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                list.add(toVO(row));
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("list", list);
        m.put("total", total);
        m.put("pageNum", pn);
        m.put("pageSize", ps);
        m.put("hasMore", (long) pn * ps < total);
        return m;
    }

    private Map<String, Object> toVO(Map<String, Object> row) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (row == null) {
            return m;
        }
        Object statusObj = row.get("status");
        int status = statusObj instanceof Number ? ((Number) statusObj).intValue() : 0;
        m.put("id", row.get("id"));
        Object roleObj = row.get("user_role");
        m.put("userRole", roleObj instanceof Number ? ((Number) roleObj).intValue() : 1);
        m.put("content", row.get("content") == null ? "" : row.get("content"));
        m.put("images", parseImages((String) row.get("images_raw")));
        m.put("contact", row.get("contact") == null ? "" : row.get("contact"));
        m.put("status", status);
        m.put("statusText", status == 1 ? "已回复" : "待处理");
        m.put("reply", row.get("reply") == null ? "" : row.get("reply"));
        m.put("repliedAt", fmtTime(row.get("replied_at")));
        m.put("createdAt", fmtTime(row.get("created_at")));
        return m;
    }

    private List<String> parseImages(String raw) {
        if (!StringUtils.hasText(raw)) {
            return Collections.emptyList();
        }
        try {
            List<String> list = objectMapper.readValue(raw, new TypeReference<List<String>>() {
            });
            return list == null ? Collections.emptyList() : list;
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private String fmtTime(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof OffsetDateTime) {
            return DT.format((OffsetDateTime) value);
        }
        if (value instanceof Timestamp) {
            return DT.format(((Timestamp) value).toInstant());
        }
        if (value instanceof java.util.Date) {
            return DT.format(((java.util.Date) value).toInstant());
        }
        return String.valueOf(value);
    }
}
