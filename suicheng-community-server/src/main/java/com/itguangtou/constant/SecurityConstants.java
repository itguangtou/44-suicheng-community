package com.itguangtou.constant;

/**
 * 安全认证相关常量
 */
public final class SecurityConstants {

    private SecurityConstants() {
    }

    public static final String TOKEN_HEADER = "Authorization";
    public static final String TOKEN_PREFIX = "Bearer ";
    public static final String CLAIM_USER_ID = "userId";
    public static final String CLAIM_ROLE = "role";
    public static final long TOKEN_EXPIRE_MILLIS = 7L * 24 * 60 * 60 * 1000;
}
