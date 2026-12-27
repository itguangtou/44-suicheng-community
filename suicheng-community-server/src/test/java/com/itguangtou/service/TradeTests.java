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
    private final Instant start = Instant.parse("2026-01-01T00:00:00Z");
    private TradeService at(long seconds) {
        return MapperFixture.service(db, TradeService.class, Clock.fixed(start.plusSeconds(seconds),ZoneOffset.UTC));
    }
    private Checkout cart() {
        return new Checkout("request-1",List.of(new Pick(1,1),new Pick(2,2)),"delivery","甲","13800000000","一栋","",350,null);
    }
    @BeforeEach void init() throws Exception {
        db=new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:trade;MODE=MySQL;DB_CLOSE_DELAY=-1"));
        db.execute("drop all objects");
        db.execute(Files.readString(Path.of("../doc/sql/22_care_schedules.sql")));
        db.execute("create table tb_user(id bigint primary key,deleted int default 0)");
        db.execute("insert into tb_user(id) values(1),(2),(3)");
        for (String sql: List.of("03_personal","06_catalog","07_trade","08_operations","09_marketing","20_shop_profile","10_care","21_simulation","23_promotions","04_fee"))
            db.execute(Files.readString(Path.of("../doc/sql/"+sql+".sql")));
        var merchants=MapperFixture.service(db, PersonalService.class);
        var catalog=MapperFixture.service(db, CatalogService.class);
        for (int i=1;i<=2;i++) {
            merchants.submit(1,i,new PersonalService.Application(null,"商店"+i,"甲","13800000000","一栋",
                "/api/uploads/20261211/"+"a".repeat(32)+".png",true,null,null));
            merchants.review(1,9,i,true,"");
            catalog.save(1,i,new CatalogService.Product(null,null,null,"商品","日用百货","",100,"盒","盒",2,0,i==1 ? "/assets/images/goods_ribs.jpg" : "/api/uploads/goods/goods_ribs.jpg",null,null));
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
            String order=trade.list(user,1L).get(0).id();
            for(String step:List.of("accept","start","deliver")) trade.act(order,user,1L,step,"");
            trade.act(order,3,null,"refund","商品退货");
            trade.act(order,user,1L,"agree","");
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

    @Test void splitConfirmAndDispute() {
        var s=at(0);
        String trade=s.create(1,3,cart());
        assertThrows(BusinessException.class,()->s.paid(trade,349,"test"));
        s.paid(trade,350,"test");
        s.paid(trade,350,"test");
        assertEquals(350,s.list(3,null).stream().mapToLong(TradeService.Order::amount).sum());
        for (int i=1;i<=2;i++) {
            var shop=s.list(i,1L);
            assertEquals(1,shop.size());
            String order=shop.get(0).id();
            assertThrows(BusinessException.class,()->s.act(order,3,1L,"accept",""));
            for (String action:List.of("accept","start","deliver")) s.act(order,i,1L,action,"");
        }
        at(1).act(s.list(2,1L).get(0).id(),3,null,"refund","商品有误");
        at(86399).expire();
        assertEquals("delivered",s.list(1,1L).get(0).state());
        at(86400).expire();
        assertEquals("completed",s.list(1,1L).get(0).state());
        assertEquals("refunding",s.list(2,1L).get(0).state());
        at(86401).expire();
        assertEquals("arbitrating",s.list(2,1L).get(0).state());
        var ops=MapperFixture.service(db, OperationsService.class);
        var entry=ops.ledger(1,2L).get(0);
        ops.arbitrate(1,9,entry.id(),new OperationsService.Decision(false,"已核实"));
        assertEquals("delivered",s.list(2,1L).get(0).state());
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
        personal.profile(1,1,new PersonalService.Profile("水果","建设银行","1234"));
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
            var order=t.list(i,1L).get(0).id();
            for(String a:List.of("accept","start","deliver")) t.act(order,i,1L,a,"");
            if(i==1) t.act(order,3,null,"confirm","");
            else {
                t.act(order,3,null,"refund","退货");
                t.act(order,i,1L,"agree","");
                assertEquals("refunded",t.list(i,1L).get(0).state());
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
