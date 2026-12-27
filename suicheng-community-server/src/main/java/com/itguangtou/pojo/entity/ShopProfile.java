package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain=true)
@TableName("tb_shop_profile")
public class ShopProfile {
    @TableId(type=IdType.INPUT)
    private Long shopId;
    private String category;
    private String bank;
    private String tail;
}
