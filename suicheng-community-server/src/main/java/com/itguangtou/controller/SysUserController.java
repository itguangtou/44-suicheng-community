package com.itguangtou.controller;

import com.itguangtou.constant.SecurityConstants;
import com.itguangtou.handler.PageResult;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.interceptor.RequireSysPerm;
import com.itguangtou.pojo.dto.SysUserDto;
import com.itguangtou.pojo.vo.SysUserVo;
import com.itguangtou.service.SysUserService;
import com.itguangtou.service.StaffWechatService;
import org.springframework.web.bind.annotation.RequestParam;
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
 * PC管理后台员工账号控制器
 *
 * 接口清单:
 * GET  /api/sys/user/page        PC端分页检索员工账号
 * POST /api/sys/user             PC端新增物业员工账号
 * PUT  /api/sys/user/{id}/status PC端启用或停用员工账号
 * PUT  /api/sys/user/password    员工本人修改密码
 */
@Slf4j
@RestController
@RequestMapping("/sys/user")
@RequiredArgsConstructor
public class SysUserController {

    private final SysUserService sysUserService;

    private final StaffWechatService wechat;

    @RequireSysPerm("sys")
    @GetMapping("/wechat/search")
    public Result<PageResult<StaffWechatService.Candidate>> search(@RequestParam String keyword,
            @RequestParam(defaultValue="1") int page) {
        return Result.ok(wechat.search(keyword, page));
    }

    @RequireSysPerm("sys")
    @PostMapping("/{id}/wechat/{userId}")
    public Result<Void> bind(@PathVariable long id, @PathVariable long userId) {
        wechat.bind(id, userId);
        return Result.ok();
    }

    @RequireSysPerm("sys")
    @PostMapping("/{id}/unbind/{bindingId}")
    public Result<Void> unbind(@PathVariable long id, @PathVariable long bindingId) {
        wechat.unbind(id, bindingId);
        return Result.ok();
    }

    @RequireSysPerm("sys")
    @GetMapping("/page")
    public Result<PageResult<SysUserVo>> page(SysUserDto dto) {
        log.debug("PC端分页查询员工账号, dto={}", dto);
        dto.setCommunityId(UserContext.currentCommunityId());
        var result = sysUserService.pageSysUsers(dto);
        wechat.populate(result.getRecords());
        return Result.ok(result);
    }

    @RequireSysPerm("sys")
    @PostMapping
    public Result<SysUserVo> create(@RequestBody SysUserDto dto) {
        log.info("PC端新增员工账号, username={}, role={}", dto.getUsername(), dto.getRoleCode());
        dto.setCommunityId(UserContext.currentCommunityId());
        return Result.ok(sysUserService.createSysUser(dto));
    }

    @RequireSysPerm("sys")
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestBody SysUserDto dto) {
        log.info("PC端切换员工账号状态, id={}, status={}", id, dto.getStatus());
        sysUserService.updateStatus(id, dto.getStatus());
        return Result.ok();
    }

    @RequireLogin(userType = SecurityConstants.USER_TYPE_PC)
    @PutMapping("/password")
    public Result<Void> updateOwnPassword(@RequestBody SysUserDto dto) {
        Long userId = UserContext.requirePcUserId();
        log.info("PC端员工修改个人密码, sysUserId={}", userId);
        sysUserService.updatePassword(userId, dto, true);
        return Result.ok();
    }
}
