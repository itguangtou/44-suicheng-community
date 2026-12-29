package com.itguangtou.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.itguangtou.pojo.entity.HouseMember;
import org.apache.ibatis.annotations.Mapper;

/**
 * 房屋认证审核与成员授权 Mapper
 */
@Mapper
public interface HouseMemberMapper extends BaseMapper<HouseMember> {
    // 在 MP 分页前对所有符合条件的申请排序，审核结果共用一个历史队列。
    default void orderForReview(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<HouseMember> query) {
        query.last("""
            ORDER BY CASE WHEN auth_status=1 THEN 0 ELSE 1 END,
                     CASE WHEN auth_status=1 THEN COALESCE(
                         (SELECT MAX(l.created_at) FROM tb_house_audit_log l
                          WHERE l.member_id=tb_house_member.id AND l.action='RESUBMIT'),created_at) END,
                     CASE WHEN auth_status=1 THEN id END,
                     COALESCE(audit_time, created_at) DESC, id DESC
            """);
    }
}
