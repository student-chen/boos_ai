package com.bossai.common.web;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class UserContext {
    private static final ThreadLocal<Ctx> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(Ctx ctx) {
        HOLDER.set(ctx);
    }

    public static Ctx get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }

    public static Long getUserId() {
        Ctx ctx = HOLDER.get();
        return ctx == null ? null : ctx.userId;
    }

    public static Long requireUserId() {
        Long userId = getUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }

    public static List<String> getRoles() {
        Ctx ctx = HOLDER.get();
        return ctx == null || ctx.roles == null ? Collections.emptyList() : ctx.roles;
    }

    public static boolean hasRole(String role) {
        return getRoles().contains(role);
    }

    public static Long getRecruiterId() {
        Ctx ctx = HOLDER.get();
        return ctx == null ? null : ctx.recruiterId;
    }

    public static Long getCompanyId() {
        Ctx ctx = HOLDER.get();
        return ctx == null ? null : ctx.companyId;
    }

    public static String getClient() {
        Ctx ctx = HOLDER.get();
        return ctx == null ? null : ctx.client;
    }

    public static String getTokenJti() {
        Ctx ctx = HOLDER.get();
        return ctx == null ? null : ctx.tokenJti;
    }

    public static boolean isAdmin() {
        return "admin".equals(getClient());
    }

    public static class Ctx {
        public Long userId;
        public List<String> roles = new ArrayList<>();
        public Long recruiterId;
        public Long companyId;
        public String client;
        public String tokenJti;
        public String traceId;
    }
}
