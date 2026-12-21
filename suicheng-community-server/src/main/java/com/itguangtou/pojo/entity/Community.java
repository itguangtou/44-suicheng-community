package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.itguangtou.enums.EnableStatusEnum;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小区基础信息实体类（对应 tb_community）
 */
@Data
@TableName("tb_community")
public class Community {

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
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
     * 备注说明
     */
    private String remark;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}
