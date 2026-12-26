package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_health_limit")
public class HealthLimit {
    private Long communityId;
    private String metric;
    private BigDecimal lo;
    private BigDecimal hi;
}
