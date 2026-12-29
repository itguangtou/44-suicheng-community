package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;

@Data
@Accessors(chain = true)
@TableName("tb_shop_applyment")
public class ShopApplyment {
    @TableId(type = IdType.INPUT)
    private Long shopId;
    private Integer revision;
    private String applyNo;
    private String merchantNo;
    private LocalDateTime dueAt;
}
