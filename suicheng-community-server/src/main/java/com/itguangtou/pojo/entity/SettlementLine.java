package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_settlement_line")
public class SettlementLine {
    @TableId(type = IdType.INPUT)
    private String orderId;
    private String settlementId;
    private Long amount;
    private Long commission;
}
