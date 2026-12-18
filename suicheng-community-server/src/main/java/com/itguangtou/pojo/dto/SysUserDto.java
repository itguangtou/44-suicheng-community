package com.itguangtou.pojo.dto;

import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.enums.SysRoleEnum;
import lombok.Data;

/**
 * PC管理后台员工账号请求DTO
 */
@Data
public class SysUserDto {

    /**
     * 所属小区ID（预留）
     */
    private Long communityId;

    /**
     * 登录账号（新增员工必填）
     */
    private String username;

    /**
     * 员工姓名（新增员工必填）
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

    // --- 以下为启停、改密及分页检索特例参数 ---

    /**
     * 初始或修改后的新密码（新增可选默认123456，改密必填）
     */
    private String password;

    /**
     * 原密码（员工本人修改密码时校验）
     */
    private String oldPassword;

    /**
     * 启用状态（状态切换接口使用）
     */
    private EnableStatusEnum status;

    /**
     * 关键字（登录账号/姓名，page 查询使用）
     */
    private String keyword;

    /**
     * 当前页码（page 查询使用）
     */
    private Long current = 1L;

    /**
     * 每页条数（page 查询使用）
     */
    private Long size = 8L;
}
