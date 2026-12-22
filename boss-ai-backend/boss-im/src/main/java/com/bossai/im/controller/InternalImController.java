package com.bossai.im.controller;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import com.bossai.im.entity.ConversationEntity;
import com.bossai.im.entity.MessageEntity;
import com.bossai.im.mapper.ConversationMapper;
import com.bossai.im.mapper.LookupMapper;
import com.bossai.im.mapper.MessageMapper;
import com.bossai.im.mapper.row.JobRow;
import com.bossai.im.service.Frames;
import com.bossai.im.service.ImConversationService;
import com.bossai.im.service.ImMessageService;
import com.bossai.im.service.ImSupport;
import com.bossai.im.ws.WsSessionRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;

@RestController
@RequestMapping("/internal/v1/im")
@RequiredArgsConstructor
public class InternalImController {

    private final ConversationMapper conversationMapper;
    private final MessageMapper messageMapper;
    private final LookupMapper lookupMapper;
    private final ImSupport support;
    private final ImMessageService messageService;
    private final ImConversationService conversationService;
    private final WsSessionRegistry registry;

    /** 供 admin 质检/封禁等反向查询会话（及可选最近消息） */
    @PostMapping("/conversations/ensure")
    public Result<Map<String, Object>> ensure(@RequestBody(required = false) Map<String, Object> body) {
        Long jobId = longOf(body, "jobId");
        Long userId = longOf(body, "userId");
        Long recruiterId = longOf(body, "recruiterId");
        if (jobId == null || userId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "jobId 与 userId 不能为空");
        }
        if (recruiterId == null) {
            JobRow job = lookupMapper.selectJob(jobId);
            if (job != null) {
                recruiterId = job.getRecruiterId();
            }
        }
        ConversationEntity conv = null;
        if (recruiterId != null) {
            conv = conversationMapper.selectByKey(ImSupport.sha256Hex(jobId + ":" + userId + ":" + recruiterId));
            if (conv == null) {
                conv = conversationMapper.selectByJobUserRecruiter(jobId, userId, recruiterId);
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("exists", conv != null);
        if (conv == null) {
            m.put("convId", null);
            return Result.ok(m);
        }
        m.put("convId", String.valueOf(conv.getId()));
        m.put("convKey", conv.getConvKey());
        m.put("jobId", String.valueOf(conv.getJobId()));
        m.put("companyId", String.valueOf(conv.getCompanyId()));
        m.put("recruiterId", String.valueOf(conv.getRecruiterId()));
        m.put("userId", String.valueOf(conv.getUserId()));
        m.put("source", conv.getSource());
        m.put("status", conv.getStatus());
        m.put("contactStatus", conv.getContactStatus());
        m.put("userUnread", conv.getUserUnread());
        m.put("recruiterUnread", conv.getRecruiterUnread());
        m.put("userLastReadSeq", conv.getUserLastReadSeq());
        m.put("recruiterLastReadSeq", conv.getRecruiterLastReadSeq());
        m.put("lastMsgPreview", conv.getLastMsgPreview());
        m.put("lastMsgType", conv.getLastMsgType());
        m.put("lastMsgAt", ImSupport.fmt(conv.getLastMsgAt()));
        m.put("createdAt", ImSupport.fmt(conv.getCreatedAt()));
        Object wm = body == null ? null : body.get("withMessages");
        if (wm != null && Boolean.parseBoolean(String.valueOf(wm))) {
            int lim = 30;
            Long limObj = longOf(body, "limit");
            if (limObj != null && limObj > 0) {
                lim = (int) Math.min(limObj, 100);
            }
            List<MessageEntity> desc = messageMapper.selectLatest(conv.getId(), lim);
            List<MessageEntity> asc = new ArrayList<>(desc);
            Collections.reverse(asc);
            List<Map<String, Object>> msgs = new ArrayList<>();
            for (MessageEntity me : asc) {
                msgs.add(messageService.messageMap(me, conv, conv.getUserId(), 2));
            }
            m.put("messages", msgs);
        }
        return Result.ok(m);
    }

    @PostMapping("/kick/{userId}")
    public Result<Map<String, Object>> kick(@PathVariable Long userId, @RequestBody(required = false) Map<String, Object> body) {
        String reason = body == null || body.get("reason") == null ? "login_other_device" : String.valueOf(body.get("reason"));
        int kicked = registry.kick(userId, reason);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", String.valueOf(userId));
        m.put("reason", reason);
        m.put("kicked", kicked);
        m.put("online", registry.isOnline(userId));
        return Result.ok(m);
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats(@RequestParam(required = false) String date) {
        LocalDate day;
        if (date == null || date.trim().isEmpty()) {
            day = LocalDate.now(ImSupport.ZONE);
        } else {
            try {
                day = LocalDate.parse(date.trim());
            } catch (DateTimeParseException e) {
                throw new BizException(ErrorCode.BAD_REQUEST, "date 格式应为 yyyy-MM-dd");
            }
        }
        OffsetDateTime from = day.atStartOfDay(ImSupport.ZONE).toOffsetDateTime();
        OffsetDateTime to = from.plusDays(1);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("date", day.toString());
        m.put("messageCount", (int) messageMapper.countByCreatedRange(from, to));
        m.put("newConversationCount", (int) conversationMapper.countByCreatedRange(from, to));
        return Result.ok(m);
    }

    private static Long longOf(Map<String, Object> body, String key) {
        if (body == null || body.get(key) == null) {
            return null;
        }
        Object v = body.get(key);
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(s);
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, key + " 不合法");
        }
    }
}
