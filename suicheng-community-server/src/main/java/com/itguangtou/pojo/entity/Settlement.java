package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_settlement")
public class Settlement {
    @TableId(type = IdType.INPUT)
    private String id;
    private Long shopId;
    private Long amount;
    private Long commission;
    private Integer rateBps;
    private Boolean feeIncluded;
    private String state;
    private LocalDateTime createdAt;
    private Long approvedBy;
}
