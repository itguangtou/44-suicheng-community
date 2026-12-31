-- 图片检测使用独立、短期的取图凭证，评价公开标识不可用于下载待检图片。
CREATE TABLE IF NOT EXISTS tb_review_scan (
 ticket CHAR(32) PRIMARY KEY, media_id CHAR(32) NOT NULL, slot INT NOT NULL,
 trace_id VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin UNIQUE,
 verdict VARCHAR(12) NOT NULL DEFAULT 'queued', created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY review_slot(media_id,slot), KEY dispatch(verdict,created_at)
);
CREATE TABLE IF NOT EXISTS tb_review_report (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, order_id VARCHAR(32) NOT NULL, reporter BIGINT NOT NULL,
 reason VARCHAR(40) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 resolved_by BIGINT, resolved_at TIMESTAMP NULL,
 UNIQUE KEY once_per_user(order_id,reporter), KEY outstanding(order_id,resolved_at)
);
-- 历史纯文字评价也提供随机公开标识，举报无需暴露订单编号。
UPDATE tb_order_review SET media_id=REPLACE(UUID(),'-','') WHERE media_id IS NULL;
