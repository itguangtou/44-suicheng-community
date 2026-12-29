-- 在应用数据库执行。回退应用时保留表及已提交数据。
CREATE TABLE IF NOT EXISTS tb_delivery_address (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  recipient VARCHAR(30) NOT NULL,
  phone VARCHAR(11) NOT NULL,
  detail VARCHAR(200) NOT NULL,
  tag VARCHAR(10) NOT NULL DEFAULT '',
  preferred TINYINT NULL,
  UNIQUE (user_id, preferred)
);
CREATE TABLE IF NOT EXISTS tb_shop_application (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  community_id BIGINT NOT NULL,
  shop VARCHAR(80) NOT NULL,
  contact VARCHAR(30) NOT NULL,
  phone VARCHAR(11) NOT NULL,
  location VARCHAR(200) NOT NULL,
  license VARCHAR(255) NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'pending',
  reason VARCHAR(255) NOT NULL DEFAULT '',
  submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  reviewer_id BIGINT NULL,
  reviewed_at TIMESTAMP NULL,
  pay_state VARCHAR(24) NOT NULL DEFAULT 'unopened',
  pay_document_tail VARCHAR(4) NULL,
  pay_account_tail VARCHAR(4) NULL,
  pay_admin_alias VARCHAR(20) NULL,
  pay_subject VARCHAR(16) NOT NULL DEFAULT '',
  pay_reason VARCHAR(200) NOT NULL DEFAULT '',
  pay_reviewer_id BIGINT NULL,
  pay_updated_at TIMESTAMP NULL,
  CONSTRAINT uk_shop_location UNIQUE (community_id,user_id,shop,location)
);
-- 仅新增表，原有开通状态和历史收款字段保留。开发进件不存真实证件或银行卡。
CREATE TABLE IF NOT EXISTS tb_shop_applyment (
  shop_id BIGINT PRIMARY KEY,
  revision INT NOT NULL,
  apply_no VARCHAR(64) UNIQUE,
  merchant_no VARCHAR(64),
  due_at DATETIME NULL,
  INDEX idx_applyment_due (due_at, shop_id)
);
CREATE TABLE IF NOT EXISTS tb_shop_applyment_material (
  shop_id BIGINT PRIMARY KEY,
  payload TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS tb_shop_applyment_log (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  shop_id BIGINT NOT NULL,
  apply_no VARCHAR(64),
  stage VARCHAR(24) NOT NULL,
  detail VARCHAR(200) NOT NULL,
  created_at DATETIME NOT NULL,
  INDEX idx_applyment_history (shop_id, id)
);
