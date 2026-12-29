CREATE TABLE IF NOT EXISTS tb_order_review (
 order_id VARCHAR(32) PRIMARY KEY, stars INT NOT NULL, content VARCHAR(400) NOT NULL,
 anonymous TINYINT NOT NULL, tags VARCHAR(160) NOT NULL, reply VARCHAR(400), handling VARCHAR(400), handled_at TIMESTAMP NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(order_id) REFERENCES tb_shop_order(id)
);
CREATE TABLE IF NOT EXISTS tb_shop_contract (
 shop_id BIGINT PRIMARY KEY, rate_bps INT NOT NULL, threshold_fen BIGINT NOT NULL,
 fee_included TINYINT NOT NULL, updated_by BIGINT NOT NULL, updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(shop_id) REFERENCES tb_shop_application(id)
);
CREATE TABLE IF NOT EXISTS tb_settlement (
 id VARCHAR(32) PRIMARY KEY, shop_id BIGINT NOT NULL, amount BIGINT NOT NULL, commission BIGINT NOT NULL,
 rate_bps INT NOT NULL, fee_included TINYINT NOT NULL, state VARCHAR(20) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, approved_by BIGINT, approved_at TIMESTAMP NULL,
 FOREIGN KEY(shop_id) REFERENCES tb_shop_application(id)
);
CREATE TABLE IF NOT EXISTS tb_settlement_line (
 order_id VARCHAR(32) PRIMARY KEY, settlement_id VARCHAR(32) NOT NULL, amount BIGINT NOT NULL, commission BIGINT NOT NULL,
 FOREIGN KEY(order_id) REFERENCES tb_shop_order(id), FOREIGN KEY(settlement_id) REFERENCES tb_settlement(id)
);
CREATE TABLE IF NOT EXISTS tb_announcement (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, community_id BIGINT NOT NULL, author BIGINT NOT NULL,
 title VARCHAR(100) NOT NULL, category VARCHAR(30) NOT NULL, content TEXT NOT NULL,
 pinned TINYINT NOT NULL, active TINYINT NOT NULL DEFAULT 1, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS tb_announcement_read (
 notice_id BIGINT NOT NULL, user_id BIGINT NOT NULL, PRIMARY KEY(notice_id,user_id),
 FOREIGN KEY(notice_id) REFERENCES tb_announcement(id)
);
