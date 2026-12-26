package com.itguangtou.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.pojo.entity.VisitItem;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface VisitItemMapper extends BaseMapper<VisitItem> {
    // 搜索词中的 % 和 _ 按字面匹配。
    static LambdaQueryWrapper<VisitItem> matchName(String keyword) {
        return Wrappers.<VisitItem>lambdaQuery().apply(keyword != null, "locate({0},name)>0", keyword);
    }
}
