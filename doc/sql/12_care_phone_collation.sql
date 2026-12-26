-- MySQL 存量库升级。紧急联系人授权需要与 tb_user.phone 直接比较。
ALTER TABLE tb_care_profile
  MODIFY COLUMN emergency_phone VARCHAR(11) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL;
