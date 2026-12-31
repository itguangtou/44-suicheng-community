-- 同一小区合付订单只计一次运费，需配置承运商家。未配置时仅开放自提。
CREATE TABLE IF NOT EXISTS tb_delivery_rule (
 community_id BIGINT PRIMARY KEY, shop_id BIGINT NOT NULL, fee BIGINT NOT NULL,
 FOREIGN KEY(shop_id) REFERENCES tb_shop_application(id)
);
CREATE TABLE IF NOT EXISTS tb_trade (
 id VARCHAR(32) PRIMARY KEY, community_id BIGINT NOT NULL, user_id BIGINT NOT NULL,
 request_key VARCHAR(64) NOT NULL, amount BIGINT NOT NULL, delivery VARCHAR(12) NOT NULL,
 recipient VARCHAR(40) NOT NULL, phone VARCHAR(11) NOT NULL, address VARCHAR(200) NOT NULL, remark VARCHAR(200) NOT NULL,
 state VARCHAR(20) NOT NULL, channel_id VARCHAR(80) UNIQUE,
 created_at TIMESTAMP NOT NULL, expires_at TIMESTAMP NOT NULL, UNIQUE(user_id,request_key)
);
CREATE TABLE IF NOT EXISTS tb_shop_order (
 id VARCHAR(32) PRIMARY KEY, trade_id VARCHAR(32) NOT NULL, shop_id BIGINT NOT NULL, shop VARCHAR(80) NOT NULL,
 amount BIGINT NOT NULL, fee BIGINT NOT NULL, state VARCHAR(20) NOT NULL,
 deadline TIMESTAMP NULL, completed_at TIMESTAMP NULL, prior_state VARCHAR(20), remaining_seconds BIGINT,
 pickup_code CHAR(6) UNIQUE, pickup_failures INT NOT NULL DEFAULT 0, pickup_locked_until TIMESTAMP NULL,
 UNIQUE(trade_id,shop_id), FOREIGN KEY(trade_id) REFERENCES tb_trade(id)
);
CREATE TABLE IF NOT EXISTS tb_trade_line (
 order_id VARCHAR(32) NOT NULL, product_id BIGINT NOT NULL, name VARCHAR(80) NOT NULL,
 price BIGINT NOT NULL, qty INT NOT NULL, cover VARCHAR(255) NOT NULL, spec VARCHAR(60) NULL,
 PRIMARY KEY(order_id,product_id), FOREIGN KEY(order_id) REFERENCES tb_shop_order(id)
);
CREATE TABLE IF NOT EXISTS tb_trade_event (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id VARCHAR(32) NOT NULL, action_name VARCHAR(32) NOT NULL,
 note VARCHAR(255) NOT NULL, created_at TIMESTAMP NOT NULL,
 FOREIGN KEY(order_id) REFERENCES tb_shop_order(id)
);
