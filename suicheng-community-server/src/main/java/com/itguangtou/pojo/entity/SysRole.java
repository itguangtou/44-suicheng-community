package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.itguangtou.enums.SysRoleEnum;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * PC端岗位角色权限矩阵实体类（对应 tb_sys_role）
 */
@Data
@TableName("tb_sys_role")
public class SysRole {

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
     * 岗位角色枚举
     */
    private SysRoleEnum roleCode;

    /**
     * 岗位名称
     */
    private String roleLabel;

    /**
     * 权限标识集合（逗号分隔）
     */
    private String permKeys;

    /**
     * 营销权限与阈值规则JSON
     */
    private String marketingRule;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}
