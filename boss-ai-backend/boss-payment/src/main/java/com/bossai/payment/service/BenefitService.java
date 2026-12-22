package com.bossai.payment.service;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.web.UserContext;
import com.bossai.payment.entity.PayMembershipEntity;
import com.bossai.payment.entity.PayPackageEntity;
import com.bossai.payment.mapper.MembershipMapper;
import com.bossai.payment.mapper.PackageMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BenefitService {

    private final MembershipMapper membershipMapper;
    private final PackageMapper packageMapper;
    private final ConfigService configService;
    private final AssetService assetService;

    /** 未显式传 userRole 时：登录账号具备 RECRUITER 角色视为招聘者身份(2)，否则求职者身份(1) */
    public int resolveRole(Integer requested) {
        if (requested != null) {
            if (requested != 1 && requested != 2) {
                throw new BizException(ErrorCode.BAD_REQUEST, "userRole 仅支持 1(求职者)/2(招聘者)");
            }
            return requested;
        }
        return UserContext.hasRole("RECRUITER") ? 2 : 1;
    }

    public Map<String, Object> membership(Long userId, Integer requestedRole) {
        int role = resolveRole(requestedRole);
        PayMembershipEntity active = membershipMapper.selectActive(userId, role);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("userRole", role);
        out.put("vip", active != null);
        out.put("level", active == null ? 0 : (active.getVipLevel() == null ? 1 : active.getVipLevel()));
        out.put("startAt", active == null ? null : PaySupport.fmt(active.getStartAt()));
        out.put("endAt", active == null ? null : PaySupport.fmt(active.getEndAt()));
        out.put("packageId", active == null ? null : active.getPackageId());
        out.put("packageName", active == null ? null : packageName(active.getPackageId()));
        out.put("benefits", benefitsOf(userId, role));
        return out;
    }

    public Map<String, Object> resolveBenefits(Long userId, Integer userRole) {
        if (userId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "userId 不能为空");
        }
        if (userRole == null || (userRole != 1 && userRole != 2)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "userRole 仅支持 1(求职者)/2(招聘者)");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("userId", userId);
        out.put("userRole", userRole);
        out.putAll(benefitsOf(userId, userRole));
        return out;
    }

    public Map<String, Object> membershipCheck(Long userId, Integer userRole) {
        if (userId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "userId 不能为空");
        }
        if (userRole == null || (userRole != 1 && userRole != 2)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "userRole 仅支持 1(求职者)/2(招聘者)");
        }
        PayMembershipEntity active = membershipMapper.selectActive(userId, userRole);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("vip", active != null);
        out.put("level", active == null ? 0 : (active.getVipLevel() == null ? 1 : active.getVipLevel()));
        out.put("endAt", active == null ? null : PaySupport.fmt(active.getEndAt()));
        return out;
    }

    public Map<String, Object> assets(Long userId, Integer requestedRole) {
        int role = resolveRole(requestedRole);
        PayMembershipEntity active = membershipMapper.selectActive(userId, role);
        Map<String, Object> membership = new LinkedHashMap<>();
        membership.put("vip", active != null);
        membership.put("level", active == null ? 0 : (active.getVipLevel() == null ? 1 : active.getVipLevel()));
        membership.put("startAt", active == null ? null : PaySupport.fmt(active.getStartAt()));
        membership.put("endAt", active == null ? null : PaySupport.fmt(active.getEndAt()));
        membership.put("packageId", active == null ? null : active.getPackageId());
        membership.put("packageName", active == null ? null : packageName(active.getPackageId()));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("userId", userId);
        out.put("userRole", role);
        out.put("membership", membership);
        out.put("assets", assetService.assetViews(userId, role));
        out.put("benefits", benefitsOf(userId, role));
        return out;
    }

    public Map<String, Object> assetLogs(Long userId, Integer requestedRole, Integer assetType, Integer pageNum, Integer pageSize) {
        int role = resolveRole(requestedRole);
        return assetService.assetLogs(userId, role, assetType, pageNum, pageSize);
    }

    /** 权益合并：生效会员的套餐 grantConfig 优先，其次 sys_config 默认值 */
    public Map<String, Object> benefitsOf(Long userId, int userRole) {
        PayMembershipEntity active = membershipMapper.selectActive(userId, userRole);
        boolean vip = active != null;
        Map<String, Object> grants = grantsOf(active);
        int chatVip = configService.intVal("limit.chat.apply.vip", 100);
        int chatFree = configService.intVal("limit.chat.apply.daily", 20);
        Integer chatDaily = PaySupport.mapInt(grants, "chatDaily");
        Integer jobQuota = PaySupport.mapInt(grants, "jobQuota");
        Integer refreshDaily = PaySupport.mapInt(grants, "refreshDaily");
        Integer resumeTop = PaySupport.mapInt(grants, "resumeTop");
        Integer coinPerDay = PaySupport.mapInt(grants, "coinPerDay");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("vip", vip);
        out.put("level", vip ? (active.getVipLevel() == null ? 1 : active.getVipLevel()) : 0);
        out.put("endAt", vip ? PaySupport.fmt(active.getEndAt()) : null);
        out.put("chatDailyLimit", chatDaily != null ? chatDaily : (vip ? chatVip : chatFree));
        out.put("applyDailyLimit", configService.intVal("limit.apply.daily", 100));
        out.put("jobQuota", jobQuota != null ? jobQuota : configService.intVal("limit.job.online.default", 10));
        out.put("advancedSearch", PaySupport.mapBool(grants, "advancedSearch"));
        out.put("refreshDaily", refreshDaily != null ? refreshDaily : configService.intVal("job.free.refresh.daily", 1));
        out.put("resumeTop", resumeTop == null ? 0 : resumeTop);
        out.put("coinPerDay", coinPerDay == null ? 0 : coinPerDay);
        out.put("contactExchangeDaily", vip
                ? configService.intVal("limit.contact.exchange.vip", 20)
                : configService.intVal("limit.contact.exchange.daily", 5));
        return out;
    }

    private Map<String, Object> grantsOf(PayMembershipEntity active) {
        if (active == null || active.getPackageId() == null) {
            return new LinkedHashMap<>();
        }
        PayPackageEntity pkg = packageMapper.selectById(active.getPackageId());
        if (pkg == null) {
            return new LinkedHashMap<>();
        }
        return PaySupport.parseMap(pkg.getGrantConfig());
    }

    private String packageName(Long packageId) {
        if (packageId == null) {
            return null;
        }
        PayPackageEntity pkg = packageMapper.selectById(packageId);
        return pkg == null ? null : pkg.getName();
    }
}
