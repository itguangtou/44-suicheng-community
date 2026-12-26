package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_visit_service")
public class VisitItem {
    private String serviceType;
    private String coverUrl;
    private String recommendUrl;
    private String description;
    private String detail;
    private String unit;
    private Integer sortOrder;
    private Boolean recommended;
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long communityId;
    private String category;
    private String name;
    private Integer price;
    private Integer durationMinutes;
    private Integer capacity;
    private String levels;
    private Boolean risky;
    private Boolean enabled;
}
