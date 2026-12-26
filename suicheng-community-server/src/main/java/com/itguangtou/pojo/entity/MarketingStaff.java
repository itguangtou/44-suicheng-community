package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("tb_marketing_staff")
public class MarketingStaff {
    private Long communityId;
    private Long userId;
    private String roleName;
}
