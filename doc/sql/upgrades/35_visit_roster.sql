-- 旧收款映射保留给历史未付款工单，新预约按订单锁定机构。
CREATE TABLE IF NOT EXISTS tb_visit_agency (
  service_id BIGINT NOT NULL, shop_id BIGINT NOT NULL,
  state VARCHAR(12) NOT NULL DEFAULT 'pending', accepting TINYINT NOT NULL DEFAULT 1,
  reason VARCHAR(160) NOT NULL DEFAULT '', applied_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  reviewed_by BIGINT, reviewed_at DATETIME,
  PRIMARY KEY(service_id,shop_id), KEY idx_agency_shop(shop_id,state)
);
INSERT IGNORE INTO tb_visit_agency(service_id,shop_id,state,reviewed_by)
 SELECT service_id,shop_id,'approved',staff_id FROM tb_service_provider;
SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='tb_care_staff' AND column_name='shop_id'),'SELECT 1',
  'ALTER TABLE tb_care_staff ADD shop_id BIGINT NULL, ADD work_days VARCHAR(7) NOT NULL DEFAULT ''1234567'', ADD start_hour INT NOT NULL DEFAULT 8, ADD end_hour INT NOT NULL DEFAULT 21, ADD INDEX idx_staff_shop(community_id,shop_id)');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='tb_visit' AND column_name='provider_shop_id'),'SELECT 1',
  'ALTER TABLE tb_visit ADD provider_shop_id BIGINT NULL, ADD provider_name VARCHAR(160) NULL, ADD INDEX idx_visit_agency(provider_shop_id,scheduled_at), ADD INDEX idx_visit_staff(staff_id,scheduled_at)');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
