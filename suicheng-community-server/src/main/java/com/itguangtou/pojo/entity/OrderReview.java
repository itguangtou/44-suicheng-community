package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_order_review")
public class OrderReview {
    @TableId(type = IdType.INPUT)
    private String orderId;
    private Integer stars;
    private String content;
    private Boolean anonymous;
    private String tags;
    private String reply;
    private String handling;
    private LocalDateTime createdAt;
    private String visibility;
    private String replyVisibility;
    private Integer replyVersion;
    private String mediaId;
    private String photos;
    private Long moderatorId;
    private LocalDateTime moderatedAt;
    private Long replyModeratorId;
    private LocalDateTime replyModeratedAt;
}
