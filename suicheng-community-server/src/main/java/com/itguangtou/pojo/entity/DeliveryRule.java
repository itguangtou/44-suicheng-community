package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_delivery_rule")
public class DeliveryRule {
    @TableId(type = IdType.INPUT)
    private Long communityId;
    private Long shopId;
    private Long fee;
}
