-- 存量库一次性升级。只记录新订单下单时的规格，历史订单不回填。
ALTER TABLE tb_trade_line ADD COLUMN spec VARCHAR(60) NULL;
