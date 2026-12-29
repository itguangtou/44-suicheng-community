-- 仅用于绥城社区本地开发库。需先设置会话变量 @sc_local_demo=1，且目标业务表为空。
-- 不修改原账号、房屋和授权。910001 至 910006、920001 为无登录能力的虚拟参与者编号。
-- 使用 MySQL 批处理模式，禁止 --force。遇错断开连接，未提交事务会自动回滚。
START TRANSACTION;
SET @ts=NOW();
SET @uid=(SELECT id FROM tb_user WHERE deleted=0 AND status=1 AND community_id=1);
SET @hid=(SELECT house_id FROM tb_house_member WHERE user_id=@uid AND community_id=1 AND deleted=0 AND auth_status=2 AND (valid_until IS NULL OR valid_until>=CURRENT_DATE) ORDER BY is_main DESC,id LIMIT 1);
SET @staff=(SELECT MIN(id) FROM tb_sys_user WHERE deleted=0 AND community_id=1);
SET @allowed = (DATABASE()='suicheng_community' AND @sc_local_demo=1 AND @uid IS NOT NULL AND @hid IS NOT NULL AND @staff IS NOT NULL
 AND NOT EXISTS(SELECT id FROM tb_user WHERE id BETWEEN 910001 AND 910006 OR id=920001)
 AND NOT EXISTS(SELECT 1 FROM tb_shop_application)
 AND NOT EXISTS(SELECT 1 FROM tb_shop_contract)
 AND NOT EXISTS(SELECT 1 FROM tb_delivery_rule)
 AND NOT EXISTS(SELECT 1 FROM tb_product)
 AND NOT EXISTS(SELECT 1 FROM tb_stock_event)
 AND NOT EXISTS(SELECT 1 FROM tb_announcement)
 AND NOT EXISTS(SELECT 1 FROM tb_delivery_address)
 AND NOT EXISTS(SELECT 1 FROM tb_repair_worker)
 AND NOT EXISTS(SELECT 1 FROM tb_repair)
 AND NOT EXISTS(SELECT 1 FROM tb_repair_event)
 AND NOT EXISTS(SELECT 1 FROM tb_fee_bill)
 AND NOT EXISTS(SELECT 1 FROM tb_fee_receipt)
 AND NOT EXISTS(SELECT 1 FROM tb_fee_follow)
 AND NOT EXISTS(SELECT 1 FROM tb_voucher)
 AND NOT EXISTS(SELECT 1 FROM tb_voucher_batch)
 AND NOT EXISTS(SELECT 1 FROM tb_user_voucher)
 AND NOT EXISTS(SELECT 1 FROM tb_promotion)
 AND NOT EXISTS(SELECT 1 FROM tb_trade)
 AND NOT EXISTS(SELECT 1 FROM tb_shop_order)
 AND NOT EXISTS(SELECT 1 FROM tb_trade_line)
 AND NOT EXISTS(SELECT 1 FROM tb_trade_event)
 AND NOT EXISTS(SELECT 1 FROM tb_order_review)
 AND NOT EXISTS(SELECT 1 FROM tb_settlement)
 AND NOT EXISTS(SELECT 1 FROM tb_settlement_line)
 AND NOT EXISTS(SELECT 1 FROM tb_visit_service)
 AND NOT EXISTS(SELECT 1 FROM tb_care_staff)
 AND NOT EXISTS(SELECT 1 FROM tb_care_profile)
 AND NOT EXISTS(SELECT 1 FROM tb_visit)
 AND NOT EXISTS(SELECT 1 FROM tb_visit_event));
-- 校验未通过时中止批处理。
SET @guard=IF(@allowed,'SELECT 1','LOCAL_DEMO_REQUIRES_EMPTY_TABLES_AND_EXPLICIT_OPT_IN');
PREPARE demo_guard FROM @guard;
EXECUTE demo_guard;
DEALLOCATE PREPARE demo_guard;
INSERT INTO tb_shop_application (`id`,`user_id`,`community_id`,`shop`,`contact`,`phone`,`location`,`license`,`status`,`submitted_at`,`reviewer_id`,`reviewed_at`) VALUES
  (860001,910001,1,'邻里鲜果铺','演示店主1','00000000000','【模拟】社区商业街 1 号','','approved',@ts - INTERVAL 60000 MINUTE,@staff,@ts - INTERVAL 59000 MINUTE);
INSERT INTO tb_shop_contract (`shop_id`,`rate_bps`,`threshold_fen`,`fee_included`,`updated_by`) VALUES
  (860001,600,1000,0,@staff);
INSERT INTO tb_shop_application (`id`,`user_id`,`community_id`,`shop`,`contact`,`phone`,`location`,`license`,`status`,`submitted_at`,`reviewer_id`,`reviewed_at`) VALUES
  (860002,910002,1,'老陈家常菜','演示店主2','00000000000','【模拟】社区商业街 2 号','','approved',@ts - INTERVAL 60000 MINUTE,@staff,@ts - INTERVAL 59000 MINUTE);
INSERT INTO tb_shop_contract (`shop_id`,`rate_bps`,`threshold_fen`,`fee_included`,`updated_by`) VALUES
  (860002,800,1000,0,@staff);
INSERT INTO tb_shop_application (`id`,`user_id`,`community_id`,`shop`,`contact`,`phone`,`location`,`license`,`status`,`submitted_at`,`reviewer_id`,`reviewed_at`) VALUES
  (860003,910003,1,'洁净到家家政','演示店主3','00000000000','【模拟】社区商业街 3 号','','approved',@ts - INTERVAL 60000 MINUTE,@staff,@ts - INTERVAL 59000 MINUTE);
INSERT INTO tb_shop_contract (`shop_id`,`rate_bps`,`threshold_fen`,`fee_included`,`updated_by`) VALUES
  (860003,600,1000,0,@staff);
INSERT INTO tb_shop_application (`id`,`user_id`,`community_id`,`shop`,`contact`,`phone`,`location`,`license`,`status`,`submitted_at`,`reviewer_id`,`reviewed_at`) VALUES
  (860004,910004,1,'城投自营生鲜','演示店主4','00000000000','【模拟】社区商业街 4 号','','approved',@ts - INTERVAL 60000 MINUTE,@staff,@ts - INTERVAL 59000 MINUTE);
INSERT INTO tb_shop_contract (`shop_id`,`rate_bps`,`threshold_fen`,`fee_included`,`updated_by`) VALUES
  (860004,0,1000,0,@staff);
INSERT INTO tb_shop_application (`id`,`user_id`,`community_id`,`shop`,`contact`,`phone`,`location`,`license`,`status`,`submitted_at`,`reviewer_id`,`reviewed_at`) VALUES
  (860005,910005,1,'万家便利超市','演示店主5','00000000000','【模拟】社区商业街 5 号','','approved',@ts - INTERVAL 60000 MINUTE,@staff,@ts - INTERVAL 59000 MINUTE);
INSERT INTO tb_shop_contract (`shop_id`,`rate_bps`,`threshold_fen`,`fee_included`,`updated_by`) VALUES
  (860005,500,1000,0,@staff);
INSERT INTO tb_shop_application (`id`,`user_id`,`community_id`,`shop`,`contact`,`phone`,`location`,`license`,`status`,`submitted_at`,`reviewer_id`,`reviewed_at`) VALUES
  (860006,910006,1,'鲜果时光（待审）','演示店主6','00000000000','【模拟】社区商业街 6 号','','pending',@ts - INTERVAL 60000 MINUTE,NULL,NULL);
UPDATE tb_shop_application SET pay_state='simulated'
 WHERE id BETWEEN 860001 AND 860006 AND status='approved' AND pay_state='unopened';
INSERT INTO tb_delivery_rule (`community_id`,`shop_id`,`fee`) VALUES
  (1,860004,300);
INSERT INTO tb_product (`id`,`shop_id`,`name`,`category`,`description`,`price`,`unit`,`spec`,`stock`,`sales`,`cover`,`status`,`reviewer`,`reviewed_at`) VALUES
  (860101,860002,'青椒炒魔芋','熟食热菜','社区厨房现炒',1800,'份','约400g/份',40,365,'/api/uploads/goods/goods_konjac.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860102,860002,'清蒸石斑鱼','熟食热菜','鲜活现蒸，少刺',6800,'份','约600g/份',12,218,'/api/uploads/goods/goods_fish.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860103,860002,'家常炒排骨','熟食热菜','黑猪肋排现烧',4200,'份','约450g/份',26,430,'/api/uploads/goods/goods_ribs.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860104,860002,'麻辣小龙虾','熟食热菜','当日清水虾现烹',7800,'份','约1.5斤/份',18,620,'/api/uploads/goods/goods_crayfish.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860105,860002,'蒜蓉小龙虾','熟食热菜','蒜香微辣口味',7800,'份','约1.5斤/份',15,590,'/api/uploads/goods/goods_crayfish.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860106,860002,'家常烧豆腐','熟食热菜','本地老豆腐炖煮',1600,'份','约400g/份',50,480,'/api/uploads/goods/goods_tofu.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860107,860002,'海蛎豆腐汤','熟食热菜','鲜海蛎清汤',2800,'份','约500ml/份',30,340,'/api/uploads/goods/goods_tofu.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860108,860002,'啤酒焖鸭','熟食热菜','农家麻鸭慢焖',4800,'份','约600g/份',20,295,'/api/uploads/goods/goods_duck.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860109,860002,'药膳炖土鸡','熟食热菜','温补汤品',6600,'份','半只/份',0,388,'/api/uploads/goods/goods_duck.jpg','off',@staff,@ts - INTERVAL 58000 MINUTE),
  (860201,860004,'高山脆甜生菜 500g','生鲜蔬果','本地基地当日采摘',680,'份','500g/份',80,512,'/api/uploads/goods/goods_lettuce.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860202,860004,'散养土鸡蛋 30枚','生鲜蔬果','当日集货包装',3290,'盒','30枚/盒',36,288,'/api/uploads/goods/goods_eggs.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860203,860004,'奶油草莓 500g','生鲜蔬果','冷链直供，现摘',2980,'盒','500g/盒',24,196,'/api/uploads/goods/goods_strawberry.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860204,860004,'稻花香新米 5kg','粮油调味','当季新米真空装',6800,'袋','5kg/袋',40,176,'/api/uploads/goods/goods_rice.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860205,860004,'本地现挖春笋 1kg','生鲜蔬果','清晨直供小区',1580,'份','1kg/份',30,143,'/api/uploads/goods/goods_bamboo.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860301,860001,'赣南脐橙 5斤','时令水果','产地直发，果肉饱满',2580,'箱','5斤/箱',50,320,'/api/uploads/goods/goods_orange.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860302,860001,'海南香蕉 1kg','时令水果','自然熟果品',890,'份','1kg/份',60,410,'/api/uploads/goods/goods_banana.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860303,860001,'阳光玫瑰葡萄 500g','时令水果','无籽脆甜',3280,'盒','500g/盒',18,158,'/api/uploads/goods/goods_grape.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860304,860001,'麒麟西瓜 1个','时令水果','沙瓤脆甜',3980,'个','约8斤/个',12,96,'/api/uploads/goods/goods_watermelon.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860401,860005,'农夫山泉 550ml×12','日用百货','整箱送货上门',2400,'箱','12瓶/箱',45,205,'/api/uploads/goods/goods_water.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860402,860005,'抽纸 3包装','日用百货','三层加厚原生木浆',1590,'提','3包/提',70,318,'/api/uploads/goods/goods_tissue.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE),
  (860403,860005,'食用调和油 5L','粮油调味','家庭装食用油',6990,'桶','5L/桶',20,84,'/api/uploads/goods/goods_oil.jpg','on',@staff,@ts - INTERVAL 58000 MINUTE);
INSERT INTO tb_product (`id`,`shop_id`,`name`,`category`,`description`,`price`,`unit`,`spec`,`stock`,`sales`,`cover`,`status`) VALUES
  (860500,860001,'【模拟】家庭水果拼箱','时令水果','待审核商品',3880,'箱','3kg/箱',20,0,'/api/uploads/goods/goods_orange.jpg','pending');
INSERT INTO tb_stock_event (`id`,`product_id`,`qty_change`,`note`,`created_at`) VALUES
  (860101,860101,40,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860102,860102,12,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860103,860103,26,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860104,860104,18,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860105,860105,15,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860106,860106,50,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860107,860107,30,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860108,860108,20,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860109,860109,0,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860201,860201,80,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860202,860202,37,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860203,860203,24,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860204,860204,40,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860205,860205,30,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860301,860301,50,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860302,860302,60,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860303,860303,18,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860304,860304,12,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860401,860401,45,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860402,860402,70,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE),
  (860403,860403,20,'本地演示期初库存',@ts - INTERVAL 58000 MINUTE);
INSERT INTO tb_announcement (`id`,`community_id`,`author`,`title`,`category`,`content`,`pinned`,`created_at`) VALUES
  (860004,1,@staff,'【模拟】邻里市集本周开放报名','社区活动','周六上午九点在小区中心广场设置闲置交换区和便民摊位，欢迎居民参加。',1,@ts - INTERVAL 10 MINUTE),
  (860003,1,@staff,'【模拟】公共楼道清理提醒','安全检查','请勿在疏散通道堆放杂物，发现楼道照明故障可在服务页报修。',0,@ts - INTERVAL 1430 MINUTE),
  (860002,1,@staff,'【模拟】本月物业账单已生成','缴费提醒','可在服务页查询账单明细。本条仅用于本地演示，请勿付款。',0,@ts - INTERVAL 2850 MINUTE),
  (860001,1,@staff,'【模拟】供水设施例行维护说明','停水停电','此为展示用维护公告，不安排实际停水。',0,@ts - INTERVAL 4270 MINUTE);
INSERT INTO tb_delivery_address (`id`,`user_id`,`recipient`,`phone`,`detail`,`tag`,`preferred`) VALUES
  (860001,@uid,'演示住户','13800000000','【模拟】社区服务中心一楼代收点','其他',NULL);
INSERT INTO tb_repair_worker (`id`,`community_id`,`name`,`skill`,`phone`) VALUES
  (860001,1,'陈师傅（演示）','管道疏通','00000000001');
INSERT INTO tb_repair (`id`,`community_id`,`user_id`,`house_id`,`area`,`category`,`description`,`expected`,`images`,`status`,`worker_id`,`created_at`,`finished_at`,`score`,`visited`) VALUES
  (860001,1,@uid,@hid,'indoor','管道疏通','【模拟】厨房下水缓慢','工作日上午','','pending',NULL,@ts - INTERVAL 20 MINUTE,NULL,NULL,0);
INSERT INTO tb_repair_event (`id`,`repair_id`,`actor`,`actor_type`,`action_name`,`note`,`created_at`) VALUES
  (860010,860001,@uid,'MP','submit','住户提交报修',@ts - INTERVAL 20 MINUTE);
INSERT INTO tb_repair_worker (`id`,`community_id`,`name`,`skill`,`phone`) VALUES
  (860002,1,'林师傅（演示）','公共照明','00000000002');
INSERT INTO tb_repair (`id`,`community_id`,`user_id`,`house_id`,`area`,`category`,`description`,`expected`,`images`,`status`,`worker_id`,`created_at`,`finished_at`,`score`,`visited`) VALUES
  (860002,1,@uid,@hid,'public','公共照明','【模拟】单元门口的感应灯不亮','工作日上午','','serving',860002,@ts - INTERVAL 80 MINUTE,NULL,NULL,0);
INSERT INTO tb_repair_event (`id`,`repair_id`,`actor`,`actor_type`,`action_name`,`note`,`created_at`) VALUES
  (860020,860002,@uid,'MP','submit','住户提交报修',@ts - INTERVAL 80 MINUTE);
INSERT INTO tb_repair_event (`id`,`repair_id`,`actor`,`actor_type`,`action_name`,`note`,`created_at`) VALUES
  (860021,860002,@staff,'PC','assign','物业已派单',@ts - INTERVAL 60 MINUTE);
INSERT INTO tb_repair_event (`id`,`repair_id`,`actor`,`actor_type`,`action_name`,`note`,`created_at`) VALUES
  (860022,860002,@staff,'PC','arrive','维修人员到场',@ts - INTERVAL 40 MINUTE);
INSERT INTO tb_repair_worker (`id`,`community_id`,`name`,`skill`,`phone`) VALUES
  (860003,1,'王师傅（演示）','门窗维修','00000000003');
INSERT INTO tb_repair (`id`,`community_id`,`user_id`,`house_id`,`area`,`category`,`description`,`expected`,`images`,`status`,`worker_id`,`created_at`,`finished_at`,`score`,`visited`) VALUES
  (860003,1,@uid,@hid,'indoor','门窗维修','【模拟】阳台窗把手松动','工作日上午','','completed',860003,@ts - INTERVAL 4320 MINUTE,@ts - INTERVAL 4260 MINUTE,5,1);
INSERT INTO tb_repair_event (`id`,`repair_id`,`actor`,`actor_type`,`action_name`,`note`,`created_at`) VALUES
  (860030,860003,@uid,'MP','submit','住户提交报修',@ts - INTERVAL 4320 MINUTE);
INSERT INTO tb_repair_event (`id`,`repair_id`,`actor`,`actor_type`,`action_name`,`note`,`created_at`) VALUES
  (860031,860003,@staff,'PC','assign','物业已派单',@ts - INTERVAL 4300 MINUTE);
INSERT INTO tb_repair_event (`id`,`repair_id`,`actor`,`actor_type`,`action_name`,`note`,`created_at`) VALUES
  (860032,860003,@staff,'PC','arrive','维修人员到场',@ts - INTERVAL 4280 MINUTE);
INSERT INTO tb_repair_event (`id`,`repair_id`,`actor`,`actor_type`,`action_name`,`note`,`created_at`) VALUES
  (860033,860003,@staff,'PC','finish','维修完成',@ts - INTERVAL 4260 MINUTE);
INSERT INTO tb_repair_event (`id`,`repair_id`,`actor`,`actor_type`,`action_name`,`note`,`created_at`) VALUES
  (860034,860003,@staff,'PC','visit','已回访，住户满意',@ts - INTERVAL 4240 MINUTE);
INSERT INTO tb_fee_bill (`id`,`community_id`,`house_id`,`cycle`,`item`,`amount`,`receipt_no`,`created_at`) VALUES
  (860001,1,@hid,DATE_FORMAT(CURRENT_DATE - INTERVAL 0 MONTH,'%Y-%m'),'【模拟】物业管理费',22400,NULL,DATE_FORMAT(CURRENT_DATE - INTERVAL 0 MONTH,'%Y-%m-01'));
INSERT INTO tb_fee_bill (`id`,`community_id`,`house_id`,`cycle`,`item`,`amount`,`receipt_no`,`created_at`) VALUES
  (860002,1,@hid,DATE_FORMAT(CURRENT_DATE - INTERVAL 0 MONTH,'%Y-%m'),'【模拟】电梯公摊',1200,NULL,DATE_FORMAT(CURRENT_DATE - INTERVAL 0 MONTH,'%Y-%m-01'));
INSERT INTO tb_fee_receipt (`receipt_no`,`payer_id`,`channel_id`,`amount`,`method`,`paid_at`) VALUES
  ('DEMO-SC-F1',920001,'LOCAL-DEMO-SC-F1',23600,'模拟收据',@ts - INTERVAL 40200 MINUTE);
INSERT INTO tb_fee_bill (`id`,`community_id`,`house_id`,`cycle`,`item`,`amount`,`receipt_no`,`created_at`) VALUES
  (860003,1,@hid,DATE_FORMAT(CURRENT_DATE - INTERVAL 1 MONTH,'%Y-%m'),'【模拟】物业管理费',22400,'DEMO-SC-F1',DATE_FORMAT(CURRENT_DATE - INTERVAL 1 MONTH,'%Y-%m-01'));
INSERT INTO tb_fee_bill (`id`,`community_id`,`house_id`,`cycle`,`item`,`amount`,`receipt_no`,`created_at`) VALUES
  (860004,1,@hid,DATE_FORMAT(CURRENT_DATE - INTERVAL 1 MONTH,'%Y-%m'),'【模拟】电梯公摊',1200,'DEMO-SC-F1',DATE_FORMAT(CURRENT_DATE - INTERVAL 1 MONTH,'%Y-%m-01'));
INSERT INTO tb_fee_receipt (`receipt_no`,`payer_id`,`channel_id`,`amount`,`method`,`paid_at`) VALUES
  ('DEMO-SC-F2',920001,'LOCAL-DEMO-SC-F2',23600,'模拟收据',@ts - INTERVAL 83400 MINUTE);
INSERT INTO tb_fee_bill (`id`,`community_id`,`house_id`,`cycle`,`item`,`amount`,`receipt_no`,`created_at`) VALUES
  (860005,1,@hid,DATE_FORMAT(CURRENT_DATE - INTERVAL 2 MONTH,'%Y-%m'),'【模拟】物业管理费',22400,'DEMO-SC-F2',DATE_FORMAT(CURRENT_DATE - INTERVAL 2 MONTH,'%Y-%m-01'));
INSERT INTO tb_fee_bill (`id`,`community_id`,`house_id`,`cycle`,`item`,`amount`,`receipt_no`,`created_at`) VALUES
  (860006,1,@hid,DATE_FORMAT(CURRENT_DATE - INTERVAL 2 MONTH,'%Y-%m'),'【模拟】电梯公摊',1200,'DEMO-SC-F2',DATE_FORMAT(CURRENT_DATE - INTERVAL 2 MONTH,'%Y-%m-01'));
INSERT INTO tb_fee_receipt (`receipt_no`,`payer_id`,`channel_id`,`amount`,`method`,`paid_at`) VALUES
  ('DEMO-SC-F3',920001,'LOCAL-DEMO-SC-F3',23600,'模拟收据',@ts - INTERVAL 126600 MINUTE);
INSERT INTO tb_fee_bill (`id`,`community_id`,`house_id`,`cycle`,`item`,`amount`,`receipt_no`,`created_at`) VALUES
  (860007,1,@hid,DATE_FORMAT(CURRENT_DATE - INTERVAL 3 MONTH,'%Y-%m'),'【模拟】物业管理费',22400,'DEMO-SC-F3',DATE_FORMAT(CURRENT_DATE - INTERVAL 3 MONTH,'%Y-%m-01'));
INSERT INTO tb_fee_bill (`id`,`community_id`,`house_id`,`cycle`,`item`,`amount`,`receipt_no`,`created_at`) VALUES
  (860008,1,@hid,DATE_FORMAT(CURRENT_DATE - INTERVAL 3 MONTH,'%Y-%m'),'【模拟】电梯公摊',1200,'DEMO-SC-F3',DATE_FORMAT(CURRENT_DATE - INTERVAL 3 MONTH,'%Y-%m-01'));
INSERT INTO tb_fee_receipt (`receipt_no`,`payer_id`,`channel_id`,`amount`,`method`,`paid_at`) VALUES
  ('DEMO-SC-F4',920001,'LOCAL-DEMO-SC-F4',23600,'模拟收据',@ts - INTERVAL 169800 MINUTE);
INSERT INTO tb_fee_bill (`id`,`community_id`,`house_id`,`cycle`,`item`,`amount`,`receipt_no`,`created_at`) VALUES
  (860009,1,@hid,DATE_FORMAT(CURRENT_DATE - INTERVAL 4 MONTH,'%Y-%m'),'【模拟】物业管理费',22400,'DEMO-SC-F4',DATE_FORMAT(CURRENT_DATE - INTERVAL 4 MONTH,'%Y-%m-01'));
INSERT INTO tb_fee_bill (`id`,`community_id`,`house_id`,`cycle`,`item`,`amount`,`receipt_no`,`created_at`) VALUES
  (860010,1,@hid,DATE_FORMAT(CURRENT_DATE - INTERVAL 4 MONTH,'%Y-%m'),'【模拟】电梯公摊',1200,'DEMO-SC-F4',DATE_FORMAT(CURRENT_DATE - INTERVAL 4 MONTH,'%Y-%m-01'));
INSERT INTO tb_fee_receipt (`receipt_no`,`payer_id`,`channel_id`,`amount`,`method`,`paid_at`) VALUES
  ('DEMO-SC-F5',920001,'LOCAL-DEMO-SC-F5',23600,'模拟收据',@ts - INTERVAL 213000 MINUTE);
INSERT INTO tb_fee_bill (`id`,`community_id`,`house_id`,`cycle`,`item`,`amount`,`receipt_no`,`created_at`) VALUES
  (860011,1,@hid,DATE_FORMAT(CURRENT_DATE - INTERVAL 5 MONTH,'%Y-%m'),'【模拟】物业管理费',22400,'DEMO-SC-F5',DATE_FORMAT(CURRENT_DATE - INTERVAL 5 MONTH,'%Y-%m-01'));
INSERT INTO tb_fee_bill (`id`,`community_id`,`house_id`,`cycle`,`item`,`amount`,`receipt_no`,`created_at`) VALUES
  (860012,1,@hid,DATE_FORMAT(CURRENT_DATE - INTERVAL 5 MONTH,'%Y-%m'),'【模拟】电梯公摊',1200,'DEMO-SC-F5',DATE_FORMAT(CURRENT_DATE - INTERVAL 5 MONTH,'%Y-%m-01'));
INSERT INTO tb_fee_follow (`id`,`bill_id`,`staff_id`,`staff_type`,`note`) VALUES
  (860001,860001,@staff,'PC','【模拟】待确认账单明细，未发送通知');
INSERT INTO tb_voucher (`id`,`community_id`,`name`,`category`,`amount`,`min_spend`,`total`,`validity`,`per_user`,`description`,`status`,`creator`,`reviewer`,`created_at`,`reviewed_at`) VALUES
  (860001,1,'邻里商城满 30 减 5','mall',500,3000,100,14,1,'本地演示，适用于商城商品','on','本地演示','本地演示',@ts - INTERVAL 28000 MINUTE,@ts - INTERVAL 27000 MINUTE);
INSERT INTO tb_voucher_batch (`id`,`community_id`,`request_key`,`voucher_id`,`label`,`operator_name`,`qty`,`owners`,`per_user`,`cost`,`period`,`created_at`) VALUES
  ('DEMO-SC-B1',1,'DEMO-SC-B1',860001,'演示住户','本地演示',1,1,1,500,DATE_FORMAT(@ts,'%Y-%m'),@ts);
INSERT INTO tb_user_voucher (`id`,`user_id`,`voucher_id`,`batch_id`,`expires_at`,`state`) VALUES
  (860001,@uid,860001,'DEMO-SC-B1',CURRENT_DATE + INTERVAL 14 DAY,'usable');
INSERT INTO tb_voucher (`id`,`community_id`,`name`,`category`,`amount`,`min_spend`,`total`,`validity`,`per_user`,`description`,`status`,`creator`,`reviewer`,`created_at`,`reviewed_at`) VALUES
  (860002,1,'生鲜采购满 60 减 10','mall',1000,6000,100,30,1,'本地演示，适用于商城商品','on','本地演示','本地演示',@ts - INTERVAL 28000 MINUTE,@ts - INTERVAL 27000 MINUTE);
INSERT INTO tb_voucher_batch (`id`,`community_id`,`request_key`,`voucher_id`,`label`,`operator_name`,`qty`,`owners`,`per_user`,`cost`,`period`,`created_at`) VALUES
  ('DEMO-SC-B2',1,'DEMO-SC-B2',860002,'演示住户','本地演示',1,1,1,1000,DATE_FORMAT(@ts,'%Y-%m'),@ts);
INSERT INTO tb_user_voucher (`id`,`user_id`,`voucher_id`,`batch_id`,`expires_at`,`state`) VALUES
  (860002,@uid,860002,'DEMO-SC-B2',CURRENT_DATE + INTERVAL 30 DAY,'usable');
INSERT INTO tb_voucher (`id`,`community_id`,`name`,`category`,`amount`,`min_spend`,`total`,`validity`,`per_user`,`description`,`status`,`creator`,`reviewer`,`created_at`,`reviewed_at`) VALUES
  (860003,1,'新人满 20 减 3','mall',300,2000,100,7,1,'本地演示，适用于商城商品','on','本地演示','本地演示',@ts - INTERVAL 28000 MINUTE,@ts - INTERVAL 27000 MINUTE);
INSERT INTO tb_voucher_batch (`id`,`community_id`,`request_key`,`voucher_id`,`label`,`operator_name`,`qty`,`owners`,`per_user`,`cost`,`period`,`created_at`) VALUES
  ('DEMO-SC-B3',1,'DEMO-SC-B3',860003,'演示住户','本地演示',1,1,1,300,DATE_FORMAT(@ts - INTERVAL 8 DAY,'%Y-%m'),@ts - INTERVAL 11520 MINUTE);
INSERT INTO tb_user_voucher (`id`,`user_id`,`voucher_id`,`batch_id`,`expires_at`,`state`) VALUES
  (860003,@uid,860003,'DEMO-SC-B3',CURRENT_DATE + INTERVAL -1 DAY,'usable');
INSERT INTO tb_promotion (`id`,`community_id`,`name`,`category`,`description`,`scope_text`,`starts`,`ends`,`budget`,`status`,`creator`) VALUES
  (860001,1,'【模拟】邻里采购节','满减','展示活动，优惠以结算页可用券为准','社区商城',CURRENT_DATE + INTERVAL -2 DAY,CURRENT_DATE + INTERVAL 12 DAY,50000,'on','本地演示');
INSERT INTO tb_trade (`id`,`community_id`,`user_id`,`request_key`,`amount`,`delivery`,`recipient`,`phone`,`address`,`remark`,`state`,`channel_id`,`created_at`,`expires_at`) VALUES
  ('DEMO-SC-T1',1,@uid,'DEMO-SC-T1',3290,'pickup','演示住户','00000000000','','【模拟】到店自提','unpaid',NULL,@ts - INTERVAL 2 MINUTE,@ts - INTERVAL -28 MINUTE);
INSERT INTO tb_shop_order (`id`,`trade_id`,`shop_id`,`shop`,`amount`,`fee`,`state`,`deadline`,`completed_at`,`prior_state`,`remaining_seconds`) VALUES
  ('DEMO-SC-T1-S1','DEMO-SC-T1',860004,'城投自营生鲜',3290,0,'unpaid',NULL,NULL,NULL,NULL);
INSERT INTO tb_trade_line (`order_id`,`product_id`,`name`,`price`,`qty`,`cover`) VALUES
  ('DEMO-SC-T1-S1',860202,'散养土鸡蛋 30枚',3290,1,'/api/uploads/goods/goods_eggs.jpg');
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860000,'DEMO-SC-T1-S1','submit','【模拟】订单已提交',@ts - INTERVAL 2 MINUTE);
INSERT INTO tb_stock_event (`id`,`product_id`,`qty_change`,`note`,`created_at`) VALUES
  (860510,860202,-1,'DEMO-SC-T1-S1',@ts - INTERVAL 2 MINUTE);
INSERT INTO tb_trade (`id`,`community_id`,`user_id`,`request_key`,`amount`,`delivery`,`recipient`,`phone`,`address`,`remark`,`state`,`channel_id`,`created_at`,`expires_at`) VALUES
  ('DEMO-SC-T2',1,@uid,'DEMO-SC-T2',4380,'pickup','演示住户','00000000000','','【模拟】到店自提','paid','LOCAL-DEMO-SC-T2',@ts - INTERVAL 8 MINUTE,@ts - INTERVAL -22 MINUTE);
INSERT INTO tb_shop_order (`id`,`trade_id`,`shop_id`,`shop`,`amount`,`fee`,`state`,`deadline`,`completed_at`,`prior_state`,`remaining_seconds`) VALUES
  ('DEMO-SC-T2-S1','DEMO-SC-T2',860002,'老陈家常菜',1800,0,'pending',NULL,NULL,NULL,NULL);
INSERT INTO tb_trade_line (`order_id`,`product_id`,`name`,`price`,`qty`,`cover`) VALUES
  ('DEMO-SC-T2-S1',860101,'青椒炒魔芋',1800,1,'/api/uploads/goods/goods_konjac.jpg');
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860020,'DEMO-SC-T2-S1','submit','【模拟】订单已提交',@ts - INTERVAL 8 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860021,'DEMO-SC-T2-S1','paid','【模拟】已付款',@ts - INTERVAL 7 MINUTE);
INSERT INTO tb_shop_order (`id`,`trade_id`,`shop_id`,`shop`,`amount`,`fee`,`state`,`deadline`,`completed_at`,`prior_state`,`remaining_seconds`) VALUES
  ('DEMO-SC-T2-S2','DEMO-SC-T2',860001,'邻里鲜果铺',2580,0,'pending',NULL,NULL,NULL,NULL);
INSERT INTO tb_trade_line (`order_id`,`product_id`,`name`,`price`,`qty`,`cover`) VALUES
  ('DEMO-SC-T2-S2',860301,'赣南脐橙 5斤',2580,1,'/api/uploads/goods/goods_orange.jpg');
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860030,'DEMO-SC-T2-S2','submit','【模拟】订单已提交',@ts - INTERVAL 8 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860031,'DEMO-SC-T2-S2','paid','【模拟】已付款',@ts - INTERVAL 7 MINUTE);
INSERT INTO tb_trade (`id`,`community_id`,`user_id`,`request_key`,`amount`,`delivery`,`recipient`,`phone`,`address`,`remark`,`state`,`channel_id`,`created_at`,`expires_at`) VALUES
  ('DEMO-SC-T3',1,@uid,'DEMO-SC-T3',2400,'pickup','演示住户','00000000000','','【模拟】到店自提','paid','LOCAL-DEMO-SC-T3',@ts - INTERVAL 30 MINUTE,@ts - INTERVAL 0 MINUTE);
INSERT INTO tb_shop_order (`id`,`trade_id`,`shop_id`,`shop`,`amount`,`fee`,`state`,`deadline`,`completed_at`,`prior_state`,`remaining_seconds`) VALUES
  ('DEMO-SC-T3-S1','DEMO-SC-T3',860005,'万家便利超市',2400,0,'accepted',NULL,NULL,NULL,NULL);
INSERT INTO tb_trade_line (`order_id`,`product_id`,`name`,`price`,`qty`,`cover`) VALUES
  ('DEMO-SC-T3-S1',860401,'农夫山泉 550ml×12',2400,1,'/api/uploads/goods/goods_water.jpg');
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860040,'DEMO-SC-T3-S1','submit','【模拟】订单已提交',@ts - INTERVAL 30 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860041,'DEMO-SC-T3-S1','paid','【模拟】已付款',@ts - INTERVAL 29 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860042,'DEMO-SC-T3-S1','accept','商家已接单',@ts - INTERVAL 20 MINUTE);
INSERT INTO tb_trade (`id`,`community_id`,`user_id`,`request_key`,`amount`,`delivery`,`recipient`,`phone`,`address`,`remark`,`state`,`channel_id`,`created_at`,`expires_at`) VALUES
  ('DEMO-SC-T4',1,@uid,'DEMO-SC-T4',4200,'pickup','演示住户','00000000000','','【模拟】到店自提','paid','LOCAL-DEMO-SC-T4',@ts - INTERVAL 70 MINUTE,@ts - INTERVAL 40 MINUTE);
INSERT INTO tb_shop_order (`id`,`trade_id`,`shop_id`,`shop`,`amount`,`fee`,`state`,`deadline`,`completed_at`,`prior_state`,`remaining_seconds`) VALUES
  ('DEMO-SC-T4-S1','DEMO-SC-T4',860002,'老陈家常菜',4200,0,'delivering',NULL,NULL,NULL,NULL);
INSERT INTO tb_trade_line (`order_id`,`product_id`,`name`,`price`,`qty`,`cover`) VALUES
  ('DEMO-SC-T4-S1',860103,'家常炒排骨',4200,1,'/api/uploads/goods/goods_ribs.jpg');
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860060,'DEMO-SC-T4-S1','submit','【模拟】订单已提交',@ts - INTERVAL 70 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860061,'DEMO-SC-T4-S1','paid','【模拟】已付款',@ts - INTERVAL 69 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860062,'DEMO-SC-T4-S1','accept','商家已接单',@ts - INTERVAL 60 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860063,'DEMO-SC-T4-S1','start','备货中',@ts - INTERVAL 35 MINUTE);
INSERT INTO tb_trade (`id`,`community_id`,`user_id`,`request_key`,`amount`,`delivery`,`recipient`,`phone`,`address`,`remark`,`state`,`channel_id`,`created_at`,`expires_at`) VALUES
  ('DEMO-SC-T5',1,@uid,'DEMO-SC-T5',2980,'pickup','演示住户','00000000000','','【模拟】到店自提','paid','LOCAL-DEMO-SC-T5',@ts - INTERVAL 160 MINUTE,@ts - INTERVAL 130 MINUTE);
INSERT INTO tb_shop_order (`id`,`trade_id`,`shop_id`,`shop`,`amount`,`fee`,`state`,`deadline`,`completed_at`,`prior_state`,`remaining_seconds`) VALUES
  ('DEMO-SC-T5-S1','DEMO-SC-T5',860004,'城投自营生鲜',2980,0,'delivered',@ts - INTERVAL -1340 MINUTE,NULL,NULL,NULL);
INSERT INTO tb_trade_line (`order_id`,`product_id`,`name`,`price`,`qty`,`cover`) VALUES
  ('DEMO-SC-T5-S1',860203,'奶油草莓 500g',2980,1,'/api/uploads/goods/goods_strawberry.jpg');
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860080,'DEMO-SC-T5-S1','submit','【模拟】订单已提交',@ts - INTERVAL 160 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860081,'DEMO-SC-T5-S1','paid','【模拟】已付款',@ts - INTERVAL 159 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860082,'DEMO-SC-T5-S1','accept','商家已接单',@ts - INTERVAL 150 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860083,'DEMO-SC-T5-S1','start','备货中',@ts - INTERVAL 125 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860084,'DEMO-SC-T5-S1','deliver','已交付，待确认',@ts - INTERVAL 100 MINUTE);
INSERT INTO tb_trade (`id`,`community_id`,`user_id`,`request_key`,`amount`,`delivery`,`recipient`,`phone`,`address`,`remark`,`state`,`channel_id`,`created_at`,`expires_at`) VALUES
  ('DEMO-SC-T6',1,@uid,'DEMO-SC-T6',6800,'pickup','演示住户','00000000000','','【模拟】到店自提','paid','LOCAL-DEMO-SC-T6',@ts - INTERVAL 1470 MINUTE,@ts - INTERVAL 1440 MINUTE);
INSERT INTO tb_shop_order (`id`,`trade_id`,`shop_id`,`shop`,`amount`,`fee`,`state`,`deadline`,`completed_at`,`prior_state`,`remaining_seconds`) VALUES
  ('DEMO-SC-T6-S1','DEMO-SC-T6',860002,'老陈家常菜',6800,0,'completed',NULL,@ts - INTERVAL 1350 MINUTE,NULL,NULL);
INSERT INTO tb_trade_line (`order_id`,`product_id`,`name`,`price`,`qty`,`cover`) VALUES
  ('DEMO-SC-T6-S1',860102,'清蒸石斑鱼',6800,1,'/api/uploads/goods/goods_fish.jpg');
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860100,'DEMO-SC-T6-S1','submit','【模拟】订单已提交',@ts - INTERVAL 1470 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860101,'DEMO-SC-T6-S1','paid','【模拟】已付款',@ts - INTERVAL 1469 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860102,'DEMO-SC-T6-S1','accept','商家已接单',@ts - INTERVAL 1460 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860103,'DEMO-SC-T6-S1','start','备货中',@ts - INTERVAL 1435 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860104,'DEMO-SC-T6-S1','deliver','已交付，待确认',@ts - INTERVAL 1410 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860105,'DEMO-SC-T6-S1','confirm','业主已确认完成',@ts - INTERVAL 1350 MINUTE);
INSERT INTO tb_trade (`id`,`community_id`,`user_id`,`request_key`,`amount`,`delivery`,`recipient`,`phone`,`address`,`remark`,`state`,`channel_id`,`created_at`,`expires_at`) VALUES
  ('DEMO-SC-T7',1,@uid,'DEMO-SC-T7',6800,'pickup','演示住户','00000000000','','【模拟】到店自提','paid','LOCAL-DEMO-SC-T7',@ts - INTERVAL 16000 MINUTE,@ts - INTERVAL 15970 MINUTE);
INSERT INTO tb_shop_order (`id`,`trade_id`,`shop_id`,`shop`,`amount`,`fee`,`state`,`deadline`,`completed_at`,`prior_state`,`remaining_seconds`) VALUES
  ('DEMO-SC-T7-S1','DEMO-SC-T7',860004,'城投自营生鲜',6800,0,'completed',NULL,@ts - INTERVAL 15880 MINUTE,NULL,NULL);
INSERT INTO tb_trade_line (`order_id`,`product_id`,`name`,`price`,`qty`,`cover`) VALUES
  ('DEMO-SC-T7-S1',860204,'稻花香新米 5kg',6800,1,'/api/uploads/goods/goods_rice.jpg');
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860120,'DEMO-SC-T7-S1','submit','【模拟】订单已提交',@ts - INTERVAL 16000 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860121,'DEMO-SC-T7-S1','paid','【模拟】已付款',@ts - INTERVAL 15999 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860122,'DEMO-SC-T7-S1','accept','商家已接单',@ts - INTERVAL 15990 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860123,'DEMO-SC-T7-S1','start','备货中',@ts - INTERVAL 15965 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860124,'DEMO-SC-T7-S1','deliver','已交付，待确认',@ts - INTERVAL 15940 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860125,'DEMO-SC-T7-S1','confirm','业主已确认完成',@ts - INTERVAL 15880 MINUTE);
INSERT INTO tb_order_review (`order_id`,`stars`,`content`,`anonymous`,`tags`,`reply`,`created_at`) VALUES
  ('DEMO-SC-T7-S1',5,'米粒饱满，包装完好。',1,'包装完好','谢谢您的支持！',@ts - INTERVAL 15860 MINUTE);
INSERT INTO tb_settlement (`id`,`shop_id`,`amount`,`commission`,`rate_bps`,`fee_included`,`state`,`created_at`) VALUES
  ('DEMO-SC-SET6',860004,6800,0,0,0,'pending',@ts - INTERVAL 1440 MINUTE);
INSERT INTO tb_settlement_line (`order_id`,`settlement_id`,`amount`,`commission`) VALUES
  ('DEMO-SC-T7-S1','DEMO-SC-SET6',6800,0);
INSERT INTO tb_trade (`id`,`community_id`,`user_id`,`request_key`,`amount`,`delivery`,`recipient`,`phone`,`address`,`remark`,`state`,`channel_id`,`created_at`,`expires_at`) VALUES
  ('DEMO-SC-T8',1,@uid,'DEMO-SC-T8',3280,'pickup','演示住户','00000000000','','【模拟】到店自提','paid','LOCAL-DEMO-SC-T8',@ts - INTERVAL 19000 MINUTE,@ts - INTERVAL 18970 MINUTE);
INSERT INTO tb_shop_order (`id`,`trade_id`,`shop_id`,`shop`,`amount`,`fee`,`state`,`deadline`,`completed_at`,`prior_state`,`remaining_seconds`) VALUES
  ('DEMO-SC-T8-S1','DEMO-SC-T8',860001,'邻里鲜果铺',3280,0,'completed',NULL,@ts - INTERVAL 18880 MINUTE,NULL,NULL);
INSERT INTO tb_trade_line (`order_id`,`product_id`,`name`,`price`,`qty`,`cover`) VALUES
  ('DEMO-SC-T8-S1',860303,'阳光玫瑰葡萄 500g',3280,1,'/api/uploads/goods/goods_grape.jpg');
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860140,'DEMO-SC-T8-S1','submit','【模拟】订单已提交',@ts - INTERVAL 19000 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860141,'DEMO-SC-T8-S1','paid','【模拟】已付款',@ts - INTERVAL 18999 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860142,'DEMO-SC-T8-S1','accept','商家已接单',@ts - INTERVAL 18990 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860143,'DEMO-SC-T8-S1','start','备货中',@ts - INTERVAL 18965 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860144,'DEMO-SC-T8-S1','deliver','已交付，待确认',@ts - INTERVAL 18940 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860145,'DEMO-SC-T8-S1','confirm','业主已确认完成',@ts - INTERVAL 18880 MINUTE);
INSERT INTO tb_order_review (`order_id`,`stars`,`content`,`anonymous`,`tags`,`reply`,`created_at`) VALUES
  ('DEMO-SC-T8-S1',4,'葡萄很新鲜，下次还会回购。',1,'包装完好',NULL,@ts - INTERVAL 18860 MINUTE);
INSERT INTO tb_settlement (`id`,`shop_id`,`amount`,`commission`,`rate_bps`,`fee_included`,`state`,`created_at`) VALUES
  ('DEMO-SC-SET7',860001,3280,197,600,0,'pending',@ts - INTERVAL 1440 MINUTE);
INSERT INTO tb_settlement_line (`order_id`,`settlement_id`,`amount`,`commission`) VALUES
  ('DEMO-SC-T8-S1','DEMO-SC-SET7',3280,197);
INSERT INTO tb_trade (`id`,`community_id`,`user_id`,`request_key`,`amount`,`delivery`,`recipient`,`phone`,`address`,`remark`,`state`,`channel_id`,`created_at`,`expires_at`) VALUES
  ('DEMO-SC-T9',1,@uid,'DEMO-SC-T9',1590,'pickup','演示住户','00000000000','','【模拟】到店自提','paid','LOCAL-DEMO-SC-T9',@ts - INTERVAL 1700 MINUTE,@ts - INTERVAL 1670 MINUTE);
INSERT INTO tb_shop_order (`id`,`trade_id`,`shop_id`,`shop`,`amount`,`fee`,`state`,`deadline`,`completed_at`,`prior_state`,`remaining_seconds`) VALUES
  ('DEMO-SC-T9-S1','DEMO-SC-T9',860005,'万家便利超市',1590,0,'arbitrating',NULL,NULL,'delivered',84600);
INSERT INTO tb_trade_line (`order_id`,`product_id`,`name`,`price`,`qty`,`cover`) VALUES
  ('DEMO-SC-T9-S1',860402,'抽纸 3包装',1590,1,'/api/uploads/goods/goods_tissue.jpg');
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860160,'DEMO-SC-T9-S1','submit','【模拟】订单已提交',@ts - INTERVAL 1700 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860161,'DEMO-SC-T9-S1','paid','【模拟】已付款',@ts - INTERVAL 1699 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860162,'DEMO-SC-T9-S1','accept','商家已接单',@ts - INTERVAL 1690 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860163,'DEMO-SC-T9-S1','start','备货中',@ts - INTERVAL 1665 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860164,'DEMO-SC-T9-S1','deliver','已交付，待确认',@ts - INTERVAL 1640 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860165,'DEMO-SC-T9-S1','refund','【模拟】规格不符，申请售后',@ts - INTERVAL 1610 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860166,'DEMO-SC-T9-S1','arbitrating','商家超时，已转物业仲裁',@ts - INTERVAL 170 MINUTE);
INSERT INTO tb_trade (`id`,`community_id`,`user_id`,`request_key`,`amount`,`delivery`,`recipient`,`phone`,`address`,`remark`,`state`,`channel_id`,`created_at`,`expires_at`) VALUES
  ('DEMO-SC-T10',1,@uid,'DEMO-SC-T10',890,'pickup','演示住户','00000000000','','【模拟】到店自提','paid','LOCAL-DEMO-SC-T10',@ts - INTERVAL 240 MINUTE,@ts - INTERVAL 210 MINUTE);
INSERT INTO tb_shop_order (`id`,`trade_id`,`shop_id`,`shop`,`amount`,`fee`,`state`,`deadline`,`completed_at`,`prior_state`,`remaining_seconds`) VALUES
  ('DEMO-SC-T10-S1','DEMO-SC-T10',860001,'邻里鲜果铺',890,0,'refunding',@ts - INTERVAL -1290 MINUTE,NULL,'delivered',84600);
INSERT INTO tb_trade_line (`order_id`,`product_id`,`name`,`price`,`qty`,`cover`) VALUES
  ('DEMO-SC-T10-S1',860302,'海南香蕉 1kg',890,1,'/api/uploads/goods/goods_banana.jpg');
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860180,'DEMO-SC-T10-S1','submit','【模拟】订单已提交',@ts - INTERVAL 240 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860181,'DEMO-SC-T10-S1','paid','【模拟】已付款',@ts - INTERVAL 239 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860182,'DEMO-SC-T10-S1','accept','商家已接单',@ts - INTERVAL 230 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860183,'DEMO-SC-T10-S1','start','备货中',@ts - INTERVAL 205 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860184,'DEMO-SC-T10-S1','deliver','已交付，待确认',@ts - INTERVAL 180 MINUTE);
INSERT INTO tb_trade_event (`id`,`order_id`,`action_name`,`note`,`created_at`) VALUES
  (860185,'DEMO-SC-T10-S1','refund','【模拟】规格不符，申请售后',@ts - INTERVAL 150 MINUTE);
INSERT INTO tb_visit_service (id,community_id,category,name,price,duration_minutes,capacity,levels,risky,enabled,service_type,cover_url,recommend_url,description,unit,sort_order,recommended) VALUES
(860001,1,'上门服务','家电上门清洗保养',9800,90,4,'自理,半失能,失能',0,1,'NORMAL','/api/uploads/services/normal_01.jpg','','洗衣机、油烟机等家电拆洗与保养。','项',1,0),
(860002,1,'上门服务','空置房巡检托管',6000,40,4,'自理,半失能,失能',0,1,'NORMAL','/api/uploads/services/normal_02.jpg','','检查门窗、水电和通风情况，反馈巡检结果。','次',2,0),
(860003,1,'上门服务','入户水电安全体检',0,50,4,'自理,半失能,失能',0,1,'NORMAL','/api/uploads/services/normal_03.jpg','','排查家庭用电和用水隐患。','次',3,0),
(860004,1,'上门服务','居家日常保洁',12800,180,4,'自理,半失能,失能',0,1,'NORMAL','/api/uploads/services/normal_04.jpg','','清扫客厅、卧室，擦拭厨房和卫生间。','次',4,0),
(860005,1,'上门服务','长者上门探访关怀',1990,60,4,'自理,半失能,失能',0,1,'NORMAL','/api/uploads/services/normal_05.jpg','','日常探望、问候与生活需求登记，不含专业护理。','次',5,0),
(860006,1,'上门服务','小件搬运协助',5800,120,4,'自理,半失能,失能',0,1,'NORMAL','/api/uploads/services/normal_06.jpg','','协助搬运小区内的纸箱、小件家具和日用品。','次',6,0),
(860007,1,'上门服务','绿植浇水与宠物代喂',4500,30,4,'自理,半失能,失能',0,1,'NORMAL','/api/uploads/services/normal_07.jpg','','出差期间上门浇水、喂食和换水。','次',7,0),
(860008,1,'上门服务','局部墙面与灯具维护',15000,60,4,'自理,半失能,失能',0,1,'NORMAL','/api/uploads/services/normal_08.jpg','','局部补漆、灯具及窗帘轨道维护。','次',8,0),
(860009,1,'上门服务','快递代取与跑腿',1500,30,4,'自理,半失能,失能',0,1,'NORMAL','/api/uploads/services/normal_09.jpg','','在小区内代取快递或递送文件。','次',9,0),
(860010,1,'上门服务','挂机空调高温蒸汽洗',8800,60,4,'自理,半失能,失能',0,1,'NORMAL','/api/uploads/services/normal_10.jpg','','清洗壁挂空调滤网、蒸发器与风道。','台',10,0),
(860011,1,'上门服务','精细保洁（3小时）',13500,180,4,'自理,半失能,失能',0,1,'NORMAL','/api/uploads/services/normal_11.jpg','','深度清洁厨房油污、卫浴水垢及卫生死角。','次',11,0),
(860012,1,'上门服务','下水管道疏通',9900,40,4,'自理,半失能,失能',0,1,'NORMAL','/api/uploads/services/normal_12.jpg','','厨房水槽、洗手池及地漏堵塞处理。','次',12,0),
(860013,1,'助餐','助餐服务',1500,30,4,'自理,半失能,失能',0,1,'ELDER','/api/uploads/care/care_meal.jpg','/api/uploads/care/recommend_meal.jpg','营养餐送到家，可备注口味和忌口。','次',1,1),
(860014,1,'助洁','助洁服务',8800,120,4,'自理,半失能,失能',0,1,'ELDER','/api/uploads/care/care_clean.jpg','/api/uploads/care/recommend_clean.jpg','清扫地面、整理居室，清洁厨房和卫生间。','次',2,1),
(860015,1,'助浴','助浴服务',12800,60,4,'自理,半失能,失能',1,1,'ELDER','/api/uploads/care/care_bath.jpg','/api/uploads/care/recommend_bath.jpg','协助擦浴、更衣和保暖，全程看护。','次',3,1),
(860016,1,'助医','助医服务',18000,240,4,'自理,半失能,失能',1,1,'ELDER','/api/uploads/care/care_medical.jpg','/api/uploads/care/recommend_medical.jpg','陪同就诊，协助挂号、取药和往返。','次',4,1),
(860017,1,'健康监测','健康监测',0,20,4,'自理,半失能,失能',0,1,'ELDER','/api/uploads/care/care_health.jpg','','上门测量血压、血糖、心率、血氧和体温。','次',5,0),
(860018,1,'助行代办','助行与代办',4000,60,4,'自理,半失能,失能',0,1,'ELDER','/api/uploads/care/care_walk.jpg','','陪同散步、外出办事，协助日常代办。','次',6,0),
(860019,1,'助急慰藉','助急与精神慰藉',0,30,4,'自理,半失能,失能',0,1,'ELDER','/api/uploads/care/care_comfort.jpg','','定期探访、电话问候与陪伴，非紧急救援。','次',7,0);
INSERT INTO tb_care_staff (`id`,`community_id`,`name`,`gender`,`skills`,`qualification`) VALUES
  (860001,1,'小林（演示）','女','助餐,助洁,助浴,健康监测,助急慰藉','本地模拟护理员'),
  (860002,1,'小陈（演示）','男','上门服务,助医,助行代办','本地模拟服务人员');
INSERT INTO tb_care_profile (`id`,`community_id`,`user_id`,`house_id`,`name`,`birth`,`ability`,`emergency_name`,`emergency_phone`,`month_limit`,`visit_limit`,`benefit_until`) VALUES
  (860001,1,920001,@hid,'演示长者','1950-05-10','自理','演示联系人','00000000000',15000,2000,CURRENT_DATE + INTERVAL 60 DAY);
INSERT INTO tb_visit (`id`,`community_id`,`profile_id`,`house_id`,`booked_by`,`service_id`,`category`,`name`,`scheduled_at`,`duration_minutes`,`price`,`benefit`,`risky`,`remark`,`status`,`staff_id`,`started_at`,`finished_at`,`confirmed_at`,`self_ok`,`stars`,`created_at`) VALUES
  ('DEMO-SC-V2',1,860001,@hid,920001,860013,'助餐','助餐服务',CURRENT_DATE + INTERVAL 2 DAY + INTERVAL 10 HOUR,30,1500,1500,0,'【模拟】预约记录','assigned',860001,NULL,NULL,NULL,0,NULL,@ts - INTERVAL 20 MINUTE);
INSERT INTO tb_visit_event (`id`,`visit_id`,`actor`,`action_name`,`note`,`created_at`) VALUES
  (860002,'DEMO-SC-V2',920001,'book','【模拟】已预约',@ts - INTERVAL 20 MINUTE);
INSERT INTO tb_visit_event (`id`,`visit_id`,`actor`,`action_name`,`note`,`created_at`) VALUES
  (860020,'DEMO-SC-V2',@staff,'assign','已安排上门人员',@ts - INTERVAL 10 MINUTE);
INSERT INTO tb_visit (`id`,`community_id`,`profile_id`,`house_id`,`booked_by`,`service_id`,`category`,`name`,`scheduled_at`,`duration_minutes`,`price`,`benefit`,`risky`,`remark`,`status`,`staff_id`,`started_at`,`finished_at`,`confirmed_at`,`self_ok`,`stars`,`created_at`) VALUES
  ('DEMO-SC-V3',1,860001,@hid,920001,860017,'健康监测','健康监测',CURRENT_DATE + INTERVAL 3 DAY + INTERVAL 10 HOUR,20,0,0,0,'【模拟】预约记录','pending',NULL,NULL,NULL,NULL,0,NULL,@ts - INTERVAL 20 MINUTE);
INSERT INTO tb_visit_event (`id`,`visit_id`,`actor`,`action_name`,`note`,`created_at`) VALUES
  (860003,'DEMO-SC-V3',920001,'book','【模拟】已预约',@ts - INTERVAL 20 MINUTE);
SELECT 'orders',COUNT(*),SUM(amount) FROM tb_trade WHERE user_id=@uid;
SELECT 'bad totals',COUNT(*) FROM tb_trade t WHERE t.amount<>(SELECT SUM(o.amount) FROM tb_shop_order o WHERE o.trade_id=t.id);
SELECT 'catalog',COUNT(*),COUNT(DISTINCT p.category) FROM tb_product p JOIN tb_shop_application s ON p.shop_id=s.id WHERE s.community_id=1 AND s.status='approved' AND p.status='on';
SELECT 'owner repairs',COUNT(*) FROM tb_repair WHERE user_id=@uid;
SELECT 'owner vouchers',COUNT(*) FROM tb_user_voucher WHERE user_id=@uid AND expires_at>NOW();
SELECT 'services',COUNT(*) FROM tb_visit_service WHERE enabled=1;
SELECT 'bills',COUNT(*),SUM(receipt_no IS NULL) FROM tb_fee_bill WHERE house_id=@hid;
SELECT 'announcements',COUNT(*) FROM tb_announcement WHERE active=1;
SELECT 'settlements',COUNT(*) FROM tb_settlement;
SELECT 'owner visits',COUNT(*) FROM tb_visit WHERE booked_by=@uid;
COMMIT;
