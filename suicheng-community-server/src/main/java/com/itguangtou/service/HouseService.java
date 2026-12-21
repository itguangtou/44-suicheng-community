package com.itguangtou.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.itguangtou.handler.PageResult;
import com.itguangtou.pojo.dto.HouseDto;
import com.itguangtou.pojo.entity.House;
import com.itguangtou.pojo.vo.HouseVo;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 房屋台账服务接口
 */
public interface HouseService extends IService<House> {

    /**
     * 房屋台账分页查询
     */
    PageResult<HouseVo> pageHouses(HouseDto dto);

    /**
     * 按小区获取「楼栋 -> 单元 -> 房号」三级联动树
     */
    List<Map<String, Object>> getTree(Long communityId);

    /**
     * 获取房屋台账顶部统计KPI
     */
    Map<String, Object> getKpi(Long communityId);

    /**
     * 获取房屋详情（含户内已认证成员）
     */
    HouseVo getDetail(Long id);

    /**
     * 新增或编辑房屋档案
     */
    HouseVo saveOrUpdateHouse(HouseDto dto, boolean isCreate);

    /**
     * 查询当前登录用户名下已关联房屋
     */
    List<HouseVo> listMyHouses(Long userId);

    /**
     * 导出房屋批量导入 Excel 模板
     */
    void exportImportTemplate(HttpServletResponse response);

    /**
     * Excel 批量导入房屋台账
     */
    Map<String, Object> importExcel(Long communityId, MultipartFile file);
}
