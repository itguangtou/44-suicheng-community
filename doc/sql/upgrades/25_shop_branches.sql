-- 原 03_personal.sql 的 MySQL 匿名唯一索引名为 community_id。仅对原表执行一次。
ALTER TABLE tb_shop_application
  ADD UNIQUE KEY uk_shop_location (community_id,user_id,shop,location),
  DROP INDEX community_id;
