package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_fee_receipt")
public class FeeReceipt {
    @TableId(type = IdType.INPUT)
    private String receiptNo;
    private Long payerId;
    private String channelId;
    private Long amount;
    private String method;
    private LocalDateTime paidAt;
    private LocalDateTime reversedAt;
    private Long reversedBy;
    private String reverseReason;
    private String reversedLines;
}
