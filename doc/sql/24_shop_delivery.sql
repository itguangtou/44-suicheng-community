-- =============================================================
-- 绥城生活智慧社区平台 - 店铺级配送规则与子单履约方式 (24)
-- 数据库: MySQL 8.0+ / H2 MySQL Mode
-- =============================================================

CREATE TABLE IF NOT EXISTS tb_shop_delivery (
    shop_id          BIGINT      PRIMARY KEY,
    community_id     BIGINT      NOT NULL,
    delivery_enabled TINYINT     NOT NULL DEFAULT 0,
    pickup_enabled   TINYINT     NOT NULL DEFAULT 1,
    delivery_fee     BIGINT      NOT NULL DEFAULT 0,
    delivery_eta     VARCHAR(32) NOT NULL DEFAULT '30分钟达',
    updated_at       TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (shop_id) REFERENCES tb_shop_application(id)
);

ALTER TABLE tb_shop_order ADD COLUMN delivery VARCHAR(12) NOT NULL DEFAULT 'pickup';

INSERT INTO tb_shop_delivery (shop_id, community_id, delivery_enabled, pickup_enabled, delivery_fee, delivery_eta)
SELECT r.shop_id, r.community_id, 1, 1, r.fee, '30分钟达'
FROM tb_delivery_rule r
WHERE NOT EXISTS (SELECT 1 FROM tb_shop_delivery d WHERE d.shop_id = r.shop_id);

UPDATE tb_shop_order o
SET delivery = COALESCE((SELECT t.delivery FROM tb_trade t WHERE t.id = o.trade_id), 'pickup');
