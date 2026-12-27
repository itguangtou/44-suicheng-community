package com.itguangtou.pojo.vo;

import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.enums.SysRoleEnum;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * PC管理后台员工账号视图VO
 */
@Data
public class SysUserVo {
    private String bindingId;
    private String wechatLabel;

    /**
     * 员工ID
     */
    private Long id;

    /**
     * 所属小区ID
     */
    private Long communityId;

    /**
     * 登录账号
     */
    private String username;

    /**
     * 员工姓名
     */
    private String realName;

    /**
     * 手机号
     */
    private String phone;

    /**
     * 岗位角色枚举
     */
    private SysRoleEnum roleCode;

    /**
     * 岗位中文名称
     */
    private String roleLabel;

    /**
     * 账号启用状态
     */
    private EnableStatusEnum status;

    /**
     * 是否启用中（方便前端表格布尔渲染）
     */
    private Boolean enabled;

    /**
     * 最近登录时间
     */
    private LocalDateTime lastLoginAt;
}
