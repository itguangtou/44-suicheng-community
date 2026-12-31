CREATE TABLE IF NOT EXISTS tb_order_review (
 visibility VARCHAR(12) NOT NULL DEFAULT 'approved',
 reply_visibility VARCHAR(12) NOT NULL DEFAULT 'approved',
 reply_version INT NOT NULL DEFAULT 0,
 media_id CHAR(32) UNIQUE,
 photos VARCHAR(350),
 moderator_id BIGINT,
 moderated_at TIMESTAMP NULL,
 reply_moderator_id BIGINT,
 reply_moderated_at TIMESTAMP NULL,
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
-- 图片检测使用独立、短期的取图凭证，评价公开标识不可用于下载待检图片。
CREATE TABLE IF NOT EXISTS tb_review_scan (
 ticket CHAR(32) PRIMARY KEY, media_id CHAR(32) NOT NULL, slot INT NOT NULL,
 trace_id VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin UNIQUE,
 verdict VARCHAR(12) NOT NULL DEFAULT 'queued', created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY review_slot(media_id,slot), KEY dispatch(verdict,created_at)
);
CREATE TABLE IF NOT EXISTS tb_review_report (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, order_id VARCHAR(32) NOT NULL, reporter BIGINT NOT NULL,
 reason VARCHAR(40) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 resolved_by BIGINT, resolved_at TIMESTAMP NULL,
 UNIQUE KEY once_per_user(order_id,reporter), KEY outstanding(order_id,resolved_at)
);
