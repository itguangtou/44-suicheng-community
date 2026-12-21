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
  UNIQUE (community_id,user_id)
);
