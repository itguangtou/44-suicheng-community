package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 公告二次提醒短信推送记录实体（对应 tb_announcement_remind）
 */
@Data
@TableName("tb_announcement_remind")
public class AnnouncementRemind {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long communityId;

    private Long noticeId;

    private Long operatorId;

    private String operatorName;

    /**
     * 推送通道: sms_mock-模拟短信 / sms-正式短信
     */
    private String channel;

    /**
     * 目标未读户数
     */
    private Integer targetHouses;

    /**
     * 模拟/实际推送手机号数
     */
    private Integer sentCount;

    /**
     * 无有效手机号跳过户数
     */
    private Integer skippedCount;

    /**
     * 提醒说明
     */
    private String note;

    private String createdAt;
}
