-- 仅升级旧库，先执行 15_fee_standards.sql。新库使用更新后的 04 和 15，无需执行本脚本。
-- MySQL 8，原 04 的匿名唯一索引名为 community_id。迁移前备份，暂停写入。
ALTER TABLE tb_fee_bill
 ADD COLUMN batch_no VARCHAR(36),
 ADD COLUMN issued_by BIGINT,
 ADD COLUMN active TINYINT DEFAULT 1,
 ADD COLUMN void_reason VARCHAR(200),
 ADD COLUMN void_by BIGINT,
 ADD COLUMN void_at DATETIME,
 DROP INDEX community_id, ADD UNIQUE KEY uk_fee_active(community_id,house_id,cycle,item,active), ADD KEY idx_fee_batch(community_id,batch_no);
ALTER TABLE tb_fee_standard
 ADD COLUMN removed_at DATETIME;
ALTER TABLE tb_fee_follow
 ADD COLUMN revoked_at DATETIME,
 ADD COLUMN revoked_by BIGINT,
 ADD COLUMN revoke_reason VARCHAR(200);
ALTER TABLE tb_fee_receipt
 ADD COLUMN reversed_at DATETIME,
 ADD COLUMN reversed_by BIGINT,
 ADD COLUMN reverse_reason VARCHAR(200),
 ADD COLUMN reversed_lines TEXT;
