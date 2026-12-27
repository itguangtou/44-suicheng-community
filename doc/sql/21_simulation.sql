-- 20 后执行。模拟款与真实渠道隔离，不写任何真实银行账户。
CREATE TABLE IF NOT EXISTS tb_shop_pause (
 shop_id BIGINT PRIMARY KEY, staff_id BIGINT NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS tb_service_provider (
 service_id BIGINT PRIMARY KEY, shop_id BIGINT NOT NULL, staff_id BIGINT NOT NULL
);
CREATE TABLE IF NOT EXISTS tb_sim_visit (
 visit_id VARCHAR(32) PRIMARY KEY, payer_id BIGINT NOT NULL, shop_id BIGINT NOT NULL,
 amount BIGINT NOT NULL, paid_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 settlement_id VARCHAR(32), commission BIGINT, KEY idx_provider(shop_id,settlement_id)
);
CREATE TABLE IF NOT EXISTS tb_sim_fee_discount (
 receipt_no VARCHAR(48) PRIMARY KEY, voucher_id BIGINT NOT NULL, discount BIGINT NOT NULL
);
-- 冲销释放原账单关联，独立保留退款所属小区以便隔离查询。
CREATE TABLE IF NOT EXISTS tb_sim_fee_reversal (
 receipt_no VARCHAR(48) PRIMARY KEY, community_id BIGINT NOT NULL, KEY idx_fee_reversal_community(community_id)
);
