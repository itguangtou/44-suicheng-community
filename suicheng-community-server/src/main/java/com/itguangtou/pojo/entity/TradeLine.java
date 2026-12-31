package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_trade_line")
public class TradeLine {
    private String orderId;
    private Long productId;
    private String name;
    private Long price;
    private Integer qty;
    private String cover;
    private String spec;
}
