package com.itguangtou.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.itguangtou.pojo.entity.User;
import org.apache.ibatis.annotations.Mapper;

/**
 * 小程序用户 Mapper
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}
