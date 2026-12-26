-- MySQL 8 存量库升级。新建库已在 10_care.sql 中包含这些字段。
SET @ddl=IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='tb_visit_service' AND column_name='service_type'),'SELECT 1',
'ALTER TABLE tb_visit_service
 ADD COLUMN service_type VARCHAR(10) NOT NULL DEFAULT ''ELDER'',
 ADD COLUMN cover_url VARCHAR(500) NOT NULL DEFAULT '''',
 ADD COLUMN recommend_url VARCHAR(500) NOT NULL DEFAULT '''',
 ADD COLUMN description VARCHAR(500) NOT NULL DEFAULT '''',
 ADD COLUMN detail TEXT,
 ADD COLUMN unit VARCHAR(20) NOT NULL DEFAULT ''次'',
 ADD COLUMN sort_order INT NOT NULL DEFAULT 0,
 ADD COLUMN recommended TINYINT NOT NULL DEFAULT 0');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;
SET @ddl=IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='tb_visit' AND column_name='contact_name'),'SELECT 1',
'ALTER TABLE tb_visit
 ADD COLUMN contact_name VARCHAR(40) NOT NULL DEFAULT '''',
 ADD COLUMN contact_phone VARCHAR(20) NOT NULL DEFAULT '''',
 ADD COLUMN room_snapshot VARCHAR(255) NOT NULL DEFAULT '''',
 ADD COLUMN cover_snapshot VARCHAR(500) NOT NULL DEFAULT '''',
 ADD COLUMN voucher_id BIGINT,
 ADD COLUMN discount INT NOT NULL DEFAULT 0,
 ADD COLUMN reviewed_at TIMESTAMP NULL');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;
UPDATE tb_visit_service SET service_type='NORMAL' WHERE category='上门服务' AND service_type='ELDER';
