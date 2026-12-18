package com.itguangtou.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.itguangtou.pojo.dto.SysRoleDto;
import com.itguangtou.pojo.entity.SysRole;
import com.itguangtou.pojo.vo.SysRoleVo;

import java.util.List;

/**
 * PC端岗位角色权限矩阵服务接口
 */
public interface SysRoleService extends IService<SysRole> {

    /**
     * 查询所有岗位角色权限矩阵
     */
    List<SysRoleVo> listRoles(Long communityId);

    /**
     * 更新角色权限矩阵与营销规则
     */
    SysRoleVo updateRolePerm(SysRoleDto dto);
}
