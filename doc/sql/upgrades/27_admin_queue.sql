-- 旧库一次性升级。历史时间保留 NULL，不用迁移时间代替。
ALTER TABLE tb_product ADD COLUMN submitted_at TIMESTAMP NULL;
ALTER TABLE tb_order_review ADD COLUMN handled_at TIMESTAMP NULL;
ALTER TABLE tb_settlement ADD COLUMN approved_at TIMESTAMP NULL;
