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
    public static final String CLAIM_USER_TYPE = "userType";
    public static final String CLAIM_COMMUNITY_ID = "communityId";
    public static final String CLAIM_ROLE = "role";
    public static final String USER_TYPE_MP = "MP";
    public static final String USER_TYPE_PC = "PC";
    public static final long DEFAULT_COMMUNITY_ID = 1L;
    public static final String DEFAULT_COMMUNITY_NAME = "荷香东苑";
    public static final long TOKEN_EXPIRE_MILLIS = 7L * 24 * 60 * 60 * 1000;
}
