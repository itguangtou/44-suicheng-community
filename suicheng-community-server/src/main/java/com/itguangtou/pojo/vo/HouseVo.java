package com.itguangtou.pojo.vo;

import com.itguangtou.enums.AuthStatusEnum;
import com.itguangtou.enums.HouseTypeEnum;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 房屋台账视图VO
 */
@Data
public class HouseVo {

    /**
     * 房屋ID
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
     * 楼栋
     */
    private String building;

    /**
     * 单元
     */
    private String unit;

    /**
     * 房号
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
     * 欠费总额（分）
     */
    private Long arrearsFen;

    // --- 以下为详情接口或KPI聚合特例字段 ---

    /**
     * 户内已通过成员列表（详情接口填充）
     */
    private List<HouseMemberVo> members;

    /**
     * 是否当前用户默认主房屋（listMyHouses 接口填充）
     */
    private Boolean isMain;
}
