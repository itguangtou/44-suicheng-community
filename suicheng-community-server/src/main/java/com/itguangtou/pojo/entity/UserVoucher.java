package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_user_voucher")
public class UserVoucher {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long voucherId;
    private String batchId;
    private LocalDateTime expiresAt;
    private String state;
    private String tradeId;
}
