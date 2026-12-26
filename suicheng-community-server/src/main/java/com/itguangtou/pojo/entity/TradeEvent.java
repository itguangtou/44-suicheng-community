package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_trade_event")
public class TradeEvent {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderId;
    private String actionName;
    private String note;
    private LocalDateTime createdAt;
}
