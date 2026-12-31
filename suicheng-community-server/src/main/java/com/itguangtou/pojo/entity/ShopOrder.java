package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_shop_order")
public class ShopOrder {
    @TableId(type = IdType.INPUT)
    private String id;
    private String tradeId;
    private Long shopId;
    private String shop;
    private Long amount;
    private Long fee;
    private String delivery;
    private String state;
    private LocalDateTime deadline;
    private LocalDateTime completedAt;
    @com.baomidou.mybatisplus.annotation.TableField(select = false)
    @lombok.ToString.Exclude
    private String pickupCode;
    private Integer pickupFailures;
    private LocalDateTime pickupLockedUntil;
    private String priorState;
    private Long remainingSeconds;
}
