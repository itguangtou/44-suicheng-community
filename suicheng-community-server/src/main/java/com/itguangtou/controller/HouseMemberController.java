package com.itguangtou.controller;

import com.itguangtou.constant.SecurityConstants;
import com.itguangtou.handler.PageResult;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.interceptor.RequireSysPerm;
import com.itguangtou.pojo.dto.HouseMemberDto;
import com.itguangtou.pojo.vo.HouseAuditLogVo;
import com.itguangtou.pojo.vo.HouseMemberVo;
import com.itguangtou.service.HouseMemberService;
import com.itguangtou.utils.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 房屋认证审核与成员/家属授权控制器
 *
 * 接口清单:
 * POST /api/house-member/apply        小程序提交房屋认证或绑定家属申请
 * PUT  /api/house-member/main/{id}    小程序设置主房屋
 * GET  /api/house-member/my           小程序查看我的房屋认证与授权记录
 * GET  /api/house-member/page         PC端分页查询业主认证审核列表
 * PUT  /api/house-member/approve/{id} PC端审核通过(同步升级用户role为owner)
 * PUT  /api/house-member/reject/{id}  PC端审核驳回
 * PUT  /api/house-member/perms/{id}   调整或撤回家属授权权限
 */
@Slf4j
@RestController
@RequestMapping("/house-member")
@RequiredArgsConstructor
public class HouseMemberController {

    private final HouseMemberService houseMemberService;

    @RequireLogin(userType = SecurityConstants.USER_TYPE_MP)
    @PostMapping("/apply")
    public Result<HouseMemberVo> apply(@RequestBody HouseMemberDto dto) {
        Long userId = UserContext.requireMpUserId();
        log.info("小程序提交房屋认证/绑定申请, userId={}, houseId={}, relation={}", userId, dto.getHouseId(), dto.getRelation());
        return Result.ok(houseMemberService.apply(userId, dto));
    }

    @RequireLogin(userType = SecurityConstants.USER_TYPE_MP)
    @PutMapping("/main/{id}")
    public Result<Void> setMain(@PathVariable Long id) {
        Long userId = UserContext.requireMpUserId();
        log.info("小程序设置主房屋, userId={}, memberId={}", userId, id);
        houseMemberService.setMain(userId, id);
        return Result.ok();
    }

    @RequireLogin(userType = SecurityConstants.USER_TYPE_MP)
    @GetMapping("/my")
    public Result<List<HouseMemberVo>> listMy() {
        Long userId = UserContext.requireMpUserId();
        log.debug("查询我的房屋认证记录, userId={}", userId);
        return Result.ok(houseMemberService.listMy(userId));
    }

    @RequireSysPerm("verify")
    @GetMapping("/page")
    public Result<PageResult<HouseMemberVo>> page(HouseMemberDto dto) {
        log.debug("PC端分页查询房屋认证列表, dto={}", dto);
        return Result.ok(houseMemberService.pageVerify(dto));
    }

    @RequireSysPerm("verify")
    @PutMapping("/approve/{id}")
    public Result<Void> approve(@PathVariable Long id, @RequestBody(required = false) HouseMemberDto dto) {
        UserContext.LoginUser current = UserContext.require();
        log.info("PC端通过房屋认证审核, memberId={}, auditorId={}, auditor={}", id, current.getUserId(), current.getDisplayName());
        houseMemberService.approve(id, dto != null ? dto : new HouseMemberDto(), current.getUserId(), current.getDisplayName());
        return Result.ok();
    }

    @RequireSysPerm("verify")
    @PutMapping("/reject/{id}")
    public Result<Void> reject(@PathVariable Long id, @RequestBody HouseMemberDto dto) {
        UserContext.LoginUser current = UserContext.require();
        log.info("PC端驳回房屋认证审核, memberId={}, auditorId={}, auditor={}", id, current.getUserId(), current.getDisplayName());
        houseMemberService.reject(id, dto, current.getUserId(), current.getDisplayName());
        return Result.ok();
    }

    @RequireLogin(userType = SecurityConstants.USER_TYPE_MP)
    @PutMapping("/resubmit/{id}")
    public Result<HouseMemberVo> resubmit(@PathVariable Long id, @RequestBody HouseMemberDto dto) {
        Long userId = UserContext.requireMpUserId();
        log.info("小程序修改并重新提交房屋认证申请, userId={}, memberId={}", userId, id);
        return Result.ok(houseMemberService.resubmit(userId, id, dto));
    }

    @RequireLogin(userType = SecurityConstants.USER_TYPE_MP)
    @DeleteMapping("/{id}")
    public Result<Void> removeApplication(@PathVariable Long id) {
        Long userId = UserContext.requireMpUserId();
        log.info("小程序撤回/删除房屋认证申请, userId={}, memberId={}", userId, id);
        houseMemberService.removeApplication(userId, id);
        return Result.ok();
    }

    @RequireSysPerm("verify")
    @GetMapping("/{id}/logs")
    public Result<List<HouseAuditLogVo>> listAuditLogs(@PathVariable Long id) {
        log.debug("PC端查询房屋认证审核流程流水, memberId={}", id);
        return Result.ok(houseMemberService.listAuditLogs(id));
    }

    @RequireLogin
    @PutMapping("/perms/{id}")
    public Result<Void> updatePerms(@PathVariable Long id, @RequestBody HouseMemberDto dto) {
        UserContext.LoginUser current = UserContext.require();
        boolean isPcAdmin = SecurityConstants.USER_TYPE_PC.equals(current.getUserType());
        log.info("调整房屋成员/家属授权, memberId={}, operator={}", id, current.getUserId());
        houseMemberService.updatePerms(current.getUserId(), isPcAdmin, id, dto);
        return Result.ok();
    }
}
