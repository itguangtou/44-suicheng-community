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
        db.execute(Files.readString(Path.of("../doc/sql/22_care_schedules.sql")));
        db.execute(Files.readString(Path.of("../doc/sql/21_simulation.sql")));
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

    @Test void weeklyPackAndPrivateReminders() {
        visits.save(1,new Item(null,"助餐","送餐",800,30,2,"自理",false,true));
        var day=LocalDate.now().plusMonths(1).withDayOfMonth(1);
        var b=new Booking(1,1L,null,day.atTime(10,0),"低盐",true);
        var plan=new Pack(b,7,1,4600L);
        assertThrows(BusinessException.class,()->visits.quote(1,2,plan));
        care.consent(1,1,1,new Consent("booking_pay",2L,true,10000L));
        assertEquals(1000,visits.quote(1,2,plan).subsidy());
        assertThrows(BusinessException.class,()->visits.pack(1,2,new Pack(b,7,1,0L)));
        var last=visits.pack(1,2,plan);
        assertEquals(7,visits.list(1,2L).size());
        assertEquals(4600L,visits.detail(1,2L,last).packDue());
        visits.action(1,2,false,last,new Command("cancel",null,"",null,null));
        assertEquals(6,visits.detail(1,2L,last).remaining());
        var reminder=new com.itguangtou.pojo.CarePlan("用药","08:30",0);
        assertThrows(BusinessException.class,()->care.plan(1,1,1,reminder));
        care.consent(1,1,1,new Consent("collect",null,true));
        care.plan(1,1,1,reminder);
        assertEquals(reminder,care.plans(1,1,1).get(0));
        assertThrows(BusinessException.class,()->care.plans(1,2,1));
        care.consent(1,1,1,new Consent("collect",null,false));
        assertEquals(0,db.queryForObject("select count(*) from tb_care_plan",Integer.class));
    }
    @Test void extrasAndDelegatedCeilingAreRecheckedForEachOrderAndPack() {
        var fee=new com.itguangtou.pojo.VisitExtra("耗材",120);
        var chosen=java.util.List.of(fee);
        visits.save(1,new Item(null,"助洁","打扫",800,60,1,"自理",false,true,"ELDER","","","","","次",0,false,chosen));
        var slot=LocalDate.now().plusDays(1).atTime(9,0);
        var b=new Booking(1,1L,null,slot,"",true,420,null,null,null,chosen,null);
        assertThrows(BusinessException.class,()->care.consent(1,1,1,new Consent("booking_pay",2L,true)));
        care.consent(1,1,1,new Consent("booking_pay",2L,true,400L));
        assertThrows(BusinessException.class,()->visits.book(1,2,b));
        care.consent(1,1,1,new Consent("booking_pay",2L,true,500L));
        assertThrows(BusinessException.class,()->visits.quote(1,2,new Pack(b,7,1,null)));
        var forged=new Booking(1,1L,null,slot,"",true,300,null,null,null,
                java.util.List.of(new com.itguangtou.pojo.VisitExtra("耗材",0)),null);
        assertThrows(BusinessException.class,()->visits.book(1,2,forged));
        var v=visits.detail(1,2L,visits.book(1,2,b));
        assertEquals(920,v.price());
        assertEquals(500,v.benefit());
        assertTrue(v.events().stream().anyMatch(e->e.note().contains("耗材")));
        assertEquals(500L,care.grants(1,1,1).get(0).ceiling());
    }

    @Test void assistanceChecksPartnersAndFollowUp() {
        visits.save(1,new Item(null,"助浴","助浴",0,60,2,"自理",true,true));
        visits.worker(1,new Worker(null,"甲","女","助浴","护理员证",0));
        visits.worker(1,new Worker(null,"乙","女","助浴","护理员证",0));
        var slot=LocalDate.now().plusDays(1).atTime(9,0);
        assertThrows(BusinessException.class,()->visits.book(1,1,new Booking(1,1L,null,slot,"家属已知情",false)));
        var b=new Booking(1,1L,null,slot,"",false,0,null,null,null,null,new Bath(true,true,"女"));
        var id=visits.book(1,1,b);
        assertThrows(BusinessException.class,()->visits.action(1,9,true,id,new Command("assign",1L,null,null,null)));
        visits.action(1,9,true,id,new Command("assign",1L,null,null,null,2L));
        assertEquals("甲、乙",visits.detail(1,1L,id).staff());
        assertTrue(visits.workers(1).stream().allMatch(w->w.workload()==1));
        visits.action(1,1,false,id,new Command("complain",null,"投诉",null,null));
        var follow=new Command("follow",null,"已协调回访",null,null);
        assertThrows(BusinessException.class,()->visits.action(1,1,false,id,follow));
        visits.action(1,9,true,id,follow);
        assertTrue(visits.detail(1,1L,id).followed());
        assertThrows(BusinessException.class,()->visits.action(1,9,true,id,follow));
    }

    @Test void inboxShowsLatestCollectionOnlyForOwningShopAndDev() throws Exception {
        for(String file:new String[]{"03_personal","04_fee","05_repair","07_trade","08_operations"})
            db.execute(Files.readString(Path.of("../doc/sql/"+file+".sql")));
        var env = new org.springframework.mock.env.MockEnvironment();
        env.setActiveProfiles("dev");
        var inbox=MapperFixture.service(db,PersonalService.class,env);
        db.update("insert into tb_shop_application(id,user_id,community_id,shop,contact,phone,location,license,status) values(777,7,1,'门店','甲','00000000000','一栋','','approved')");
        for (String stage:java.util.List.of("verifying","auditing","signing"))
            db.update("insert into tb_shop_applyment_log(shop_id,stage,detail,created_at) values(777,?,?,current_timestamp)",stage,stage);
        assertEquals(1,inbox.inbox(1,7).size());
        assertEquals("门店 · signing",inbox.inbox(1,7).get(0).getTitle());
        assertTrue(inbox.inbox(2,7).isEmpty());
        assertTrue(inbox.inbox(1,8).isEmpty());
        env.setActiveProfiles("prod");
        assertTrue(inbox.inbox(1,7).isEmpty());
    }

    @Test void inboxChecksRevokedHealthAccess() throws Exception {
        for(String file:new String[]{"03_personal","04_fee","05_repair","07_trade","08_operations"})
            db.execute(Files.readString(Path.of("../doc/sql/"+file+".sql")));
        var inbox=MapperFixture.service(db,PersonalService.class);
        care.consent(1,1,1,new Consent("collect",null,true));
        care.consent(1,1,1,new Consent("health",2L,true));
        db.update("insert into tb_care_alert(profile_id,kind,note) values(1,'health','测试')");
        assertEquals(1,inbox.inbox(1,2).size());
        assertTrue(inbox.inbox(2,2).isEmpty());
        care.consent(1,1,1,new Consent("health",2L,false));
        assertTrue(inbox.inbox(1,2).isEmpty());
        care.sos(1,1,1);
        assertEquals("待物业处理",care.response(1,1,1));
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

    @Test void bathMeasurementsRequireConsentAndNeverAppearInOrderNotes() {
        visits.save(1,new Item(null,"助浴","助浴",0,60,2,"自理",true,true));
        visits.worker(1,new Worker(null,"甲","女","助浴","护理员证",0));
        String id=visits.book(1,1,new Booking(1,1L,null,LocalDate.now().plusDays(1).atTime(9,0),"",false,
                0,null,null,null,null,new Bath(true,false,"女")));
        visits.action(1,9,true,id,new Command("assign",1L,null,null,null));
        var before=new Pressure(id,"浴前",126,82);
        var after=new Pressure(id,"浴后",132,80);
        assertThrows(BusinessException.class,()->care.pressure(1,1,1,before));
        care.consent(1,1,1,new Consent("collect",null,true));
        assertEquals(id,care.baths(1,1,1).get(0).id());
        assertThrows(BusinessException.class,()->care.pressure(1,2,1,before));
        assertThrows(BusinessException.class,()->care.pressure(1,1,1,after));
        care.pressure(1,1,1,before);
        visits.action(1,9,true,id,new Command("start",null,null,null,null));
        care.pressure(1,1,1,after);
        assertThrows(BusinessException.class,()->care.readings(1,9,1,true,7));
        assertEquals(4,care.readings(1,1,1,false,7).size());
        assertEquals("浴后",care.readings(1,1,1,false,7).get(0).phase());
        assertTrue(visits.detail(1,null,id).events().stream().noneMatch(e->e.note().contains("126")));
        care.consent(1,1,1,new Consent("collect",null,false));
        care.erase(1,1,1);
        assertEquals(0,db.queryForObject("select count(*) from tb_care_bath_reading",Integer.class));
    }

    @Test void highRiskNeedsTwoPeople() {
        visits.save(1,new Item(null,"助浴","上门协助",500,60,1,"自理",false,true));
        visits.worker(1,new Worker(null,"丙","女","助浴","已备案",0));
        var b=new Booking(1,1L,null,LocalDate.now().plusDays(1).atTime(10,0),"",true,0,null,null,null,null,new Bath(true,false,"不限"));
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
        var grant=new Consent("booking_pay",2L,true,10000L);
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

    @Test void serviceRefundIsScopedPausesConfirmationAndRestoresRemainingTime() throws Exception {
        db.execute(Files.readString(Path.of("../doc/sql/03_personal.sql")));
        db.execute(Files.readString(Path.of("../doc/sql/09_marketing.sql")));
        db.update("insert into tb_shop_application(user_id,community_id,shop,contact,phone,location,license,status,pay_state) values(7,1,'服务商','甲','13800000000','一栋','','approved','simulated')");
        visits.save(1,new Item(null,"上门服务","家电清洗",3000,90,2,"自理",false,true));
        var request=new Booking(1,null,1L,LocalDate.now().plusDays(1).atTime(9,0),"",false,3000,"甲","13800000000",null);
        var id=visits.book(1,2,request);
        var refund=new Command("refund",null,"需要返工",null,null);
        db.update("update tb_visit set status='delivered',finished_at=?",LocalDateTime.now().minusHours(18));
        assertThrows(BusinessException.class,()->visits.action(1,2,false,id,refund));
        db.update("insert into tb_sim_visit(visit_id,payer_id,shop_id,amount) values(?,2,1,3000)",id);
        assertThrows(BusinessException.class,()->visits.action(1,1,false,id,refund));
        visits.action(1,2,false,id,refund);
        var ops=MapperFixture.service(db,OperationsService.class);
        assertTrue(ops.visitCases(1,9L).isEmpty());
        var key=ops.visitCases(1,1L).get(0).id();
        assertThrows(BusinessException.class,()->ops.acceptVisitRefund(1,8,1,key));
        assertThrows(BusinessException.class,()->ops.acceptVisitRefund(2,7,1,key));
        db.update("update tb_visit_dispute set deadline='2001-01-01'");
        db.update("update tb_visit set finished_at='2001-01-01'");
        visits.expire();
        visits.expire();
        assertEquals("arbitrating",visits.detail(1,2L,id).state());
        assertThrows(BusinessException.class,()->ops.acceptVisitRefund(1,7,1,key));
        ops.arbitrate(1,9,key,new OperationsService.Decision(false,"恢复服务"));
        visits.expire();
        assertEquals("delivered",visits.detail(1,2L,id).state());
        long hours=Duration.between(LocalDateTime.now(),db.queryForObject("select resume_until from tb_visit_dispute",LocalDateTime.class)).toHours();
        assertTrue(hours>=5 && hours<=6);
        visits.action(1,2,false,id,refund);
        ops.acceptVisitRefund(1,7,1,key);
        assertEquals("refunded",visits.detail(1,2L,id).state());
        assertThrows(BusinessException.class,()->ops.acceptVisitRefund(1,7,1,key));
        assertEquals(0,db.queryForObject("select count(*) from tb_sim_visit where settlement_id is not null",Integer.class));
        String second=visits.book(1,2,request);
        db.update("update tb_visit set status='serving' where id=?",second);
        db.update("insert into tb_sim_visit(visit_id,payer_id,shop_id,amount) values(?,2,1,3000)",second);
        visits.action(1,2,false,second,refund);
        db.update("update tb_visit_dispute set deadline='2001-01-01' where visit_id=?",second);
        visits.expire();
        ops.arbitrate(1,9,"V-"+second,new OperationsService.Decision(true,"核实未服务"));
        assertEquals("refunded",visits.detail(1,2L,second).state());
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
        db.execute(Files.readString(Path.of("../doc/sql/21_simulation.sql")));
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
