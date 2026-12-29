package com.itguangtou.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.itguangtou.pojo.entity.House;
import org.apache.ibatis.annotations.Mapper;

/**
 * 房屋台账 Mapper
 */
@Mapper
public interface HouseMapper extends BaseMapper<House> {
    default void orderByRoom(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<House> query) {
        query.last("""
            ORDER BY CAST(COALESCE(REGEXP_SUBSTR(building,'[0-9]+'),'0') AS UNSIGNED), building,
                     CAST(COALESCE(REGEXP_SUBSTR(unit,'[0-9]+'),'0') AS UNSIGNED), unit,
                     CAST(COALESCE(REGEXP_SUBSTR(room_no,'[0-9]+'),'0') AS UNSIGNED), room_no,id
            """);
    }
}
