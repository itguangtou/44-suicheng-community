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
        db.execute("create table tb_house_member(id bigint,house_id bigint,community_id bigint,user_id bigint,auth_status int,deleted int,valid_until date,relation int)");
        db.execute("insert into tb_house_member values(1,1,1,1,2,0,null,1),(2,1,1,2,2,0,null,2)");
        care=MapperFixture.service(db, CareService.class);
        visits=MapperFixture.service(db, VisitService.class,care);
        care.register(1,new Profile(null,"1","1","甲",LocalDate.now().minusYears(65),"自理","","乙","13800000000",
            1000,500,LocalDate.now().plusYears(1),false,false));
    }

    @Test void catalogAndStaffPages() {
        visits.save(1,new Item(null,"助浴","助浴甲",1234,60,1,"自理",false,true));
        visits.save(1,new Item(null,"助浴","助浴乙",0,30,2,"自理",false,true));
        visits.save(2,new Item(null,"助浴","助浴丙",0,30,1,"自理",false,true));
        var filter = new ItemFilter(" 助浴 ","ELDER","助浴",true,false);
        var result = visits.itemPage(1,filter,2,1);
        assertEquals(2L,result.getTotal());
        assertEquals("助浴乙",result.getRecords().get(0).name());
        assertThrows(BusinessException.class,()->visits.setEnabled(2,1,false));
        visits.setEnabled(1,1,false);
        assertEquals(1L,visits.itemPage(1,filter,1,10).getTotal());
        assertEquals(1234,visits.items(1).get(0).price());
        assertThrows(BusinessException.class,()->visits.itemPage(1,filter,1,101));
        visits.worker(1,new Worker(null,"王甲","女","助浴,助洁","护理员证",0));
        visits.worker(2,new Worker(null,"王乙","女","助洁","护理员证",0));
        var staff = new WorkerFilter("王","女","助洁","护理");
        assertEquals(1L,visits.workerPage(1,staff,1,10).getTotal());
        var edit = new Worker("1","王丙","女","助浴","护理员证",99);
        assertThrows(BusinessException.class,()->visits.worker(2,edit));
        visits.worker(1,edit);
        assertEquals(0L,visits.workerPage(1,staff,1,10).getTotal());
        assertEquals(1,visits.workers(1).size());
        assertEquals("王丙",visits.workers(1).get(0).name());
        assertEquals(0,visits.workers(1).get(0).workload());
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

    @Test void paidFamilyBookingRequiresSeparateRevocableGrant() {
        visits.save(1,new Item(null,"助洁","助洁服务",8800,120,1,"自理",false,true));
        var request=new Booking(1,1L,null,LocalDate.now().plusDays(1).atTime(10,0),"",false,8800);
        var grant=new Consent("booking_pay",2L,true);
        assertThrows(BusinessException.class,()->care.consent(1,2,1,grant));
        assertThrows(BusinessException.class,()->visits.book(1,2,request));
        care.consent(1,1,1,new Consent("booking",2L,true));
        assertThrows(BusinessException.class,()->visits.book(1,2,request));
        db.update("update tb_house_member set relation=4 where user_id=2");
        assertThrows(BusinessException.class,()->care.consent(1,1,1,grant));
        db.update("update tb_house_member set relation=2 where user_id=2");
        care.consent(1,1,1,grant);
        care.consent(1,1,1,new Consent("booking_pay",2L,false));
        assertThrows(BusinessException.class,()->visits.book(1,2,request));
        care.consent(1,1,1,grant);
        db.update("update tb_house_member set valid_until='2000-01-01' where user_id=2");
        assertThrows(BusinessException.class,()->visits.book(1,2,request));
        db.update("update tb_house_member set valid_until=null where user_id=2");
        care.consent(1,1,1,new Consent("booking",2L,false));
        assertNotNull(visits.book(1,2,request));
    }

    @Test void previewRequiresBookingGrantAndValidHouse() {
        visits.save(1,new Item(null,"助洁","助洁服务",8800,120,1,"自理",false,true));
        var date=LocalDate.now().plusDays(1);
        assertEquals("profile",visits.options(1,2,1,date,null).reason());
        care.consent(1,1,1,new Consent("confirm",2L,true));
        assertEquals("permission",visits.options(1,2,1,date,null).reason());
        care.consent(1,1,1,new Consent("booking",2L,true));
        assertFalse(visits.options(1,2,1,date,1L).recipients().get(0).self());
        assertTrue(visits.options(1,2,1,date,9L).recipients().isEmpty());
        db.update("update tb_house_member set deleted=1 where user_id=1");
        assertEquals("house",visits.options(1,2,1,date,null).reason());
    }

    @Test void previewUsesServiceMonthAndCapacityWithoutWriting() {
        visits.save(1,new Item(null,"助洁","助洁服务",8800,120,1,"自理",false,true));
        var date=LocalDate.now().plusMonths(1).withDayOfMonth(1);
        var first=visits.options(1,1,1,date,null);
        assertEquals(500,first.recipients().get(0).subsidy());
        assertEquals(11,first.hours().size());
        assertTrue(visits.list(1,1L).isEmpty());
        assertThrows(BusinessException.class,()->visits.book(1,1,new Booking(1,1L,null,date.atTime(9,0),"",true,0)));
        visits.book(1,1,new Booking(1,1L,null,date.atTime(9,0),"",true,8300));
        var hours=visits.options(1,1,1,date,null).hours();
        assertFalse(hours.contains("10:00"));
        assertTrue(hours.contains("11:00"));
        visits.book(1,1,new Booking(1,1L,null,date.atTime(11,0),"",true,8300));
        assertEquals(0,visits.options(1,1,1,date,null).recipients().get(0).subsidy());
        assertEquals(500,visits.options(1,1,1,date.plusMonths(1),null).recipients().get(0).subsidy());
    }

    @Test void regularBookingAndVoucherLifecycle() throws Exception {
        db.execute(Files.readString(Path.of("../doc/sql/09_marketing.sql")));
        db.update("insert into tb_voucher(id,community_id,name,category,amount,min_spend,total,validity,per_user,description,status,creator) values(1,1,'服务券','service',1000,1000,10,30,1,'','on','物业')");
        db.update("insert into tb_voucher_batch(id,community_id,request_key,voucher_id,label,operator_name,qty,owners,per_user,note,cost,period) values('A',1,'A',1,'模拟','物业',1,1,1,'',1000,'2026-01')");
        db.update("insert into tb_user_voucher(id,user_id,voucher_id,batch_id,expires_at,state) values(1,2,1,'A',?,'usable')",LocalDate.now().plusDays(5));
        visits.save(1,new Item(null,"上门服务","家电清洗",3000,90,2,"自理",false,true));
        var date=LocalDate.now().plusDays(1);
        assertEquals("NORMAL",visits.options(1,2,1,date,null).item().serviceType());
        assertEquals("101",visits.options(1,2,1,date,null).recipients().get(0).room());
        assertTrue(visits.options(1,99,1,date,null).recipients().isEmpty());
        var b=new Booking(1,null,1L,date.atTime(9,0),"备注",false,2000,"甲","13800000000",1L);
        assertThrows(BusinessException.class,()->visits.book(1,1,b));
        String id=visits.book(1,2,b);
        assertThrows(BusinessException.class,()->visits.detail(1,1L,id));
        assertThrows(BusinessException.class,()->visits.detail(2,2L,id));
        assertEquals(1000,visits.detail(1,2L,id).discount());
        assertEquals("locked",db.queryForObject("select state from tb_user_voucher",String.class));
        visits.action(1,2,false,id,new Command("cancel",null,null,null,null));
        assertEquals("cancelled",visits.detail(1,2L,id).state());
        visits.book(1,2,b);
        db.update("update tb_visit set created_at=?",LocalDateTime.now().minusMinutes(31));
        visits.expire();
        assertEquals("usable",db.queryForObject("select state from tb_user_voucher",String.class));
        db.update("update tb_voucher set amount=3000");
        var full=new Booking(1,null,1L,date.atTime(9,0),"",false,0,"甲","13800000000",1L);
        var fullId=visits.book(1,2,full);
        assertEquals("pending",visits.detail(1,2L,fullId).state());
        assertEquals("used",db.queryForObject("select state from tb_user_voucher",String.class));
        visits.action(1,2,false,fullId,new Command("cancel",null,null,null,null));
        assertEquals("usable",db.queryForObject("select state from tb_user_voucher",String.class));
    }

    @Test void regularFreeSnapshotAndDuplicateGuard() {
        visits.save(1,new Item(null,"上门服务","安全体检",0,50,4,"自理",false,true));
        var b=new Booking(1,null,1L,LocalDate.now().plusDays(1).atTime(10,0),"",false,0,"甲","13800000000",null);
        var id=visits.book(1,2,b);
        assertThrows(BusinessException.class,()->visits.book(1,2,b));
        db.update("update tb_house set full_room='102'");
        assertEquals("101",visits.detail(1,2L,id).room());
        assertEquals("pending",visits.detail(1,2L,id).state());
    }

    @Test void orderCenterCombinesOnlyVisibleOrders() throws Exception {
        db.execute("create table tb_shop_application(id bigint primary key)");
        db.execute(Files.readString(Path.of("../doc/sql/07_trade.sql")));
        db.execute("create table tb_order_review(order_id varchar)");
        db.update("insert into tb_trade values('t',1,1,'key',100,'pickup','','','','','paid',null,'2020-01-01','2020-01-02')");
        db.update("insert into tb_shop_order(id,trade_id,shop_id,shop,amount,fee,state) values('o','t',1,'店',100,0,'delivering')");
        db.update("insert into tb_trade_line values('o',1,'苹果',100,1,'a.jpg')");
        visits.save(1,new Item(null,"助洁","助洁",500,60,1,"自理",false,true));
        visits.book(1,1,new Booking(1,1L,null,LocalDate.now().plusDays(1).atTime(10,0),"",true));
        db.execute(Files.readString(Path.of("../doc/sql/04_fee.sql")));
        db.execute("alter table tb_house_member add column auth_perms varchar default ''");
        var center=MapperFixture.service(db, OrderCenter.class);
        var rows=center.list(1,1,"all","all",1).rows();
        assertEquals(2,rows.size());
        assertEquals("elder",rows.get(0).module());
        assertEquals("苹果",rows.get(1).lines().get(0).name());
        assertEquals("preparing",rows.get(1).state());
        assertEquals(2,center.counts(1,1).get("serving"));
        assertTrue(center.list(1,2,"all","all",1).rows().isEmpty());
        assertTrue(center.list(2,1,"all","all",1).rows().isEmpty());
        db.update("update tb_visit set status='delivered',finished_at='2020-01-02'");
        assertEquals(1,center.list(1,1,"elder","inspect",1).rows().size());
        assertEquals(1,center.counts(1,1).get("confirm"));
        for(int i=2;i<=16;i++) db.update("insert into tb_shop_order(id,trade_id,shop_id,shop,amount,fee,state) values(?,'t',?,'店',100,0,'completed')","o"+i,i);
        assertTrue(center.list(1,1,"all","all",1).more());
        assertEquals(2,center.list(1,1,"all","all",2).rows().size());
        assertEquals(15,center.counts(1,1).get("review"));
    }
}
