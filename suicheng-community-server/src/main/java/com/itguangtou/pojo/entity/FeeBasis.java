package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_fee_basis")
public class FeeBasis {
    @TableId(type = IdType.INPUT)
    private Long billId;
    private Long standardId;
    private Integer revision;
    private String basis;
}
