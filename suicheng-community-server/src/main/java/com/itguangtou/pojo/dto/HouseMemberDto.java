package com.itguangtou.pojo.dto;

import com.itguangtou.enums.AuthStatusEnum;
import com.itguangtou.enums.HouseRelationEnum;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 房屋认证申请与成员/家属授权请求DTO
 */
@Data
public class HouseMemberDto {

    /**
     * 所属小区ID（预留）
     */
    private Long communityId;

    /**
     * 房屋ID（apply 接口必填）
     */
    private Long houseId;

    /**
     * 申请人或成员姓名（apply 接口必填）
     */
    private String name;

    /**
     * 联系电话（apply 接口必填）
     */
    private String phone;

    /**
     * 与房屋关系枚举
     */
    private HouseRelationEnum relation;

    /**
     * 佐证材料说明（apply 接口使用）
     */
    private String certInfo;

    /**
     * 材料照片地址（逗号分隔，apply 接口使用）
     */
    private String certUrls;

    /**
     * 是否设为主房屋
     */
    private Boolean isMain;

    /**
     * 家属授权权限标识（如 order_pay,health_view,confirm_service,alert_notify）
     */
    private String authPerms;

    // --- 以下为审核与分页查询特例参数 ---

    /**
     * 租户认证截止日期（approve 租户申请时使用）
     */
    private LocalDate validUntil;

    /**
     * 驳回原因（reject 接口必填，兼容旧参数）
     */
    private String rejectReason;

    /**
     * 审批意见（approve 选填，reject 与 rejectReason 二选一必填）
     */
    private String auditRemark;

    /**
     * 审核状态过滤（page 查询使用）
     */
    private AuthStatusEnum authStatus;

    /**
     * 仅查询已审核历史（已通过或已驳回，page 查询特例使用）
     */
    private Boolean historyOnly;

    /**
     * 关键字（姓名/手机号，page 查询使用）
     */
    private String keyword;

    /**
     * 当前页码（page 查询使用）
     */
    private Long current = 1L;

    /**
     * 每页条数（page 查询使用）
     */
    private Long size = 8L;

    // --- 以下为小程序手填台账外新房号特例参数（houseId 为空时使用） ---

    /**
     * 楼栋（手填新房号必填）
     */
    private String building;

    /**
     * 单元（手填新房号必填）
     */
    private String unit;

    /**
     * 房号（手填新房号必填）
     */
    private String roomNo;

    /**
     * 建筑面积（㎡，手填新房号可选）
     */
    private BigDecimal area;
}
