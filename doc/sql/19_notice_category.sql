-- =============================================================
-- 绥城生活智慧社区平台 - 公告分类管理表 (19)
-- 数据库: MySQL 8.0+
-- =============================================================

CREATE TABLE IF NOT EXISTS `tb_announcement_category` (
    `id`           BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    `community_id` BIGINT      NOT NULL COMMENT '所属小区ID',
    `name`         VARCHAR(30) NOT NULL COMMENT '分类名称',
    `sort_order`   INT         NOT NULL DEFAULT 0 COMMENT '排序号(越小越靠前)',
    `status`       TINYINT     NOT NULL DEFAULT 1 COMMENT '状态: 1-启用 0-停用',
    `is_public`    TINYINT     NOT NULL DEFAULT 1 COMMENT '是否未登录公开可见: 1-是 0-否',
    `created_at`   TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`   TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY `uk_announcement_category_name` (`community_id`, `name`),
    KEY `idx_announcement_category_sort` (`community_id`, `status`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='社区公告分类表';

INSERT IGNORE INTO `tb_announcement_category` (`community_id`, `name`, `sort_order`, `status`, `is_public`) VALUES
(1, '停水停电', 10, 1, 1),
(1, '缴费提醒', 20, 1, 1),
(1, '安全检查', 30, 1, 1),
(1, '社区活动', 40, 1, 1),
(1, '公开公告', 50, 1, 1);
