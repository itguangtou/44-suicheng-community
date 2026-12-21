package com.itguangtou.controller;

import com.itguangtou.handler.PageResult;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.interceptor.RequireSysPerm;
import com.itguangtou.pojo.dto.CommunityDto;
import com.itguangtou.pojo.vo.CommunityVo;
import com.itguangtou.service.CommunityService;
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
 * 小区管理控制器
 *
 * 接口清单:
 * GET    /api/community/list 查询启用中的小区列表(供PC与小程序下拉选择)
 * GET    /api/community/page PC端分页查询小区列表(含关联房屋数量)
 * POST   /api/community      PC端新增小区
 * PUT    /api/community      PC端编辑小区信息或启停状态
 * DELETE /api/community/{id} PC端删除小区(有关联数据时拦截)
 */
@Slf4j
@RestController
@RequestMapping("/community")
@RequiredArgsConstructor
public class CommunityController {

    private final CommunityService communityService;

    @RequireLogin
    @GetMapping("/list")
    public Result<List<CommunityVo>> list() {
        log.debug("查询启用中的小区列表");
        return Result.ok(communityService.listEnabled());
    }

    @RequireSysPerm("verify")
    @GetMapping("/page")
    public Result<PageResult<CommunityVo>> page(CommunityDto dto) {
        log.debug("PC端分页查询小区, dto={}", dto);
        return Result.ok(communityService.pageCommunities(dto));
    }

    @RequireSysPerm("verify")
    @PostMapping
    public Result<CommunityVo> create(@RequestBody CommunityDto dto) {
        log.info("PC端新增小区, name={}, manager={}", dto.getName(), dto.getManagerName());
        return Result.ok(communityService.saveOrUpdateCommunity(dto, true));
    }

    @RequireSysPerm("verify")
    @PutMapping
    public Result<CommunityVo> update(@RequestBody CommunityDto dto) {
        log.info("PC端编辑小区, id={}, name={}", dto.getId(), dto.getName());
        return Result.ok(communityService.saveOrUpdateCommunity(dto, false));
    }

    @RequireSysPerm("verify")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        log.info("PC端删除小区, id={}", id);
        communityService.deleteCommunity(id);
        return Result.ok();
    }
}
