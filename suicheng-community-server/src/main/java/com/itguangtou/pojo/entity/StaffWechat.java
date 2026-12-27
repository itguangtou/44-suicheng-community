package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("tb_staff_wechat")
public class StaffWechat {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long communityId;
    private Long staffId;
    private Long userId;
    private Integer active;
    private Long boundBy;
    private LocalDateTime boundAt;
    private Long unboundBy;
    private LocalDateTime unboundAt;
}
