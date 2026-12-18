package com.itguangtou.pojo.dto;

import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.enums.MpRoleEnum;
import lombok.Data;

/**
 * 小程序用户管理与资料补全请求DTO
 */
@Data
public class UserDto {

    /**
     * 所属小区ID（预留多小区筛选或切换）
     */
    private Long communityId;

    /**
     * 所属小区名称
     */
    private String communityName;

    /**
     * 昵称
     */
    private String nickname;

    /**
     * 头像地址
     */
    private String avatarUrl;

    /**
     * 实名姓名（complete-profile 必填）
     */
    private String realName;

    /**
     * 身份证号（complete-profile 必填）
     */
    private String idCard;

    /**
     * 联系电话（complete-profile 必填）
     */
    private String phone;

    /**
     * 默认联系/收货地址（complete-profile 必填）
     */
    private String address;

    // --- 以下为特定接口参数 ---

    /**
     * 是否确认同意用户协议与隐私条款（首次授权或 complete-profile 必须为 true）
     */
    private Boolean agreedTerms;

    /**
     * 小程序角色（PC端授权更改角色接口使用）
     */
    private MpRoleEnum role;

    /**
     * 账号启用状态（PC端启停接口使用）
     */
    private EnableStatusEnum status;

    /**
     * 查询关键字（姓名/昵称/手机号，page 查询使用）
     */
    private String keyword;

    /**
     * 当前页码（page 查询使用）
     */
    private Long current = 1L;

    /**
     * 每页条数（page 查询使用）
     */
    private Long size = 10L;
}
