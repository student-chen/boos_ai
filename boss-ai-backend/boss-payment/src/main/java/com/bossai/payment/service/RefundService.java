package com.bossai.payment.service;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.payment.dto.RefundApplyRequest;
import com.bossai.payment.dto.RefundOperateRequest;
import com.bossai.payment.entity.PayAssetLogEntity;
import com.bossai.payment.entity.PayOrderEntity;
import com.bossai.payment.entity.PayRefundEntity;
import com.bossai.payment.mapper.AssetLogMapper;
import com.bossai.payment.mapper.MembershipMapper;
import com.bossai.payment.mapper.OrderMapper;
import com.bossai.payment.mapper.RefundMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 内部接口：退款申请/确认（含权益冲正）/驳回，供后台交易管理调用 */
@Service
@RequiredArgsConstructor
public class RefundService {

    private final RefundMapper refundMapper;
    private final OrderMapper orderMapper;
    private final MembershipMapper membershipMapper;
    private final AssetLogMapper assetLogMapper;
    private final AssetService assetService;
    private final NotificationClient notificationClient;
    private final BenefitService benefitService;
    private final JobClient jobClient;
    private final PayChannelRouter channelRouter;

    @Transactional
    public Map<String, Object> apply(RefundApplyRequest req) {
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        if (!StringUtils.hasText(req.getOrderNo())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "orderNo 不能为空");
        }
        if (req.getAmount() == null || req.getAmount() <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "退款金额必须大于 0");
        }
        int refundChannel = req.getRefundChannel() == null ? PaySupport.REFUND_CHANNEL_ORIGINAL : req.getRefundChannel();
        if (refundChannel != PaySupport.REFUND_CHANNEL_ORIGINAL && refundChannel != PaySupport.REFUND_CHANNEL_OFFLINE) {
            throw new BizException(ErrorCode.BAD_REQUEST, "refundChannel 仅支持 1(原路退回)/2(线下退款)");
        }
        PayOrderEntity order = orderMapper.selectByOrderNo(req.getOrderNo().trim());
        if (order == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        if (order.getStatus() == null
                || (order.getStatus() != PaySupport.ORDER_PAID && order.getStatus() != PaySupport.ORDER_REFUNDED)) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "仅已支付订单可退款，当前状态：" + PaySupport.orderStatusText(order.getStatus()));
        }
        int occupied = refundMapper.sumOccupied(order.getId());
        int remaining = (order.getPayAmount() == null ? 0 : order.getPayAmount()) - occupied;
        if (remaining <= 0) {
            throw new BizException(ErrorCode.REFUND_AMOUNT_EXCEEDED, "订单已无可退金额");
        }
        if (req.getAmount() > remaining) {
            throw new BizException(ErrorCode.REFUND_AMOUNT_EXCEEDED, "退款金额超出可退金额（剩余 " + remaining + " 分）");
        }
        OffsetDateTime now = OffsetDateTime.now();
        PayRefundEntity refund = new PayRefundEntity();
        refund.setRefundNo(PaySupport.genNo("RF"));
        refund.setOrderId(order.getId());
        refund.setOrderNo(order.getOrderNo());
        refund.setUserId(order.getUserId());
        refund.setAmount(req.getAmount());
        refund.setReason(PaySupport.truncate(req.getReason() == null ? "" : req.getReason(), 255));
        refund.setStatus(PaySupport.REFUND_PENDING);
        refund.setRefundChannel(refundChannel);
        refund.setOperatorId(req.getOperatorId());
        refund.setCreatedAt(now);
        refund.setUpdatedAt(now);
        refundMapper.insert(refund);
        Map<String, Object> out = toVO(refund, order);
        out.put("remainingBefore", remaining);
        return out;
    }

    @Transactional
    public Map<String, Object> confirm(Long id, RefundOperateRequest req) {
        if (id == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "退款单 id 不能为空");
        }
        PayRefundEntity refund = refundMapper.selectById(id);
        if (refund == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "退款单不存在");
        }
        if (refund.getStatus() == null || refund.getStatus() != PaySupport.REFUND_PENDING) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "退款单已处理：" + PaySupport.refundStatusText(refund.getStatus()));
        }
        String remark = req != null && StringUtils.hasText(req.getRemark()) ? PaySupport.truncate(req.getRemark().trim(), 500) : null;
        String thirdNo = req != null && StringUtils.hasText(req.getThirdRefundNo()) ? PaySupport.truncate(req.getThirdRefundNo().trim(), 64) : null;
        Long operatorId = req == null ? null : req.getOperatorId();
        PayOrderEntity order = orderMapper.selectById(refund.getOrderId());
        if (order == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        if (!StringUtils.hasText(thirdNo) && refund.getRefundChannel() != null
                && refund.getRefundChannel() == PaySupport.REFUND_CHANNEL_ORIGINAL
                && order.getPayChannel() != null
                && (order.getPayChannel() == PaySupport.CHANNEL_WECHAT || order.getPayChannel() == PaySupport.CHANNEL_ALIPAY)
                && channelRouter.enabled(order.getPayChannel())) {
            thirdNo = PaySupport.truncate(channelRouter.refund(order, refund), 64);
        }
        int rows = refundMapper.casApprove(id, remark, thirdNo, operatorId);
        if (rows == 0) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "退款单已处理");
        }
        refund = refundMapper.selectById(id);
        order = orderMapper.selectById(refund.getOrderId());
        if (order == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        int totalApproved = refundMapper.sumApproved(order.getId());
        int payAmount = order.getPayAmount() == null ? 0 : order.getPayAmount();
        boolean full = payAmount > 0 && totalApproved >= payAmount;
        if (order.getStatus() != null && order.getStatus() == PaySupport.ORDER_PAID) {
            orderMapper.casRefunded(order.getId());
            order.setStatus(PaySupport.ORDER_REFUNDED);
        }
        List<Map<String, Object>> clawed = clawBack(order, refund, full);
        Map<String, Object> snap = PaySupport.parseMap(order.getPackageSnapshot());
        String packageName = snap.get("name") == null ? "" : String.valueOf(snap.get("name"));
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("orderNo", order.getOrderNo());
        vars.put("packageName", packageName);
        vars.put("refundAmount", PaySupport.yuan(refund.getAmount()));
        vars.put("amount", PaySupport.yuan(refund.getAmount()));
        notificationClient.sendAfterCommit("PAY_REFUND", order.getUserId(), order.getUserRole(),
                Arrays.asList(1, 2), vars, "refund", refund.getRefundNo());
        Map<String, Object> out = toVO(refund, order);
        out.put("totalApproved", totalApproved);
        out.put("fullRefund", full);
        out.put("orderStatus", order.getStatus());
        out.put("orderStatusText", PaySupport.orderStatusText(order.getStatus()));
        out.put("clawedBack", clawed);
        Integer pkgType = PaySupport.mapInt(snap, "packageType");
        boolean quotaSynced = false;
        if (full && pkgType != null && pkgType == PaySupport.PKG_VIP
                && order.getUserRole() != null && order.getUserRole() == 2) {
            boolean terminated = false;
            for (Map<String, Object> c : clawed) {
                if ("membership".equals(c.get("type")) && c.get("affected") instanceof Number
                        && ((Number) c.get("affected")).intValue() > 0) {
                    terminated = true;
                    break;
                }
            }
            if (terminated) {
                Integer newQuota = PaySupport.mapInt(benefitService.benefitsOf(order.getUserId(), 2), "jobQuota");
                int quota = newQuota == null ? 10 : newQuota;
                jobClient.offlineExcessAfterCommit(order.getUserId(), quota, refund.getRefundNo());
                out.put("newJobQuota", quota);
                quotaSynced = true;
            }
        }
        out.put("jobQuotaSynced", quotaSynced);
        return out;
    }

    @Transactional
    public Map<String, Object> reject(Long id, RefundOperateRequest req) {
        if (id == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "退款单 id 不能为空");
        }
        PayRefundEntity refund = refundMapper.selectById(id);
        if (refund == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "退款单不存在");
        }
        String remark = req != null && StringUtils.hasText(req.getRemark()) ? PaySupport.truncate(req.getRemark().trim(), 500) : null;
        Long operatorId = req == null ? null : req.getOperatorId();
        int rows = refundMapper.casReject(id, remark, operatorId);
        if (rows == 0) {
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID, "退款单已处理");
        }
        refund = refundMapper.selectById(id);
        return toVO(refund, null);
    }

    public Map<String, Object> list(String orderNo) {
        List<PayRefundEntity> rows;
        PayOrderEntity order = null;
        if (StringUtils.hasText(orderNo)) {
            rows = refundMapper.selectByOrderNo(orderNo.trim());
        } else {
            com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<PayRefundEntity> qw =
                    new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>();
            qw.orderByDesc("created_at", "id").last("LIMIT 200");
            rows = refundMapper.selectList(qw);
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (PayRefundEntity r : rows) {
            list.add(toVO(r, order));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("list", list);
        out.put("total", list.size());
        return out;
    }

    /** 退款冲正：按订单实发流水扣回资产（余额不足扣到 0），全额退款时终止该订单开通/续期的会员 */
    private List<Map<String, Object>> clawBack(PayOrderEntity order, PayRefundEntity refund, boolean full) {
        List<Map<String, Object>> clawed = new ArrayList<>();
        Map<Integer, Integer> grantedByType = new LinkedHashMap<>();
        List<PayAssetLogEntity> payLogs = assetLogMapper.selectByBiz("order_pay", order.getOrderNo());
        for (PayAssetLogEntity l : payLogs) {
            if (l.getAssetType() != null && l.getChangeAmount() != null && l.getChangeAmount() > 0) {
                grantedByType.merge(l.getAssetType(), l.getChangeAmount(), Integer::sum);
            }
        }
        int payAmount = order.getPayAmount() == null || order.getPayAmount() <= 0 ? 1 : order.getPayAmount();
        int refundAmount = refund.getAmount() == null ? 0 : refund.getAmount();
        for (Map.Entry<Integer, Integer> e : grantedByType.entrySet()) {
            int granted = e.getValue();
            int want = full ? granted : (int) Math.min(Integer.MAX_VALUE, (long) granted * refundAmount / payAmount);
            if (want <= 0) {
                continue;
            }
            Map<String, Object> r = assetService.deductCapped(order.getUserId(), order.getUserRole(), e.getKey(), want,
                    "order_refund", refund.getRefundNo(), "退款扣回（订单 " + order.getOrderNo() + "）");
            if (r != null) {
                clawed.add(r);
            }
        }
        Map<String, Object> snap = PaySupport.parseMap(order.getPackageSnapshot());
        Integer pkgType = PaySupport.mapInt(snap, "packageType");
        if (full && pkgType != null && pkgType == PaySupport.PKG_VIP) {
            int t = membershipMapper.terminateByOrder(order.getId());
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("type", "membership");
            r.put("action", "terminate");
            r.put("affected", t);
            clawed.add(r);
        }
        return clawed;
    }

    public static Map<String, Object> toVO(PayRefundEntity r, PayOrderEntity order) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("refundNo", r.getRefundNo());
        m.put("orderId", r.getOrderId());
        m.put("orderNo", r.getOrderNo());
        m.put("userId", r.getUserId());
        m.put("amount", r.getAmount());
        m.put("amountYuan", PaySupport.yuan(r.getAmount()));
        m.put("reason", r.getReason());
        m.put("status", r.getStatus());
        m.put("statusText", PaySupport.refundStatusText(r.getStatus()));
        m.put("refundChannel", r.getRefundChannel());
        m.put("refundChannelText", PaySupport.refundChannelText(r.getRefundChannel()));
        m.put("thirdRefundNo", r.getThirdRefundNo());
        m.put("operatorId", r.getOperatorId());
        m.put("remark", r.getRemark());
        m.put("createdAt", PaySupport.fmt(r.getCreatedAt()));
        m.put("refundedAt", PaySupport.fmt(r.getRefundedAt()));
        if (order != null) {
            m.put("orderPayAmount", order.getPayAmount());
            m.put("orderStatus", order.getStatus());
        }
        return m;
    }
}
