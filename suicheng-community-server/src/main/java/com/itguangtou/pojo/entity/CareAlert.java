package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_care_alert")
public class CareAlert {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long profileId;
    private String kind;
    private String note;
    private String resolution;
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;
}
