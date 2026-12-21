package com.itguangtou.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.itguangtou.handler.PageResult;
import com.itguangtou.pojo.dto.CommunityDto;
import com.itguangtou.pojo.entity.Community;
import com.itguangtou.pojo.vo.CommunityVo;

import java.util.List;

/**
 * 小区管理服务接口
 */
public interface CommunityService extends IService<Community> {

    /**
     * 查询启用中的小区列表（下拉选择）
     */
    List<CommunityVo> listEnabled();

    /**
     * PC端分页查询小区（含关联房屋数量统计）
     */
    PageResult<CommunityVo> pageCommunities(CommunityDto dto);

    /**
     * 新增或编辑小区
     */
    CommunityVo saveOrUpdateCommunity(CommunityDto dto, boolean isCreate);

    /**
     * 删除小区（存在关联房屋或用户时拦截）
     */
    void deleteCommunity(Long id);
}
