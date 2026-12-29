package com.itguangtou.service;

import com.itguangtou.MapperFixture;

import com.itguangtou.exception.BusinessException;
import com.itguangtou.service.TradeService.*;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class TradeTests {
    private JdbcTemplate db;
    @org.junit.jupiter.api.io.TempDir Path temp;
    private com.itguangtou.config.FileProperties fileProperties() {
        var files = new com.itguangtou.config.FileProperties();
        files.setUploadDir(temp.resolve("uploads").toString());
        return files;
    }
    private org.springframework.mock.web.MockMultipartFile photo(int size) throws Exception {
        var out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(size,size,1),"png",out);
        return new org.springframework.mock.web.MockMultipartFile("file","test.png","image/png",out.toByteArray());
    }
    private final Instant start = Instant.parse("2026-01-01T00:00:00Z");
    private TradeService at(long seconds) {
        return MapperFixture.service(db, TradeService.class, Clock.fixed(start.plusSeconds(seconds),ZoneOffset.UTC));
    }
    private Checkout cart() {
        return new Checkout("request-1",List.of(new Pick(1,1),new Pick(2,2)),"delivery","甲","13800000000","一栋","",350,null);
    }
    @Test void productReviewUsesSubmissionTimeAndKeepsPublicOrder() {
        var catalog = MapperFixture.service(db, CatalogService.class);
        db.update("update tb_product set status='pending', submitted_at='2026-01-01 10:00:00'");
        assertEquals("1",catalog.products(1,null,false).get(0).id());
        db.update("update tb_product set submitted_at='2026-01-01 11:00:00' where id=1");
        assertEquals("2",catalog.products(1,null,false).get(0).id());
        catalog.review(1,9,2,true,"");
        assertEquals("1",catalog.products(1,null,false).get(0).id());
        assertEquals("2",catalog.products(1,null,true).get(0).id());
        assertEquals(2,MapperFixture.service(db, SettlementCenter.class).performance(1).size());
    }

    @BeforeEach void init() throws Exception {
        db=new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:trade;MODE=MySQL;DB_CLOSE_DELAY=-1"));
        db.execute("drop all objects");
        db.execute(Files.readString(Path.of("../doc/sql/22_care_schedules.sql")));
        db.execute("create table tb_user(id bigint primary key,deleted int default 0)");
        db.execute("insert into tb_user(id) values(1),(2),(3)");
        for (String sql: List.of("03_personal","06_catalog","07_trade","08_operations","09_marketing","20_shop_profile","10_care","21_simulation","23_promotions","04_fee","24_shop_delivery"))
            db.execute(Files.readString(Path.of("../doc/sql/"+sql+".sql")));
        var merchants=MapperFixture.service(db, PersonalService.class);
        var catalog=MapperFixture.service(db, CatalogService.class);
        for (int i=1;i<=2;i++) {
            merchants.submit(1,i,new PersonalService.Application(null,"商店"+i,"甲","13800000000","一栋",
                "/api/uploads/20261211/"+"a".repeat(32)+".png",true,null,null));
            merchants.review(1,9,i,true,"");
            db.update("update tb_shop_application set pay_state='active' where id=?", i);
            catalog.save(1,i,i,new CatalogService.Product(null,null,null,"商品","日用百货","",100,"盒","盒",2,0,i==1 ? "/assets/images/goods_ribs.jpg" : "/api/uploads/goods/goods_ribs.jpg",null,null));
            assertEquals(i-1,catalog.products(1,null,true).size());
            catalog.review(1,9,i,true,"");
            assertEquals("/api/uploads/goods/goods_ribs.jpg", catalog.products(1,(long)i,true).get(0).cover());
        }
        at(0).configure(1,new Rule("1",50));
    }

    @Test void deliveryRulesRespectCommunityAndQuotedAmount() {
        var t=at(0);
        assertThrows(BusinessException.class,()->t.configure(2,new Rule("1",100)));
        assertThrows(BusinessException.class,()->t.configure(1,new Rule("1",-1)));
        t.configure(1,new Rule("2",70));
        assertThrows(BusinessException.class,()->t.create(1,3,cart()));
        t.configure(1,new Rule("",0));
        assertNull(t.rule(1));
        assertThrows(BusinessException.class,()->t.create(1,3,cart()));
        assertTrue(t.list(3,null).isEmpty());
    }

    @Test void mixedShopDeliveryAndConfig() {
        var t = at(0);
        // 至少开启配送或自提之一
        assertThrows(BusinessException.class, () -> t.saveShopDelivery(1, 1, new ShopDeliveryUpdate(false, false, 0, "30分钟达")));
        // 店铺1：支持配送+自提，运费300分，30分钟达；店铺2：仅自提
        var s1 = t.saveShopDelivery(1, 1, new ShopDeliveryUpdate(true, true, 300, "30分钟达"));
        var s2 = t.saveShopDelivery(1, 2, new ShopDeliveryUpdate(false, true, 500, "2小时达"));
        assertEquals(300, s1.fee());
        assertFalse(s2.deliveryEnabled());
        assertEquals(0, s2.fee());
        assertEquals(2, t.listShopDeliveries(1).size());

        // 店铺2不支持配送，若强传 delivery 必须拦截
        assertThrows(BusinessException.class, () -> t.create(1, 3, new Checkout(
                "bad-mix-1", cart().items(), "mixed", "甲", "13800000000", "一栋", "", 600, null, null,
                Map.of("1", "delivery", "2", "delivery"))));

        // 混合下单：店铺1配送(100+300=400)，店铺2自提(200+0=200)，合计600
        String tradeId = t.create(1, 3, new Checkout(
                "good-mix-1", cart().items(), "mixed", "甲", "13800000000", "一栋501", "放门口", 600, null, null,
                Map.of("1", "delivery", "2", "pickup")));
        assertEquals("mixed", db.queryForObject("select delivery from tb_trade where id=?", String.class, tradeId));
        var orders = t.list(3, null);
        assertEquals(2, orders.size());
        var o1 = orders.stream().filter(o -> "1".equals(o.shopId())).findFirst().orElseThrow();
        var o2 = orders.stream().filter(o -> "2".equals(o.shopId())).findFirst().orElseThrow();
        assertEquals("delivery", o1.delivery());
        assertEquals(300, o1.fee());
        assertEquals(400, o1.amount());
        assertEquals("pickup", o2.delivery());
        assertEquals(0, o2.fee());
        assertEquals(200, o2.amount());
        assertEquals("一栋", o2.shopLocation());

        // 两店都支持配送时各自收各自运费：店铺1(300) + 店铺2(200) + 商品(300) = 800
        t.saveShopDelivery(1, 2, new ShopDeliveryUpdate(true, true, 200, "2小时达"));
        String bothDelivery = t.create(1, 3, new Checkout(
                "both-del-1", List.of(new Pick(1, 1)), "delivery", "甲", "13800000000", "一栋501", "", 400, null, null,
                Map.of("1", "delivery")));
        assertEquals("delivery", db.queryForObject("select delivery from tb_trade where id=?", String.class, bothDelivery));
    }

    private void issueCoupon() {
        db.update("insert into tb_voucher(community_id,name,category,amount,min_spend,total,validity,per_user,description,status,creator) values(1,'券','mall',41,200,1,2,1,'','on','甲')");
        db.update("insert into tb_voucher_batch(id,community_id,request_key,voucher_id,label,operator_name,qty,owners,per_user,cost,period) values('a',1,'a',1,'甲','甲',1,1,1,41,'2026-01')");
        db.update("insert into tb_user_voucher(user_id,voucher_id,batch_id,expires_at,state) values(3,1,'a',?,'usable')",LocalDateTime.now().plusYears(2));
    }

    @Test void returnOneCouponOnlyWhenAllShopsHaveRefunded() {
        issueCoupon();
        var trade=at(0);
        var sim=MapperFixture.service(db,SimulationService.class,trade);
        String id=trade.create(1,3,new Checkout("voucher-full-refund",cart().items(),"delivery","甲","13800000000","一栋","",309,1L));
        db.update("update tb_trade set expires_at=?",LocalDateTime.now().plusMinutes(5));
        sim.mall(1,3,new SimulationService.Payment(id,309));
        for (int user=1;user<=2;user++) {
            String order=trade.list(user,(long)user).get(0).id();
            for(String step:List.of("accept","start","deliver")) trade.act(order,user,(long)user,step,"");
            trade.act(order,3,null,"refund","商品退货");
            trade.act(order,user,(long)user,"agree","");
            assertEquals(user==1?"used":"usable",db.queryForObject("select state from tb_user_voucher",String.class));
        }
        assertEquals(309,sim.mine(1,3).stream().filter(r->"已退款".equals(r.state())).mapToLong(r->r.amount()).sum());
        assertTrue(sim.credits(1).stream().noneMatch(r->"已到账".equals(r.state())));
    }

    @Test void couponReservation() {
        issueCoupon();
        var first=new Checkout("voucher-1",cart().items(),"delivery","甲","13800000000","一栋","",309,1L);
        var second=new Checkout("voucher-2",cart().items(),"delivery","甲","13800000000","一栋","",309,1L);
        var service=at(0);
        service.create(1,3,first);
        assertEquals(309,service.list(3,null).stream().mapToLong(TradeService.Order::amount).sum());
        assertThrows(BusinessException.class,()->service.create(1,3,second));
        at(1800).expire();
        String id=at(1801).create(1,3,second);
        at(1802).paid(id,309,"test");
        assertEquals("used",db.queryForObject("select state from tb_user_voucher",String.class));
    }

    @Test void expiresOnce() {
        var s=at(0);
        assertEquals(s.create(1,3,cart()),s.create(1,3,cart()));
        assertThrows(BusinessException.class,()->s.create(1,1,cart()));
        at(1799).expire();
        assertEquals("unpaid",s.list(3,null).get(0).state());
        at(1800).expire();
        at(1801).expire();
        assertEquals("closed",s.list(3,null).get(0).state());
        assertEquals(4,db.queryForObject("select sum(stock) from tb_product",Integer.class));
    }

    @Test void collectionErrorsIdentifyTheFieldWithoutEchoingItsValue() {
        var today = LocalDate.ofInstant(start,ZoneOffset.UTC);
        for (var sample : Map.of("front","missing-photo","license","old-file","bank","x".repeat(41),
                "branch","x".repeat(61),"admin","admin123","owner","user123","same","unknown",
                "business","x".repeat(81),"address","x".repeat(101),"account","0123456789").entrySet()) {
            var form = new ApplymentForm(0,"individual",Map.of(sample.getKey(),sample.getValue()),false);
            var err = assertThrows(ApplymentForm.FieldError.class,()->form.checked(false,false,today));
            assertEquals(sample.getKey(),err.field());
            assertFalse(err.getMessage().contains(sample.getValue()));
        }
        var incomplete = new ApplymentForm(0,"company",Map.of(),true);
        var err = assertThrows(ApplymentForm.FieldError.class,()->incomplete.checked(true,false,today));
        assertEquals("business",err.field());
        assertEquals("请填写主体全称",err.getMessage());
    }

    @Test void collectionIsSeparateFromApprovalAndNeverEnablesRealPayments() throws Exception {
        db.update("update tb_shop_application set pay_state='unopened',user_id=1 where id=2");
        var env = new org.springframework.mock.env.MockEnvironment();
        env.setActiveProfiles("dev");
        var mock = Optional.of(new MockApplymentProvider());
        var pay = MapperFixture.service(db,ShopCollectionService.class,env,new ShopApplymentImages(fileProperties()),new ApplymentStorage(fileProperties()),mock,Clock.fixed(start,ZoneOffset.UTC));
        var later = MapperFixture.service(db,ShopCollectionService.class,env,new ShopApplymentImages(fileProperties()),new ApplymentStorage(fileProperties()),mock,Clock.fixed(start.plusSeconds(15),ZoneOffset.UTC));
        var catalog = MapperFixture.service(db,CatalogService.class,env);
        var t = MapperFixture.service(db,TradeService.class,env,Clock.fixed(start,ZoneOffset.UTC));
        assertEquals(1,catalog.products(1,null,true).size());
        assertEquals(1,catalog.products(1,2L,false).size());
        assertThrows(BusinessException.class,()->t.create(1,3,cart()));
        var data = new HashMap<String,String>();
        var company = new ApplymentForm(0,"company",data,true);
        assertThrows(BusinessException.class,()->pay.save(2,2,company,true));
        assertThrows(BusinessException.class,()->pay.save(2,1,company,true));
        assertThrows(BusinessException.class,()->pay.detail(2,2));
        data.put("account","invalid");
        assertThrows(BusinessException.class,()->pay.save(2,1,company,false));
        data.put("account","6222000012340007");
        pay.save(2,1,company,false);
        assertEquals("draft",pay.mine(2,1).state());
        assertEquals(data,pay.mine(2,1).fields());
        String payload = db.queryForObject("select payload from tb_shop_applyment_material where shop_id=2",String.class);
        assertTrue(payload.startsWith("v1:"));
        assertFalse(payload.contains(data.get("account")));
        assertThrows(BusinessException.class,()->new ApplymentStorage(fileProperties()).open(1,payload));
        assertTrue(pay.detail(2,1).fields().isEmpty());
        assertEquals("0007",pay.detail(2,1).accountTail());
        var image = photo(400);
        var original = pay.mine(2,1).license();
        assertThrows(BusinessException.class,()->pay.upload(2,2,"front",image));
        assertThrows(BusinessException.class,()->pay.upload(2,1,"other",image));
        assertThrows(BusinessException.class,()->pay.upload(2,1,"front",
                new org.springframework.mock.web.MockMultipartFile("file","fake.png","image/png",new byte[]{1,2})));
        String license = pay.upload(2,1,"license",image);
        assertTrue(Files.exists(pay.photo(2,1,"license",license)));
        assertThrows(BusinessException.class,()->pay.photo(1,1,"license",license));
        assertThrows(BusinessException.class,()->pay.photo(2,2,"license",license));
        assertThrows(BusinessException.class,()->pay.photo(2,1,"front",license));
        data.put("license",license);
        data.putAll(Map.of("business","样本公司","credit","T12345678901234567","address","一栋","expiry","长期",
                "owner","张三","document","11010519491231002X","valid","长期","front",pay.upload(2,1,"front",photo(80)),"back",pay.upload(2,1,"back",image)));
        data.putAll(Map.of("bank","银行","branch","支行","same","yes","mobile","13900000001","email","shop@merchant.cn"));
        data.put("validFrom","2016-01-01");
        data.put("licenseFrom","2020-02-29");
        assertThrows(BusinessException.class,()->pay.save(2,1,company,true));
        assertThrows(BusinessException.class,()->pay.save(2,1,new ApplymentForm(1,"company",data,false),true));
        assertThrows(BusinessException.class,()->new ApplymentForm(1,"company",data,true).checked(true,true,LocalDate.now()));
        data.put("permit",pay.upload(2,1,"permit",image));
        LocalDate today = LocalDate.ofInstant(start,ZoneOffset.UTC);
        data.remove("licenseFrom");
        assertEquals("长期",company.checked(false,true,today).get("expiry"));
        assertThrows(BusinessException.class,()->company.checked(true,true,today));
        for (String invalidStart : List.of("2026-01-02","2025-02-29","长期")) {
            data.put("licenseFrom",invalidStart);
            assertThrows(BusinessException.class,()->company.checked(true,true,today));
        }
        data.put("licenseFrom","2020-02-29");
        for (String invalidEnd : List.of("2019-01-01","2020-02-29","2025-12-31")) {
            data.put("expiry",invalidEnd);
            assertThrows(BusinessException.class,()->company.checked(true,true,today));
        }
        data.put("expiry","2026-01-01");
        assertEquals(data,company.checked(true,true,today));
        data.put("expiry","长期");
        data.remove("validFrom");
        assertDoesNotThrow(()->company.checked(false,true,today));
        assertThrows(BusinessException.class,()->company.checked(true,true,today));
        for (String invalidStart : List.of("2026-01-02","2025-02-29","长期")) {
            data.put("validFrom",invalidStart);
            assertThrows(BusinessException.class,()->company.checked(true,true,today));
        }
        data.put("validFrom","2016-01-01");
        for (String invalidEnd : List.of("2015-12-31","2016-01-01","2025-12-31")) {
            data.put("valid",invalidEnd);
            assertThrows(BusinessException.class,()->company.checked(true,true,today));
        }
        data.put("valid","2026-01-01");
        assertEquals(data,company.checked(true,true,today));
        data.put("valid","长期");
        pay.save(2,1,new ApplymentForm(1,"company",data,true),true);
        var first = pay.mine(2,1);
        assertEquals("verifying",first.state());
        assertEquals(original,first.license());
        assertEquals(license,first.fields().get("license"));
        assertThrows(BusinessException.class,()->pay.upload(2,1,"license",image));
        assertThrows(BusinessException.class,()->pay.sign(2,1,2));
        assertThrows(BusinessException.class,()->pay.revise(2,2,2));
        assertThrows(BusinessException.class,()->pay.revise(2,1,1));
        pay.revise(2,1,2);
        var editable = pay.mine(2,1);
        assertEquals("draft",editable.state());
        assertNull(editable.applyNo());
        assertEquals(data,editable.fields());
        data.put("valid","2036-01-01");
        data.put("expiry","2030-02-28");
        assertThrows(BusinessException.class,()->pay.verify(2,1,2));
        data.put("email","edited@merchant.cn");
        pay.save(2,1,new ApplymentForm(3,"company",data,true),true);
        assertEquals(data,pay.mine(2,1).fields());
        assertNotEquals(first.applyNo(),pay.mine(2,1).applyNo());
        assertThrows(BusinessException.class,()->pay.verify(2,1,2));
        pay.verify(2,1,4);
        assertThrows(BusinessException.class,()->pay.revise(2,1,5));
        assertEquals("auditing",pay.mine(2,1).state());
        var rejected = later.mine(2,1);
        assertEquals("rejected",rejected.state());
        assertTrue(rejected.reason().contains("人像面"));
        data.put("front",pay.upload(2,1,"front",image));
        pay.save(2,1,new ApplymentForm(6,"company",data,true),true);
        assertNotEquals(first.applyNo(),pay.mine(2,1).applyNo());
        assertThrows(BusinessException.class,()->pay.verify(2,1,2));
        pay.verify(2,1,7);
        later.refreshDue(2);
        later.refreshDue(2);
        assertEquals("signing",pay.mine(2,1).state());
        assertEquals(1,catalog.products(1,null,true).size());
        assertThrows(BusinessException.class,()->pay.sign(2,2,9));
        pay.sign(2,1,9);
        assertThrows(BusinessException.class,()->pay.sign(2,1,9));
        assertEquals(9,pay.mine(2,1).history().size());
        assertEquals("TEST-2",pay.mine(2,1).merchantNo());
        assertEquals("simulated",pay.mine(2,1).state());
        assertEquals("active",pay.mine(1,1).state());
        assertEquals(2,catalog.products(1,null,true).size());
        var id=t.create(1,3,new Checkout("request-2",cart().items(),"delivery","甲","13800000000","一栋","",350,null));
        assertThrows(BusinessException.class,()->t.paid(id,350,"real"));
        t.paid(id,350,"SIM-M-"+id);
        env.setActiveProfiles("dev","prod");
        assertEquals(1,catalog.products(1,null,true).size());
        assertThrows(BusinessException.class,()->pay.save(2,1,company,true));
        assertTrue(pay.mine(2,1).fields().isEmpty());
        assertEquals("unopened",pay.mine(2,1).state());
    }

    @Test void legacySigningAndMultiStoreDraftStaySeparate() {
        var env = new org.springframework.mock.env.MockEnvironment();
        env.setActiveProfiles("dev");
        var pay = MapperFixture.service(db,ShopCollectionService.class,env,new ShopApplymentImages(fileProperties()),new ApplymentStorage(fileProperties()),Optional.of(new MockApplymentProvider()),Clock.systemUTC());
        db.update("update tb_shop_application set pay_state='signing', user_id=1 where id=1");
        db.update("update tb_shop_application set pay_state='pending', user_id=1 where id=2");
        assertEquals("draft",pay.mine(2,1).state());
        pay.save(2,1,new ApplymentForm(0,"individual",Map.of("owner","甲"),false),false);
        pay.sign(1,1,0);
        assertEquals("simulated",pay.mine(1,1).state());
        assertTrue(pay.mine(1,1).fields().isEmpty());
        assertEquals("甲",pay.mine(2,1).fields().get("owner"));
        assertEquals("draft",pay.mine(2,1).state());
    }

    @Test void twoShopsOfSameUserAreIsolated() {
        db.update("update tb_shop_application set user_id=1 where id=2");
        var center=MapperFixture.service(db,SettlementCenter.class);
        assertEquals(2,center.branches(1,1).size());
        assertThrows(BusinessException.class,()->center.resolve(null,1,1));
        assertThrows(BusinessException.class,()->center.resolve(2L,2,1));
        assertEquals(2,center.resolve(2L,1,1).shopId());
        var catalog=MapperFixture.service(db,CatalogService.class);
        assertEquals(1,catalog.products(1,2L,false).size());
        assertThrows(BusinessException.class,()->catalog.change(1,1,1,2,"off"));
        var trade=at(0);
        trade.paid(trade.create(1,3,cart()),350,"test");
        assertEquals(1,trade.list(1,2L).size());
        String order=trade.list(1,2L).get(0).id();
        assertThrows(BusinessException.class,()->trade.act(order,1,1L,"accept",""));
        for (String action:List.of("accept","start","deliver")) trade.act(order,1,2L,action,"");
        trade.act(order,3,null,"confirm","");
        var ops=MapperFixture.service(db,OperationsService.class);
        ops.review(3,new OperationsService.Review(order,5,"很好",true,"准时",null,null,null,null));
        assertTrue(ops.reviews(1,1L).isEmpty());
        assertThrows(BusinessException.class,()->ops.reply(1,1L,order,"谢谢"));
        ops.reply(1,2L,order,"谢谢");
        assertEquals(1,center.stores(1,2L).size());
        assertTrue(center.load(1,1L,false).batches().isEmpty());
        assertEquals(1,center.load(1,2L,false).batches().size());
    }

    @Test void splitConfirmAndDispute() {
        var s=at(0);
        String trade=s.create(1,3,cart());
        assertThrows(BusinessException.class,()->s.paid(trade,349,"test"));
        s.paid(trade,350,"test");
        s.paid(trade,350,"test");
        assertEquals(350,s.list(3,null).stream().mapToLong(TradeService.Order::amount).sum());
        for (int i=1;i<=2;i++) {
            var shop=s.list(i,(long)i);
            assertEquals(1,shop.size());
            String order=shop.get(0).id();
            assertThrows(BusinessException.class,()->s.act(order,3,1L,"accept",""));
            for (String action:List.of("accept","start","deliver")) s.act(order,i,(long)i,action,"");
        }
        at(1).act(s.list(2,2L).get(0).id(),3,null,"refund","商品有误");
        at(86399).expire();
        assertEquals("delivered",s.list(1,1L).get(0).state());
        at(86400).expire();
        assertEquals("completed",s.list(1,1L).get(0).state());
        assertEquals("refunding",s.list(2,2L).get(0).state());
        at(86401).expire();
        assertEquals("arbitrating",s.list(2,2L).get(0).state());
        var ops=MapperFixture.service(db, OperationsService.class);
        var entry=ops.ledger(1,2L).get(0);
        ops.arbitrate(1,9,entry.id(),new OperationsService.Decision(false,"已核实"));
        assertEquals("delivered",s.list(2,2L).get(0).state());
        String id=s.list(1,1L).get(0).id();
        var review=new OperationsService.Review(id,4,"好",true,"准时",null,null,null,null);
        ops.review(3,review);
        assertThrows(BusinessException.class,()->ops.review(3,review));
        ops.reply(1,1L,id,"谢谢");
        assertEquals("谢谢",ops.reviews(1,1L).get(0).reply());
        assertEquals("谢谢",ops.storefront(1,1).get(0).reply());
        assertTrue(ops.storefront(2,1).isEmpty());
        ops.contract(1,9,new OperationsService.Contract(1,500,1,false));
        db.update("update tb_shop_order set completed_at=? where id=?",LocalDateTime.now().minusDays(8),id);
        var center=MapperFixture.service(db,SettlementCenter.class);
        assertThrows(BusinessException.class,()->center.community(1L,2,1));
        assertEquals(1L,center.community(1L,1,2));
        var personal=MapperFixture.service(db,PersonalService.class);
        personal.profile(1,1,1,new PersonalService.Profile("水果","建设银行","1234"));
        assertEquals("1234",center.stores(1,1L).get(0).getTail());
        var preview=center.load(1,1L,false).batches().get(0);
        assertEquals(5L,preview.commission());
        assertTrue(preview.lines().get(0).due());
        assertTrue(center.load(1,2L,false).batches().isEmpty());
        var counters=new HashMap<String,Object>();
        center.addSummary(counters,1);
        assertEquals(145L,counters.get("settleNet"));
        db.update("update tb_order_review set stars=2,created_at=? where order_id=?",LocalDateTime.now().minusHours(25),id);
        assertThrows(BusinessException.class,()->ops.generate(1,1));
        ops.reply(1,null,id,"已处理");
        ops.generate(1,1);
        assertEquals("pending",center.load(1,1L,false).batches().get(0).state());
        assertThrows(BusinessException.class,()->ops.generate(1,1));
        var bill=ops.settlements(1,1L).get(0);
        assertEquals(5,bill.commission());
        assertEquals(150,bill.amount());
        assertThrows(BusinessException.class,()->ops.approve(2,9,bill.id()));
        ops.approve(1,9,bill.id());
        assertTrue(center.load(1,null,true).batches().isEmpty());
        assertThrows(BusinessException.class,()->ops.approve(1,9,bill.id()));
        assertTrue(ops.settlements(1,2L).isEmpty());
    }

    @Test void simulationIsScopedAndCreditsOnlyAfterReview() {
        var t=at(0);
        var ops=MapperFixture.service(db,OperationsService.class);
        var sim=MapperFixture.service(db,SimulationService.class,t);
        ops.pause(1,9,1,true);
        assertEquals(1,MapperFixture.service(db,CatalogService.class).products(1,null,true).size());
        assertThrows(BusinessException.class,()->t.create(1,3,cart()));
        assertThrows(BusinessException.class,()->ops.pause(2,9,1,false));
        ops.pause(1,9,1,false);
        String id=t.create(1,3,cart());
        var p=new SimulationService.Payment(id,350);
        assertThrows(BusinessException.class,()->sim.mall(1,3,p));
        db.update("update tb_trade set expires_at=?",LocalDateTime.now().plusMinutes(5));
        assertThrows(BusinessException.class,()->sim.mall(2,3,p));
        assertThrows(BusinessException.class,()->sim.mall(1,1,p));
        assertThrows(BusinessException.class,()->sim.mall(1,3,new SimulationService.Payment(id,1)));
        sim.mall(1,3,p);
        sim.mall(1,3,p);
        assertTrue(sim.credits(2).isEmpty());
        assertEquals(2,sim.mine(1,3).size());
        assertTrue(sim.mine(1,1).isEmpty());
        assertEquals(350,sim.credits(1).stream().mapToLong(r->r.amount()).sum());
        for(int i=1;i<=2;i++) {
            var order=t.list(i,(long)i).get(0).id();
            for(String a:List.of("accept","start","deliver")) t.act(order,i,(long)i,a,"");
            if(i==1) t.act(order,3,null,"confirm","");
            else {
                t.act(order,3,null,"refund","退货");
                t.act(order,i,(long)i,"agree","");
                assertEquals("refunded",t.list(i,(long)i).get(0).state());
            }
        }
        ops.contract(1,9,new OperationsService.Contract(1,500,0,false));
        ops.generate(1,1);
        assertTrue(sim.credits(1).stream().noneMatch(r->r.state().equals("已到账")));
        ops.approve(1,9,ops.settlements(1,1L).get(0).id());
        assertTrue(sim.due().isEmpty());
        assertEquals(1,sim.mine(1,3).stream().filter(r->"已退款".equals(r.state())).count());
        var paid=sim.credits(1).stream().filter(r->r.state().equals("已到账")).toList();
        assertEquals(150,paid.stream().mapToLong(r->r.amount()).sum());
        assertEquals(5,paid.stream().filter(r->r.account().equals("平台服务费")).findFirst().orElseThrow().amount());
    }

    @Test void feeReversalPreservesPayerAndCommunityButNotBalance() {
        var sim=MapperFixture.service(db,SimulationService.class,at(0));
        db.update("insert into tb_fee_bill(community_id,house_id,cycle,item,amount,receipt_no) values(1,1,'2026-12','物业费',222,'SIM-test')");
        db.update("insert into tb_fee_receipt(receipt_no,payer_id,channel_id,amount,method) values('SIM-test',3,'SIM:3:1',222,'模拟支付')");
        assertEquals("已到账",sim.property(1).get(0).state());
        var reversal=MapperFixture.service(db,DevFeeReversalService.class);
        assertThrows(BusinessException.class,()->reversal.reverse(2,9,"SIM-test","跨小区"));
        reversal.reverse(1,9,"SIM-test","模拟收据冲销");
        assertEquals("已退回付款人",sim.property(1).get(0).state());
        assertTrue(sim.property(2).isEmpty());
        assertEquals(1,sim.mine(1,3).size());
        assertEquals("已退款",sim.mine(1,3).get(0).state());
        assertEquals(222,sim.mine(1,3).get(0).amount());
        assertTrue(sim.mine(2,3).isEmpty());
        assertTrue(sim.mine(1,2).isEmpty());
    }

    @Test void visitSettlementUsesPaidProvider() {
        var ops=MapperFixture.service(db,OperationsService.class);
        var sim=MapperFixture.service(db,SimulationService.class,at(0));
        db.update("insert into tb_visit_service(community_id,category,name,price,duration_minutes,capacity,levels,risky,enabled) values(1,'上门服务','清洁',1000,60,1,'',0,1)");
        db.update("insert into tb_visit(id,community_id,house_id,booked_by,service_id,category,name,scheduled_at,duration_minutes,price,benefit,risky,remark,status) values('v',1,1,3,1,'上门服务','清洁',current_timestamp,60,1000,0,0,'','unpaid')");
        var pay=new SimulationService.Payment("v",1000,1L);
        assertThrows(BusinessException.class,()->sim.visit(1,3,pay));
        assertThrows(BusinessException.class,()->sim.bind(2,9,1,1));
        sim.bind(1,9,1,1);
        assertEquals(1L,sim.providers(1).get(0).shopId());
        assertEquals("1",sim.payee(1,3,"v").id());
        assertThrows(BusinessException.class,()->sim.payee(1,1,"v"));
        assertThrows(BusinessException.class,()->sim.payee(2,3,"v"));
        sim.bind(1,9,1,2);
        assertThrows(BusinessException.class,()->sim.visit(1,3,pay));
        sim.bind(1,9,1,1);
        assertThrows(BusinessException.class,()->sim.visit(1,1,pay));
        sim.visit(1,3,pay);
        sim.visit(1,3,pay);
        sim.bind(1,9,1,2);
        ops.contract(1,9,new OperationsService.Contract(1,500,0,false));
        assertThrows(BusinessException.class,()->ops.generate(1,1));
        db.update("update tb_visit set status='completed',confirmed_at=?",LocalDateTime.now().minusDays(8));
        ops.generate(1,1);
        assertThrows(BusinessException.class,()->ops.generate(1,1));
        ops.approve(1,9,ops.settlements(1,1L).get(0).id());
        assertEquals(950,sim.credits(1).stream().filter(r->r.account().endsWith("#1")).findFirst().orElseThrow().amount());
        assertEquals(1000,MapperFixture.service(db,SettlementCenter.class).load(1,1L,false).batches().get(0).amount());
    }

    @Test void servicePackPaymentChecksWholeAmountAndOwner() {
        var sim=MapperFixture.service(db,SimulationService.class,at(0));
        db.update("insert into tb_visit_service(community_id,category,name,price,duration_minutes,capacity,levels,risky,enabled) values(1,'助餐','午餐',1000,60,1,'自理',0,1)");
        db.update("insert into tb_care_profile(community_id,user_id,house_id,name,birth,ability,emergency_name,emergency_phone) values(1,3,1,'甲','1950-01-01','自理','乙','13800000000')");
        for(int i=1;i<=2;i++) {
            db.update("insert into tb_visit(id,community_id,profile_id,house_id,booked_by,service_id,category,name,scheduled_at,duration_minutes,price,benefit,risky,remark,status) values(?,1,1,1,3,1,'助餐','午餐',current_timestamp,60,1000,100,0,'','unpaid')","v"+i);
            db.update("insert into tb_visit_pack values(?,'pack',?,2)","v"+i,i);
        }
        sim.bind(1,9,1,1);
        assertThrows(BusinessException.class,()->sim.pack(1,3,new SimulationService.Payment("v1",900,1L)));
        assertThrows(BusinessException.class,()->sim.pack(1,2,new SimulationService.Payment("v1",1800,1L)));
        sim.pack(1,3,new SimulationService.Payment("v1",1800,1L));
        assertEquals(1800,sim.credits(1).stream().mapToLong(r->r.amount()).sum());
        assertThrows(BusinessException.class,()->sim.pack(1,3,new SimulationService.Payment("v1",1800,1L)));
    }

    @Test void participationAndBudgetAreEnforcedAtCheckout() {
        db.update("insert into tb_promotion(community_id,name,category,description,scope_text,starts,ends,budget,status) values(1,'测试','满减','满2减1','签约门店','2025-01-01','2030-01-01',100,'on')");
        var t=at(0);
        var quote=new Quote(300,List.of(1L,2L));
        assertTrue(t.offers(1,3,quote).isEmpty());
        assertThrows(BusinessException.class,()->t.participate(1,3,1,1,true));
        t.participate(1,1,1,1,true);
        t.participate(1,2,2,1,true);
        assertEquals(100,t.offers(1,3,quote).get(0).saving());
        var first=new Checkout("campaign1",cart().items(),"delivery","甲","13800000000","一栋","",250,null,1L);
        t.create(1,3,first);
        assertTrue(t.offers(1,3,quote).isEmpty());
        assertEquals(100,db.queryForObject("select sum(saving) from tb_promo_order",Integer.class));
        at(1800).expire();
        assertEquals(1,t.offers(1,3,quote).size());
    }

    @Test void settlementPreviewAndCutoff() {
        var ops=MapperFixture.service(db,OperationsService.class);
        var center=MapperFixture.service(db,SettlementCenter.class);
        int[] amounts={2000,4400,7600,8000};
        for(int i=0;i<amounts.length;i++){
            String id="batch-"+i;
            db.update("insert into tb_trade values(?,1,3,?,?,'pickup','甲','13800000000','','','paid',null,current_timestamp,current_timestamp)",id,id,amounts[i]);
            db.update("insert into tb_shop_order(id,trade_id,shop_id,shop,amount,fee,state,completed_at) values(?,?,1,'甲',?,0,'completed',?)",
                id,id,amounts[i],LocalDateTime.now().minusDays(i==0?6:8));
        }
        assertNull(center.load(1,1L,false).batches().get(0).commission());
        ops.contract(1,9,new OperationsService.Contract(1,800,20240,false));
        var batch=center.load(1,1L,false).batches().get(0);
        assertEquals(22000L,batch.amount());
        assertEquals(1760L,batch.commission());
        assertEquals(3,batch.lines().stream().filter(SettlementCenter.Line::due).count());
        assertThrows(BusinessException.class,()->ops.generate(1,1));
        db.update("update tb_shop_order set completed_at=? where id='batch-0'",LocalDateTime.now().minusDays(8));
        ops.generate(1,1);
        ops.contract(1,9,new OperationsService.Contract(1,500,1,false));
        var report=new HashMap<String,Object>();
        center.addSummary(report,1);
        assertEquals(20240L,report.get("settleNet"));
        assertEquals(1L,report.get("settleShops"));
        assertEquals(1760L,center.load(1,1L,false).batches().get(0).commission());
        assertTrue(center.load(2,null,false).batches().isEmpty());
    }
}
