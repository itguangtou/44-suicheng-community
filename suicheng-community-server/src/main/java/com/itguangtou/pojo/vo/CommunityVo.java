package com.itguangtou.pojo.vo;

import com.itguangtou.enums.EnableStatusEnum;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小区管理视图VO
 */
@Data
public class CommunityVo {

    /**
     * 小区ID
     */
    private Long id;

    /**
     * 小区名称
     */
    private String name;

    /**
     * 小区详细地址
     */
    private String address;

    /**
     * 物业负责人
     */
    private String managerName;

    /**
     * 联系电话/服务中心热线
     */
    private String managerPhone;

    /**
     * 物业办公时间
     */
    private String serviceTime;

    /**
     * 启用状态
     */
    private EnableStatusEnum status;

    /**
     * 是否启用中
     */
    private Boolean enabled;

    /**
     * 备注说明
     */
    private String remark;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    // --- 以下为统计聚合特例字段 ---

    /**
     * 关联在册房屋数量
     */
    private Long houseCount;
}
