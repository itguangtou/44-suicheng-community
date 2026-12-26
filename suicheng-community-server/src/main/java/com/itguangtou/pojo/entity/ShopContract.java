package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_shop_contract")
public class ShopContract {
    @TableId(type = IdType.INPUT)
    private Long shopId;
    private Integer rateBps;
    private Long thresholdFen;
    private Boolean feeIncluded;
    private Long updatedBy;
    private LocalDateTime updatedAt;
}
