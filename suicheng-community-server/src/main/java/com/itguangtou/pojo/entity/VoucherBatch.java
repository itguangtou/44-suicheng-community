package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_voucher_batch")
public class VoucherBatch {
    @TableId(type = IdType.INPUT)
    private String id;
    private Long communityId;
    private String requestKey;
    private Long voucherId;
    private String label;
    private String operatorName;
    private Integer qty;
    private Integer owners;
    private Integer perUser;
    private String note;
    private Long cost;
    private String period;
    private LocalDateTime createdAt;
}
