package com.bossai.user.service;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.web.UserContext;
import com.bossai.user.dto.UserReportRequest;
import com.bossai.user.mapper.ReportMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class ReportService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZONE);
    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(ZONE);

    private final ReportMapper reportMapper;
    private final ObjectMapper objectMapper;

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submit(UserReportRequest req) {
        Long userId = UserContext.requireUserId();
        int targetType = req.getTargetType() == null ? 0 : req.getTargetType();
        if (targetType < 1 || targetType > 5) {
            throw new BizException(ErrorCode.BAD_REQUEST, "举报对象类型仅支持 1-5");
        }
        if (req.getTargetId() == null || req.getTargetId() <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "举报对象不能为空");
        }
        String reasonCode = req.getReasonCode() == null ? "" : req.getReasonCode().trim();
        if (!reasonCode.matches("^[a-z0-9_]{1,32}$")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择有效的举报原因");
        }
        String description = req.getDescription() == null ? "" : req.getDescription().trim();
        if (description.length() > 1000) {
            throw new BizException(ErrorCode.BAD_REQUEST, "举报描述最多 1000 字");
        }
        List<String> evidence = new ArrayList<>();
        if (req.getEvidence() != null) {
            if (req.getEvidence().size() > 6) {
                throw new BizException(ErrorCode.BAD_REQUEST, "证据图片最多 6 张");
            }
            for (String item : req.getEvidence()) {
                if (item == null) {
                    continue;
                }
                String s = item.trim();
                if (s.isEmpty()) {
                    continue;
                }
                if (s.length() > 500) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "证据图片地址过长");
                }
                evidence.add(s);
            }
        }
        if (reportMapper.countPendingDuplicate(userId, targetType, req.getTargetId()) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "您已举报过该对象，请耐心等待处理");
        }
        String evidenceJson;
        try {
            evidenceJson = objectMapper.writeValueAsString(evidence);
        } catch (Exception e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "evidence 格式错误");
        }
        Long ownerId = reportMapper.selectTargetOwner(targetType, req.getTargetId());
        int reporterRole = UserContext.hasRole("RECRUITER") ? 2 : 1;
        String reportNo = "R" + NO_FMT.format(OffsetDateTime.now()) + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
        Long id = reportMapper.insertReport(reportNo, userId, reporterRole, targetType, req.getTargetId(),
                ownerId, reasonCode, description, evidenceJson);
        Map<String, Object> row = reportMapper.selectById(id);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("id", row == null || row.get("id") == null ? String.valueOf(id) : String.valueOf(row.get("id")));
        res.put("reportNo", row == null ? reportNo : row.get("report_no"));
        res.put("status", 0);
        res.put("statusText", "待处理");
        Object createdAt = row == null ? null : row.get("created_at");
        res.put("createdAt", createdAt == null ? "" : fmtTime(createdAt));
        return res;
    }

    private String fmtTime(Object v) {
        if (v == null) {
            return "";
        }
        if (v instanceof java.sql.Timestamp) {
            return DT.format(((java.sql.Timestamp) v).toInstant());
        }
        if (v instanceof OffsetDateTime) {
            return DT.format((OffsetDateTime) v);
        }
        String s = String.valueOf(v);
        return StringUtils.hasText(s) ? s : "";
    }
}
