-- 先同步 uploads/goods 到服务端。仅迁移内置商品封面，保留用户上传的图片。
START TRANSACTION;
UPDATE tb_product
SET cover = REPLACE(cover, '/assets/images/', '/api/uploads/goods/')
WHERE cover REGEXP '^/assets/images/goods_[a-z_]+[.]jpg$';
UPDATE tb_trade_line
SET cover = REPLACE(cover, '/assets/images/', '/api/uploads/goods/')
WHERE cover REGEXP '^/assets/images/goods_[a-z_]+[.]jpg$';
COMMIT;
