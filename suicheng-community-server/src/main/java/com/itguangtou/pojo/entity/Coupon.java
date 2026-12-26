package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_voucher")
public class Coupon {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long communityId;
    private String name;
    private String category;
    private Long amount;
    private Long minSpend;
    private Integer total;
    private Integer validity;
    private Integer perUser;
    private String description;
    private String status;
    private String creator;
    private String reviewer;
    private String reviewNote;
    private LocalDateTime createdAt;
    private LocalDateTime reviewedAt;
}
