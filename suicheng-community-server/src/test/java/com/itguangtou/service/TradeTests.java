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
        db.execute("create table tb_user(id bigint primary key,deleted int default 0)");
        db.execute("insert into tb_user(id) values(1),(2),(3)");
        for (String sql: List.of("03_personal","06_catalog","07_trade","08_operations","09_marketing"))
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

    @Test void couponReservation() {
        db.update("insert into tb_voucher(community_id,name,category,amount,min_spend,total,validity,per_user,description,status,creator) values(1,'券','mall',41,200,1,2,1,'','on','甲')");
        db.update("insert into tb_voucher_batch(id,community_id,request_key,voucher_id,label,operator_name,qty,owners,per_user,cost,period) values('a',1,'a',1,'甲','甲',1,1,1,41,'2026-01')");
        db.update("insert into tb_user_voucher(user_id,voucher_id,batch_id,expires_at,state) values(3,1,'a','2027-01-01','usable')");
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
        ops.generate(1,1);
        assertThrows(BusinessException.class,()->ops.generate(1,1));
        var bill=ops.settlements(1,1L).get(0);
        assertEquals(5,bill.commission());
        assertEquals(150,bill.amount());
        ops.approve(1,9,bill.id());
        assertTrue(ops.settlements(1,2L).isEmpty());
    }
}
