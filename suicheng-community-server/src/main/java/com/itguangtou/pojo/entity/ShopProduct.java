package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_product")
public class ShopProduct {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long shopId;
    private String name;
    private String category;
    private String description;
    private Long price;
    private String unit;
    private String spec;
    private Integer stock;
    private Integer sales;
    private String cover;
    private String extraImages;
    private String status;
    private String reason;
    private Long reviewer;
    private LocalDateTime submittedAt;
    private LocalDateTime reviewedAt;
}
