package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_health_reading")
public class HealthReading {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long profileId;
    private String metric;
    private BigDecimal reading;
    private Boolean flagged;
    private LocalDateTime createdAt;
}
