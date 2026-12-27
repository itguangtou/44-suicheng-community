-- 微信只作为员工身份凭证。解绑保留历史，NULL 不占用唯一键。
CREATE TABLE IF NOT EXISTS tb_staff_wechat (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 community_id BIGINT NOT NULL,
 staff_id BIGINT NOT NULL,
 user_id BIGINT NOT NULL,
 active TINYINT DEFAULT 1,
 bound_by BIGINT NOT NULL,
 bound_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 unbound_by BIGINT,
 unbound_at DATETIME,
 UNIQUE KEY uk_staff_live (staff_id, active),
 UNIQUE KEY uk_wechat_live (community_id, user_id, active)
);
