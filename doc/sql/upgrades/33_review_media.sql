-- 保留历史已发布评价与回复，新提交的内容由服务端设置审核状态。
ALTER TABLE tb_order_review
 ADD COLUMN visibility VARCHAR(12) NOT NULL DEFAULT 'approved',
 ADD COLUMN reply_visibility VARCHAR(12) NOT NULL DEFAULT 'approved',
 ADD COLUMN reply_version INT NOT NULL DEFAULT 0,
 ADD COLUMN media_id CHAR(32) UNIQUE,
 ADD COLUMN photos VARCHAR(350),
 ADD COLUMN moderator_id BIGINT,
 ADD COLUMN moderated_at TIMESTAMP NULL,
 ADD COLUMN reply_moderator_id BIGINT,
 ADD COLUMN reply_moderated_at TIMESTAMP NULL;
