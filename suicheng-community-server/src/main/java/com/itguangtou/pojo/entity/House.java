package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.itguangtou.enums.AuthStatusEnum;
import com.itguangtou.enums.HouseTypeEnum;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 房屋台账实体类（对应 tb_house）
 */
@Data
@TableName("tb_house")
public class House {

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
     * 完整房屋名称
     */
    private String fullRoom;

    /**
     * 建筑面积（㎡）
     */
    private BigDecimal area;

    /**
     * 房屋类型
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
     * 认证状态
     */
    private AuthStatusEnum authStatus;

    /**
     * 当前欠费总额（分）
     */
    private Long arrearsFen;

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
