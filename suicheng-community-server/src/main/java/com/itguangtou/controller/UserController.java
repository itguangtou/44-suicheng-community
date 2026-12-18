package com.itguangtou.controller;

import com.itguangtou.constant.SecurityConstants;
import com.itguangtou.handler.PageResult;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.interceptor.RequireSysPerm;
import com.itguangtou.pojo.dto.UserDto;
import com.itguangtou.pojo.vo.UserVo;
import com.itguangtou.service.UserService;
import com.itguangtou.utils.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序统一用户控制器
 *
 * 接口清单:
 * POST /api/user/complete-profile 小程序注册后强制补全(条款+实名+身份证+电话+地址)
 * PUT  /api/user/profile          小程序修改个人资料或默认小区
 * GET  /api/user/page             PC端分页查询居民用户
 * PUT  /api/user/{id}/role        PC端授权或变更小程序用户角色
 * PUT  /api/user/{id}/status      PC端启用或禁用小程序用户
 */
@Slf4j
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @RequireLogin(userType = SecurityConstants.USER_TYPE_MP)
    @PostMapping("/complete-profile")
    public Result<UserVo> completeProfile(@RequestBody UserDto dto) {
        Long userId = UserContext.requireMpUserId();
        log.info("小程序用户强制资料补全, userId={}, realName={}", userId, dto.getRealName());
        return Result.ok(userService.completeProfile(userId, dto));
    }

    @RequireLogin(userType = SecurityConstants.USER_TYPE_MP)
    @PutMapping("/profile")
    public Result<UserVo> updateProfile(@RequestBody UserDto dto) {
        Long userId = UserContext.requireMpUserId();
        log.info("更新小程序用户资料, userId={}", userId);
        return Result.ok(userService.updateProfile(userId, dto));
    }

    @RequireSysPerm("verify")
    @GetMapping("/page")
    public Result<PageResult<UserVo>> page(UserDto dto) {
        log.debug("PC端分页查询居民用户, dto={}", dto);
        return Result.ok(userService.pageUsers(dto));
    }

    @RequireSysPerm("sys")
    @PutMapping("/{id}/role")
    public Result<Void> updateRole(@PathVariable Long id, @RequestBody UserDto dto) {
        log.info("PC端调整小程序用户角色, targetUserId={}, role={}", id, dto.getRole());
        userService.updateRole(id, dto.getRole());
        return Result.ok();
    }

    @RequireSysPerm("sys")
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestBody UserDto dto) {
        log.info("PC端调整小程序用户状态, targetUserId={}, status={}", id, dto.getStatus());
        userService.updateStatus(id, dto.getStatus());
        return Result.ok();
    }
}
