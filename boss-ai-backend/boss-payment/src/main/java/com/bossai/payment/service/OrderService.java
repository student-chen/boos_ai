package com.bossai.payment.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.web.UserContext;
import com.bossai.payment.dto.CreateOrderRequest;
import com.bossai.payment.dto.PayOrderRequest;
import com.bossai.payment.entity.PayMembershipEntity;
import com.bossai.payment.entity.PayOrderEntity;
import com.bossai.payment.entity.PayPackageEntity;
import com.bossai.payment.entity.PayRefundEntity;
import com.bossai.payment.mapper.MembershipMapper;
import com.bossai.payment.mapper.OrderMapper;
import com.bossai.payment.mapper.PackageMapper;
import com.bossai.payment.mapper.RefundMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OrderService {

    private static final Map<String, Integer> ASSET_GRANT_KEYS = new LinkedHashMap<>();

    static {
        ASSET_GRANT_KEYS.put("coin", PaySupport.ASSET_COIN);
        ASSET_GRANT_KEYS.put("resumeDownload", PaySupport.ASSET_DOWNLOAD_VOUCHER);
        ASSET_GRANT_KEYS.put("downloadVoucher", PaySupport.ASSET_DOWNLOAD_VOUCHER);
        ASSET_GRANT_KEYS.put("resumeDownloadVoucher", PaySupport.ASSET_DOWNLOAD_VOUCHER);
        ASSET_GRANT_KEYS.put("topCard", PaySupport.ASSET_TOP_CARD);
        ASSET_GRANT_KEYS.put("urgentCard", PaySupport.ASSET_URGENT_CARD);
        ASSET_GRANT_KEYS.put("refreshCard", PaySupport.ASSET_REFRESH_CARD);
    }

    private final OrderMapper orderMapper;
    private final PackageMapper packageMapper;
    private final MembershipMapper membershipMapper;
    private final RefundMapper refundMapper;
    private final AssetService assetService;
    private final ConfigService configService;
    private final NotificationClient notificationClient;
    private final PayChannelRouter channelRouter;

    @Value("${boss.payment.mock-enabled:true}")
    private boolean mockEnabled;

    @Value("${boss.payment.order-expire-minutes:30}")
    private int defaultExpireMinutes;

    public boolean mockEnabledNow() {
        return mockEnabled && configService.boolVal("pay.mock.enabled", true);
    }

    private int expireMinutes() {
        int m = configService.intVal("order.expire.minutes", defaultExpireMinutes);
        return m <= 0 ? defaultExpireMinutes : m;
    }

    private void validateChannel(int channel) {
        if (channel == PaySupport.CHANNEL_MOCK) {
            if (!mockEnabledNow()) {
                throw new BizException(ErrorCode.PAY_CHANNEL_UNSUPPORTED, "Mock 支付未开启");
            }
            return;
        }
        if (channel == PaySupport.CHANNEL_WECHAT || channel == PaySupport.CHANNEL_ALIPAY
                || channel == PaySupport.CHANNEL_APPLE || channel == PaySupport.CHANNEL_OFFLINE) {
            channelRouter.ensureAvailable(channel);
            return;
        }
        throw new BizException(ErrorCode.PAY_CHANNEL_UNSUPPORTED, "不支持的支付渠道: " + channel);
    }

    public Map<String, Object> create(Long userId, String idemKey, CreateOrderRequest req, String clientIp) {
        if (!StringUtils.hasText(idemKey)) {
            throw new BizException(ErrorCode.MISSING_HEADER, "缺少必要请求头: Idempotency-Key");
        }
        String key = idemKey.trim();
        if (key.length() > 64) {
            throw new BizException(ErrorCode.BAD_REQUEST, "Idempotency-Key 长度不能超过 64");
        }
        if (req == null || req.getPackageId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "packageId 不能为空");
        }
        int quantity = req.getQuantity() == null ? 1 : req.getQuantity();
        if (quantity < 1 || quantity > 99) {
            throw new BizException(ErrorCode.BAD_REQUEST, "购买数量需在 1-99 之间");
        }
        PayOrderEntity exist = orderMapper.selectByIdem(userId, key);
        if (exist != null) {
            refreshExpired(exist);
            return createResp(exist, true);
        }
        PayPackageEntity pkg = packageMapper.selectById(req.getPackageId());
        if (pkg == null || pkg.getStatus() == null || pkg.getStatus() != 0) {
            throw new BizException(ErrorCode.PACKAGE_NOT_FOUND);
        }
        int pkgUserType = pkg.getUserType() == null ? 1 : pkg.getUserType();
        if (pkgUserType == 2 && !UserContext.hasRole("RECRUITER")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "当前账号非招聘者身份，无法购买该商品");
        }
        int channel;
        if (req.getPayChannel() == null) {
            channel = mockEnabledNow() ? PaySupport.CHANNEL_MOCK : PaySupport.CHANNEL_WECHAT;
        } else {
            channel = req.getPayChannel();
        }
        validateChannel(channel);

        OffsetDateTime now = OffsetDateTime.now();
        int unitOriginal = pkg.getOriginalPrice() != null && pkg.getOriginalPrice() > 0 ? pkg.getOriginalPrice() : pkg.getPrice();
        int unitPay = pkg.getPrice() == null ? 0 : pkg.getPrice();
        int originalAmount = unitOriginal * quantity;
        int payAmount = unitPay * quantity;
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("packageId", pkg.getId());
        snap.put("code", pkg.getCode());
        snap.put("name", pkg.getName());
        snap.put("userType", pkg.getUserType());
        snap.put("packageType", pkg.getPackageType());
        snap.put("price", pkg.getPrice());
        snap.put("originalPrice", pkg.getOriginalPrice());
        snap.put("durationDays", pkg.getDurationDays());
        snap.put("packageQuantity", pkg.getQuantity());
        snap.put("grantConfig", PaySupport.parseMap(pkg.getGrantConfig()));
        snap.put("icon", pkg.getIcon());
        snap.put("description", pkg.getDescription());

        PayOrderEntity order = new PayOrderEntity();
        order.setOrderNo(PaySupport.genNo("BX"));
        order.setUserId(userId);
        order.setUserRole(pkgUserType);
        order.setPackageId(pkg.getId());
        order.setPackageSnapshot(PaySupport.toJson(snap));
        order.setQuantity(quantity);
        order.setOriginalAmount(originalAmount);
        order.setDiscountAmount(Math.max(0, originalAmount - payAmount));
        order.setPayAmount(payAmount);
        order.setPayChannel(channel);
        order.setStatus(PaySupport.ORDER_PENDING);
        order.setExpireAt(now.plusMinutes(expireMinutes()));
        order.setClientIp(PaySupport.truncate(clientIp, 64));
        order.setIdempotencyKey(key);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        Map<String, Object> preParams = payParams(order);
        try {
            orderMapper.insert(order);
        } catch (DuplicateKeyException e) {
            PayOrderEntity dup = orderMapper.selectByIdem(userId, key);
            if (dup != null) {
                refreshExpired(dup);
                return createResp(dup, true);
            }
            throw e;
        }
        return createResp(order, false, preParams);
    }

    public Map<String, Object> getOrder(Long userId, String orderNo) {
        PayOrderEntity order = requireOwned(userId, orderNo);
        refreshExpired(order);
        Map<String, Object> out = orderItem(order, true, isPayable(order) && isMockOrder(order));
        List<PayRefundEntity> refunds = refundMapper.selectByOrderNo(order.getOrderNo());
        List<Map<String, Object>> refundViews = new ArrayList<>();
        for (PayRefundEntity r : refunds) {
            refundViews.add(RefundService.toVO(r, null));
        }
        out.put("refunds", refundViews);
        return out;
    }

    public Map<String, Object> pay(Long userId, String orderNo, PayOrderRequest req) {
        PayOrderEntity order = requireOwned(userId, orderNo);
        refreshExpired(order);
        if (order.getStatus() == PaySupport.ORDER_PAID) {
            throw new BizException(ErrorCode.ORDER_ALREADY_PAID, "订单已支付，请勿重复支付");
        }
        if (order.getStatus() != PaySupport.ORDER_PENDING && order.getStatus() != PaySupport.ORDER_FAILED) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "当前订单状态不可支付：" + PaySupport.orderStatusText(order.getStatus()));
        }
        int channel = req != null && req.getPayChannel() != null
                ? req.getPayChannel()
                : (order.getPayChannel() == null ? PaySupport.CHANNEL_MOCK : order.getPayChannel());
        validateChannel(channel);
        OffsetDateTime now = OffsetDateTime.now();
        order.setPayChannel(channel);
        order.setStatus(PaySupport.ORDER_PENDING);
        order.setExpireAt(now.plusMinutes(expireMinutes()));
        order.setUpdatedAt(now);
        Map<String, Object> params = payParams(order);
        orderMapper.updateById(order);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderNo", order.getOrderNo());
        out.put("status", PaySupport.ORDER_PENDING);
        out.put("statusText", PaySupport.orderStatusText(PaySupport.ORDER_PENDING));
        out.put("payChannel", channel);
        out.put("payChannelText", PaySupport.channelText(channel));
        out.put("payAmount", order.getPayAmount());
        out.put("expireAt", PaySupport.fmt(order.getExpireAt()));
        out.put("payParams", params);
        return out;
    }

    public Map<String, Object> cancel(Long userId, String orderNo) {
        PayOrderEntity order = requireOwned(userId, orderNo);
        refreshExpired(order);
        if (order.getStatus() == PaySupport.ORDER_CANCELLED) {
            return simpleOrderState(order);
        }
        if (order.getStatus() != PaySupport.ORDER_PENDING) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "当前订单状态不可取消：" + PaySupport.orderStatusText(order.getStatus()));
        }
        int rows = orderMapper.casCancel(order.getId());
        if (rows == 0) {
            PayOrderEntity fresh = orderMapper.selectById(order.getId());
            if (fresh != null && fresh.getStatus() == PaySupport.ORDER_CANCELLED) {
                return simpleOrderState(fresh);
            }
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "订单状态已变更，请刷新重试");
        }
        order.setStatus(PaySupport.ORDER_CANCELLED);
        return simpleOrderState(order);
    }

    public Map<String, Object> myOrders(Long userId, Integer status, Integer userRole, Integer pageNum, Integer pageSize) {
        if (status != null && (status < 0 || status > 5)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "status 仅支持 0-5");
        }
        if (userRole != null && userRole != 1 && userRole != 2) {
            throw new BizException(ErrorCode.BAD_REQUEST, "userRole 仅支持 1(求职者)/2(招聘者)");
        }
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 100);
        QueryWrapper<PayOrderEntity> qw = new QueryWrapper<>();
        qw.eq("user_id", userId);
        if (userRole != null) {
            qw.eq("user_role", userRole);
        }
        if (status != null) {
            qw.eq("status", status);
        }
        qw.orderByDesc("created_at", "id");
        Page<PayOrderEntity> res = orderMapper.selectPage(new Page<>(pn, ps), qw);
        List<Map<String, Object>> list = new ArrayList<>();
        for (PayOrderEntity o : res.getRecords()) {
            if (o.getStatus() != null && o.getStatus() == PaySupport.ORDER_PENDING) {
                refreshExpired(o);
            }
            list.add(orderItem(o, false, isPayable(o) && isMockOrder(o)));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("list", list);
        out.put("total", res.getTotal());
        out.put("pageNum", pn);
        out.put("pageSize", ps);
        out.put("hasMore", (long) pn * ps < res.getTotal());
        return out;
    }

    public Map<String, Object> payResult(Long userId, String orderNo) {
        PayOrderEntity order = requireOwned(userId, orderNo);
        refreshExpired(order);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderNo", order.getOrderNo());
        out.put("status", order.getStatus());
        out.put("statusText", PaySupport.orderStatusText(order.getStatus()));
        out.put("result", PaySupport.orderResultText(order.getStatus()));
        out.put("payAmount", order.getPayAmount());
        out.put("payChannel", order.getPayChannel());
        out.put("payChannelText", PaySupport.channelText(order.getPayChannel()));
        out.put("paidAt", PaySupport.fmt(order.getPaidAt()));
        out.put("payNo", order.getPayNo());
        out.put("expireAt", PaySupport.fmt(order.getExpireAt()));
        if (isPayable(order) && isMockOrder(order)) {
            out.put("payParams", payParams(order));
        }
        return out;
    }

    /** 支付回调：mock 走本地模拟；wechat/alipay/offline 走渠道适配器验签，幂等 */
    @Transactional
    public Map<String, Object> callback(String channel, String orderNo, String result) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("orderNo", orderNo);
        body.put("result", result);
        return callback(channel, body);
    }

    @Transactional
    public Map<String, Object> callback(String channel, Map<String, Object> body) {
        if (!StringUtils.hasText(channel)) {
            throw new BizException(ErrorCode.PAY_CHANNEL_UNSUPPORTED, "缺少支付渠道");
        }
        String ch = channel.trim().toLowerCase(java.util.Locale.ROOT);
        Map<String, Object> b = body == null ? new LinkedHashMap<>() : body;
        if ("mock".equals(ch)) {
            if (!mockEnabledNow()) {
                throw new BizException(ErrorCode.PAY_CHANNEL_UNSUPPORTED, "Mock 支付未开启");
            }
            String orderNo = b.get("orderNo") == null ? null : String.valueOf(b.get("orderNo")).trim();
            String result = b.get("result") == null ? null : String.valueOf(b.get("result")).trim();
            if (!StringUtils.hasText(orderNo)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "orderNo 不能为空");
            }
            PayOrderEntity order = orderMapper.selectByOrderNo(orderNo);
            if (order == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
            }
            if (order.getPayChannel() == null || order.getPayChannel() != PaySupport.CHANNEL_MOCK) {
                throw new BizException(ErrorCode.PAY_CHANNEL_UNSUPPORTED, "订单非 Mock 渠道订单，不能使用 Mock 回调");
            }
            boolean success = !("fail".equalsIgnoreCase(result) || "failed".equalsIgnoreCase(result));
            if (success) {
                return doPaid(order, PaySupport.CHANNEL_MOCK, PaySupport.genNo("MOCK"));
            }
            return doFailed(order);
        }
        PayChannelRouter.PayCallback cb = channelRouter.verifyCallback(ch, b);
        PayOrderEntity order = orderMapper.selectByOrderNo(cb.orderNo);
        if (order == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        if (order.getPayChannel() == null || order.getPayChannel() != cb.channel) {
            throw new BizException(ErrorCode.BAD_REQUEST, "回调渠道与订单下单渠道不一致");
        }
        if (cb.amount != null && order.getPayAmount() != null && !cb.amount.equals(order.getPayAmount())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "回调金额与订单金额不一致");
        }
        if (cb.success) {
            String payNo = StringUtils.hasText(cb.tradeNo)
                    ? PaySupport.truncate(cb.tradeNo, 64) : PaySupport.genNo("PAY");
            return doPaid(order, cb.channel, payNo);
        }
        return doFailed(order);
    }

    private Map<String, Object> doPaid(PayOrderEntity order, int payChannel, String payNo) {
        if (order.getStatus() == PaySupport.ORDER_PAID) {
            return dupPaidResp(order);
        }
        refreshExpired(order);
        if (order.getStatus() != PaySupport.ORDER_PENDING && order.getStatus() != PaySupport.ORDER_FAILED) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "当前订单状态不可支付：" + PaySupport.orderStatusText(order.getStatus()));
        }
        OffsetDateTime now = OffsetDateTime.now();
        int rows = orderMapper.casPaid(order.getId(), payNo, now, payChannel);
        if (rows == 0) {
            PayOrderEntity fresh = orderMapper.selectById(order.getId());
            if (fresh != null && fresh.getStatus() == PaySupport.ORDER_PAID) {
                return dupPaidResp(fresh);
            }
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "订单状态已变更，请刷新重试");
        }
        order.setStatus(PaySupport.ORDER_PAID);
        order.setPayNo(payNo);
        order.setPaidAt(now);
        order.setPayChannel(payChannel);
        List<Map<String, Object>> granted = grantBenefits(order);
        String packageName = snapshotName(order);
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("packageName", packageName);
        vars.put("orderNo", order.getOrderNo());
        vars.put("payAmount", PaySupport.yuan(order.getPayAmount()));
        vars.put("amount", PaySupport.yuan(order.getPayAmount()));
        notificationClient.sendAfterCommit("PAY_SUCCESS", order.getUserId(), order.getUserRole(),
                Arrays.asList(1, 2), vars, "order", order.getOrderNo());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("duplicated", false);
        out.put("orderNo", order.getOrderNo());
        out.put("status", PaySupport.ORDER_PAID);
        out.put("statusText", PaySupport.orderStatusText(PaySupport.ORDER_PAID));
        out.put("payNo", payNo);
        out.put("paidAt", PaySupport.fmt(now));
        out.put("granted", granted);
        return out;
    }

    private Map<String, Object> doFailed(PayOrderEntity order) {
        if (order.getStatus() == PaySupport.ORDER_PAID) {
            throw new BizException(ErrorCode.ORDER_ALREADY_PAID, "订单已支付，无法置为支付失败");
        }
        if (order.getStatus() == PaySupport.ORDER_FAILED) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", false);
            out.put("duplicated", true);
            out.put("orderNo", order.getOrderNo());
            out.put("status", PaySupport.ORDER_FAILED);
            out.put("statusText", PaySupport.orderStatusText(PaySupport.ORDER_FAILED));
            return out;
        }
        refreshExpired(order);
        if (order.getStatus() != PaySupport.ORDER_PENDING) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "当前订单状态不可置为支付失败：" + PaySupport.orderStatusText(order.getStatus()));
        }
        int rows = orderMapper.casPayFailed(order.getId());
        if (rows == 0) {
            PayOrderEntity fresh = orderMapper.selectById(order.getId());
            if (fresh != null && fresh.getStatus() == PaySupport.ORDER_FAILED) {
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("success", false);
                out.put("duplicated", true);
                out.put("orderNo", fresh.getOrderNo());
                out.put("status", PaySupport.ORDER_FAILED);
                out.put("statusText", PaySupport.orderStatusText(PaySupport.ORDER_FAILED));
                return out;
            }
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "订单状态已变更，请刷新重试");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", false);
        out.put("duplicated", false);
        out.put("orderNo", order.getOrderNo());
        out.put("status", PaySupport.ORDER_FAILED);
        out.put("statusText", PaySupport.orderStatusText(PaySupport.ORDER_FAILED));
        return out;
    }

    private Map<String, Object> dupPaidResp(PayOrderEntity order) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("duplicated", true);
        out.put("orderNo", order.getOrderNo());
        out.put("status", PaySupport.ORDER_PAID);
        out.put("statusText", PaySupport.orderStatusText(PaySupport.ORDER_PAID));
        out.put("payNo", order.getPayNo());
        out.put("paidAt", PaySupport.fmt(order.getPaidAt()));
        return out;
    }

    /** 发放订单权益：会员开通/续期 + 资产入账，均基于订单快照 */
    private List<Map<String, Object>> grantBenefits(PayOrderEntity order) {
        List<Map<String, Object>> granted = new ArrayList<>();
        Map<String, Object> snap = PaySupport.parseMap(order.getPackageSnapshot());
        String pkgName = snapshotName(order);
        int qty = order.getQuantity() == null ? 1 : order.getQuantity();
        Integer pkgType = PaySupport.mapInt(snap, "packageType");
        Map<String, Object> grants = nestedMap(snap.get("grantConfig"));
        OffsetDateTime now = OffsetDateTime.now();
        if (pkgType != null && pkgType == PaySupport.PKG_VIP) {
            Integer dur = PaySupport.mapInt(snap, "durationDays");
            int days = (dur == null ? 0 : dur) * qty;
            if (days > 0) {
                PayMembershipEntity active = membershipMapper.selectActive(order.getUserId(), order.getUserRole());
                Map<String, Object> r = new LinkedHashMap<>();
                if (active != null) {
                    OffsetDateTime base = active.getEndAt() != null && active.getEndAt().isAfter(now) ? active.getEndAt() : now;
                    active.setEndAt(base.plusDays(days));
                    active.setPackageId(order.getPackageId());
                    active.setOrderId(order.getId());
                    active.setUpdatedAt(now);
                    membershipMapper.updateById(active);
                    r.put("type", "membership");
                    r.put("action", "extend");
                    r.put("days", days);
                    r.put("level", active.getVipLevel() == null ? 1 : active.getVipLevel());
                    r.put("startAt", PaySupport.fmt(active.getStartAt()));
                    r.put("endAt", PaySupport.fmt(active.getEndAt()));
                } else {
                    PayMembershipEntity m = new PayMembershipEntity();
                    m.setUserId(order.getUserId());
                    m.setUserRole(order.getUserRole());
                    m.setVipLevel(1);
                    m.setPackageId(order.getPackageId());
                    m.setOrderId(order.getId());
                    m.setStartAt(now);
                    m.setEndAt(now.plusDays(days));
                    m.setStatus(PaySupport.MEMBER_ACTIVE);
                    m.setCreatedAt(now);
                    m.setUpdatedAt(now);
                    membershipMapper.insert(m);
                    r.put("type", "membership");
                    r.put("action", "activate");
                    r.put("days", days);
                    r.put("level", 1);
                    r.put("startAt", PaySupport.fmt(m.getStartAt()));
                    r.put("endAt", PaySupport.fmt(m.getEndAt()));
                }
                r.put("packageId", order.getPackageId());
                granted.add(r);
            }
        }
        for (Map.Entry<String, Integer> e : ASSET_GRANT_KEYS.entrySet()) {
            Integer val = PaySupport.mapInt(grants, e.getKey());
            if (val == null || val <= 0) {
                continue;
            }
            int total = val * qty;
            Map<String, Object> r = assetService.grantAsset(order.getUserId(), order.getUserRole(), e.getValue(),
                    total, "order_pay", order.getOrderNo(), "购买「" + pkgName + "」发放" + PaySupport.assetName(e.getValue()));
            r.put("type", "asset");
            r.put("key", e.getKey());
            granted.add(r);
        }
        return granted;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> nestedMap(Object o) {
        if (o instanceof Map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                out.put(String.valueOf(e.getKey()), e.getValue());
            }
            return out;
        }
        if (o instanceof String) {
            return PaySupport.parseMap((String) o);
        }
        return new LinkedHashMap<>();
    }

    private String snapshotName(PayOrderEntity order) {
        Map<String, Object> snap = PaySupport.parseMap(order.getPackageSnapshot());
        Object name = snap.get("name");
        return name == null ? "" : String.valueOf(name);
    }

    public void refreshExpired(PayOrderEntity order) {
        if (order == null || order.getStatus() == null || order.getStatus() != PaySupport.ORDER_PENDING) {
            return;
        }
        if (order.getExpireAt() != null && order.getExpireAt().isBefore(OffsetDateTime.now())) {
            int rows = orderMapper.casClose(order.getId());
            if (rows > 0) {
                order.setStatus(PaySupport.ORDER_CLOSED);
            } else {
                PayOrderEntity fresh = orderMapper.selectById(order.getId());
                if (fresh != null && fresh.getStatus() != null) {
                    order.setStatus(fresh.getStatus());
                    order.setPayNo(fresh.getPayNo());
                    order.setPaidAt(fresh.getPaidAt());
                }
            }
        }
    }

    public int closeExpiredOrders() {
        return orderMapper.closeExpired();
    }

    private PayOrderEntity requireOwned(Long userId, String orderNo) {
        if (!StringUtils.hasText(orderNo)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "orderNo 不能为空");
        }
        PayOrderEntity order = orderMapper.selectByOrderNo(orderNo.trim());
        if (order == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        if (userId == null || !userId.equals(order.getUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权查看该订单");
        }
        return order;
    }

    private boolean isPayable(PayOrderEntity order) {
        Integer st = order.getStatus();
        return st != null && (st == PaySupport.ORDER_PENDING || st == PaySupport.ORDER_FAILED);
    }

    private boolean isMockOrder(PayOrderEntity order) {
        return order.getPayChannel() != null && order.getPayChannel() == PaySupport.CHANNEL_MOCK;
    }

    private Map<String, Object> payParams(PayOrderEntity order) {
        int channel = order.getPayChannel() == null ? PaySupport.CHANNEL_MOCK : order.getPayChannel();
        Map<String, Object> p = new LinkedHashMap<>();
        if (channel == PaySupport.CHANNEL_MOCK) {
            p.put("mockPayUrl", "/api/payment/v1/mock/pay?orderNo=" + order.getOrderNo());
            return p;
        }
        validateChannel(channel);
        Map<String, Object> params = channelRouter.prepare(channel, order, snapshotName(order));
        if (params != null) {
            p.putAll(params);
        }
        return p;
    }

    private Map<String, Object> simpleOrderState(PayOrderEntity order) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderNo", order.getOrderNo());
        out.put("status", order.getStatus());
        out.put("statusText", PaySupport.orderStatusText(order.getStatus()));
        out.put("result", PaySupport.orderResultText(order.getStatus()));
        return out;
    }

    private Map<String, Object> createResp(PayOrderEntity order, boolean idempotent) {
        return createResp(order, idempotent, null);
    }

    private Map<String, Object> createResp(PayOrderEntity order, boolean idempotent, Map<String, Object> preParams) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderNo", order.getOrderNo());
        out.put("status", order.getStatus());
        out.put("statusText", PaySupport.orderStatusText(order.getStatus()));
        out.put("result", PaySupport.orderResultText(order.getStatus()));
        out.put("packageId", order.getPackageId());
        out.put("packageName", snapshotName(order));
        out.put("quantity", order.getQuantity());
        out.put("originalAmount", order.getOriginalAmount());
        out.put("discountAmount", order.getDiscountAmount());
        out.put("payAmount", order.getPayAmount());
        out.put("payChannel", order.getPayChannel());
        out.put("payChannelText", PaySupport.channelText(order.getPayChannel()));
        out.put("expireAt", PaySupport.fmt(order.getExpireAt()));
        out.put("createdAt", PaySupport.fmt(order.getCreatedAt()));
        out.put("idempotent", idempotent);
        if (isPayable(order)) {
            out.put("payParams", preParams != null ? preParams : payParams(order));
        }
        return out;
    }

    private Map<String, Object> orderItem(PayOrderEntity o, boolean withDetail, boolean withPayParams) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("orderNo", o.getOrderNo());
        m.put("userId", o.getUserId());
        m.put("userRole", o.getUserRole());
        m.put("packageId", o.getPackageId());
        Map<String, Object> snap = PaySupport.parseMap(o.getPackageSnapshot());
        m.put("packageName", snap.get("name"));
        m.put("packageSnapshot", snap);
        m.put("quantity", o.getQuantity());
        m.put("originalAmount", o.getOriginalAmount());
        m.put("discountAmount", o.getDiscountAmount());
        m.put("payAmount", o.getPayAmount());
        m.put("payChannel", o.getPayChannel());
        m.put("payChannelText", PaySupport.channelText(o.getPayChannel()));
        m.put("status", o.getStatus());
        m.put("statusText", PaySupport.orderStatusText(o.getStatus()));
        m.put("result", PaySupport.orderResultText(o.getStatus()));
        m.put("payNo", o.getPayNo());
        m.put("paidAt", PaySupport.fmt(o.getPaidAt()));
        m.put("expireAt", PaySupport.fmt(o.getExpireAt()));
        m.put("createdAt", PaySupport.fmt(o.getCreatedAt()));
        if (withPayParams) {
            m.put("payParams", payParams(o));
        }
        if (withDetail) {
            m.put("clientIp", o.getClientIp());
        }
        return m;
    }
}
