package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.itguangtou.enums.AuthStatusEnum;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 房屋认证审核流程流水实体（对应 tb_house_audit_log，仅追加不修改）
 */
@Data
@TableName("tb_house_audit_log")
public class HouseAuditLog {

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 关联 tb_house_member.id
     */
    private Long memberId;

    /**
     * 关联 tb_house.id
     */
    private Long houseId;

    /**
     * 申请人小程序用户ID
     */
    private Long userId;

    /**
     * 动作: SUBMIT/RESUBMIT/WITHDRAW/APPROVE/REJECT
     */
    private String action;

    /**
     * 变更前状态
     */
    private AuthStatusEnum fromStatus;

    /**
     * 变更后状态
     */
    private AuthStatusEnum toStatus;

    /**
     * 操作端: MP/PC
     */
    private String operatorType;

    /**
     * 操作人ID
     */
    private Long operatorId;

    /**
     * 操作人姓名
     */
    private String operatorName;

    /**
     * 备注/审批意见/驳回原因
     */
    private String remark;

    /**
     * 操作时间
     */
    private LocalDateTime createdAt;
}
