package com.itguangtou.controller;

import com.itguangtou.constant.MessageConstants;
import com.itguangtou.constant.SecurityConstants;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.pojo.dto.AuthDto;
import com.itguangtou.pojo.vo.AuthVo;
import com.itguangtou.pojo.vo.UserVo;
import com.itguangtou.service.AuthService;
import com.itguangtou.utils.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 统一认证控制器
 *
 * 接口清单:
 * POST /api/auth/wx-login     小程序微信code登录并自动建档
 * POST /api/auth/wx-phone     小程序绑定微信手机号
 * POST /api/auth/admin-login  PC管理后台员工账密登录
 * GET  /api/auth/me           获取当前登录人信息与权限
 */
@Slf4j
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/wx-login")
    public Result<AuthVo> wxLogin(@RequestBody AuthDto dto) {
        log.info("小程序微信登录请求, communityId={}", dto.getCommunityId());
        return Result.ok(MessageConstants.LOGIN_SUCCESS, authService.wxLogin(dto));
    }

    @RequireLogin(userType = SecurityConstants.USER_TYPE_MP)
    @PostMapping("/wx-phone")
    public Result<UserVo> bindWxPhone(@RequestBody AuthDto dto) {
        Long userId = UserContext.requireMpUserId();
        log.info("小程序绑定微信手机号, userId={}", userId);
        return Result.ok(authService.bindWxPhone(userId, dto));
    }

    @PostMapping("/wx-phone-resolve")
    public Result<java.util.Map<String, String>> resolveWxPhone(@RequestBody AuthDto dto) {
        log.info("小程序登录弹窗解析微信手机号");
        return Result.ok(java.util.Map.of("phone", authService.resolveWxPhone(dto)));
    }

    @PostMapping("/admin-login")
    public Result<AuthVo> adminLogin(@RequestBody AuthDto dto) {
        log.info("PC后台登录请求, username={}", dto.getUsername());
        return Result.ok(MessageConstants.LOGIN_SUCCESS, authService.adminLogin(dto));
    }

    @RequireLogin
    @GetMapping("/me")
    public Result<AuthVo> me() {
        log.debug("获取当前登录态, current={}", UserContext.get());
        return Result.ok(authService.getCurrentAuthInfo());
    }
}
