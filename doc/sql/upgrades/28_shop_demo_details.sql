ALTER TABLE tb_shop_application
  ADD COLUMN pay_document_tail VARCHAR(4) NULL,
  ADD COLUMN pay_account_tail VARCHAR(4) NULL,
  ADD COLUMN pay_admin_alias VARCHAR(20) NULL;
