package com.itguangtou.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.handler.PageResult;
import com.itguangtou.pojo.dto.SysUserDto;
import com.itguangtou.pojo.entity.SysUser;
import com.itguangtou.pojo.vo.SysUserVo;

/**
 * PC管理后台员工账号服务接口
 */
public interface SysUserService extends IService<SysUser> {

    /**
     * 转换员工视图对象（隐藏密码）
     */
    SysUserVo toSysUserVo(SysUser sysUser);

    /**
     * PC端员工分页列表
     */
    PageResult<SysUserVo> pageSysUsers(SysUserDto dto);

    /**
     * 新增物业员工账号
     */
    SysUserVo createSysUser(SysUserDto dto);

    /**
     * 启用或停用员工账号
     */
    void updateStatus(Long id, EnableStatusEnum status);

    /**
     * 修改本人密码或重置员工密码
     */
    void updatePassword(Long targetId, SysUserDto dto, boolean verifyOldPassword);
}
