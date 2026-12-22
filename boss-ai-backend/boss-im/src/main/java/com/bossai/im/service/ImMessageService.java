package com.bossai.im.service;

import com.bossai.common.cache.CacheStore;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.im.dto.SendMessageRequest;
import com.bossai.im.entity.ContactExchangeEntity;
import com.bossai.im.entity.ConversationEntity;
import com.bossai.im.entity.MessageEntity;
import com.bossai.im.mapper.*;
import com.bossai.im.mapper.row.RecruiterRow;
import com.bossai.im.mapper.row.SensitiveWordRow;
import com.bossai.im.mapper.row.UserRow;
import com.bossai.im.ws.WsSessionRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImMessageService {

    private static final Pattern PHONE_PATTERN = Pattern.compile("(?<!\\d)(1[3-9]\\d)\\d{4}(\\d{4})(?!\\d)");

    private final ConversationMapper conversationMapper;
    private final MessageMapper messageMapper;
    private final ContactExchangeMapper contactExchangeMapper;
    private final LookupMapper lookupMapper;
    private final UserBlockMapper userBlockMapper;
    private final CacheStore cacheStore;
    private final ImSupport support;
    private final WsSessionRegistry registry;
    private final NotificationClient notificationClient;

    @Value("${boss.im.rate-limit-max:30}")
    private int rateLimitMax;
    @Value("${boss.im.rate-limit-window:10}")
    private int rateLimitWindow;
    @Value("${boss.im.recall-seconds:120}")
    private long recallSeconds;
    @Value("${boss.im.file-base-url:http://127.0.0.1:8088/oss}")
    private String fileBaseUrl;
    @Value("${boss.im.sensitive-filter-enabled:true}")
    private boolean sensitiveFilterEnabled;

    // ------------------------------------------------------------------ 发送消息

    @Transactional
    public Map<String, Object> sendMessage(Long userId, Long convId, SendMessageRequest req, String excludeSessionId) {
        if (convId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "convId 不能为空");
        }
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        Integer msgType = req.getMsgType();
        if (msgType == null || !(msgType == 1 || msgType == 2 || msgType == 3 || msgType == 8)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不支持的消息类型");
        }
        ConversationEntity conv = conversationMapper.selectForUpdate(convId);
        if (conv == null) {
            throw new BizException(ErrorCode.CONV_NOT_FOUND);
        }
        final int role = support.requireRole(conv, userId);
        final int otherRole = role == 1 ? 2 : 1;
        final Long peerUserId = support.peerUserId(conv, role);

        String clientMsgId = trimToNull(req.getClientMsgId());
        if (clientMsgId != null && clientMsgId.length() > 64) {
            throw new BizException(ErrorCode.BAD_REQUEST, "clientMsgId 过长");
        }
        // 幂等：同一会话近 5 分钟内的相同 clientMsgId 直接返回已有消息
        if (clientMsgId != null) {
            MessageEntity exist = messageMapper.selectByClientMsgId(convId, clientMsgId);
            if (exist != null && exist.getCreatedAt() != null
                    && exist.getCreatedAt().isAfter(OffsetDateTime.now().minusMinutes(5))) {
                return buildSendResult(exist, conv, userId, role);
            }
        }
        if (conv.getStatus() != null && conv.getStatus() == 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, "会话已结束");
        }
        if (conv.getStatus() != null && conv.getStatus() == 2) {
            throw new BizException(ErrorCode.IM_USER_BLOCKED);
        }
        checkNotBlocked(userId, peerUserId);

        Map<String, Object> punishment = lookupMapper.selectActivePunishment(userId);
        if (punishment != null) {
            throw new BizException(ErrorCode.IM_SEND_TOO_FAST, "您已被禁言或限制发言，暂时无法发送消息");
        }

        // 发送频率限流：默认 10 秒 30 条
        long sent = cacheStore.increment("boss:im:rate:" + userId, rateLimitWindow);
        if (sent > rateLimitMax) {
            throw new BizException(ErrorCode.IM_SEND_TOO_FAST);
        }

        Map<String, Object> content = req.getContent() == null
                ? new LinkedHashMap<>() : new LinkedHashMap<>(req.getContent());
        content = validateAndSanitize(msgType, content);

        final MessageEntity msg = appendMessage(conv, userId, role, msgType, content, clientMsgId, null);

        final ConversationEntity fConv = conv;
        final Long fUserId = userId;
        afterCommit(() -> {
            Map<String, Object> summary = conversationSummary(fConv);
            if (peerUserId != null) {
                boolean delivered = registry.pushToUser(peerUserId,
                        Frames.of("MSG_PUSH", pushData(msg, fConv, peerUserId, otherRole, summary, false)));
                if (!delivered) {
                    // 离线：通知服务 Push（5 分钟同类合并）
                    log.info("[IM] offline message convId={}, msgId={}, seq={}, receiverId={}, receiverRole={}",
                            fConv.getId(), msg.getId(), msg.getSeq(), peerUserId, otherRole);
                    notificationClient.pushNewMessage(peerUserId, otherRole,
                            senderName(fConv, role, fUserId), fConv.getLastMsgPreview(), msg.getId());
                }
            }
            // 多端：同步推给发送者其他在线设备
            registry.pushToUserExcept(fUserId, excludeSessionId,
                    Frames.of("MSG_PUSH", pushData(msg, fConv, fUserId, role, summary, true)));
        });
        return buildSendResult(msg, conv, userId, role);
    }

    /** 内部追加消息（系统卡片 / 联系方式卡片 / 打招呼），由调用方负责推送 */
    public MessageEntity appendMessage(ConversationEntity conv, Long senderId, int senderRole, int msgType,
                                       Map<String, Object> content, String clientMsgId, String previewOverride) {
        long seq = messageMapper.selectMaxSeq(conv.getId()) + 1;
        MessageEntity m = new MessageEntity();
        m.setConvId(conv.getId());
        m.setSeq(seq);
        m.setSenderId(senderId == null ? 0L : senderId);
        m.setSenderRole(senderRole);
        m.setMsgType(msgType);
        m.setContent(Frames.json(content == null ? new LinkedHashMap<>() : content));
        m.setClientMsgId(trimToNull(clientMsgId));
        m.setStatus(0);
        OffsetDateTime now = OffsetDateTime.now();
        m.setCreatedAt(now);
        messageMapper.insertMessage(m);

        String preview = previewOverride != null ? previewOverride : ImSupport.preview(msgType, content);
        if (preview.length() > 255) {
            preview = preview.substring(0, 255);
        }
        if (senderRole == 1) {
            conversationMapper.updateLastOnUserSend(conv.getId(), m.getId(), msgType, preview, now, seq);
            conv.setRecruiterUnread(nz(conv.getRecruiterUnread()) + 1);
            if (conv.getUserLastReadSeq() == null || conv.getUserLastReadSeq() < seq) {
                conv.setUserLastReadSeq(seq);
            }
        } else if (senderRole == 2) {
            conversationMapper.updateLastOnRecruiterSend(conv.getId(), m.getId(), msgType, preview, now, seq);
            conv.setUserUnread(nz(conv.getUserUnread()) + 1);
            if (conv.getRecruiterLastReadSeq() == null || conv.getRecruiterLastReadSeq() < seq) {
                conv.setRecruiterLastReadSeq(seq);
            }
        } else {
            conversationMapper.updateLastOnSystemSend(conv.getId(), m.getId(), msgType, preview, now);
        }
        conv.setLastMsgId(m.getId());
        conv.setLastMsgType(msgType);
        conv.setLastMsgPreview(preview);
        conv.setLastMsgAt(now);
        return m;
    }

    // ------------------------------------------------------------------ 历史 / 增量拉取

    public Map<String, Object> listMessages(Long userId, Long convId, Long beforeSeq, Long afterSeq, Integer limit) {
        ConversationEntity conv = conversationMapper.selectById(convId);
        if (conv == null) {
            throw new BizException(ErrorCode.CONV_NOT_FOUND);
        }
        int role = support.requireRole(conv, userId);
        int lim = limit == null ? (afterSeq != null ? 50 : 20) : Math.max(1, Math.min(limit, 100));
        List<MessageEntity> rows;
        boolean hasMore;
        if (afterSeq != null) {
            List<MessageEntity> asc = messageMapper.selectAfter(convId, afterSeq, lim + 1);
            hasMore = asc.size() > lim;
            rows = hasMore ? new ArrayList<>(asc.subList(0, lim)) : asc;
        } else {
            List<MessageEntity> desc = beforeSeq != null
                    ? messageMapper.selectBefore(convId, beforeSeq, lim + 1)
                    : messageMapper.selectLatest(convId, lim + 1);
            hasMore = desc.size() > lim;
            if (hasMore) {
                desc = desc.subList(0, lim);
            }
            rows = new ArrayList<>(desc);
            Collections.reverse(rows);
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (MessageEntity m : rows) {
            list.add(messageMap(m, conv, userId, role));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("list", list);
        result.put("hasMore", hasMore);
        result.put("limit", lim);
        return result;
    }

    // ------------------------------------------------------------------ 已读回执

    @Transactional
    public Map<String, Object> markRead(Long userId, Long convId, Long seq) {
        ConversationEntity conv = conversationMapper.selectForUpdate(convId);
        if (conv == null) {
            throw new BizException(ErrorCode.CONV_NOT_FOUND);
        }
        final int role = support.requireRole(conv, userId);
        long maxSeq = messageMapper.selectMaxSeq(convId);
        final long target = seq == null ? maxSeq : Math.max(0L, Math.min(seq, maxSeq));
        long prev = role == 1 ? nzL(conv.getUserLastReadSeq()) : nzL(conv.getRecruiterLastReadSeq());
        int otherRole = role == 1 ? 2 : 1;
        final int unread = messageMapper.countUnreadAfter(convId, target, otherRole);
        int currentUnread = nz(role == 1 ? conv.getUserUnread() : conv.getRecruiterUnread());

        Map<String, Object> r = new LinkedHashMap<>();
        if (target <= prev && unread == currentUnread) {
            r.put("convId", String.valueOf(convId));
            r.put("seq", prev);
            r.put("unread", unread);
            r.put("userUnread", nz(conv.getUserUnread()));
            r.put("recruiterUnread", nz(conv.getRecruiterUnread()));
            r.put("userLastReadSeq", nzL(conv.getUserLastReadSeq()));
            r.put("recruiterLastReadSeq", nzL(conv.getRecruiterLastReadSeq()));
            return r;
        }
        if (role == 1) {
            conversationMapper.updateUserRead(convId, target, unread);
            conv.setUserLastReadSeq(target);
            conv.setUserUnread(unread);
        } else {
            conversationMapper.updateRecruiterRead(convId, target, unread);
            conv.setRecruiterLastReadSeq(target);
            conv.setRecruiterUnread(unread);
        }
        final ConversationEntity fConv = conv;
        final Long fUserId = userId;
        afterCommit(() -> {
            Long peer = support.peerUserId(fConv, role);
            if (peer != null) {
                Map<String, Object> readData = new LinkedHashMap<>();
                readData.put("convId", String.valueOf(convId));
                readData.put("readerRole", role);
                readData.put("seq", target);
                readData.put("readerId", String.valueOf(fUserId));
                readData.put("readerUserId", String.valueOf(fUserId));
                registry.pushToUser(peer, Frames.of("MSG_READ_PUSH", readData));
            }
            Map<String, Object> summary = conversationSummary(fConv);
            if (peer != null) {
                registry.pushToUser(peer, Frames.of("CONV_UPDATE", convUpdateData(summary)));
            }
            registry.pushToUser(fUserId, Frames.of("CONV_UPDATE", convUpdateData(summary)));
        });
        r.put("convId", String.valueOf(convId));
        r.put("seq", target);
        r.put("unread", unread);
        r.put("userUnread", nz(conv.getUserUnread()));
        r.put("recruiterUnread", nz(conv.getRecruiterUnread()));
        r.put("userLastReadSeq", nzL(conv.getUserLastReadSeq()));
        r.put("recruiterLastReadSeq", nzL(conv.getRecruiterLastReadSeq()));
        return r;
    }

    // ------------------------------------------------------------------ 撤回

    @Transactional
    public Map<String, Object> recall(Long userId, Long convId, Long msgId) {
        if (convId == null || msgId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "convId 与 msgId 不能为空");
        }
        ConversationEntity conv = conversationMapper.selectForUpdate(convId);
        if (conv == null) {
            throw new BizException(ErrorCode.CONV_NOT_FOUND);
        }
        final int role = support.requireRole(conv, userId);
        MessageEntity msg = messageMapper.selectByMsgId(msgId);
        if (msg == null || !convId.equals(msg.getConvId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "消息不存在");
        }
        if (!userId.equals(msg.getSenderId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "只能撤回自己发送的消息");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        if (msg.getStatus() != null && msg.getStatus() == 1) {
            result.put("message", messageMap(msg, conv, userId, role));
            return result;
        }
        if (msg.getStatus() != null && msg.getStatus() == 2) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该消息已被屏蔽，无法撤回");
        }
        if (msg.getCreatedAt() != null && Duration.between(msg.getCreatedAt(), OffsetDateTime.now()).getSeconds() > recallSeconds) {
            throw new BizException(ErrorCode.BAD_REQUEST, "发送超过" + (recallSeconds / 60) + "分钟的消息不能撤回");
        }
        messageMapper.markRecalled(msgId);
        msg.setStatus(1);
        if (msgId.equals(conv.getLastMsgId())) {
            conversationMapper.updateLastPreview(convId, "[消息已撤回]");
            conv.setLastMsgPreview("[消息已撤回]");
        }
        final ConversationEntity fConv = conv;
        final MessageEntity fMsg = msg;
        afterCommit(() -> {
            Map<String, Object> summary = conversationSummary(fConv);
            Long userA = fConv.getUserId();
            RecruiterRow rec = lookupMapper.selectRecruiterById(fConv.getRecruiterId());
            Long userB = rec == null ? null : rec.getUserId();
            Map<String, Object> msgDataA = new LinkedHashMap<>();
            msgDataA.put("message", messageMap(fMsg, fConv, userA, 1));
            Map<String, Object> msgDataB = new LinkedHashMap<>();
            msgDataB.put("message", messageMap(fMsg, fConv, userB, 2));
            if (userA != null) {
                registry.pushToUser(userA, Frames.of("MSG_UPDATE", msgDataA));
                registry.pushToUser(userA, Frames.of("CONV_UPDATE", convUpdateData(summary)));
            }
            if (userB != null) {
                registry.pushToUser(userB, Frames.of("MSG_UPDATE", msgDataB));
                registry.pushToUser(userB, Frames.of("CONV_UPDATE", convUpdateData(summary)));
            }
        });
        result.put("message", messageMap(msg, conv, userId, role));
        return result;
    }

    // ------------------------------------------------------------------ 视图组装

    public Map<String, Object> messageMap(MessageEntity m, ConversationEntity conv, Long viewerUserId, int viewerRole) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", String.valueOf(m.getId()));
        map.put("convId", String.valueOf(m.getConvId()));
        map.put("seq", m.getSeq());
        map.put("senderId", String.valueOf(m.getSenderId()));
        map.put("senderRole", m.getSenderRole());
        map.put("msgType", m.getMsgType());
        Map<String, Object> content = Frames.parseMap(m.getContent());
        if (m.getStatus() != null && m.getStatus() == 1) {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("text", "消息已撤回");
            content = c;
        } else if (m.getMsgType() != null && m.getMsgType() == 6) {
            content = enrichExchangeContent(m, viewerRole, content);
        } else if (m.getMsgType() != null && (m.getMsgType() == 2 || m.getMsgType() == 3)) {
            content = enrichMediaContent(content);
        }
        map.put("content", content);
        map.put("clientMsgId", m.getClientMsgId());
        map.put("status", m.getStatus());
        map.put("createdAt", ImSupport.fmt(m.getCreatedAt()));
        return map;
    }

    private Map<String, Object> enrichMediaContent(Map<String, Object> raw) {
        Map<String, Object> content = new LinkedHashMap<>(raw);
        String url = trimToNull(content.get("url"));
        String objectKey = trimToNull(content.get("objectKey"));
        if (url == null && objectKey != null) {
            content.put("url", joinFileUrl(objectKey));
        }
        return content;
    }

    private String joinFileUrl(String objectKey) {
        String base = fileBaseUrl == null ? "" : fileBaseUrl;
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String key = objectKey;
        while (key.startsWith("/")) {
            key = key.substring(1);
        }
        return base + "/" + key;
    }

    /** 联系方式卡片视图：按查看者角色裁剪字段，绝不泄露 cipher；未同意前仅展示脱敏信息 */
    public Map<String, Object> enrichExchangeContent(MessageEntity m, int viewerRole, Map<String, Object> raw) {
        Map<String, Object> clean = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : raw.entrySet()) {
            String k = e.getKey();
            if (k != null && k.toLowerCase().contains("cipher")) {
                continue;
            }
            clean.put(k, e.getValue());
        }
        Long exId = parseLongObj(clean.get("exchangeId"));
        ContactExchangeEntity ex = exId == null ? null : contactExchangeMapper.selectById(exId);
        if (ex == null) {
            return clean;
        }
        int status = effectiveExchangeStatus(ex);
        boolean isRequester = ex.getRequesterRole() != null && viewerRole == ex.getRequesterRole();
        String reqPhone = support.safeDecrypt(ex.getPhoneCipher());
        String reqWechat = support.safeDecrypt(ex.getWechatCipher());
        String phone;
        String wechat;
        String myPhone;
        String myWechat;
        if (status == 2) {
            Map<String, Object> rawContent = Frames.parseMap(m.getContent());
            String respPhone = support.safeDecrypt(trimToNull(rawContent.get("responderPhoneCipher")));
            String respWechat = support.safeDecrypt(trimToNull(rawContent.get("responderWechatCipher")));
            if (isRequester) {
                phone = respPhone;
                wechat = respWechat;
                myPhone = ImSupport.maskPhone(reqPhone);
                myWechat = ImSupport.maskWechat(reqWechat);
            } else {
                phone = reqPhone;
                wechat = reqWechat;
                myPhone = ImSupport.maskPhone(respPhone);
                myWechat = ImSupport.maskWechat(respWechat);
            }
        } else {
            phone = ImSupport.maskPhone(reqPhone);
            wechat = ImSupport.maskWechat(reqWechat);
            if (isRequester) {
                myPhone = phone;
                myWechat = wechat;
            } else {
                myPhone = null;
                myWechat = null;
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("exchangeId", String.valueOf(ex.getId()));
        out.put("status", status);
        out.put("requesterRole", ex.getRequesterRole());
        out.put("isRequester", isRequester);
        out.put("remark", ex.getRemark());
        out.put("createdAt", ImSupport.fmt(ex.getCreatedAt()));
        out.put("respondedAt", ImSupport.fmt(ex.getRespondedAt()));
        out.put("expireAt", ImSupport.fmt(ex.getExpireAt()));
        out.put("phone", phone);
        out.put("wechat", wechat);
        out.put("myPhone", myPhone);
        out.put("myWechat", myWechat);
        out.put("agreedAt", status == 2 ? ImSupport.fmt(ex.getRespondedAt()) : null);
        return out;
    }

    public static int effectiveExchangeStatus(ContactExchangeEntity ex) {
        int st = ex.getStatus() == null ? 0 : ex.getStatus();
        if (st == 1 && ex.getExpireAt() != null && ex.getExpireAt().isBefore(OffsetDateTime.now())) {
            return 4;
        }
        return st;
    }

    public Map<String, Object> conversationSummary(ConversationEntity conv) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("convId", String.valueOf(conv.getId()));
        s.put("userUnread", nz(conv.getUserUnread()));
        s.put("recruiterUnread", nz(conv.getRecruiterUnread()));
        s.put("lastMsgPreview", conv.getLastMsgPreview());
        s.put("lastMsgAt", ImSupport.fmt(conv.getLastMsgAt()));
        s.put("contactStatus", nz(conv.getContactStatus()));
        s.put("userLastReadSeq", conv.getUserLastReadSeq());
        s.put("recruiterLastReadSeq", conv.getRecruiterLastReadSeq());
        return s;
    }

    public static Map<String, Object> convUpdateData(Map<String, Object> summary) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("conversation", summary);
        return data;
    }

    private Map<String, Object> pushData(MessageEntity msg, ConversationEntity conv, Long viewerUserId, int viewerRole,
                                         Map<String, Object> summary, boolean self) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("message", messageMap(msg, conv, viewerUserId, viewerRole));
        data.put("conversation", summary);
        if (self) {
            data.put("self", true);
        }
        return data;
    }

    private Map<String, Object> buildSendResult(MessageEntity msg, ConversationEntity conv, Long userId, int role) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("message", messageMap(msg, conv, userId, role));
        r.put("clientMsgId", msg.getClientMsgId());
        r.put("msgId", String.valueOf(msg.getId()));
        r.put("convId", String.valueOf(msg.getConvId()));
        r.put("seq", msg.getSeq());
        r.put("status", msg.getStatus());
        r.put("createdAt", ImSupport.fmt(msg.getCreatedAt()));
        return r;
    }

    // ------------------------------------------------------------------ 校验 / 过滤

    private void checkNotBlocked(Long userId, Long peerUserId) {
        if (peerUserId == null) {
            return;
        }
        if (userBlockMapper.selectByUserAndBlocked(peerUserId, userId) != null) {
            throw new BizException(ErrorCode.IM_USER_BLOCKED);
        }
        if (userBlockMapper.selectByUserAndBlocked(userId, peerUserId) != null) {
            throw new BizException(ErrorCode.IM_USER_BLOCKED, "你已将对方拉黑，请先解除拉黑");
        }
    }

    private Map<String, Object> validateAndSanitize(int msgType, Map<String, Object> content) {
        if (msgType == 1) {
            String text = content.get("text") == null ? null : String.valueOf(content.get("text")).trim();
            if (text == null || text.isEmpty()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "消息内容不能为空");
            }
            if (text.length() > 2000) {
                throw new BizException(ErrorCode.BAD_REQUEST, "消息内容过长（最多2000字）");
            }
            boolean review = false;
            if (sensitiveFilterEnabled) {
                List<SensitiveWordRow> words = lookupMapper.selectSensitiveWords();
                for (SensitiveWordRow w : words) {
                    String word = w.getWord();
                    if (word == null || word.isEmpty() || !text.contains(word)) {
                        continue;
                    }
                    int action = w.getAction() == null ? 2 : w.getAction();
                    if (action == 2) {
                        throw new BizException(ErrorCode.IM_SENSITIVE_BLOCKED);
                    }
                    if (action == 3) {
                        review = true;
                    } else if (action == 1) {
                        StringBuilder stars = new StringBuilder();
                        for (int i = 0; i < word.length(); i++) {
                            stars.append('*');
                        }
                        text = text.replace(word, stars.toString());
                    }
                }
            }
            Matcher matcher = PHONE_PATTERN.matcher(text);
            if (matcher.find()) {
                text = matcher.replaceAll("$1****$2");
                content.put("notice", "为保护隐私，手机号已脱敏，建议使用交换联系方式功能");
            }
            content.put("text", text);
            if (review) {
                content.put("review", true);
            }
            return content;
        }
        if (msgType == 8) {
            String emoji = content.get("emoji") == null ? null : String.valueOf(content.get("emoji")).trim();
            if (emoji == null || emoji.isEmpty()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "表情内容不能为空");
            }
            if (emoji.length() > 32) {
                throw new BizException(ErrorCode.BAD_REQUEST, "表情内容不合法");
            }
            content.put("emoji", emoji);
            if (content.get("name") != null) {
                String name = String.valueOf(content.get("name")).trim();
                content.put("name", name.length() > 32 ? name.substring(0, 32) : name);
            }
            return content;
        }
        if (msgType == 2) {
            String url = trimToNull(content.get("url"));
            String objectKey = trimToNull(content.get("objectKey"));
            if (url == null && objectKey == null) {
                throw new BizException(ErrorCode.BAD_REQUEST, "图片地址不能为空");
            }
            if (objectKey != null) {
                content.put("objectKey", objectKey);
            }
            content.put("url", url != null ? url : joinFileUrl(objectKey));
            return content;
        }
        // msgType == 3 附件简历
        String fileName = trimToNull(content.get("fileName"));
        String attachmentId = trimToNull(content.get("attachmentId"));
        String url = trimToNull(content.get("url"));
        String objectKey = trimToNull(content.get("objectKey"));
        if (fileName == null && attachmentId == null && url == null && objectKey == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "附件简历信息不完整");
        }
        if (fileName != null) {
            content.put("fileName", fileName.length() > 128 ? fileName.substring(0, 128) : fileName);
        } else {
            content.put("fileName", "附件简历");
        }
        if (attachmentId != null) {
            content.put("attachmentId", attachmentId);
        }
        if (objectKey != null) {
            content.put("objectKey", objectKey);
        }
        if (url != null || objectKey != null) {
            content.put("url", url != null ? url : joinFileUrl(objectKey));
        }
        return content;
    }

    // ------------------------------------------------------------------ 工具

    private String senderName(ConversationEntity conv, int senderRole, Long senderUserId) {
        if (senderRole == 2) {
            RecruiterRow rec = conv.getRecruiterId() == null ? null : lookupMapper.selectRecruiterById(conv.getRecruiterId());
            if (rec != null) {
                if (StringUtils.hasText(rec.getRealName())) {
                    return rec.getRealName();
                }
                if (StringUtils.hasText(rec.getNickname())) {
                    return rec.getNickname();
                }
            }
            return "招聘者";
        }
        UserRow user = senderUserId == null ? null : lookupMapper.selectUser(senderUserId);
        if (user != null && StringUtils.hasText(user.getNickname())) {
            return user.getNickname();
        }
        return "求职者";
    }

    public static void afterCommit(Runnable r) {
        if (TransactionSynchronizationManager.isSynchronizationActive() && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        r.run();
                    } catch (Exception e) {
                        log.warn("afterCommit push failed: {}", e.getMessage(), e);
                    }
                }
            });
        } else {
            try {
                r.run();
            } catch (Exception e) {
                log.warn("push failed: {}", e.getMessage(), e);
            }
        }
    }

    private static String trimToNull(Object o) {
        if (o == null) {
            return null;
        }
        String s = String.valueOf(o).trim();
        return s.isEmpty() ? null : s;
    }

    private static long nzL(Long v) {
        return v == null ? 0L : v;
    }

    private static int nz(Integer v) {
        return v == null ? 0 : v;
    }

    public static Long parseLongObj(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number) {
            return ((Number) o).longValue();
        }
        String s = String.valueOf(o).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
