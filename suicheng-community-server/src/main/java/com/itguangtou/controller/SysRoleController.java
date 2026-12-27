package com.itguangtou.controller;

import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireSysPerm;
import com.itguangtou.pojo.dto.SysRoleDto;
import com.itguangtou.pojo.vo.SysRoleVo;
import com.itguangtou.service.SysRoleService;
import com.itguangtou.utils.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * PC端岗位角色权限矩阵控制器
 *
 * 接口清单:
 * GET /api/sys/role/list 查询5类岗位角色权限矩阵与营销阈值
 * PUT /api/sys/role/perm 更新角色权限矩阵与营销规则
 */
@Slf4j
@RestController
@RequestMapping("/sys/role")
@RequiredArgsConstructor
public class SysRoleController {

    private final SysRoleService sysRoleService;

    @RequireSysPerm("sys")
    @GetMapping("/list")
    public Result<List<SysRoleVo>> list(@RequestParam(required = false) Long communityId) {
        log.debug("查询PC端岗位角色权限矩阵, communityId={}", communityId);
        return Result.ok(sysRoleService.listRoles(UserContext.currentCommunityId()));
    }

    @RequireSysPerm("sys")
    @PutMapping("/perm")
    public Result<SysRoleVo> updatePerm(@RequestBody SysRoleDto dto) {
        log.info("更新PC端岗位权限矩阵, roleCode={}, permKeys={}", dto.getRoleCode(), dto.getPermKeys());
        dto.setCommunityId(UserContext.currentCommunityId());
        return Result.ok(sysRoleService.updateRolePerm(dto));
    }
}
