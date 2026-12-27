-- 活动只适用于明确参加的商户，按子单记录分摊，便于退款和统计
CREATE TABLE IF NOT EXISTS tb_promo_shop (
 promo_id BIGINT NOT NULL, shop_id BIGINT NOT NULL, PRIMARY KEY(promo_id,shop_id)
);
CREATE TABLE IF NOT EXISTS tb_promo_order (
 order_id VARCHAR(32) PRIMARY KEY, promo_id BIGINT NOT NULL, saving BIGINT NOT NULL,
 KEY idx_promo_order(promo_id)
);
