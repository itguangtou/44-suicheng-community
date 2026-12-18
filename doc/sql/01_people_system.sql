-- =============================================================
-- 绥城生活智慧社区平台 - 人员与系统权限核心表结构 (精简版 5 表)
-- 数据库: MySQL 8.0+
-- 说明: 金额单位统一为分; 小程序预留 community_id / community_name
-- =============================================================

CREATE DATABASE IF NOT EXISTS `suicheng_community`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE `suicheng_community`;

-- -------------------------------------------------------------
-- 1. 小程序统一用户表 (所有小程序使用者统一建档, 认证后改 role)
-- role: 0-未认证(guest), 1-业主(owner), 2-商家(merchant), 3-物业(property)
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `tb_user`;
CREATE TABLE `tb_user` (
    `id`               BIGINT       NOT NULL COMMENT '主键ID',
    `community_id`     BIGINT       NOT NULL DEFAULT 1 COMMENT '所属小区ID(预留多小区扩展)',
    `community_name`   VARCHAR(64)  NOT NULL DEFAULT '荷香东苑' COMMENT '所属小区名称',
    `openid`           VARCHAR(64)  NOT NULL COMMENT '微信小程序openid',
    `nickname`         VARCHAR(64)  NOT NULL DEFAULT '绥城居民' COMMENT '昵称',
    `avatar_url`       VARCHAR(255) NOT NULL DEFAULT '' COMMENT '头像地址',
    `real_name`        VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '实名姓名(注册后补全)',
    `id_card`          VARCHAR(32)  NOT NULL DEFAULT '' COMMENT '身份证号(注册后补全)',
    `phone`            VARCHAR(20)  NOT NULL DEFAULT '' COMMENT '联系电话(注册后补全)',
    `address`          VARCHAR(255) NOT NULL DEFAULT '' COMMENT '默认联系/收货地址(注册后补全)',
    `agreed_terms`     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否同意用户协议与隐私条款: 0-否 1-是',
    `agreed_terms_at`  DATETIME              DEFAULT NULL COMMENT '同意条款时间',
    `role`             TINYINT      NOT NULL DEFAULT 0 COMMENT '小程序角色: 0-未认证 1-业主 2-商家 3-物业',
    `verified`         TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否完成身份/房屋认证: 0-未认证 1-已认证',
    `current_house_id` BIGINT                DEFAULT NULL COMMENT '当前主房屋ID',
    `points`           INT          NOT NULL DEFAULT 0 COMMENT '社区积分',
    `status`           TINYINT      NOT NULL DEFAULT 1 COMMENT '账号状态: 1-正常 0-禁用',
    `deleted`          TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0-否 1-是',
    `created_at`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_openid` (`openid`),
    KEY `idx_community_role` (`community_id`, `role`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='小程序统一用户表';

-- -------------------------------------------------------------
-- 2. 房屋台账表 (对应 PC 端 D02)
-- house_type: 1-业主, 2-家属, 3-租户, 4-商铺
-- auth_status: 0-未认证, 1-待审核, 2-已认证, 3-已驳回
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `tb_house`;
CREATE TABLE `tb_house` (
    `id`             BIGINT        NOT NULL COMMENT '主键ID',
    `community_id`   BIGINT        NOT NULL DEFAULT 1 COMMENT '所属小区ID(预留多小区扩展)',
    `community_name` VARCHAR(64)   NOT NULL DEFAULT '荷香东苑' COMMENT '小区名称',
    `building`       VARCHAR(32)   NOT NULL COMMENT '楼栋(如 3栋)',
    `unit`           VARCHAR(32)   NOT NULL DEFAULT '1单元' COMMENT '单元(如 2单元)',
    `room_no`        VARCHAR(32)   NOT NULL COMMENT '房号(如 501室)',
    `full_room`      VARCHAR(128)  NOT NULL COMMENT '完整房屋名称(如 荷香东苑 3栋2单元501室)',
    `area`           DECIMAL(10,2) NOT NULL DEFAULT 100.00 COMMENT '建筑面积(㎡)',
    `house_type`     TINYINT       NOT NULL DEFAULT 1 COMMENT '房屋类型: 1-业主 2-家属 3-租户 4-商铺',
    `owner_name`     VARCHAR(64)   NOT NULL DEFAULT '' COMMENT '产权人姓名',
    `owner_phone`    VARCHAR(20)   NOT NULL DEFAULT '' COMMENT '产权人手机号',
    `auth_status`    TINYINT       NOT NULL DEFAULT 0 COMMENT '认证状态: 0-未认证 1-待审核 2-已认证 3-已驳回',
    `arrears_fen`    BIGINT        NOT NULL DEFAULT 0 COMMENT '当前欠费总额(分)',
    `deleted`        TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0-否 1-是',
    `created_at`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_community_building` (`community_id`, `building`),
    KEY `idx_full_room` (`full_room`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='房屋台账表';

-- -------------------------------------------------------------
-- 3. 房屋认证审核与成员/家属授权表 (合二为一, 对应 A14/C05/D03)
-- relation: 1-本人, 2-配偶, 3-子女, 4-租户, 5-监护家属
-- auth_status: 1-待审核, 2-已通过, 3-已驳回
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `tb_house_member`;
CREATE TABLE `tb_house_member` (
    `id`             BIGINT       NOT NULL COMMENT '主键ID',
    `community_id`   BIGINT       NOT NULL DEFAULT 1 COMMENT '所属小区ID(预留多小区扩展)',
    `house_id`       BIGINT       NOT NULL COMMENT '关联房屋ID',
    `user_id`        BIGINT                DEFAULT NULL COMMENT '关联小程序用户ID',
    `name`           VARCHAR(64)  NOT NULL COMMENT '申请人/成员姓名',
    `phone`          VARCHAR(20)  NOT NULL COMMENT '联系电话',
    `relation`       TINYINT      NOT NULL DEFAULT 1 COMMENT '与房屋关系: 1-本人 2-配偶 3-子女 4-租户 5-监护家属',
    `cert_info`      VARCHAR(255) NOT NULL DEFAULT '' COMMENT '佐证材料说明',
    `cert_urls`      TEXT                  COMMENT '材料图片地址(逗号分隔)',
    `is_main`        TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否设为主房屋: 0-否 1-是',
    `auth_status`    TINYINT      NOT NULL DEFAULT 1 COMMENT '审核状态: 1-待审核 2-已通过 3-已驳回',
    `valid_until`    DATE                  DEFAULT NULL COMMENT '租户认证有效期截止日',
    `reject_reason`  VARCHAR(255) NOT NULL DEFAULT '' COMMENT '驳回原因',
    `auth_perms`     VARCHAR(255) NOT NULL DEFAULT '' COMMENT '家属授权权限(如 order_pay,health_view,confirm_service,alert_notify)',
    `auditor_name`   VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '审核员姓名',
    `audit_time`     DATETIME              DEFAULT NULL COMMENT '审核时间',
    `deleted`        TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0-否 1-是',
    `created_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_house_id` (`house_id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_auth_status` (`community_id`, `auth_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='房屋认证审核与成员授权表';

-- -------------------------------------------------------------
-- 4. PC 管理后台专用员工账号表 (对应 D14, 与小程序 User 解耦)
-- role_code: 1-manager(物业经理), 2-operator(社区运营), 3-service(社区客服), 4-finance(财务结算), 5-repair(工程主管)
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `tb_sys_user`;
CREATE TABLE `tb_sys_user` (
    `id`             BIGINT       NOT NULL COMMENT '主键ID',
    `community_id`   BIGINT       NOT NULL DEFAULT 1 COMMENT '所属小区ID(预留多小区扩展)',
    `username`       VARCHAR(64)  NOT NULL COMMENT '登录账号',
    `password`       VARCHAR(128) NOT NULL COMMENT 'BCrypt加密密码',
    `real_name`      VARCHAR(64)  NOT NULL COMMENT '员工姓名',
    `phone`          VARCHAR(20)  NOT NULL DEFAULT '' COMMENT '手机号',
    `role_code`      TINYINT      NOT NULL DEFAULT 3 COMMENT '岗位角色: 1-物业经理 2-社区运营 3-社区客服 4-财务结算 5-工程主管',
    `status`         TINYINT      NOT NULL DEFAULT 1 COMMENT '账号状态: 1-启用 0-停用',
    `last_login_at`  DATETIME              DEFAULT NULL COMMENT '最近登录时间',
    `deleted`        TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0-否 1-是',
    `created_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='PC端物业员工账号表';

-- -------------------------------------------------------------
-- 5. PC 端岗位角色权限矩阵与营销合规规则表 (对应 D14 & 4.4)
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `tb_sys_role`;
CREATE TABLE `tb_sys_role` (
    `id`             BIGINT       NOT NULL COMMENT '主键ID',
    `community_id`   BIGINT       NOT NULL DEFAULT 1 COMMENT '所属小区ID(预留多小区扩展)',
    `role_code`      TINYINT      NOT NULL COMMENT '岗位角色枚举: 1-物业经理 2-社区运营 3-社区客服 4-财务结算 5-工程主管',
    `role_label`     VARCHAR(32)  NOT NULL COMMENT '岗位名称',
    `perm_keys`      VARCHAR(512) NOT NULL DEFAULT '' COMMENT '权限标识集合(逗号分隔)',
    `marketing_rule` VARCHAR(512) NOT NULL DEFAULT '' COMMENT '营销权限与阈值规则JSON',
    `created_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_community_role` (`community_id`, `role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='PC端角色权限矩阵表';

-- =============================================================
-- 初始化种子数据 (默认后台账号密码均为 123456)
-- =============================================================
INSERT INTO `tb_sys_user` (`id`, `community_id`, `username`, `password`, `real_name`, `phone`, `role_code`, `status`) VALUES
(1001, 1, 'admin',      '$2a$10$6toefcZt1/8HSb2gCwZ9ieuu86Sn8pTvgEk2nyCRF1bHHOZ0/rPJe', '陈经理', '13900000001', 1, 1),
(1002, 1, 'operator01', '$2a$10$6toefcZt1/8HSb2gCwZ9ieuu86Sn8pTvgEk2nyCRF1bHHOZ0/rPJe', '林运营', '13800000012', 2, 1),
(1003, 1, 'kefu01',     '$2a$10$6toefcZt1/8HSb2gCwZ9ieuu86Sn8pTvgEk2nyCRF1bHHOZ0/rPJe', '张管家', '13700000055', 3, 1),
(1004, 1, 'finance01',  '$2a$10$6toefcZt1/8HSb2gCwZ9ieuu86Sn8pTvgEk2nyCRF1bHHOZ0/rPJe', '李会计', '13800000023', 4, 1),
(1005, 1, 'repair01',   '$2a$10$6toefcZt1/8HSb2gCwZ9ieuu86Sn8pTvgEk2nyCRF1bHHOZ0/rPJe', '王主管', '13900006688', 5, 1);

INSERT INTO `tb_sys_role` (`id`, `community_id`, `role_code`, `role_label`, `perm_keys`, `marketing_rule`) VALUES
(2001, 1, 1, '物业经理', 'bill,dun,repair,verify,mall,settle,elder,sys', '{"approveCreate":true,"allowIndividual":true,"approveAmountFen":3000,"grantLimit":200,"monthBudgetFen":500000}'),
(2002, 1, 2, '社区运营', 'verify,mall,elder', '{"approveCreate":false,"allowIndividual":false,"approveAmountFen":3000,"grantLimit":200,"monthBudgetFen":500000}'),
(2003, 1, 3, '社区客服', 'bill,dun,repair,verify', '{"approveCreate":false,"allowIndividual":false,"approveAmountFen":0,"grantLimit":0,"monthBudgetFen":0}'),
(2004, 1, 4, '财务结算', 'bill,dun,settle', '{"approveCreate":false,"allowIndividual":false,"approveAmountFen":0,"grantLimit":0,"monthBudgetFen":0}'),
(2005, 1, 5, '工程主管', 'repair,elder', '{"approveCreate":false,"allowIndividual":false,"approveAmountFen":0,"grantLimit":0,"monthBudgetFen":0}');

INSERT INTO `tb_house` (`id`, `community_id`, `community_name`, `building`, `unit`, `room_no`, `full_room`, `area`, `house_type`, `owner_name`, `owner_phone`, `auth_status`, `arrears_fen`) VALUES
(3001, 1, '荷香东苑', '3栋', '2单元', '501室',  '荷香东苑 3栋2单元501室',  118.50, 1, '张先生', '13800005501', 2, 0),
(3002, 1, '荷香东苑', '5栋', '1单元', '702室',  '荷香东苑 5栋1单元702室',  105.00, 1, '李女士', '13900007702', 2, 26500),
(3003, 1, '荷香东苑', '6栋', '1单元', '301室',  '荷香东苑 6栋1单元301室',  98.00,  1, '张先生', '13900002266', 1, 0),
(3004, 1, '荷香东苑', '2栋', '1单元', '904室',  '荷香东苑 2栋1单元904室',  89.50,  3, '王业主', '13700006632', 1, 18000),
(3005, 1, '荷香东苑', '1栋', '1单元', '202室',  '荷香东苑 1栋1单元202室',  126.00, 1, '陈先生', '13600001202', 2, 0),
(3006, 1, '荷香东苑', '5栋', '2单元', '1102室', '荷香东苑 5栋2单元1102室', 132.00, 2, '周先生', '18600000412', 1, 0);

INSERT INTO `tb_house_member` (`id`, `community_id`, `house_id`, `user_id`, `name`, `phone`, `relation`, `cert_info`, `cert_urls`, `is_main`, `auth_status`, `valid_until`, `reject_reason`, `auth_perms`, `auditor_name`, `audit_time`) VALUES
(4001, 1, 3003, NULL, '张女士', '13900002266', 2, '购房合同、结婚证照片已上传', '', 1, 1, NULL, '', '', '', NULL),
(4002, 1, 3004, NULL, '林先生', '13700006632', 4, '房屋租赁合同(1年期)、身份证照片', '', 0, 1, '2027-12-31', '', '', '', NULL),
(4003, 1, 3006, NULL, '周先生', '18600000412', 3, '户口本亲属关系页、业主授权书', '', 0, 1, NULL, '', 'order_pay,health_view,confirm_service,alert_notify', '', NULL);
