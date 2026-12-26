package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("tb_announcement")
public class Announcement {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long communityId;
    private Long author;
    private String title;
    private String category;
    private String content;
    private Boolean pinned;
    private Boolean active;
    private String createdAt;
}
