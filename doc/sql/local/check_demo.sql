-- 只读核对本地演示批次的编号清单。新增测试操作产生的关联记录不在初始清单内。
SELECT 'tb_shop_application' AS demo_table, 6 AS expected_rows, COUNT(*) AS matched_rows FROM tb_shop_application WHERE id IN (860001,860002,860003,860004,860005,860006)
UNION ALL
SELECT 'tb_shop_contract' AS demo_table, 5 AS expected_rows, COUNT(*) AS matched_rows FROM tb_shop_contract WHERE shop_id IN (860001,860002,860003,860004,860005)
UNION ALL
SELECT 'tb_delivery_rule' AS demo_table, 1 AS expected_rows, COUNT(*) AS matched_rows FROM tb_delivery_rule WHERE community_id IN (1) AND shop_id=860004
UNION ALL
SELECT 'tb_product' AS demo_table, 22 AS expected_rows, COUNT(*) AS matched_rows FROM tb_product WHERE id IN (860101,860102,860103,860104,860105,860106,860107,860108,860109,860201,860202,860203,860204,860205,860301,860302,860303,860304,860401,860402,860403,860500)
UNION ALL
SELECT 'tb_stock_event' AS demo_table, 22 AS expected_rows, COUNT(*) AS matched_rows FROM tb_stock_event WHERE id IN (860101,860102,860103,860104,860105,860106,860107,860108,860109,860201,860202,860203,860204,860205,860301,860302,860303,860304,860401,860402,860403,860510)
UNION ALL
SELECT 'tb_announcement' AS demo_table, 4 AS expected_rows, COUNT(*) AS matched_rows FROM tb_announcement WHERE id IN (860004,860003,860002,860001)
UNION ALL
SELECT 'tb_delivery_address' AS demo_table, 1 AS expected_rows, COUNT(*) AS matched_rows FROM tb_delivery_address WHERE id IN (860001)
UNION ALL
SELECT 'tb_repair_worker' AS demo_table, 3 AS expected_rows, COUNT(*) AS matched_rows FROM tb_repair_worker WHERE id IN (860001,860002,860003)
UNION ALL
SELECT 'tb_repair' AS demo_table, 3 AS expected_rows, COUNT(*) AS matched_rows FROM tb_repair WHERE id IN (860001,860002,860003)
UNION ALL
SELECT 'tb_repair_event' AS demo_table, 9 AS expected_rows, COUNT(*) AS matched_rows FROM tb_repair_event WHERE id IN (860010,860020,860021,860022,860030,860031,860032,860033,860034)
UNION ALL
SELECT 'tb_fee_bill' AS demo_table, 12 AS expected_rows, COUNT(*) AS matched_rows FROM tb_fee_bill WHERE id IN (860001,860002,860003,860004,860005,860006,860007,860008,860009,860010,860011,860012)
UNION ALL
SELECT 'tb_fee_receipt' AS demo_table, 5 AS expected_rows, COUNT(*) AS matched_rows FROM tb_fee_receipt WHERE receipt_no IN ('DEMO-SC-F1','DEMO-SC-F2','DEMO-SC-F3','DEMO-SC-F4','DEMO-SC-F5')
UNION ALL
SELECT 'tb_fee_follow' AS demo_table, 1 AS expected_rows, COUNT(*) AS matched_rows FROM tb_fee_follow WHERE id IN (860001)
UNION ALL
SELECT 'tb_voucher' AS demo_table, 3 AS expected_rows, COUNT(*) AS matched_rows FROM tb_voucher WHERE id IN (860001,860002,860003)
UNION ALL
SELECT 'tb_voucher_batch' AS demo_table, 3 AS expected_rows, COUNT(*) AS matched_rows FROM tb_voucher_batch WHERE id IN ('DEMO-SC-B1','DEMO-SC-B2','DEMO-SC-B3')
UNION ALL
SELECT 'tb_user_voucher' AS demo_table, 3 AS expected_rows, COUNT(*) AS matched_rows FROM tb_user_voucher WHERE id IN (860001,860002,860003)
UNION ALL
SELECT 'tb_promotion' AS demo_table, 1 AS expected_rows, COUNT(*) AS matched_rows FROM tb_promotion WHERE id IN (860001)
UNION ALL
SELECT 'tb_trade' AS demo_table, 10 AS expected_rows, COUNT(*) AS matched_rows FROM tb_trade WHERE id IN ('DEMO-SC-T1','DEMO-SC-T2','DEMO-SC-T3','DEMO-SC-T4','DEMO-SC-T5','DEMO-SC-T6','DEMO-SC-T7','DEMO-SC-T8','DEMO-SC-T9','DEMO-SC-T10')
UNION ALL
SELECT 'tb_shop_order' AS demo_table, 11 AS expected_rows, COUNT(*) AS matched_rows FROM tb_shop_order WHERE id IN ('DEMO-SC-T1-S1','DEMO-SC-T2-S1','DEMO-SC-T2-S2','DEMO-SC-T3-S1','DEMO-SC-T4-S1','DEMO-SC-T5-S1','DEMO-SC-T6-S1','DEMO-SC-T7-S1','DEMO-SC-T8-S1','DEMO-SC-T9-S1','DEMO-SC-T10-S1')
UNION ALL
SELECT 'tb_trade_line' AS demo_table, 11 AS expected_rows, COUNT(*) AS matched_rows FROM tb_trade_line WHERE order_id IN ('DEMO-SC-T1-S1','DEMO-SC-T2-S1','DEMO-SC-T2-S2','DEMO-SC-T3-S1','DEMO-SC-T4-S1','DEMO-SC-T5-S1','DEMO-SC-T6-S1','DEMO-SC-T7-S1','DEMO-SC-T8-S1','DEMO-SC-T9-S1','DEMO-SC-T10-S1')
UNION ALL
SELECT 'tb_trade_event' AS demo_table, 48 AS expected_rows, COUNT(*) AS matched_rows FROM tb_trade_event WHERE id IN (860000,860020,860021,860030,860031,860040,860041,860042,860060,860061,860062,860063,860080,860081,860082,860083,860084,860100,860101,860102,860103,860104,860105,860120,860121,860122,860123,860124,860125,860140,860141,860142,860143,860144,860145,860160,860161,860162,860163,860164,860165,860166,860180,860181,860182,860183,860184,860185)
UNION ALL
SELECT 'tb_order_review' AS demo_table, 2 AS expected_rows, COUNT(*) AS matched_rows FROM tb_order_review WHERE order_id IN ('DEMO-SC-T7-S1','DEMO-SC-T8-S1')
UNION ALL
SELECT 'tb_settlement' AS demo_table, 2 AS expected_rows, COUNT(*) AS matched_rows FROM tb_settlement WHERE id IN ('DEMO-SC-SET6','DEMO-SC-SET7')
UNION ALL
SELECT 'tb_settlement_line' AS demo_table, 2 AS expected_rows, COUNT(*) AS matched_rows FROM tb_settlement_line WHERE order_id IN ('DEMO-SC-T7-S1','DEMO-SC-T8-S1')
UNION ALL
SELECT 'tb_visit_service' AS demo_table, 19 AS expected_rows, COUNT(*) AS matched_rows FROM tb_visit_service WHERE community_id=1 AND id BETWEEN 860001 AND 860019
UNION ALL
SELECT 'tb_care_staff' AS demo_table, 2 AS expected_rows, COUNT(*) AS matched_rows FROM tb_care_staff WHERE id IN (860001,860002)
UNION ALL
SELECT 'tb_care_profile' AS demo_table, 1 AS expected_rows, COUNT(*) AS matched_rows FROM tb_care_profile WHERE id IN (860001)
UNION ALL
SELECT 'tb_visit' AS demo_table, 2 AS expected_rows, COUNT(*) AS matched_rows FROM tb_visit WHERE id IN ('DEMO-SC-V2','DEMO-SC-V3')
UNION ALL
SELECT 'tb_visit_event' AS demo_table, 3 AS expected_rows, COUNT(*) AS matched_rows FROM tb_visit_event WHERE id IN (860002,860020,860003);
