package com.itguangtou.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.itguangtou.handler.PageResult;
import com.itguangtou.pojo.dto.HouseMemberDto;
import com.itguangtou.pojo.entity.HouseMember;
import com.itguangtou.pojo.vo.HouseAuditLogVo;
import com.itguangtou.pojo.vo.HouseMemberVo;

import java.util.List;

/**
 * 房屋认证审核与成员授权服务接口
 */
public interface HouseMemberService extends IService<HouseMember> {

    /**
     * 业主提交房屋认证申请或绑定家属
     */
    HouseMemberVo apply(Long userId, HouseMemberDto dto);

    /**
     * 设置当前主房屋
     */
    void setMain(Long userId, Long memberId);

    /**
     * 查询我的房屋认证与家属授权记录
     */
    List<HouseMemberVo> listMy(Long userId);

    /**
     * 物业端认证审核分页列表
     */
    PageResult<HouseMemberVo> pageVerify(HouseMemberDto dto);

    /**
     * 物业审核通过（同步更新房屋状态并升级申请人 User.role 为 owner）
     */
    void approve(Long memberId, HouseMemberDto dto, Long auditorId, String auditorName);

    /**
     * 物业审核驳回
     */
    void reject(Long memberId, HouseMemberDto dto, Long auditorId, String auditorName);

    /**
     * 业主修改并重新提交已驳回的房屋认证申请
     */
    HouseMemberVo resubmit(Long userId, Long memberId, HouseMemberDto dto);

    /**
     * 小程序撤回待审核申请或删除已驳回记录
     */
    void removeApplication(Long userId, Long memberId);

    /**
     * 查询某条房屋认证申请的完整审核流程流水
     */
    List<HouseAuditLogVo> listAuditLogs(Long memberId);

    /**
     * 调整或撤回家属授权权限
     */
    void updatePerms(Long operatorId, boolean isPcAdmin, Long memberId, HouseMemberDto dto);
}
