-- =============================================================
-- 绥城生活智慧社区平台 - 公告二次提醒短信记录表 (18)
-- 数据库: MySQL 8.0+
-- =============================================================

CREATE TABLE IF NOT EXISTS `tb_announcement_remind` (
    `id`            BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    `community_id`  BIGINT       NOT NULL COMMENT '所属小区ID',
    `notice_id`     BIGINT       NOT NULL COMMENT '公告ID',
    `operator_id`   BIGINT       NOT NULL COMMENT '操作人ID',
    `operator_name` VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '操作人姓名',
    `channel`       VARCHAR(20)  NOT NULL DEFAULT 'sms_mock' COMMENT '推送通道: sms_mock-模拟短信 / sms-正式短信',
    `target_houses` INT          NOT NULL DEFAULT 0 COMMENT '目标未读户数',
    `sent_count`    INT          NOT NULL DEFAULT 0 COMMENT '模拟/实际推送手机号数',
    `skipped_count` INT          NOT NULL DEFAULT 0 COMMENT '无有效手机号跳过户数',
    `note`          VARCHAR(255) NOT NULL DEFAULT '' COMMENT '提醒说明',
    `created_at`    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间',
    KEY `idx_announcement_remind_notice` (`community_id`, `notice_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='公告二次提醒短信推送记录表';
