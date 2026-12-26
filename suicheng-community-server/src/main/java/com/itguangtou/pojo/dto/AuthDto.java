package com.itguangtou.pojo.dto;

import lombok.Data;

/**
 * 统一认证请求参数DTO
 */
@Data
public class AuthDto {

    /**
     * 所属小区ID（预留，不传默认荷香东苑）
     */
    private Long communityId;

    // --- 以下为小程序登录/绑定手机接口参数 ---

    /**
     * 小程序 wx.login 临时凭证（wx-login 接口必填）
     */
    private String code;

    /** 仅恢复已同意协议的账号，禁止自动建档。 */
    private Boolean existingOnly;

    /**
     * 微信 getPhoneNumber 动态令牌（wx-phone 接口必填）
     */
    private String phoneCode;

    // --- 以下为PC后台账密登录接口参数 ---

    /**
     * PC管理员登录账号（admin-login 接口必填）
     */
    private String username;

    /**
     * PC管理员登录密码（admin-login 接口必填）
     */
    private String password;
}
