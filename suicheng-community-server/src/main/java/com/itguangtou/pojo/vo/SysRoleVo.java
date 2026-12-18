package com.itguangtou.pojo.vo;

import com.itguangtou.enums.SysRoleEnum;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * PC端岗位角色权限矩阵视图VO
 */
@Data
public class SysRoleVo {

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 所属小区ID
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

    // --- 以下为前端表格展示转换特例字段 ---

    /**
     * 拆分后的权限列表
     */
    private List<String> permList;

    /**
     * 权限布尔映射，方便前端权限矩阵勾选渲染
     */
    private Map<String, Boolean> perms;
}
