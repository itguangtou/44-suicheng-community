package com.itguangtou.pojo.dto;

import com.itguangtou.enums.AuthStatusEnum;
import com.itguangtou.enums.HouseRelationEnum;
import lombok.Data;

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
     * 驳回原因（reject 接口必填）
     */
    private String rejectReason;

    /**
     * 审核状态过滤（page 查询使用）
     */
    private AuthStatusEnum authStatus;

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
}
