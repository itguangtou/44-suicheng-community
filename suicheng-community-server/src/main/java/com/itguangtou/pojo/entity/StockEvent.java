package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_stock_event")
public class StockEvent {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long productId;
    private Integer qtyChange;
    private String note;
    private LocalDateTime createdAt;
}
