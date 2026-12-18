package com.itguangtou.pojo.vo;

import lombok.Data;

import java.util.List;

/**
 * 统一认证响应视图VO
 */
@Data
public class AuthVo {

    /**
     * JWT 访问令牌
     */
    private String token;

    /**
     * 登录端类型（MP-小程序用户 / PC-物业后台员工）
     */
    private String userType;

    /**
     * 小程序登录用户信息（userType=MP 时返回）
     */
    private UserVo mpUser;

    /**
     * 是否需要强制补全条款与实名/电话/地址资料（userType=MP 时返回）
     */
    private Boolean needCompleteProfile;

    // --- 以下为PC端后台登录特例字段 ---

    /**
     * PC端物业员工信息（userType=PC 时返回）
     */
    private SysUserVo sysUser;

    /**
     * 当前岗位权限标识列表（userType=PC 时返回）
     */
    private List<String> permKeys;
}
