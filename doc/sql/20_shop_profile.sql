-- 入驻补充资料。只记录用于对账展示的尾号，禁止保存完整卡号。
CREATE TABLE IF NOT EXISTS tb_shop_profile (
 shop_id BIGINT PRIMARY KEY,
 category VARCHAR(32) NOT NULL DEFAULT '',
 bank VARCHAR(40) NOT NULL DEFAULT '',
 tail VARCHAR(4) NOT NULL DEFAULT '',
 FOREIGN KEY (shop_id) REFERENCES tb_shop_application(id)
);
