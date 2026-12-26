package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_fee_bill")
public class FeeBill {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long communityId;
    private Long houseId;
    private String cycle;
    private String item;
    private Long amount;
    private String receiptNo;
    private LocalDateTime createdAt;
    private String batchNo;
    private Long issuedBy;
    private Integer active;
    private String voidReason;
    private Long voidBy;
    private LocalDateTime voidAt;
}
