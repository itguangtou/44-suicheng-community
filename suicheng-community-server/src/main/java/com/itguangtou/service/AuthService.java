package com.itguangtou.service;

import com.itguangtou.pojo.dto.AuthDto;
import com.itguangtou.pojo.vo.AuthVo;
import com.itguangtou.pojo.vo.UserVo;

/**
 * 统一认证服务接口（小程序微信登录 + PC后台账密登录）
 */
public interface AuthService {

    /**
     * 小程序微信登录（自动建档）
     */
    AuthVo wxLogin(AuthDto dto);

    /**
     * 绑定微信授权手机号
     */
    UserVo bindWxPhone(Long userId, AuthDto dto);

    /**
     * 仅解析微信授权手机号（首次登录表单回填用，不落库）
     */
    String resolveWxPhone(AuthDto dto);

    /**
     * PC管理后台员工账号密码登录
     */
    AuthVo adminLogin(AuthDto dto);

    /**
     * 获取当前登录人最新信息及权限
     */
    AuthVo getCurrentAuthInfo();
}
