package com.itguangtou.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.itguangtou.pojo.entity.House;
import org.apache.ibatis.annotations.Mapper;

/**
 * 房屋台账 Mapper
 */
@Mapper
public interface HouseMapper extends BaseMapper<House> {
}
