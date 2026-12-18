package com.itguangtou.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.itguangtou.handler.PageResult;
import com.itguangtou.pojo.dto.HouseDto;
import com.itguangtou.pojo.entity.House;
import com.itguangtou.pojo.vo.HouseVo;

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
}
