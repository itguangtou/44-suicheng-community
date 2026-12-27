package com.itguangtou.controller;

import com.itguangtou.constant.SecurityConstants;
import com.itguangtou.handler.PageResult;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.interceptor.RequireSysPerm;
import com.itguangtou.pojo.dto.HouseDto;
import com.itguangtou.pojo.vo.HouseVo;
import com.itguangtou.service.HouseService;
import com.itguangtou.utils.UserContext;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 房屋台账控制器
 *
 * 接口清单:
 * GET  /api/house/page             分页检索房屋台账
 * GET  /api/house/tree             按小区获取楼栋->单元->房号三级联动树
 * GET  /api/house/kpi              PC端获取房屋台账顶部KPI汇总
 * GET  /api/house/my               小程序获取当前用户名下已绑定房屋
 * GET  /api/house/{id}             获取房屋详情与户内认证成员
 * POST /api/house                  PC端新增房屋档案
 * PUT  /api/house                  PC端编辑房屋档案
 * GET  /api/house/import-template  PC端下载房屋批量导入Excel模板
 * POST /api/house/import           PC端Excel批量导入房屋台账
 */
@Slf4j
@RestController
@RequestMapping("/house")
@RequiredArgsConstructor
public class HouseController {

    private final HouseService houseService;

    @RequireSysPerm("verify")
    @GetMapping("/page")
    public Result<PageResult<HouseVo>> page(HouseDto dto) {
        log.debug("查询房屋台账分页, dto={}", dto);
        dto.setCommunityId(UserContext.currentCommunityId());
        return Result.ok(houseService.pageHouses(dto));
    }

    @RequireLogin
    @GetMapping("/tree")
    public Result<List<Map<String, Object>>> tree(@RequestParam(required = false) Long communityId) {
        log.debug("获取小区房屋三级联动树, communityId={}", communityId);
        return Result.ok(houseService.getTree(SecurityConstants.USER_TYPE_PC.equals(UserContext.require().getUserType())
                ? UserContext.currentCommunityId() : communityId));
    }

    @RequireLogin(userType = SecurityConstants.USER_TYPE_PC)
    @GetMapping("/kpi")
    public Result<Map<String, Object>> kpi(@RequestParam(required = false) Long communityId) {
        log.debug("获取房屋台账KPI, communityId={}", communityId);
        return Result.ok(houseService.getKpi(UserContext.currentCommunityId()));
    }

    @RequireLogin(userType = SecurityConstants.USER_TYPE_MP)
    @GetMapping("/my")
    public Result<List<HouseVo>> myHouses() {
        Long userId = UserContext.requireMpUserId();
        log.debug("查询当前业主名下房屋, userId={}", userId);
        return Result.ok(houseService.listMyHouses(userId));
    }

    @RequireSysPerm("verify")
    @GetMapping("/{id}")
    public Result<HouseVo> detail(@PathVariable Long id) {
        log.debug("获取房屋详情, id={}", id);
        return Result.ok(houseService.getDetail(id));
    }

    @RequireSysPerm("verify")
    @PostMapping
    public Result<HouseVo> create(@RequestBody HouseDto dto) {
        log.info("PC端新增房屋档案, building={}, roomNo={}", dto.getBuilding(), dto.getRoomNo());
        return Result.ok(houseService.saveOrUpdateHouse(dto, true));
    }

    @RequireSysPerm("verify")
    @PutMapping
    public Result<HouseVo> update(@RequestBody HouseDto dto) {
        log.info("PC端更新房屋档案, id={}", dto.getId());
        return Result.ok(houseService.saveOrUpdateHouse(dto, false));
    }

    @RequireSysPerm("verify")
    @GetMapping("/import-template")
    public void exportTemplate(HttpServletResponse response) {
        log.info("PC端下载房屋台账导入模板");
        houseService.exportImportTemplate(response);
    }

    @RequireSysPerm("verify")
    @PostMapping("/import")
    public Result<Map<String, Object>> importExcel(
            @RequestParam(required = false) Long communityId,
            @RequestParam("file") MultipartFile file) {
        log.info("PC端Excel批量导入房屋台账, communityId={}, file={}", communityId, file.getOriginalFilename());
        return Result.ok(houseService.importExcel(UserContext.currentCommunityId(), file));
    }
}
