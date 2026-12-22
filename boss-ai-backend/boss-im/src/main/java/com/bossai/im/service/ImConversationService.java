package com.bossai.im.service;

import com.bossai.common.cache.CacheStore;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.im.dto.ConversationCreateRequest;
import com.bossai.im.dto.ExchangeRequest;
import com.bossai.im.dto.ExchangeRespondRequest;
import com.bossai.im.dto.SendMessageRequest;
import com.bossai.im.entity.ContactExchangeEntity;
import com.bossai.im.entity.ConversationEntity;
import com.bossai.im.entity.MessageEntity;
import com.bossai.im.entity.UserBlockEntity;
import com.bossai.im.mapper.*;
import com.bossai.im.mapper.row.*;
import com.bossai.im.ws.WsSessionRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImConversationService {

    private final ConversationMapper conversationMapper;
    private final MessageMapper messageMapper;
    private final ContactExchangeMapper contactExchangeMapper;
    private final UserBlockMapper userBlockMapper;
    private final LookupMapper lookupMapper;
    private final CacheStore cacheStore;
    private final ImSupport support;
    private final ImMessageService messageService;
    private final ApplicationClient applicationClient;
    private final WsSessionRegistry registry;
    private final PaymentClient paymentClient;

    @Value("${boss.im.contact-exchange-days:7}")
    private int contactExchangeDays;

    // ------------------------------------------------------------------ 发起 / 获取会话

    @Transactional
    public Map<String, Object> createConversation(Long userId, ConversationCreateRequest req) {
        if (req == null || req.getJobId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "jobId 不能为空");
        }
        Long jobId = req.getJobId();
        JobRow job = lookupMapper.selectJob(jobId);
        if (job == null || job.getStatus() == null || job.getStatus() != 2
                || (job.getExpireAt() != null && job.getExpireAt().isBefore(OffsetDateTime.now()))) {
            throw new BizException(ErrorCode.JOB_NOT_FOUND);
        }
        RecruiterRow myRecruiter = lookupMapper.selectRecruiterByUserId(userId);
        boolean recruiterInitiated = myRecruiter != null && myRecruiter.getId() != null
                && myRecruiter.getId().equals(job.getRecruiterId());
        Long seekerId;
        Long recruiterId;
        int initiatorRole;
        int source;
        if (recruiterInitiated) {
            if (req.getUserId() == null) {
                throw new BizException(ErrorCode.BAD_REQUEST, "招聘者发起沟通需提供求职者 userId");
            }
            if (req.getUserId().equals(userId)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "不能与自己沟通");
            }
            seekerId = req.getUserId();
            recruiterId = myRecruiter.getId();
            initiatorRole = 2;
            source = req.getSource() != null ? req.getSource() : 4;
        } else {
            seekerId = userId;
            recruiterId = job.getRecruiterId();
            initiatorRole = 1;
            source = req.getSource() != null ? req.getSource() : 3;
        }
        Long companyId = job.getCompanyId();
        CompanyRow company = lookupMapper.selectCompany(companyId);
        if (company == null || company.getVerifyStatus() == null || company.getVerifyStatus() != 2) {
            throw new BizException(ErrorCode.COMPANY_NOT_VERIFIED);
        }
        UserRow seeker = lookupMapper.selectUser(seekerId);
        if (seeker == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "求职者不存在");
        }
        RecruiterRow recruiter = lookupMapper.selectRecruiterById(recruiterId);
        if (recruiter == null) {
            throw new BizException(ErrorCode.JOB_NOT_FOUND, "职位招聘者不存在");
        }
        if (userBlockMapper.selectByUserAndBlocked(seekerId, recruiter.getUserId()) != null
                || userBlockMapper.selectByUserAndBlocked(recruiter.getUserId(), seekerId) != null) {
            throw new BizException(ErrorCode.IM_USER_BLOCKED);
        }
        String convKey = ImSupport.sha256Hex(jobId + ":" + seekerId + ":" + recruiterId);
        ConversationEntity conv = conversationMapper.selectByKey(convKey);
        if (conv == null) {
            conv = conversationMapper.selectByJobUserRecruiter(jobId, seekerId, recruiterId);
        }
        boolean created = false;
        if (conv == null) {
            if (initiatorRole == 1) {
                int limit = paymentClient.benefitInt(userId, 1, "chatDailyLimit",
                        support.configInt("limit.chat.apply.daily", 20));
                String day = LocalDate.now(ImSupport.ZONE).toString();
                long cnt = cacheStore.increment("boss:im:conv:limit:" + userId + ":" + day, 86400);
                if (cnt > limit) {
                    throw new BizException(ErrorCode.IM_CHAT_DAILY_LIMIT);
                }
            }
            conv = new ConversationEntity();
            conv.setConvKey(convKey);
            conv.setJobId(jobId);
            conv.setCompanyId(companyId);
            conv.setRecruiterId(recruiterId);
            conv.setUserId(seekerId);
            conv.setSource(source);
            conv.setUserLastReadSeq(0L);
            conv.setRecruiterLastReadSeq(0L);
            conv.setUserUnread(0);
            conv.setRecruiterUnread(0);
            conv.setContactStatus(0);
            conv.setStatus(0);
            conversationMapper.insert(conv);
            created = true;
            applicationClient.ensureApplication(jobId, seekerId, recruiterId, companyId, source);
            lookupMapper.incrementJobChatCount(jobId);
            Map<String, Object> card = new LinkedHashMap<>();
            card.put("jobId", String.valueOf(jobId));
            card.put("title", job.getTitle());
            card.put("salaryText", ImSupport.salaryText(job.getSalaryMin(), job.getSalaryMax(), job.getSalaryMonths()));
            card.put("companyName", company.getName());
            card.put("logo", company.getLogo());
            card.put("cityName", support.cityName(job.getCityCode()));
            messageService.appendMessage(conv, 0L, 3, 4, card, null, "[职位] " + job.getTitle());
        } else if (conv.getStatus() != null && conv.getStatus() == 2) {
            throw new BizException(ErrorCode.IM_USER_BLOCKED);
        }

        String greeting = req.getGreeting() == null ? null : req.getGreeting().trim();
        Map<String, Object> firstMessage = null;
        if (!created && (greeting == null || greeting.isEmpty())) {
            conv = conversationMapper.selectById(conv.getId());
            return buildCreateResult(conv, userId, null, false);
        }
        if (greeting == null || greeting.isEmpty()) {
            greeting = initiatorRole == 1
                    ? "您好，我对贵公司「" + job.getTitle() + "」的职位很感兴趣，希望能和您聊聊！"
                    : "您好，我们正在招聘「" + job.getTitle() + "」，方便聊聊吗？";
        }
        if (greeting.length() > 500) {
            greeting = greeting.substring(0, 500);
        }
        SendMessageRequest sm = new SendMessageRequest();
        sm.setClientMsgId(req.getClientMsgId());
        sm.setMsgType(1);
        Map<String, Object> textContent = new LinkedHashMap<>();
        textContent.put("text", greeting);
        sm.setContent(textContent);
        Map<String, Object> sendRes = messageService.sendMessage(userId, conv.getId(), sm, null);
        Object fm = sendRes.get("message");
        if (fm instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> cast = (Map<String, Object>) fm;
            firstMessage = cast;
        }
        conv = conversationMapper.selectById(conv.getId());
        return buildCreateResult(conv, userId, firstMessage, created);
    }

    private Map<String, Object> buildCreateResult(ConversationEntity conv, Long userId, Map<String, Object> firstMessage, boolean created) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("convId", String.valueOf(conv.getId()));
        res.put("conversation", conversationDetail(userId, conv.getId()));
        res.put("firstMessage", firstMessage);
        res.put("created", created);
        return res;
    }

    // ------------------------------------------------------------------ 会话列表 / 详情

    public Map<String, Object> listConversations(Long userId, String roleParam, Integer pageNum, Integer pageSize) {
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 100);
        boolean recruiterRole = "recruiter".equalsIgnoreCase(roleParam);
        int viewerRole = recruiterRole ? 2 : 1;
        List<ConversationEntity> rows;
        long total;
        if (recruiterRole) {
            RecruiterRow r = lookupMapper.selectRecruiterByUserId(userId);
            if (r == null) {
                rows = Collections.emptyList();
                total = 0;
            } else {
                total = conversationMapper.countRecruiterList(r.getId());
                rows = conversationMapper.selectRecruiterList(r.getId(), ps, (pn - 1) * ps);
            }
        } else {
            total = conversationMapper.countUserList(userId);
            rows = conversationMapper.selectUserList(userId, ps, (pn - 1) * ps);
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (ConversationEntity c : rows) {
            list.add(convSummaryForList(c, viewerRole));
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("list", list);
        res.put("total", total);
        res.put("pageNum", pn);
        res.put("pageSize", ps);
        res.put("hasMore", (long) pn * ps < total);
        return res;
    }

    private Map<String, Object> convSummaryForList(ConversationEntity c, int viewerRole) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("convId", String.valueOf(c.getId()));
        m.put("convKey", c.getConvKey());
        m.put("role", viewerRole == 1 ? "user" : "recruiter");
        m.put("peer", peerFor(c, viewerRole));
        JobRow job = lookupMapper.selectJob(c.getJobId());
        m.put("job", jobBrief(job, c.getJobId()));
        CompanyRow company = lookupMapper.selectCompany(c.getCompanyId());
        m.put("company", companyBrief(company, c.getCompanyId()));
        m.put("lastMsgPreview", c.getLastMsgPreview());
        m.put("lastMsgType", c.getLastMsgType());
        m.put("lastMsgTypeText", c.getLastMsgType() == null ? null : ImSupport.msgTypeText(c.getLastMsgType()));
        m.put("lastMsgAt", ImSupport.fmt(c.getLastMsgAt()));
        m.put("unread", viewerRole == 1 ? nz(c.getUserUnread()) : nz(c.getRecruiterUnread()));
        m.put("contactStatus", effectiveContactStatus(c));
        m.put("pinned", false);
        m.put("myLastReadSeq", viewerRole == 1 ? nzL(c.getUserLastReadSeq()) : nzL(c.getRecruiterLastReadSeq()));
        m.put("peerLastReadSeq", viewerRole == 1 ? nzL(c.getRecruiterLastReadSeq()) : nzL(c.getUserLastReadSeq()));
        m.put("userUnread", nz(c.getUserUnread()));
        m.put("recruiterUnread", nz(c.getRecruiterUnread()));
        m.put("createdAt", ImSupport.fmt(c.getCreatedAt()));
        return m;
    }

    public Map<String, Object> conversationDetail(Long userId, Long convId) {
        ConversationEntity conv = conversationMapper.selectById(convId);
        if (conv == null) {
            throw new BizException(ErrorCode.CONV_NOT_FOUND);
        }
        int role = support.requireRole(conv, userId);
        JobRow job = lookupMapper.selectJob(conv.getJobId());
        CompanyRow company = lookupMapper.selectCompany(conv.getCompanyId());
        ContactExchangeEntity latestEx = contactExchangeMapper.selectLatestByConv(convId);
        ContactExchangeEntity agreedEx = contactExchangeMapper.selectLatestAgreed(convId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("convId", String.valueOf(convId));
        m.put("convKey", conv.getConvKey());
        m.put("status", conv.getStatus());
        m.put("source", conv.getSource());
        m.put("role", role == 1 ? "user" : "recruiter");
        m.put("myRole", role);
        m.put("myUserId", String.valueOf(userId));
        m.put("job", jobBrief(job, conv.getJobId()));
        m.put("company", companyBrief(company, conv.getCompanyId()));
        m.put("peer", peerFor(conv, role));
        m.put("contactStatus", effectiveContactStatus(conv));
        m.put("contact", contactView(conv, agreedEx, role));
        m.put("latestExchange", latestEx == null ? null : exchangeView(latestEx, role));
        m.put("lastMsgPreview", conv.getLastMsgPreview());
        m.put("lastMsgType", conv.getLastMsgType());
        m.put("lastMsgAt", ImSupport.fmt(conv.getLastMsgAt()));
        m.put("userUnread", nz(conv.getUserUnread()));
        m.put("recruiterUnread", nz(conv.getRecruiterUnread()));
        m.put("userLastReadSeq", nzL(conv.getUserLastReadSeq()));
        m.put("recruiterLastReadSeq", nzL(conv.getRecruiterLastReadSeq()));
        m.put("myLastReadSeq", role == 1 ? nzL(conv.getUserLastReadSeq()) : nzL(conv.getRecruiterLastReadSeq()));
        m.put("peerLastReadSeq", role == 1 ? nzL(conv.getRecruiterLastReadSeq()) : nzL(conv.getUserLastReadSeq()));
        m.put("createdAt", ImSupport.fmt(conv.getCreatedAt()));
        return m;
    }

    private Map<String, Object> contactView(ConversationEntity conv, ContactExchangeEntity ex, int viewerRole) {
        if (ex == null || ex.getStatus() == null || ex.getStatus() != 2) {
            return null;
        }
        String phone;
        String wechat;
        if (ex.getRequesterRole() != null && viewerRole == ex.getRequesterRole()) {
            MessageEntity msg = messageMapper.selectContactMessage(conv.getId(), ex.getId());
            Map<String, Object> raw = msg == null ? new LinkedHashMap<>() : Frames.parseMap(msg.getContent());
            phone = support.safeDecrypt(str(raw.get("responderPhoneCipher")));
            wechat = support.safeDecrypt(str(raw.get("responderWechatCipher")));
        } else {
            phone = support.safeDecrypt(ex.getPhoneCipher());
            wechat = support.safeDecrypt(ex.getWechatCipher());
        }
        if (!StringUtils.hasText(phone) && !StringUtils.hasText(wechat)) {
            return null;
        }
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("phone", phone);
        c.put("wechat", wechat);
        c.put("agreedAt", ImSupport.fmt(ex.getRespondedAt()));
        c.put("exchangeId", String.valueOf(ex.getId()));
        return c;
    }

    public Map<String, Object> peerFor(ConversationEntity conv, int viewerRole) {
        Map<String, Object> peer = new LinkedHashMap<>();
        Long peerUserId;
        String name;
        String title;
        String avatar;
        OffsetDateTime lastActive = null;
        if (viewerRole == 1) {
            RecruiterRow r = lookupMapper.selectRecruiterById(conv.getRecruiterId());
            UserRow u = r == null ? null : lookupMapper.selectUser(r.getUserId());
            peerUserId = r == null ? null : r.getUserId();
            if (r == null && u == null) {
                peer.put("userId", null);
                peer.put("name", "招聘者");
                peer.put("title", null);
                peer.put("avatar", null);
                peer.put("online", false);
                peer.put("activeText", "离线");
                return peer;
            }
            if (r != null && StringUtils.hasText(r.getRealName())) {
                name = r.getRealName();
            } else if (r != null && StringUtils.hasText(r.getNickname())) {
                name = r.getNickname();
            } else {
                name = u == null ? "招聘者" : u.getNickname();
            }
            title = r == null ? null : r.getPositionTitle();
            avatar = r != null && StringUtils.hasText(r.getAvatar()) ? r.getAvatar() : (u == null ? null : u.getAvatar());
            lastActive = u == null ? null : (u.getLastActiveAt() != null ? u.getLastActiveAt() : u.getLastLoginAt());
        } else {
            UserRow u = lookupMapper.selectUser(conv.getUserId());
            peerUserId = conv.getUserId();
            if (u == null) {
                name = "求职者";
                title = null;
                avatar = null;
            } else {
                String real = support.safeDecrypt(u.getRealNameCipher());
                name = StringUtils.hasText(real) ? real : u.getNickname();
                title = "求职者";
                avatar = u.getAvatar();
                lastActive = u.getLastActiveAt() != null ? u.getLastActiveAt() : u.getLastLoginAt();
            }
        }
        boolean online = registry.isOnline(peerUserId);
        peer.put("userId", peerUserId == null ? null : String.valueOf(peerUserId));
        peer.put("name", name);
        peer.put("title", title);
        peer.put("avatar", avatar);
        peer.put("online", online);
        peer.put("activeText", ImSupport.activeText(online, lastActive));
        return peer;
    }

    public Map<String, Object> jobBrief(JobRow job, Long jobId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("jobId", String.valueOf(jobId));
        if (job == null) {
            m.put("title", "职位已删除");
            m.put("salaryText", null);
            m.put("status", null);
            m.put("cityName", null);
            return m;
        }
        m.put("title", job.getTitle());
        m.put("salaryText", ImSupport.salaryText(job.getSalaryMin(), job.getSalaryMax(), job.getSalaryMonths()));
        m.put("status", job.getStatus());
        m.put("cityName", support.cityName(job.getCityCode()));
        return m;
    }

    public Map<String, Object> companyBrief(CompanyRow company, Long companyId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("companyId", String.valueOf(companyId));
        if (company == null) {
            m.put("name", "企业已注销");
            m.put("logo", null);
            m.put("verifyStatus", null);
            return m;
        }
        m.put("name", company.getName());
        m.put("shortName", company.getShortName());
        m.put("logo", company.getLogo());
        m.put("verifyStatus", company.getVerifyStatus());
        return m;
    }

    private int effectiveContactStatus(ConversationEntity conv) {
        int cs = nz(conv.getContactStatus());
        if (cs != 1) {
            return cs;
        }
        ContactExchangeEntity pending = contactExchangeMapper.selectPending(conv.getId());
        if (pending == null) {
            return cs;
        }
        return ImMessageService.effectiveExchangeStatus(pending);
    }

    // ------------------------------------------------------------------ 未读汇总

    public Map<String, Object> unreadSummary(Long userId) {
        long userUnread = conversationMapper.sumUserUnread(userId);
        long userConv = conversationMapper.countUserUnreadConv(userId);
        long recruiterUnread = 0;
        long recruiterConv = 0;
        RecruiterRow r = lookupMapper.selectRecruiterByUserId(userId);
        if (r != null) {
            recruiterUnread = conversationMapper.sumRecruiterUnread(r.getId());
            recruiterConv = conversationMapper.countRecruiterUnreadConv(r.getId());
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalUnread", (int) (userUnread + recruiterUnread));
        m.put("convUnread", (int) (userConv + recruiterConv));
        m.put("userUnread", (int) userUnread);
        m.put("userConvUnread", (int) userConv);
        m.put("recruiterUnread", (int) recruiterUnread);
        m.put("recruiterConvUnread", (int) recruiterConv);
        if (r != null) {
            m.put("recruiterId", String.valueOf(r.getId()));
        }
        return m;
    }

    // ------------------------------------------------------------------ 拉黑

    public Map<String, Object> block(Long userId, Long targetUserId) {
        if (targetUserId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "targetUserId 不能为空");
        }
        if (userId.equals(targetUserId)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不能拉黑自己");
        }
        UserRow target = lookupMapper.selectUser(targetUserId);
        if (target == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        if (userBlockMapper.selectByUserAndBlocked(userId, targetUserId) == null) {
            UserBlockEntity b = new UserBlockEntity();
            b.setUserId(userId);
            b.setBlockedUserId(targetUserId);
            b.setCreatedAt(OffsetDateTime.now());
            userBlockMapper.insert(b);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", String.valueOf(targetUserId));
        m.put("blocked", true);
        return m;
    }

    public Map<String, Object> unblock(Long userId, Long targetUserId) {
        if (targetUserId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "targetUserId 不能为空");
        }
        userBlockMapper.deleteByUserAndBlocked(userId, targetUserId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", String.valueOf(targetUserId));
        m.put("blocked", false);
        return m;
    }

    public Map<String, Object> listBlocks(Long userId, Integer pageNum, Integer pageSize) {
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 100);
        long total = userBlockMapper.countByUser(userId);
        List<BlockRow> rows = userBlockMapper.selectBlockList(userId, ps, (pn - 1) * ps);
        List<Map<String, Object>> list = new ArrayList<>();
        for (BlockRow b : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(b.getId()));
            m.put("userId", String.valueOf(b.getBlockedUserId()));
            m.put("nickname", b.getNickname());
            m.put("avatar", b.getAvatar());
            m.put("createdAt", ImSupport.fmt(b.getCreatedAt()));
            list.add(m);
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("list", list);
        res.put("total", total);
        res.put("pageNum", pn);
        res.put("pageSize", ps);
        res.put("hasMore", (long) pn * ps < total);
        return res;
    }

    // ------------------------------------------------------------------ 联系方式交换

    @Transactional
    public Map<String, Object> initiateExchange(Long userId, Long convId, ExchangeRequest req) {
        ConversationEntity conv = conversationMapper.selectForUpdate(convId);
        if (conv == null) {
            throw new BizException(ErrorCode.CONV_NOT_FOUND);
        }
        int role = support.requireRole(conv, userId);
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        String phone = trimToNull(req.getPhone());
        String wechat = trimToNull(req.getWechat());
        if (phone == null && wechat == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请至少填写手机号或微信号");
        }
        validateContact(phone, wechat);
        Long peerUserId = support.peerUserId(conv, role);
        if (peerUserId == null) {
            throw new BizException(ErrorCode.CONV_NOT_FOUND);
        }
        if (userBlockMapper.selectByUserAndBlocked(peerUserId, userId) != null
                || userBlockMapper.selectByUserAndBlocked(userId, peerUserId) != null) {
            throw new BizException(ErrorCode.IM_USER_BLOCKED);
        }
        int limit = paymentClient.benefitInt(userId, role, "contactExchangeDaily",
                support.configInt("limit.contact.exchange.daily", 5));
        int used = contactExchangeMapper.countTodayByRequester(userId);
        if (used >= limit) {
            throw new BizException(ErrorCode.CONTACT_EXCHANGE_DAILY_LIMIT);
        }
        ContactExchangeEntity pending = contactExchangeMapper.selectPending(convId);
        if (pending != null) {
            if (ImMessageService.effectiveExchangeStatus(pending) == 1) {
                throw new BizException(ErrorCode.CONTACT_EXCHANGE_STATUS_INVALID, "已有待处理的联系方式交换申请");
            }
            contactExchangeMapper.updateStatus(pending.getId(), 4);
        }
        OffsetDateTime now = OffsetDateTime.now();
        ContactExchangeEntity ex = new ContactExchangeEntity();
        ex.setConvId(convId);
        ex.setRequesterId(userId);
        ex.setRequesterRole(role);
        ex.setPhoneCipher(support.encrypt(phone));
        ex.setWechatCipher(support.encrypt(wechat));
        ex.setStatus(1);
        if (req.getRemark() != null) {
            String remark = req.getRemark().trim();
            ex.setRemark(remark.length() > 255 ? remark.substring(0, 255) : remark);
        }
        ex.setCreatedAt(now);
        ex.setExpireAt(now.plusDays(contactExchangeDays));
        contactExchangeMapper.insert(ex);
        conversationMapper.updateContactStatus(convId, 1);
        conv.setContactStatus(1);

        Map<String, Object> content = new LinkedHashMap<>();
        content.put("exchangeId", String.valueOf(ex.getId()));
        content.put("requesterRole", role);
        final MessageEntity msg = messageService.appendMessage(conv, userId, role, 6, content, null, "[联系方式交换]");

        final ConversationEntity fConv = conv;
        final ContactExchangeEntity fEx = ex;
        final int fRole = role;
        final int otherRole = role == 1 ? 2 : 1;
        ImMessageService.afterCommit(() -> {
            Map<String, Object> summary = messageService.conversationSummary(fConv);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("convId", String.valueOf(convId));
            data.put("exchange", exchangeView(fEx, otherRole));
            data.put("message", messageService.messageMap(msg, fConv, peerUserId, otherRole));
            data.put("conversation", summary);
            boolean delivered = registry.pushToUser(peerUserId, Frames.of("CONTACT_EXCHANGE", data));
            if (!delivered) {
                log.info("[IM] offline contact-exchange convId={}, exchangeId={}, receiverId={}", convId, fEx.getId(), peerUserId);
            }
            Map<String, Object> selfData = new LinkedHashMap<>();
            selfData.put("message", messageService.messageMap(msg, fConv, userId, fRole));
            selfData.put("conversation", summary);
            selfData.put("self", true);
            registry.pushToUser(userId, Frames.of("MSG_PUSH", selfData));
        });

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("exchange", exchangeView(ex, role));
        res.put("message", messageService.messageMap(msg, conv, userId, role));
        return res;
    }

    @Transactional
    public Map<String, Object> respondExchange(Long userId, Long exchangeId, ExchangeRespondRequest req) {
        ContactExchangeEntity ex = exchangeId == null ? null : contactExchangeMapper.selectById(exchangeId);
        if (ex == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "联系方式交换申请不存在");
        }
        ConversationEntity conv = conversationMapper.selectForUpdate(ex.getConvId());
        if (conv == null) {
            throw new BizException(ErrorCode.CONV_NOT_FOUND);
        }
        int role = support.requireRole(conv, userId);
        if (ex.getRequesterRole() != null && role == ex.getRequesterRole()) {
            throw new BizException(ErrorCode.CONTACT_EXCHANGE_STATUS_INVALID, "不能处理自己发起的申请");
        }
        int eff = ImMessageService.effectiveExchangeStatus(ex);
        if (eff != 1) {
            if (eff == 4) {
                contactExchangeMapper.updateStatus(ex.getId(), 4);
                conversationMapper.updateContactStatus(conv.getId(), 4);
                conv.setContactStatus(4);
            }
            throw new BizException(ErrorCode.CONTACT_EXCHANGE_STATUS_INVALID, eff == 4 ? "该申请已过期" : "该申请已处理");
        }
        if (req == null || req.getAgree() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请指定是否同意");
        }
        boolean agree = req.getAgree();
        String phone = trimToNull(req.getPhone());
        String wechat = trimToNull(req.getWechat());
        if (agree) {
            if (phone == null && wechat == null) {
                throw new BizException(ErrorCode.BAD_REQUEST, "同意交换时请至少填写自己的手机号或微信号");
            }
            validateContact(phone, wechat);
            ex.setStatus(2);
        } else {
            ex.setStatus(3);
        }
        ex.setRespondedAt(OffsetDateTime.now());
        contactExchangeMapper.updateById(ex);
        conversationMapper.updateContactStatus(conv.getId(), ex.getStatus());
        conv.setContactStatus(ex.getStatus());

        MessageEntity msg = messageMapper.selectContactMessage(conv.getId(), ex.getId());
        if (msg != null) {
            Map<String, Object> raw = Frames.parseMap(msg.getContent());
            raw.put("status", ex.getStatus());
            if (agree) {
                if (phone != null) {
                    raw.put("responderPhoneCipher", support.encrypt(phone));
                }
                if (wechat != null) {
                    raw.put("responderWechatCipher", support.encrypt(wechat));
                }
            }
            String json = Frames.json(raw);
            messageMapper.updateContent(msg.getId(), json);
            msg.setContent(json);
        }

        final ConversationEntity fConv = conv;
        final ContactExchangeEntity fEx = ex;
        final MessageEntity fMsg = msg;
        final int fRole = role;
        final int otherRole = role == 1 ? 2 : 1;
        final Long fUserId = userId;
        ImMessageService.afterCommit(() -> {
            Map<String, Object> summary = messageService.conversationSummary(fConv);
            if (fMsg != null) {
                Long requesterUser = support.peerUserId(fConv, fRole);
                pushExchangeUpdates(requesterUser, fMsg, fConv, otherRole, fEx, summary);
                pushExchangeUpdates(fUserId, fMsg, fConv, fRole, fEx, summary);
            }
        });

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("exchange", exchangeView(ex, role));
        res.put("message", msg == null ? null : messageService.messageMap(msg, conv, userId, role));
        return res;
    }

    private void pushExchangeUpdates(Long targetUserId, MessageEntity msg, ConversationEntity conv, int viewerRole,
                                     ContactExchangeEntity ex, Map<String, Object> summary) {
        if (targetUserId == null) {
            return;
        }
        Map<String, Object> msgView = messageService.messageMap(msg, conv, targetUserId, viewerRole);
        Map<String, Object> upd = new LinkedHashMap<>();
        upd.put("message", msgView);
        registry.pushToUser(targetUserId, Frames.of("MSG_UPDATE", upd));
        Map<String, Object> exData = new LinkedHashMap<>();
        exData.put("convId", String.valueOf(conv.getId()));
        exData.put("exchange", exchangeView(ex, viewerRole));
        exData.put("message", msgView);
        exData.put("conversation", summary);
        registry.pushToUser(targetUserId, Frames.of("CONTACT_EXCHANGE", exData));
        registry.pushToUser(targetUserId, Frames.of("CONV_UPDATE", ImMessageService.convUpdateData(summary)));
    }

    public Map<String, Object> exchangeView(ContactExchangeEntity ex, int viewerRole) {
        if (ex == null) {
            return null;
        }
        int status = ImMessageService.effectiveExchangeStatus(ex);
        boolean isRequester = ex.getRequesterRole() != null && viewerRole == ex.getRequesterRole();
        String reqPhone = support.safeDecrypt(ex.getPhoneCipher());
        String reqWechat = support.safeDecrypt(ex.getWechatCipher());
        String phone;
        String wechat;
        if (status == 2) {
            if (isRequester) {
                MessageEntity msg = messageMapper.selectContactMessage(ex.getConvId(), ex.getId());
                Map<String, Object> raw = msg == null ? new LinkedHashMap<>() : Frames.parseMap(msg.getContent());
                phone = support.safeDecrypt(str(raw.get("responderPhoneCipher")));
                wechat = support.safeDecrypt(str(raw.get("responderWechatCipher")));
            } else {
                phone = reqPhone;
                wechat = reqWechat;
            }
        } else {
            phone = ImSupport.maskPhone(reqPhone);
            wechat = ImSupport.maskWechat(reqWechat);
        }
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("id", String.valueOf(ex.getId()));
        v.put("exchangeId", String.valueOf(ex.getId()));
        v.put("convId", String.valueOf(ex.getConvId()));
        v.put("requesterId", String.valueOf(ex.getRequesterId()));
        v.put("requesterRole", ex.getRequesterRole());
        v.put("isRequester", isRequester);
        v.put("status", status);
        v.put("remark", ex.getRemark());
        v.put("phone", phone);
        v.put("wechat", wechat);
        v.put("createdAt", ImSupport.fmt(ex.getCreatedAt()));
        v.put("respondedAt", ImSupport.fmt(ex.getRespondedAt()));
        v.put("expireAt", ImSupport.fmt(ex.getExpireAt()));
        return v;
    }

    private void validateContact(String phone, String wechat) {
        if (phone != null && !phone.matches("^1[3-9]\\d{9}$")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "手机号格式不正确");
        }
        if (wechat != null && (wechat.length() < 2 || wechat.length() > 64)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "微信号长度应为 2-64 个字符");
        }
    }

    // ------------------------------------------------------------------ 工具

    private static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static long nzL(Long v) {
        return v == null ? 0L : v;
    }

    private static int nz(Integer v) {
        return v == null ? 0 : v;
    }
}
