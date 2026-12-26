-- 仅供本地旧演示库，先执行 14_service_catalog.sql 并设置 @sc_local_demo=1。
START TRANSACTION;
SET @guard=IF(DATABASE()='suicheng_community' AND @sc_local_demo=1,'SELECT 1','REQUIRES_LOCAL_DEMO_OPT_IN');
PREPARE local_guard FROM @guard;
EXECUTE local_guard;
DEALLOCATE PREPARE local_guard;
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
(860012,1,'上门服务','下水管道疏通',9900,40,4,'自理,半失能,失能',0,1,'NORMAL','/api/uploads/services/normal_12.jpg','','厨房水槽、洗手池及地漏堵塞处理。','次',12,0)
ON DUPLICATE KEY UPDATE id=tb_visit_service.id;
UPDATE tb_visit_service SET cover_url='/api/uploads/care/care_meal.jpg', recommend_url='/api/uploads/care/recommend_meal.jpg', sort_order=1, recommended=1, description='营养餐送到家，可备注口味和忌口。' WHERE @sc_local_demo=1 AND community_id=1 AND id=860013 AND category='助餐' AND cover_url='';
UPDATE tb_visit_service SET cover_url='/api/uploads/care/care_clean.jpg', recommend_url='/api/uploads/care/recommend_clean.jpg', sort_order=2, recommended=1, description='清扫地面、整理居室，清洁厨房和卫生间。' WHERE @sc_local_demo=1 AND community_id=1 AND id=860014 AND category='助洁' AND cover_url='';
UPDATE tb_visit_service SET cover_url='/api/uploads/care/care_bath.jpg', recommend_url='/api/uploads/care/recommend_bath.jpg', sort_order=3, recommended=1, description='协助擦浴、更衣和保暖，全程看护。' WHERE @sc_local_demo=1 AND community_id=1 AND id=860015 AND category='助浴' AND cover_url='';
UPDATE tb_visit_service SET cover_url='/api/uploads/care/care_medical.jpg', recommend_url='/api/uploads/care/recommend_medical.jpg', sort_order=4, recommended=1, description='陪同就诊，协助挂号、取药和往返。' WHERE @sc_local_demo=1 AND community_id=1 AND id=860016 AND category='助医' AND cover_url='';
UPDATE tb_visit_service SET cover_url='/api/uploads/care/care_health.jpg', recommend_url='', sort_order=5, recommended=0, description='上门测量血压、血糖、心率、血氧和体温。' WHERE @sc_local_demo=1 AND community_id=1 AND id=860017 AND category='健康监测' AND cover_url='';
UPDATE tb_visit_service SET cover_url='/api/uploads/care/care_walk.jpg', recommend_url='', sort_order=6, recommended=0, description='陪同散步、外出办事，协助日常代办。' WHERE @sc_local_demo=1 AND community_id=1 AND id=860018 AND category='助行代办' AND cover_url='';
UPDATE tb_visit_service SET cover_url='/api/uploads/care/care_comfort.jpg', recommend_url='', sort_order=7, recommended=0, description='定期探访、电话问候与陪伴，非紧急救援。' WHERE @sc_local_demo=1 AND community_id=1 AND id=860019 AND category='助急慰藉' AND cover_url='';
COMMIT;
