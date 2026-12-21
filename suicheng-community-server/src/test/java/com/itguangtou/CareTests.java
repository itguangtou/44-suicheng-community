package com.itguangtou;

import com.itguangtou.exception.BusinessException;
import com.itguangtou.service.*;
import com.itguangtou.service.CareService.*;
import com.itguangtou.service.VisitService.*;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.nio.file.*;
import java.time.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class CareTests {
    JdbcTemplate db;
    CareService care;
    VisitService visits;
    @BeforeEach void prepare() throws Exception {
        db=new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:care;MODE=MySQL;DB_CLOSE_DELAY=-1"));
        db.execute("drop all objects");
        db.execute(Files.readString(Path.of("../doc/sql/10_care.sql")));
        db.execute("create table tb_user(id bigint,phone varchar,status int,deleted int)");
        db.execute("insert into tb_user values(2,'13800000000',1,0)");
        db.execute("create table tb_house(id bigint,community_id bigint,full_room varchar,deleted int)");
        db.execute("insert into tb_house values(1,1,'101',0)");
        db.execute("create table tb_house_member(id bigint,house_id bigint,community_id bigint,user_id bigint,auth_status int,deleted int,valid_until date)");
        db.execute("insert into tb_house_member values(1,1,1,1,2,0,null),(2,1,1,2,2,0,null)");
        care=new CareService(db);
        visits=new VisitService(db,care);
        care.register(1,new Profile(null,"1","1","甲",LocalDate.now().minusYears(65),"自理","","乙","13800000000",
            1000,500,LocalDate.now().plusYears(1),false,false));
    }

    @Test void highRiskNeedsTwoPeople() {
        visits.save(1,new Item(null,"助浴","上门协助",500,60,1,"自理",false,true));
        visits.worker(1,new Worker(null,"丙","女","助浴","已备案",0));
        var b=new Booking(1,1L,null,LocalDate.now().plusDays(1).atTime(10,0),"",true);
        assertThrows(BusinessException.class,()->visits.book(1,2,b));
        var id=visits.book(1,1,b);
        assertThrows(BusinessException.class,()->visits.book(1,1,b));
        for (var action:new String[]{"assign","start","finish"}) visits.action(1,5,true,id,new Command(action,1L,null,null,null));
        var confirm=new Command("confirm",null,null,null,null);
        visits.action(1,1,false,id,confirm);
        db.update("update tb_visit set finished_at='2001-01-01 10:00:00'");
        visits.expire();
        assertEquals("delivered",visits.list(1,1L).get(0).state());
        assertThrows(BusinessException.class,()->visits.action(1,1,false,id,confirm));
        care.consent(1,1,1,new Consent("contact",2L,true));
        visits.action(1,2,false,id,confirm);
        assertEquals("completed",visits.list(1,1L).get(0).state());
    }

    @Test void accessFollowsMembershipAndPhone() {
        care.consent(1,1,1,new Consent("collect",null,true));
        for (String scope:new String[]{"contact","confirm","health"}) care.consent(1,1,1,new Consent(scope,2L,true));
        assertEquals(3,care.grants(1,1,1).size());
        assertEquals(1,care.profiles(1,2L).size());
        db.update("update tb_house_member set deleted=1 where user_id=2");
        assertThrows(BusinessException.class,()->care.readings(1,2,1,false,7));
        db.update("update tb_user set phone=null");
        assertTrue(care.profiles(1,2L).isEmpty());
        care.record(1,1,1,new Reading("心率",BigDecimal.ONE,false,null));
        assertThrows(BusinessException.class,()->care.erase(1,1,1));
        care.consent(1,1,1,new Consent("collect",null,false));
        care.erase(1,1,1);
        assertTrue(care.readings(1,1,1,false,7).isEmpty());
    }

    @Test void revoke() {
        var reading=new Reading("心率",BigDecimal.valueOf(3),false,null);
        assertThrows(BusinessException.class,()->care.record(1,1,1,reading));
        care.consent(1,1,1,new Consent("collect",null,true));
        care.limit(1,new Limit("心率",BigDecimal.ZERO,BigDecimal.ONE));
        care.record(1,1,1,reading);
        assertTrue(care.alerts(1).isEmpty());
        care.consent(1,1,1,new Consent("property",null,true));
        care.consent(1,1,1,new Consent("health",2L,true));
        assertEquals(1,care.alerts(1).size());
        care.handle(1,9,1,"已联系");
        assertTrue(care.readings(1,2,1,false,7).get(0).flagged());
        care.consent(1,1,1,new Consent("collect",null,false));
        assertThrows(BusinessException.class,()->care.readings(1,2,1,false,7));
        assertThrows(BusinessException.class,()->care.readings(1,9,1,true,7));
        assertTrue(care.alerts(1).isEmpty());
    }
}
