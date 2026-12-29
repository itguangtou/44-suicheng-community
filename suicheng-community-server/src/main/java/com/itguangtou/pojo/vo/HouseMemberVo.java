package com.itguangtou.pojo.vo;

import com.itguangtou.enums.AuthStatusEnum;
import com.itguangtou.enums.HouseRelationEnum;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 房屋认证审核与成员授权视图VO
 */
@Data
public class HouseMemberVo {

    /**
     * 记录ID
     */
    private Long id;

    /**
     * 所属小区ID
     */
    private Long communityId;

    /**
     * 关联房屋ID
     */
    private Long houseId;

    /**
     * 关联用户ID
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
     * 租户认证有效期截止日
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
     * 家属授权权限标识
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
     * 提交时间
     */
    private LocalDateTime createdAt;
    private LocalDateTime submittedAt;

    // --- 以下为关联房屋展示特例字段 ---

    /**
     * 完整房屋名称
     */
    private String fullRoom;

    /**
     * 建筑面积（㎡）
     */
    private BigDecimal area;
}
