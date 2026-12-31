-- 存量库执行一次。首图继续使用 cover，附图按展示顺序存为 JSON 数组。
ALTER TABLE tb_product ADD COLUMN extra_images VARCHAR(1024) NULL;
