-- 服务包按次完成和结算；计划仅本人可读，撤销采集时同步删除
CREATE TABLE IF NOT EXISTS tb_visit_pack (
 visit_id VARCHAR(32) PRIMARY KEY, pack_id VARCHAR(32) NOT NULL,
 position_no INT NOT NULL, total INT NOT NULL, UNIQUE(pack_id,position_no)
);
CREATE TABLE IF NOT EXISTS tb_visit_partner (
 visit_id VARCHAR(32) PRIMARY KEY, staff_id BIGINT NOT NULL, KEY idx_staff_visit(staff_id)
);
CREATE TABLE IF NOT EXISTS tb_care_plan (
 profile_id BIGINT NOT NULL, metric VARCHAR(16) NOT NULL, at_time VARCHAR(5) NOT NULL,
 weekday INT NOT NULL, PRIMARY KEY(profile_id,metric)
);

-- 每笔家属代付上限按整包或单次实付核定，金额均为分
CREATE TABLE IF NOT EXISTS tb_care_pay_limit (
 profile_id BIGINT NOT NULL, delegate_id BIGINT NOT NULL, amount BIGINT NOT NULL,
 PRIMARY KEY(profile_id,delegate_id)
);
CREATE TABLE IF NOT EXISTS tb_visit_extra (
 service_id BIGINT NOT NULL, name VARCHAR(32) NOT NULL, price INT NOT NULL,
 PRIMARY KEY(service_id,name)
);
CREATE TABLE IF NOT EXISTS tb_visit_bath (
 visit_id VARCHAR(32) PRIMARY KEY, informed BOOLEAN NOT NULL, pair_required BOOLEAN NOT NULL,
 preferred_gender VARCHAR(8) NOT NULL
);
-- 暂停普通服务自动确认，按原剩余秒数恢复。操作历史保存在 tb_visit_event。
CREATE TABLE IF NOT EXISTS tb_visit_dispute (
 visit_id VARCHAR(32) PRIMARY KEY, prior_state VARCHAR(20) NOT NULL,
 reason VARCHAR(180) NOT NULL, opened_at DATETIME NOT NULL, deadline DATETIME NOT NULL,
 remaining_seconds BIGINT, resume_until DATETIME, KEY idx_dispute_deadline(deadline)
);
-- 血压值只保存在健康档案，工单和商家接口不返回读数。
CREATE TABLE IF NOT EXISTS tb_care_bath_reading (
 reading_id BIGINT PRIMARY KEY, profile_id BIGINT NOT NULL, visit_id VARCHAR(32) NOT NULL,
 phase VARCHAR(8) NOT NULL, KEY idx_bath_profile(profile_id,visit_id)
);
