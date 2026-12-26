package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_shop_application")
public class ShopApplication {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long communityId;
    private String shop;
    private String contact;
    private String phone;
    private String location;
    private String license;
    private String status;
    private String reason;
    private LocalDateTime submittedAt;
    private Long reviewerId;
    private LocalDateTime reviewedAt;
}
