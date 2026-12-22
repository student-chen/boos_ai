package com.bossai.payment.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.payment.dto.AssetDeductRequest;
import com.bossai.payment.dto.AssetGrantRequest;
import com.bossai.payment.entity.PayAssetLogEntity;
import com.bossai.payment.entity.PayMembershipEntity;
import com.bossai.payment.entity.PayPackageEntity;
import com.bossai.payment.mapper.AssetLogMapper;
import com.bossai.payment.mapper.MembershipMapper;
import com.bossai.payment.mapper.PackageMapper;
import com.bossai.payment.mapper.UserAssetMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AssetService {

    private final UserAssetMapper userAssetMapper;
    private final AssetLogMapper assetLogMapper;
    private final MembershipMapper membershipMapper;
    private final PackageMapper packageMapper;

    private static void validateTarget(Long userId, Integer userRole, Integer assetType) {
        if (userId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "userId 不能为空");
        }
        if (userRole == null || (userRole != 1 && userRole != 2)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "userRole 仅支持 1(求职者)/2(招聘者)");
        }
        if (assetType == null || assetType < 1 || assetType > 5) {
            throw new BizException(ErrorCode.BAD_REQUEST, "assetType 仅支持 1-5");
        }
    }

    /** 增加资产并记流水（正数），返回最新余额信息 */
    @Transactional
    public Map<String, Object> grantAsset(Long userId, Integer userRole, Integer assetType, int amount,
                                          String bizType, String bizId, String remark) {
        validateTarget(userId, userRole, assetType);
        if (amount <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "增加数量必须大于 0");
        }
        String safeBizType = StringUtils.hasText(bizType) ? PaySupport.truncate(bizType.trim(), 32) : "adjust";
        userAssetMapper.upsertIncrease(userId, userRole, assetType, amount);
        Integer balance = userAssetMapper.selectBalance(userId, userRole, assetType);
        int after = balance == null ? 0 : balance;
        PayAssetLogEntity log = new PayAssetLogEntity();
        log.setUserId(userId);
        log.setUserRole(userRole);
        log.setAssetType(assetType);
        log.setChangeAmount(amount);
        log.setBalanceAfter(after);
        log.setBizType(safeBizType);
        log.setBizId(StringUtils.hasText(bizId) ? PaySupport.truncate(bizId.trim(), 64) : null);
        log.setRemark(PaySupport.truncate(remark == null ? "" : remark, 255));
        log.setCreatedAt(OffsetDateTime.now());
        assetLogMapper.insert(log);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", userId);
        m.put("userRole", userRole);
        m.put("assetType", assetType);
        m.put("assetName", PaySupport.assetName(assetType));
        m.put("changeAmount", amount);
        m.put("balance", after);
        m.put("balanceAfter", after);
        m.put("logId", log.getId());
        return m;
    }

    /** 内部接口：扣减资产（按 biz_type + biz_id + asset_type 幂等） */
    @Transactional
    public Map<String, Object> deduct(AssetDeductRequest req) {
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        validateTarget(req.getUserId(), req.getUserRole(), req.getAssetType());
        if (req.getAmount() == null || req.getAmount() <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "amount 必须大于 0");
        }
        if (!StringUtils.hasText(req.getBizType())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "bizType 不能为空");
        }
        String bizType = PaySupport.truncate(req.getBizType().trim(), 32);
        String bizId = StringUtils.hasText(req.getBizId()) ? PaySupport.truncate(req.getBizId().trim(), 64) : null;
        if (bizId != null) {
            PayAssetLogEntity exist = assetLogMapper.selectByBizKey(bizType, bizId, req.getAssetType());
            if (exist != null) {
                Integer balance = userAssetMapper.selectBalance(req.getUserId(), req.getUserRole(), req.getAssetType());
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("success", true);
                m.put("deduped", true);
                m.put("userId", req.getUserId());
                m.put("userRole", req.getUserRole());
                m.put("assetType", req.getAssetType());
                m.put("assetName", PaySupport.assetName(req.getAssetType()));
                m.put("amount", 0);
                m.put("deducted", 0);
                m.put("balance", balance == null ? 0 : balance);
                m.put("balanceAfter", balance == null ? 0 : balance);
                m.put("logId", exist.getId());
                return m;
            }
        }
        int rows = userAssetMapper.deduct(req.getUserId(), req.getUserRole(), req.getAssetType(), req.getAmount());
        if (rows == 0) {
            throw new BizException(ErrorCode.INSUFFICIENT_BALANCE);
        }
        Integer balance = userAssetMapper.selectBalance(req.getUserId(), req.getUserRole(), req.getAssetType());
        int after = balance == null ? 0 : balance;
        PayAssetLogEntity log = new PayAssetLogEntity();
        log.setUserId(req.getUserId());
        log.setUserRole(req.getUserRole());
        log.setAssetType(req.getAssetType());
        log.setChangeAmount(-req.getAmount());
        log.setBalanceAfter(after);
        log.setBizType(bizType);
        log.setBizId(bizId);
        log.setRemark(PaySupport.truncate(req.getRemark() == null ? "" : req.getRemark(), 255));
        log.setCreatedAt(OffsetDateTime.now());
        assetLogMapper.insert(log);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("success", true);
        m.put("deduped", false);
        m.put("userId", req.getUserId());
        m.put("userRole", req.getUserRole());
        m.put("assetType", req.getAssetType());
        m.put("assetName", PaySupport.assetName(req.getAssetType()));
        m.put("amount", req.getAmount());
        m.put("deducted", req.getAmount());
        m.put("balance", after);
        m.put("balanceAfter", after);
        m.put("logId", log.getId());
        return m;
    }

    /** 内部接口：后台补发/调整资产（changeAmount 可正可负，流水 biz_type=admin_adjust） */
    @Transactional
    public Map<String, Object> adjust(AssetGrantRequest req) {
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        validateTarget(req.getUserId(), req.getUserRole(), req.getAssetType());
        if (req.getChangeAmount() == null || req.getChangeAmount() == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "changeAmount 不能为 0");
        }
        if (!StringUtils.hasText(req.getRemark())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "remark 不能为空");
        }
        String bizType = StringUtils.hasText(req.getBizType()) ? req.getBizType().trim() : "admin_adjust";
        int change = req.getChangeAmount();
        if (change > 0) {
            return grantAsset(req.getUserId(), req.getUserRole(), req.getAssetType(), change,
                    bizType, req.getBizId(), req.getRemark());
        }
        int deductAmount = -change;
        int rows = userAssetMapper.deduct(req.getUserId(), req.getUserRole(), req.getAssetType(), deductAmount);
        if (rows == 0) {
            throw new BizException(ErrorCode.INSUFFICIENT_BALANCE);
        }
        Integer balance = userAssetMapper.selectBalance(req.getUserId(), req.getUserRole(), req.getAssetType());
        int after = balance == null ? 0 : balance;
        PayAssetLogEntity log = new PayAssetLogEntity();
        log.setUserId(req.getUserId());
        log.setUserRole(req.getUserRole());
        log.setAssetType(req.getAssetType());
        log.setChangeAmount(change);
        log.setBalanceAfter(after);
        log.setBizType(PaySupport.truncate(bizType, 32));
        log.setBizId(StringUtils.hasText(req.getBizId()) ? PaySupport.truncate(req.getBizId().trim(), 64) : null);
        log.setRemark(PaySupport.truncate(req.getRemark(), 255));
        log.setCreatedAt(OffsetDateTime.now());
        assetLogMapper.insert(log);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", req.getUserId());
        m.put("userRole", req.getUserRole());
        m.put("assetType", req.getAssetType());
        m.put("assetName", PaySupport.assetName(req.getAssetType()));
        m.put("changeAmount", change);
        m.put("balance", after);
        m.put("balanceAfter", after);
        m.put("logId", log.getId());
        return m;
    }

    /** 退款等场景按余额上限扣回，余额不足时扣到 0；返回 null 表示未扣到 */
    public Map<String, Object> deductCapped(Long userId, Integer userRole, Integer assetType, int want,
                                            String bizType, String bizId, String remark) {
        if (want <= 0) {
            return null;
        }
        Integer balance = userAssetMapper.selectBalance(userId, userRole, assetType);
        int have = balance == null ? 0 : balance;
        int deductAmount = Math.min(have, want);
        if (deductAmount <= 0) {
            return null;
        }
        int rows = userAssetMapper.deduct(userId, userRole, assetType, deductAmount);
        if (rows == 0) {
            return null;
        }
        Integer afterBalance = userAssetMapper.selectBalance(userId, userRole, assetType);
        int after = afterBalance == null ? 0 : afterBalance;
        PayAssetLogEntity log = new PayAssetLogEntity();
        log.setUserId(userId);
        log.setUserRole(userRole);
        log.setAssetType(assetType);
        log.setChangeAmount(-deductAmount);
        log.setBalanceAfter(after);
        log.setBizType(PaySupport.truncate(bizType, 32));
        log.setBizId(PaySupport.truncate(bizId, 64));
        log.setRemark(PaySupport.truncate(remark == null ? "" : remark, 255));
        log.setCreatedAt(OffsetDateTime.now());
        assetLogMapper.insert(log);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("assetType", assetType);
        m.put("assetName", PaySupport.assetName(assetType));
        m.put("requested", want);
        m.put("deducted", deductAmount);
        m.put("balanceAfter", after);
        return m;
    }

    /** 当前身份全部资产余额（5 种类型全量返回） */
    public List<Map<String, Object>> assetViews(Long userId, Integer userRole) {
        Map<Integer, Integer> balances = new LinkedHashMap<>();
        for (int t = 1; t <= 5; t++) {
            balances.put(t, 0);
        }
        for (com.bossai.payment.entity.PayUserAssetEntity a : userAssetMapper.selectByUser(userId, userRole)) {
            if (a.getAssetType() != null && balances.containsKey(a.getAssetType())) {
                balances.put(a.getAssetType(), a.getBalance() == null ? 0 : a.getBalance());
            }
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map.Entry<Integer, Integer> e : balances.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("assetType", e.getKey());
            m.put("assetName", PaySupport.assetName(e.getKey()));
            m.put("balance", e.getValue());
            list.add(m);
        }
        return list;
    }

    /** 资产流水分页 */
    public Map<String, Object> assetLogs(Long userId, Integer userRole, Integer assetType, Integer pageNum, Integer pageSize) {
        if (assetType != null && (assetType < 1 || assetType > 5)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "assetType 仅支持 1-5");
        }
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 100);
        QueryWrapper<PayAssetLogEntity> qw = new QueryWrapper<>();
        qw.eq("user_id", userId).eq("user_role", userRole);
        if (assetType != null) {
            qw.eq("asset_type", assetType);
        }
        qw.orderByDesc("created_at", "id");
        Page<PayAssetLogEntity> res = assetLogMapper.selectPage(new Page<>(pn, ps), qw);
        List<Map<String, Object>> list = new ArrayList<>();
        for (PayAssetLogEntity e : res.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId());
            m.put("assetType", e.getAssetType());
            m.put("assetName", PaySupport.assetName(e.getAssetType()));
            m.put("changeAmount", e.getChangeAmount());
            m.put("balanceAfter", e.getBalanceAfter());
            m.put("bizType", e.getBizType());
            m.put("bizId", e.getBizId());
            m.put("remark", e.getRemark());
            m.put("createdAt", PaySupport.fmt(e.getCreatedAt()));
            list.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("list", list);
        out.put("total", res.getTotal());
        out.put("pageNum", pn);
        out.put("pageSize", ps);
        out.put("hasMore", (long) pn * ps < res.getTotal());
        return out;
    }

    /** 会员每日赠送直豆（coinPerDay），按会员 + 日期幂等 */
    public Map<String, Object> dailyCoinGrant(String dateStr) {
        String bizId = StringUtils.hasText(dateStr)
                ? dateStr.trim()
                : LocalDate.now(ZoneId.of("Asia/Shanghai")).toString();
        List<PayMembershipEntity> actives = membershipMapper.selectAllActive();
        int granted = 0;
        List<Map<String, Object>> details = new ArrayList<>();
        for (PayMembershipEntity m : actives) {
            if (m.getPackageId() == null) {
                continue;
            }
            PayPackageEntity pkg = packageMapper.selectById(m.getPackageId());
            if (pkg == null) {
                continue;
            }
            Map<String, Object> grants = PaySupport.parseMap(pkg.getGrantConfig());
            Integer perDay = PaySupport.mapInt(grants, "coinPerDay");
            if (perDay == null || perDay <= 0) {
                continue;
            }
            if (assetLogMapper.countByBizUser("daily_grant", bizId, m.getUserId(), m.getUserRole(), PaySupport.ASSET_COIN) > 0) {
                continue;
            }
            Map<String, Object> r = grantAsset(m.getUserId(), m.getUserRole(), PaySupport.ASSET_COIN, perDay,
                    "daily_grant", bizId, "会员每日赠送直豆（" + bizId + "）");
            r.put("packageId", m.getPackageId());
            details.add(r);
            granted++;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("date", bizId);
        out.put("granted", granted);
        out.put("details", details);
        return out;
    }
}
