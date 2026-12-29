-- 已有数据库只执行一次。物业审核通过不会自动取得收款权限。
ALTER TABLE tb_shop_application
  ADD COLUMN pay_state VARCHAR(24) NOT NULL DEFAULT 'unopened',
  ADD COLUMN pay_subject VARCHAR(16) NOT NULL DEFAULT '',
  ADD COLUMN pay_reason VARCHAR(200) NOT NULL DEFAULT '',
  ADD COLUMN pay_reviewer_id BIGINT NULL,
  ADD COLUMN pay_updated_at TIMESTAMP NULL;
