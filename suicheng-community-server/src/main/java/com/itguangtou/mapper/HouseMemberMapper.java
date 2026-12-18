package com.itguangtou.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.itguangtou.pojo.entity.HouseMember;
import org.apache.ibatis.annotations.Mapper;

/**
 * 房屋认证审核与成员授权 Mapper
 */
@Mapper
public interface HouseMemberMapper extends BaseMapper<HouseMember> {
}
