package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_fee_follow")
public class FeeFollow {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long billId;
    private Long staffId;
    private String staffType;
    private String note;
    private LocalDateTime createdAt;
    private LocalDateTime revokedAt;
    private Long revokedBy;
    private String revokeReason;
}
