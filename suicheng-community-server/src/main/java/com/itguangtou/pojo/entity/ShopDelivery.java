package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 店铺级配送规则实体（对应 tb_shop_delivery）
 */
@Data
@Accessors(chain = true)
@TableName("tb_shop_delivery")
public class ShopDelivery {

    @TableId(type = IdType.INPUT)
    private Long shopId;

    private Long communityId;

    private Boolean deliveryEnabled;

    private Boolean pickupEnabled;

    private Long deliveryFee;

    private String deliveryEta;

    private LocalDateTime updatedAt;
}
