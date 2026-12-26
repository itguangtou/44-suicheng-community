package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_marketing_policy")
public class MarketingPolicy {
    @TableId(type = IdType.INPUT)
    private Long communityId;
    private Integer grantLimit;
    private Long monthBudget;
    private Integer approveAmount;
    private Boolean individual;
}
