package com.itguangtou.utils;

import com.itguangtou.constant.MessageConstants;
import com.itguangtou.constant.SecurityConstants;
import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.exception.BusinessException;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 当前请求登录用户上下文（ThreadLocal）
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser loginUser) {
        HOLDER.set(loginUser);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    /**
     * 获取当前登录用户（未登录直接抛出401异常）
     */
    public static LoginUser require() {
        LoginUser loginUser = HOLDER.get();
        if (loginUser == null) {
            throw new BusinessException(ResultCodeEnum.UNAUTHORIZED);
        }
        return loginUser;
    }

    /**
     * 获取当前登录小程序用户ID
     */
    public static Long requireMpUserId() {
        LoginUser loginUser = require();
        if (!SecurityConstants.USER_TYPE_MP.equals(loginUser.getUserType())) {
            throw new BusinessException(ResultCodeEnum.FORBIDDEN.getCode(), MessageConstants.NO_PERMISSION);
        }
        return loginUser.getUserId();
    }

    /**
     * 获取当前登录PC端员工ID
     */
    public static Long requirePcUserId() {
        LoginUser loginUser = require();
        if (!SecurityConstants.USER_TYPE_PC.equals(loginUser.getUserType())) {
            throw new BusinessException(ResultCodeEnum.FORBIDDEN.getCode(), MessageConstants.NO_PERMISSION);
        }
        return loginUser.getUserId();
    }

    /**
     * 获取当前操作所属小区ID（预留多小区隔离）
     */
    public static Long currentCommunityId() {
        LoginUser loginUser = HOLDER.get();
        if (loginUser != null && loginUser.getCommunityId() != null) {
            return loginUser.getCommunityId();
        }
        return SecurityConstants.DEFAULT_COMMUNITY_ID;
    }

    public static void clear() {
        HOLDER.remove();
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LoginUser {
        private Long userId;
        private Long communityId;
        private String userType;
        private String role;
        private String displayName;
        private List<String> permKeys;

        public boolean can(String permission) {
            return "manager".equals(role) || (permKeys != null && permKeys.contains(permission));
        }

        public com.itguangtou.enums.SysRoleEnum staffRole() {
            for (var candidate : com.itguangtou.enums.SysRoleEnum.values())
                if (candidate.getValue().equals(role)) return candidate;
            return null;
        }
    }
}
