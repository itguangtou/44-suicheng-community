package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("tb_announcement_read")
public class AnnouncementRead {
    private Long noticeId;
    private Long userId;
    @TableField(exist = false)
    private Integer readers;
}
