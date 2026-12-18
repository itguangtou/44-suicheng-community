package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.enums.SysRoleEnum;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * PC管理后台专用员工账号实体类（对应 tb_sys_user）
 */
@Data
@TableName("tb_sys_user")
public class SysUser {

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 所属小区ID（预留多小区扩展）
     */
    private Long communityId;

    /**
     * 登录账号
     */
    private String username;

    /**
     * BCrypt加密密码
     */
    private String password;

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
     * 账号启用状态
     */
    private EnableStatusEnum status;

    /**
     * 最近登录时间
     */
    private LocalDateTime lastLoginAt;

    /**
     * 逻辑删除标识
     */
    @TableLogic
    private Integer deleted;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}
