-- MySQL 8. 在同一连接内执行，先确认当前库已具备 01 的 tb_house_member。
-- 只补缺失列，不覆盖已有人员、房屋及认证流水。
SET @sc_ddl = IF(EXISTS(
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'tb_house_member' AND column_name = 'audit_remark'
), 'SELECT 1', 'ALTER TABLE tb_house_member ADD COLUMN audit_remark TEXT NULL');
PREPARE sc_house_upgrade FROM @sc_ddl;
EXECUTE sc_house_upgrade;
DEALLOCATE PREPARE sc_house_upgrade;

SET @sc_ddl = IF(EXISTS(
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'tb_house_member' AND column_name = 'auditor_id'
), 'SELECT 1', 'ALTER TABLE tb_house_member ADD COLUMN auditor_id BIGINT NULL');
PREPARE sc_house_upgrade FROM @sc_ddl;
EXECUTE sc_house_upgrade;
DEALLOCATE PREPARE sc_house_upgrade;

CREATE TABLE IF NOT EXISTS tb_house_audit_log (
    id BIGINT PRIMARY KEY,
    member_id BIGINT NOT NULL,
    house_id BIGINT NOT NULL,
    user_id BIGINT,
    action VARCHAR(32) NOT NULL,
    from_status TINYINT,
    to_status TINYINT,
    operator_type VARCHAR(16) NOT NULL,
    operator_id BIGINT,
    operator_name VARCHAR(100),
    remark TEXT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_member_time(member_id,created_at),
    INDEX idx_house_time(house_id,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
