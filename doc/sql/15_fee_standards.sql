-- 在 04_fee.sql 之后执行。仅新增表，旧账单不按新标准回算。
CREATE TABLE IF NOT EXISTS tb_fee_standard (
 removed_at DATETIME,
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 community_id BIGINT NOT NULL, item VARCHAR(60) NOT NULL,
 amount BIGINT NOT NULL, by_area BOOLEAN NOT NULL,
 scope_type VARCHAR(12) NOT NULL, building VARCHAR(32), house_ids TEXT,
 start_month CHAR(7) NOT NULL, end_month CHAR(7), enabled BOOLEAN NOT NULL,
 revision INT NOT NULL DEFAULT 1, operator_id BIGINT NOT NULL,
 updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS tb_fee_basis (
 bill_id BIGINT PRIMARY KEY, standard_id BIGINT, revision INT,
 basis VARCHAR(160) NOT NULL,
 FOREIGN KEY(bill_id) REFERENCES tb_fee_bill(id)
);
