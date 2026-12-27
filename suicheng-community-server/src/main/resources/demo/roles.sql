-- 仅在新建的隔离批次内加载，禁止作为现有库的增量脚本执行。
UPDATE tb_sys_user SET password='demo-login-only';
INSERT INTO tb_community(id,name,address) VALUES(2,'演示西苑','演示西路 2 号');
INSERT INTO tb_house(id,community_id,community_name,building,unit,room_no,full_room,area,house_type,owner_name,owner_phone,auth_status)
VALUES(3101,2,'演示西苑','1栋','1单元','101室','演示西苑 1栋1单元101室',88,1,'西苑住户','13800000005',2);
INSERT INTO tb_user(id,community_id,openid,nickname,real_name,phone,agreed_terms,role,verified,current_house_id) VALUES
(900002,1,'demo-family','授权家属','演示家属','13800000002',1,1,1,3001),
(900003,1,'demo-other','楼栋住户','同区其他住户','13800000003',1,1,1,3002),
(900004,1,'demo-staff','物业员工','演示员工','13800000004',1,3,0,NULL),
(900005,2,'demo-b','西苑住户','西苑住户','13800000005',1,1,1,3101),
(900006,1,'demo-guest','新住户','未认证住户','13800000006',1,0,0,NULL),
(900007,1,'demo-pending','待审住户','待审住户','13800000007',1,0,0,NULL),
(900008,1,'demo-newshop','入驻申请人','入驻申请人','13800000008',1,0,0,NULL),
(900009,1,'demo-engineer','工程员工','工程员工','13800000009',1,3,0,NULL),
(900010,1,'demo-unbound','待绑定员工','待绑定员工','13800000010',1,0,0,NULL),
(910001,1,'demo-shop-a','鲜果店主','演示甲','13800000011',1,2,0,NULL),
(910002,1,'demo-shop-b','餐饮店主','演示乙','13800000012',1,2,0,NULL),
(920001,1,'demo-elder','演示长者','演示长者','13800000013',1,1,1,3001);
UPDATE tb_user SET community_name='演示西苑' WHERE id=900005;
UPDATE tb_house_member SET user_id=900007,name='待审住户',phone='13800000007' WHERE id=4001;
INSERT INTO tb_house_member(id,community_id,house_id,user_id,name,phone,relation,is_main,auth_status) VALUES
(909002,1,3001,900002,'演示家属','13800000002',3,1,2),
(909003,1,3002,900003,'同区其他住户','13800000003',1,1,2),
(909005,2,3101,900005,'西苑住户','13800000005',1,1,2),
(909006,1,3001,920001,'演示长者','13800000013',2,1,2);
INSERT INTO tb_house_member(id,community_id,house_id,user_id,name,phone,relation,is_main,auth_status,valid_until)
VALUES(909007,1,3001,900003,'过期家属','13800000003',2,0,2,CURRENT_DATE-INTERVAL 1 DAY);
INSERT INTO tb_staff_wechat(community_id,staff_id,user_id,bound_by) VALUES(1,1001,900004,1001),(1,1005,900009,1001);
INSERT INTO tb_sys_user(id,community_id,username,password,real_name,role_code,status) VALUES
(1101,2,'managerb','demo-login-only','西苑经理',1,1),(1102,1,'disabled','demo-login-only','已停用员工',5,0);
INSERT INTO tb_sys_role(id,community_id,role_code,role_label,perm_keys) VALUES(2101,2,1,'西苑经理','bill,dun,repair,verify,mall,settle,elder,sys');
INSERT INTO tb_fee_bill(community_id,house_id,cycle,item,amount) VALUES
(2,3101,DATE_FORMAT(CURRENT_DATE,'%Y-%m'),'西苑物业费',8800),(1,3002,DATE_FORMAT(CURRENT_DATE,'%Y-%m'),'楼栋物业费',9900);
INSERT INTO tb_announcement(community_id,author,title,category,content,pinned,created_at)
VALUES(2,1101,'西苑通知','社区活动','仅西苑可见',0,NOW());
INSERT INTO tb_voucher (id,community_id,name,category,amount,min_spend,total,validity,per_user,description,status,creator)
VALUES(870001,1,'物业演示券','fee',500,1000,100,30,1,'模拟抵扣','on','演示');
INSERT INTO tb_voucher_batch(id,community_id,request_key,voucher_id,label,operator_name,qty,owners,per_user,cost,period)
VALUES('D-FEE',1,'demo_fee_voucher',870001,'定向','演示',1,1,1,500,DATE_FORMAT(NOW(),'%Y-%m'));
INSERT INTO tb_user_voucher(user_id,voucher_id,batch_id,expires_at,state)
VALUES(900001,870001,'D-FEE',NOW()+INTERVAL 30 DAY,'usable');
UPDATE tb_care_profile SET emergency_phone='13800000002',visit_limit=500,collect_health=1,share_health=0 WHERE id=860001;
INSERT INTO tb_care_grant(profile_id,delegate_id,scope_name,enabled) VALUES
(860001,900002,'booking',1),(860001,900002,'booking_pay',1),(860001,900002,'contact',1);
INSERT INTO tb_care_pay_limit VALUES(860001,900002,10000);
INSERT INTO tb_health_reading(profile_id,metric,reading,flagged) VALUES(860001,'心率',78,0);
INSERT INTO tb_service_provider(service_id,shop_id,staff_id) SELECT id,IF(category='助餐',860002,860001),1001 FROM tb_visit_service;
UPDATE tb_shop_order SET completed_at=NOW()-INTERVAL 9 DAY WHERE id='DEMO-SC-T6-S1';
UPDATE tb_shop_contract SET threshold_fen=1000 WHERE shop_id=860002;
-- 业主有第二套可切换房屋，且可作为已授权家属为长者下单。
INSERT INTO tb_house(id,community_id,community_name,building,unit,room_no,full_room,area,house_type,owner_name,owner_phone,auth_status)
VALUES(3199,1,'荷香东苑','9栋','1单元','901室','荷香东苑 9栋1单元901室',91,1,'演示业主','13800000001',2);
INSERT INTO tb_house_member(id,community_id,house_id,user_id,name,phone,relation,is_main,auth_status)
VALUES(909008,1,3199,900001,'演示业主','13800000001',1,0,2);
INSERT INTO tb_care_grant(profile_id,delegate_id,scope_name,enabled) VALUES
(860001,900001,'booking',1),(860001,900001,'booking_pay',1);
INSERT INTO tb_care_pay_limit VALUES(860001,900001,10000);
