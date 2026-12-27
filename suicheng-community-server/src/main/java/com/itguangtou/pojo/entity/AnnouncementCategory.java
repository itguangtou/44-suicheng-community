package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 社区公告分类实体（对应 tb_announcement_category）
 */
@Data
@TableName("tb_announcement_category")
public class AnnouncementCategory {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long communityId;

    private String name;

    private Integer sortOrder;

    /**
     * 状态: 1-启用 0-停用
     */
    private Integer status;

    /**
     * 是否未登录公开可见: 1-是 0-否
     */
    private Boolean isPublic;

    private String createdAt;

    private String updatedAt;
}
