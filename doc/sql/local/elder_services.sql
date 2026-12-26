-- 历史版本，仅用于还原旧的七项养老目录。当前开发库请使用 services_19.sql。
-- 必须显式设置 @sc_legacy_elder_only=1，否则停止执行。
SET @legacy_guard=IF(@sc_legacy_elder_only=1,'SELECT 1','LEGACY_ELDER_ONLY_DISABLED');
PREPARE legacy_guard FROM @legacy_guard;
EXECUTE legacy_guard;
DEALLOCATE PREPARE legacy_guard;
-- 仅升级已导入旧版 demo.sql 的本地开发库。先 SET @sc_local_demo=1。
-- 不改预约快照、账号、档案、授权或其他小区。可重复执行。
START TRANSACTION;
DELETE FROM tb_visit_service
WHERE @sc_legacy_elder_only=1 AND DATABASE()='suicheng_community' AND @sc_local_demo=1
  AND community_id=1 AND category='上门服务' AND (id,name) IN (
    (860001,'家电上门清洗保养'),
    (860002,'空置房巡检托管'),
    (860003,'入户水电安全体检'),
    (860004,'居家日常保洁'),
    (860005,'长者上门探访关怀'),
    (860006,'小件搬运协助'),
    (860007,'绿植浇水与宠物代喂'),
    (860008,'局部墙面与灯具维护'),
    (860009,'快递代取与跑腿'),
    (860010,'挂机空调高温蒸汽洗'),
    (860011,'精细保洁（3小时）'),
    (860012,'下水管道疏通')
  );
UPDATE tb_visit_service
SET name=CASE id
  WHEN 860013 THEN '助餐服务'
  WHEN 860014 THEN '助洁服务'
  WHEN 860015 THEN '助浴服务'
  WHEN 860016 THEN '助医服务'
  WHEN 860017 THEN '健康监测'
  WHEN 860018 THEN '助行与代办'
  WHEN 860019 THEN '助急与精神慰藉'
  ELSE name END
WHERE @sc_legacy_elder_only=1 AND DATABASE()='suicheng_community' AND @sc_local_demo=1 AND community_id=1
  AND (id,category,name) IN (
    (860013,'助餐','营养午餐 / 晚餐（送餐上门）'),
    (860014,'助洁','居家打扫 2 小时（地面 / 厨卫）'),
    (860015,'助浴','上门擦浴（床上擦浴 + 更衣）'),
    (860016,'助医','陪同就诊（4 小时内）'),
    (860017,'健康监测','上门测量五项体征'),
    (860018,'助行代办','陪同散步 / 办事（1 小时）'),
    (860019,'助急慰藉','每周定期探访 / 电话问候')
  );
COMMIT;
