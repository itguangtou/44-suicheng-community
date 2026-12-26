package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_fee_adjustment")
public class FeeAdjustment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long billId;
    private Long staffId;
    private Long previousAmount;
    private Long amount;
    private String reason;
    private LocalDateTime createdAt;
}
