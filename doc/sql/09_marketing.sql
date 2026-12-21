CREATE TABLE IF NOT EXISTS tb_marketing_staff (
 community_id BIGINT NOT NULL, user_id BIGINT NOT NULL, role_name VARCHAR(12) NOT NULL,
 PRIMARY KEY(community_id,user_id)
);
CREATE TABLE IF NOT EXISTS tb_marketing_policy (
 community_id BIGINT PRIMARY KEY, grant_limit INT NOT NULL DEFAULT 200,
 month_budget BIGINT NOT NULL DEFAULT 500000, approve_amount INT NOT NULL DEFAULT 3000,
 individual TINYINT NOT NULL DEFAULT 1
);
CREATE TABLE IF NOT EXISTS tb_voucher (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, community_id BIGINT NOT NULL, name VARCHAR(80) NOT NULL,
 category VARCHAR(16) NOT NULL, amount BIGINT NOT NULL, min_spend BIGINT NOT NULL, total INT NOT NULL,
 validity INT NOT NULL, per_user INT NOT NULL, description VARCHAR(255) NOT NULL,
 status VARCHAR(16) NOT NULL, creator VARCHAR(64) NOT NULL, reviewer VARCHAR(64), review_note VARCHAR(200),
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, reviewed_at TIMESTAMP NULL
);
CREATE TABLE IF NOT EXISTS tb_voucher_batch (
 id VARCHAR(32) PRIMARY KEY, community_id BIGINT NOT NULL, request_key VARCHAR(64) NOT NULL,
 voucher_id BIGINT NOT NULL, label VARCHAR(100) NOT NULL, operator_name VARCHAR(64) NOT NULL,
 qty INT NOT NULL, owners INT NOT NULL, per_user INT NOT NULL, note VARCHAR(200), cost BIGINT NOT NULL,
 period CHAR(7) NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(community_id,request_key), FOREIGN KEY(voucher_id) REFERENCES tb_voucher(id)
);
CREATE TABLE IF NOT EXISTS tb_user_voucher (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, voucher_id BIGINT NOT NULL,
 batch_id VARCHAR(32) NOT NULL, expires_at TIMESTAMP NOT NULL, state VARCHAR(12) NOT NULL,
 trade_id VARCHAR(32), FOREIGN KEY(voucher_id) REFERENCES tb_voucher(id),
 FOREIGN KEY(batch_id) REFERENCES tb_voucher_batch(id)
);
CREATE TABLE IF NOT EXISTS tb_promotion (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, community_id BIGINT NOT NULL, name VARCHAR(80) NOT NULL,
 category VARCHAR(24) NOT NULL, description VARCHAR(255) NOT NULL, scope_text VARCHAR(100) NOT NULL,
 starts DATE NOT NULL, ends DATE NOT NULL, budget BIGINT NOT NULL, status VARCHAR(16) NOT NULL, creator VARCHAR(64)
);
