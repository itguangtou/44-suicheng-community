-- 25_worker_portals.sql
-- 维修人员端与上门服务人员端（便民/养老）增量字段

-- 1. tb_repair_worker 增加微信绑定与启用状态
SET @s = (SELECT IF(
  EXISTS(SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'tb_repair_worker' AND COLUMN_NAME = 'user_id'),
  'SELECT 1',
  'ALTER TABLE tb_repair_worker ADD COLUMN user_id BIGINT NULL COMMENT ''绑定的小程序用户ID'', ADD COLUMN enabled TINYINT(1) NOT NULL DEFAULT 1 COMMENT ''启用状态 1启用 0停用'', ADD COLUMN bound_by BIGINT NULL, ADD COLUMN bound_at DATETIME NULL, ADD INDEX idx_repair_worker_comm_user (community_id, user_id)'
));
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2. tb_care_staff 增加联系电话、服务分类（NORMAL/ELDER/BOTH）与微信绑定
SET @s = (SELECT IF(
  EXISTS(SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'tb_care_staff' AND COLUMN_NAME = 'service_scope'),
  'SELECT 1',
  'ALTER TABLE tb_care_staff ADD COLUMN phone VARCHAR(20) NULL COMMENT ''联系电话'', ADD COLUMN service_scope VARCHAR(16) NOT NULL DEFAULT ''BOTH'' COMMENT ''服务分类: NORMAL便民/ELDER养老/BOTH兼任'', ADD COLUMN user_id BIGINT NULL COMMENT ''绑定的小程序用户ID'', ADD COLUMN bound_by BIGINT NULL, ADD COLUMN bound_at DATETIME NULL, ADD INDEX idx_care_staff_comm_user (community_id, user_id)'
));
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3. tb_repair 增加维修完工照片字段
SET @s = (SELECT IF(
  EXISTS(SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'tb_repair' AND COLUMN_NAME = 'finish_images'),
  'SELECT 1',
  'ALTER TABLE tb_repair ADD COLUMN finish_images VARCHAR(1000) NULL COMMENT ''维修完工照片(逗号分隔)'' AFTER images'
));
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;
