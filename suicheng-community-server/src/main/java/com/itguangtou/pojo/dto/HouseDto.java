package com.itguangtou.pojo.dto;

import com.itguangtou.enums.AuthStatusEnum;
import com.itguangtou.enums.HouseTypeEnum;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 房屋台账请求DTO
 */
@Data
public class HouseDto {

    /**
     * 房屋ID（编辑接口必填）
     */
    private Long id;

    /**
     * 所属小区ID（预留多小区扩展）
     */
    private Long communityId;

    /**
     * 小区名称
     */
    private String communityName;

    /**
     * 楼栋（如 3栋）
     */
    private String building;

    /**
     * 单元（如 2单元）
     */
    private String unit;

    /**
     * 房号（如 501室）
     */
    private String roomNo;

    /**
     * 完整房号（新增/编辑时未传则自动拼接）
     */
    private String fullRoom;

    /**
     * 建筑面积（㎡）
     */
    private BigDecimal area;

    /**
     * 房屋类型枚举
     */
    private HouseTypeEnum houseType;

    /**
     * 产权人姓名
     */
    private String ownerName;

    /**
     * 产权人手机号
     */
    private String ownerPhone;

    /**
     * 认证状态枚举
     */
    private AuthStatusEnum authStatus;

    /**
     * 欠费金额（分）
     */
    private Long arrearsFen;

    // --- 以下为分页检索特例参数 ---

    /**
     * 关键字（房号/产权人/手机号，page 查询使用）
     */
    private String keyword;

    /**
     * 是否仅筛选欠费房屋（page 查询使用）
     */
    private Boolean onlyArrears;

    /**
     * 当前页码（page 查询使用）
     */
    private Long current = 1L;

    /**
     * 每页条数（page 查询使用）
     */
    private Long size = 8L;
}
