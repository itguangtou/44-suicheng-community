package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.itguangtou.enums.AuthStatusEnum;
import com.itguangtou.enums.HouseRelationEnum;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 房屋认证审核与成员授权实体类（对应 tb_house_member）
 */
@Data
@TableName("tb_house_member")
public class HouseMember {

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 所属小区ID（预留多小区扩展）
     */
    private Long communityId;

    /**
     * 关联房屋ID
     */
    private Long houseId;

    /**
     * 关联小程序用户ID
     */
    private Long userId;

    /**
     * 申请人或成员姓名
     */
    private String name;

    /**
     * 联系电话
     */
    private String phone;

    /**
     * 与房屋关系
     */
    private HouseRelationEnum relation;

    /**
     * 佐证材料说明
     */
    private String certInfo;

    /**
     * 证件照片地址（逗号分隔）
     */
    private String certUrls;

    /**
     * 是否设为主房屋
     */
    private Boolean isMain;

    /**
     * 审核状态
     */
    private AuthStatusEnum authStatus;

    /**
     * 租户认证截止日期
     */
    private LocalDate validUntil;

    /**
     * 驳回原因
     */
    private String rejectReason;

    /**
     * 审批意见（通过备注或驳回原因）
     */
    private String auditRemark;

    /**
     * 家属授权权限标识（逗号分隔）
     */
    private String authPerms;

    /**
     * 审核人ID
     */
    private Long auditorId;

    /**
     * 审核员姓名
     */
    private String auditorName;

    /**
     * 审核时间
     */
    private LocalDateTime auditTime;

    /**
     * 逻辑删除标识
     */
    @TableLogic
    private Integer deleted;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}
