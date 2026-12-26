package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_delivery_address")
public class DeliveryAddress {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String recipient;
    private String phone;
    private String detail;
    private String tag;
    private Integer preferred;
}
