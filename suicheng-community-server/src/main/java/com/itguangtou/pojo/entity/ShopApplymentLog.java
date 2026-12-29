package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;

@Data
@Accessors(chain = true)
@TableName("tb_shop_applyment_log")
public class ShopApplymentLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long shopId;
    private String applyNo;
    private String stage;
    private String detail;
    private LocalDateTime createdAt;
}
