-- 按房屋、月、科目唯一出账。回退时保留账务和跟进记录。
CREATE TABLE IF NOT EXISTS tb_fee_bill (
 batch_no VARCHAR(36), issued_by BIGINT, active TINYINT DEFAULT 1, void_reason VARCHAR(200), void_by BIGINT, void_at DATETIME,
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 community_id BIGINT NOT NULL, house_id BIGINT NOT NULL,
 cycle CHAR(7) NOT NULL, item VARCHAR(60) NOT NULL,
 amount BIGINT NOT NULL CHECK(amount > 0),
 receipt_no VARCHAR(48), created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uk_fee_active(community_id,house_id,cycle,item,active), KEY idx_fee_batch(community_id,batch_no)
);
CREATE TABLE IF NOT EXISTS tb_fee_receipt (
 reversed_at DATETIME, reversed_by BIGINT, reverse_reason VARCHAR(200), reversed_lines TEXT,
 receipt_no VARCHAR(48) PRIMARY KEY, payer_id BIGINT NOT NULL,
 channel_id VARCHAR(80) NOT NULL UNIQUE, amount BIGINT NOT NULL,
 method VARCHAR(24) NOT NULL, paid_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS tb_fee_follow (
 revoked_at DATETIME, revoked_by BIGINT, revoke_reason VARCHAR(200),
 id BIGINT AUTO_INCREMENT PRIMARY KEY, bill_id BIGINT NOT NULL,
 staff_id BIGINT NOT NULL, staff_type VARCHAR(8) NOT NULL, note VARCHAR(200) NOT NULL,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(bill_id) REFERENCES tb_fee_bill(id)
);
CREATE TABLE IF NOT EXISTS tb_fee_adjustment (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, bill_id BIGINT NOT NULL, staff_id BIGINT NOT NULL,
 previous_amount BIGINT NOT NULL, amount BIGINT NOT NULL, reason VARCHAR(200) NOT NULL,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(bill_id) REFERENCES tb_fee_bill(id)
);
