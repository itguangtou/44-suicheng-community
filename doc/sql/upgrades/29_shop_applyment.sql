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
