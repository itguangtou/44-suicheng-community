package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_care_log")
public class CareLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long profileId;
    private Long actor;
    private String actionName;
    private String detail;
    private LocalDateTime createdAt;
}
