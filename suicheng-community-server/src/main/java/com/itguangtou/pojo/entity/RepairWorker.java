package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_repair_worker")
public class RepairWorker {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long communityId;
    private String name;
    private String skill;
    private String phone;
    private Long userId;
    private Boolean enabled;
    private Long boundBy;
    private LocalDateTime boundAt;
}
