package com.itguangtou.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.itguangtou.pojo.entity.HouseAuditLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 房屋认证审核流程流水 Mapper
 */
@Mapper
public interface HouseAuditLogMapper extends BaseMapper<HouseAuditLog> {
}
