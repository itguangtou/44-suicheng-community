package com.itguangtou.pojo.dto;

import com.itguangtou.enums.EnableStatusEnum;
import lombok.Data;

/**
 * 小区管理请求DTO
 */
@Data
public class CommunityDto {

    /**
     * 小区ID（编辑接口必填）
     */
    private Long id;

    /**
     * 小区名称（新增/编辑必填）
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

    // --- 以下为分页检索特例参数 ---

    /**
     * 关键字（小区名称/负责人/电话，page 查询使用）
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
