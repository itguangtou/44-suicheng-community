package com.itguangtou;

import com.itguangtou.exception.BusinessException;
import com.itguangtou.service.SimulationService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@ActiveProfiles("dev")
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:simulation;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.sql.init.mode=never", "community.deadlines.enabled=false"
})
class SimulationTransactionTests {
    @Autowired private JdbcTemplate db;
    @Autowired private SimulationService simulation;

    @Test void failedSecondPaymentRollsBackTheWholePack() throws Exception {
        for(String name:List.of("03_personal","10_care","21_simulation","22_care_schedules"))
            db.execute(Files.readString(Path.of("../doc/sql/"+name+".sql")));
        db.execute("create table tb_user(id bigint,phone varchar,status int,deleted int)");
        db.execute("create table tb_house_member(house_id bigint,user_id bigint,community_id bigint,relation int,auth_status int,deleted int,valid_until date)");
        db.update("insert into tb_house_member values(1,2,1,2,2,0,null)");
        db.update("insert into tb_shop_application(user_id,community_id,shop,contact,phone,location,license,status,pay_state) values(7,1,'服务商','甲','13800000000','一栋','','approved','simulated')");
        db.update("insert into tb_visit_service(community_id,category,name,price,duration_minutes,capacity,levels,risky,enabled) values(1,'助餐','早餐',800,30,1,'自理',0,1)");
        db.update("insert into tb_care_profile(community_id,user_id,house_id,name,birth,ability,emergency_name,emergency_phone) values(1,1,1,'甲','1950-01-01','自理','乙','13800000000')");
        db.update("insert into tb_care_grant values(1,2,'booking_pay',1)");
        db.update("insert into tb_care_pay_limit values(1,2,1500)");
        for(int i=1;i<=2;i++) {
            db.update("insert into tb_visit(id,community_id,profile_id,house_id,booked_by,service_id,category,name,scheduled_at,duration_minutes,price,benefit,risky,remark,status) values(?,1,1,1,2,1,'助餐','早餐',current_timestamp,30,800,0,0,'','unpaid')","t"+i);
            db.update("insert into tb_visit_pack values(?,'pack',?,2)","t"+i,i);
        }
        simulation.bind(1,9,1,1);
        var pay=new SimulationService.Payment("t1",1600,1L);
        assertThrows(BusinessException.class,()->simulation.pack(1,2,pay));
        db.update("update tb_care_pay_limit set amount=1600");
        db.update("update tb_care_grant set enabled=0");
        assertThrows(BusinessException.class,()->simulation.pack(1,2,pay));
        db.update("update tb_care_grant set enabled=1");
        db.update("update tb_visit set created_at='2020-01-01' where id='t2'");
        assertThrows(BusinessException.class,()->simulation.pack(1,2,pay));
        assertEquals(0,db.queryForObject("select count(*) from tb_sim_visit",Integer.class));
        assertEquals(0,db.queryForObject("select count(*) from tb_visit_event",Integer.class));
        assertEquals(2,db.queryForObject("select count(*) from tb_visit where status='unpaid'",Integer.class));
        db.update("update tb_visit set created_at=current_timestamp where id='t2'");
        simulation.pack(1,2,pay);
        assertEquals(1600,db.queryForObject("select sum(amount) from tb_sim_visit",Integer.class));
        assertEquals(2,db.queryForObject("select count(*) from tb_visit where status='pending'",Integer.class));
    }
}
