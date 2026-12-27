INSERT INTO tb_user(id,openid,nickname,real_name,phone,address,agreed_terms,role,verified,current_house_id)
VALUES(900001,'demo-owner','演示业主','演示业主','13800000001','荷香东苑 3栋2单元501室',1,1,1,3001);
INSERT INTO tb_house_member(id,community_id,house_id,user_id,name,phone,relation,is_main,auth_status)
VALUES(909001,1,3001,900001,'演示业主','13800000001',1,1,2);
SET @sc_local_demo=1;
