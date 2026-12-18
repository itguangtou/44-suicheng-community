package com.itguangtou.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.enums.MpRoleEnum;
import com.itguangtou.handler.PageResult;
import com.itguangtou.pojo.dto.UserDto;
import com.itguangtou.pojo.entity.User;
import com.itguangtou.pojo.vo.UserVo;

/**
 * 小程序统一用户服务接口
 */
public interface UserService extends IService<User> {

    /**
     * 转换用户视图对象（含脱敏与资料完整度校验）
     */
    UserVo toUserVo(User user);

    /**
     * 注册后强制资料补全（条款同意 + 实名 + 身份证 + 电话 + 地址）
     */
    UserVo completeProfile(Long userId, UserDto dto);

    /**
     * 更新个人资料或默认小区
     */
    UserVo updateProfile(Long userId, UserDto dto);

    /**
     * PC端分页检索小程序居民用户
     */
    PageResult<UserVo> pageUsers(UserDto dto);

    /**
     * PC端授权/变更小程序用户角色
     */
    void updateRole(Long userId, MpRoleEnum role);

    /**
     * PC端启用或禁用小程序用户账号
     */
    void updateStatus(Long userId, EnableStatusEnum status);
}
