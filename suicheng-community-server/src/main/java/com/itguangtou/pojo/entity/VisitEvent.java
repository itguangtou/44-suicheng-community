package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_visit_event")
public class VisitEvent {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String visitId;
    private Long actor;
    private String actionName;
    private String note;
    private String photo;
    private LocalDateTime createdAt;
}
