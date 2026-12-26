package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_fee_standard")
public class FeeStandard {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long communityId;
    private String item;
    private Long amount;
    private Boolean byArea;
    private String scopeType;
    private String building;
    private String houseIds;
    private String startMonth;
    private String endMonth;
    private Boolean enabled;
    private Integer revision;
    private Long operatorId;
    private LocalDateTime updatedAt;
    private LocalDateTime removedAt;
}
