package com.itguangtou.pojo.dto;

import com.itguangtou.enums.SysRoleEnum;
import lombok.Data;

/**
 * PC端角色权限矩阵更新请求DTO
 */
@Data
public class SysRoleDto {

    /**
     * 所属小区ID（预留）
     */
    private Long communityId;

    /**
     * 岗位角色枚举（必填）
     */
    private SysRoleEnum roleCode;

    /**
     * 权限标识集合（逗号分隔，如 bill,dun,repair）
     */
    private String permKeys;

    // --- 以下为营销权限阈值更新特例参数 ---

    /**
     * 营销权限与阈值规则JSON
     */
    private String marketingRule;
}
