package com.bossai.payment.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.web.UserContext;
import com.bossai.payment.entity.PayPackageEntity;
import com.bossai.payment.mapper.MembershipMapper;
import com.bossai.payment.mapper.PackageMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PackageService {

    private final PackageMapper packageMapper;
    private final MembershipMapper membershipMapper;

    public Map<String, Object> list(Integer userType, Integer packageType, Boolean includeOff) {
        if (userType != null && userType != 1 && userType != 2) {
            throw new BizException(ErrorCode.BAD_REQUEST, "userType 仅支持 1(求职者)/2(招聘者)");
        }
        if (packageType != null && (packageType < 1 || packageType > 4)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "packageType 仅支持 1-4");
        }
        QueryWrapper<PayPackageEntity> qw = new QueryWrapper<>();
        if (userType != null) {
            qw.eq("user_type", userType);
        }
        if (packageType != null) {
            qw.eq("package_type", packageType);
        }
        if (!Boolean.TRUE.equals(includeOff)) {
            qw.eq("status", 0);
        }
        qw.orderByAsc("sort", "id");
        List<PayPackageEntity> rows = packageMapper.selectList(qw);
        Long userId = UserContext.getUserId();
        boolean loggedIn = userId != null;
        boolean recruiter = UserContext.hasRole("RECRUITER");
        boolean vip1 = loggedIn && membershipMapper.selectActive(userId, 1) != null;
        boolean vip2 = loggedIn && membershipMapper.selectActive(userId, 2) != null;
        List<Map<String, Object>> list = new ArrayList<>();
        for (PayPackageEntity p : rows) {
            list.add(toVO(p, loggedIn, recruiter, p.getUserType() != null && p.getUserType() == 2 ? vip2 : vip1));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("list", list);
        out.put("total", list.size());
        return out;
    }

    public Map<String, Object> detail(Long id) {
        if (id == null) {
            throw new BizException(ErrorCode.PACKAGE_NOT_FOUND);
        }
        PayPackageEntity p = packageMapper.selectById(id);
        if (p == null || p.getStatus() == null || p.getStatus() != 0) {
            throw new BizException(ErrorCode.PACKAGE_NOT_FOUND);
        }
        Long userId = UserContext.getUserId();
        boolean loggedIn = userId != null;
        boolean recruiter = UserContext.hasRole("RECRUITER");
        boolean active = loggedIn && membershipMapper.selectActive(userId, p.getUserType() != null && p.getUserType() == 2 ? 2 : 1) != null;
        return toVO(p, loggedIn, recruiter, active);
    }

    /** 上架商品，不存在或已下架抛 26002 */
    public PayPackageEntity requireOnShelf(Long id) {
        if (id == null) {
            throw new BizException(ErrorCode.PACKAGE_NOT_FOUND);
        }
        PayPackageEntity p = packageMapper.selectById(id);
        if (p == null || p.getStatus() == null || p.getStatus() != 0) {
            throw new BizException(ErrorCode.PACKAGE_NOT_FOUND);
        }
        return p;
    }

    private Map<String, Object> toVO(PayPackageEntity p, boolean loggedIn, boolean recruiter, boolean memberActive) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("code", p.getCode());
        m.put("name", p.getName());
        m.put("userType", p.getUserType());
        m.put("userTypeText", p.getUserType() != null && p.getUserType() == 2 ? "招聘者" : "求职者");
        m.put("packageType", p.getPackageType());
        m.put("packageTypeText", PaySupport.packageTypeText(p.getPackageType()));
        m.put("price", p.getPrice());
        m.put("originalPrice", p.getOriginalPrice());
        m.put("durationDays", p.getDurationDays());
        m.put("quantity", p.getQuantity());
        m.put("grantConfig", PaySupport.parseMap(p.getGrantConfig()));
        m.put("icon", p.getIcon());
        m.put("description", p.getDescription());
        m.put("sort", p.getSort());
        m.put("status", p.getStatus());
        m.put("purchasable", loggedIn ? ((p.getUserType() != null && p.getUserType() == 1) || recruiter)
                && p.getStatus() != null && p.getStatus() == 0 : null);
        m.put("memberActive", loggedIn ? memberActive : null);
        return m;
    }
}
