package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_trade")
public class TradeRecord {
    @TableId(type = IdType.INPUT)
    private String id;
    private Long communityId;
    private Long userId;
    private String requestKey;
    private Long amount;
    private String delivery;
    private String recipient;
    private String phone;
    private String address;
    private String remark;
    private String state;
    private String channelId;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
}
