-- =============================================================
-- 绥城生活智慧社区平台 - 小区管理表增量脚本 (02)
-- 数据库: MySQL 8.0+
-- =============================================================

USE `suicheng_community`;

CREATE TABLE IF NOT EXISTS `tb_community` (
    `id`            BIGINT       NOT NULL COMMENT '主键ID',
    `name`          VARCHAR(64)  NOT NULL COMMENT '小区名称',
    `address`       VARCHAR(255) NOT NULL DEFAULT '' COMMENT '小区详细地址',
    `manager_name`  VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '物业负责人',
    `manager_phone` VARCHAR(20)  NOT NULL DEFAULT '' COMMENT '联系电话/服务中心热线',
    `service_time`  VARCHAR(64)  NOT NULL DEFAULT '08:00-20:00' COMMENT '物业办公时间',
    `status`        TINYINT      NOT NULL DEFAULT 1 COMMENT '状态: 1-启用 0-停用',
    `remark`        VARCHAR(255) NOT NULL DEFAULT '' COMMENT '备注说明',
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_community_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='小区基础信息表';

INSERT INTO `tb_community` (`id`, `name`, `address`, `manager_name`, `manager_phone`, `service_time`, `status`, `remark`)
VALUES (1, '荷香东苑', '福建省三明市建宁县荷香东路', '陈经理', '0598-3980000', '08:00-20:00', 1, '一期默认运营小区')
ON DUPLICATE KEY UPDATE
    `name` = VALUES(`name`);
