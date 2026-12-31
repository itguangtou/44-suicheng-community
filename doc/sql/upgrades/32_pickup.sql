-- 已执行 07、24 的存量库。历史自提状态由应用兼容，保留原有订单与仲裁记录。
ALTER TABLE tb_shop_order
 ADD COLUMN pickup_code CHAR(6) NULL,
 ADD COLUMN pickup_failures INT NOT NULL DEFAULT 0,
 ADD COLUMN pickup_locked_until TIMESTAMP NULL,
 ADD UNIQUE KEY uk_shop_pickup_code (pickup_code);
