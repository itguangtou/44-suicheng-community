package com.itguangtou;

import com.itguangtou.exception.BusinessException;
import com.itguangtou.service.FeeService;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class FeeServiceTests {
    @Test void issueCombineAndReplay() throws Exception {
        var db = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:fees;MODE=MySQL;DB_CLOSE_DELAY=-1"));
        db.execute("create table tb_house(id bigint primary key, community_id bigint, full_room varchar, owner_name varchar,deleted int default 0,area decimal(10,2))");
        db.execute("insert into tb_house values(1,1,'101','A',0,100.01),(2,2,'201','B',0,90)");
        db.execute("create table tb_house_member(house_id bigint, community_id bigint,user_id bigint,auth_status int,relation int,valid_until date,auth_perms varchar,deleted int default 0)");
        db.execute("insert into tb_house_member values(1,1,10,2,1,null,'',0),(1,1,11,2,1,'2000-01-01','',0)");
        db.execute(Files.readString(Path.of("../doc/sql/04_fee.sql")));
        db.execute(Files.readString(Path.of("../doc/sql/21_simulation.sql")));
        db.execute(Files.readString(Path.of("../doc/sql/15_fee_standards.sql")));
        var s = MapperFixture.service(db, FeeService.class);
        var a = new FeeService.Batch("2026-12","物业费",1200,null,false,null);
        var quote=s.issue(1,a,true);
        assertEquals(1,quote.added());
        assertTrue(s.bills(1L,null).isEmpty());
        var approved=new FeeService.Batch(a.cycle(),a.item(),a.amount(),null,false,quote.previewKey());
        assertEquals(1,s.issue(1,approved,false).added());
        assertThrows(BusinessException.class,()->s.issue(1,approved,false));
        var duplicate = s.issue(1,a,true);
        assertEquals(1,duplicate.existing());
        assertEquals(0,duplicate.added());
        assertEquals(0,duplicate.total());
        var area=s.issue(1,new FeeService.Batch("2026-12","公摊",50,null,true,null),true);
        assertEquals(5001,area.total());
        assertEquals(0,area.existing());
        assertThrows(BusinessException.class,()->s.issue(1,new FeeService.Batch("2026-12","公摊",51,null,true,area.previewKey()),false));
        s.issue(1,new FeeService.Batch("2026-12","公摊",50,null,true,area.previewKey()),false);
        var adjustment=new FeeService.Adjustment(5001,100,"核对公摊");
        assertThrows(BusinessException.class,()->s.correct(2,8,2,adjustment));
        s.correct(1,8,2,adjustment);
        assertThrows(BusinessException.class,()->s.correct(1,8,2,adjustment));
        assertEquals(1,db.queryForObject("select count(*) from tb_fee_adjustment",Integer.class));
        assertTrue(s.bills(null,11L).isEmpty());
        assertTrue(s.bills(2L,null).isEmpty());
        var ids = List.of(1L,2L);
        s.follow(1,8,"PC",ids,"电话回访");
        assertEquals(2,s.history(1).size());
        assertThrows(BusinessException.class, () -> s.confirm(10,ids,"test",1,"测试"));
        var review = new FeeService.Review(1,ids);
        assertEquals(1300,s.review(1,10,review).stream().mapToLong(FeeService.Bill::amount).sum());
        assertThrows(BusinessException.class,()->s.review(1,11,review));
        var simulation = new FeeService.Simulation(1,ids,1300);
        assertThrows(BusinessException.class,()->s.simulate(2,10,simulation));
        assertThrows(BusinessException.class,()->s.simulate(1,11,simulation));
        assertThrows(BusinessException.class,()->s.simulate(1,10,new FeeService.Simulation(2,ids,1300)));
        assertThrows(BusinessException.class,()->s.simulate(1,10,new FeeService.Simulation(1,ids,1299)));
        assertThrows(BusinessException.class,()->s.simulate(1,10,new FeeService.Simulation(1,List.of(1L,1L),1200)));
        assertEquals(0,db.queryForObject("select count(*) from tb_fee_receipt",Integer.class));
        var receipt = s.simulate(1,10,simulation);
        assertTrue(receipt.startsWith("SIM-"));
        assertEquals(receipt,s.simulate(1,10,new FeeService.Simulation(1,List.of(2L,1L),1300)));
        assertTrue(s.bills(1L,null).stream().allMatch(b->"paid".equals(b.status()) && "模拟支付".equals(b.method())));
        assertEquals(1,db.queryForObject("select count(*) from tb_fee_receipt",Integer.class));
        assertThrows(BusinessException.class,()->s.correct(1,8,2,new FeeService.Adjustment(100,90,"更正")));
        assertThrows(BusinessException.class,()->s.review(1,10,review));
        assertThrows(BusinessException.class,()->s.confirm(10,ids,"test",1300,"测试"));
        assertEquals(2,s.bills(null,10L).stream().filter(b -> receipt.equals(b.receiptNo())).count());
        assertThrows(BusinessException.class, () -> s.follow(1,8,"PC",ids,"催缴"));
        db.execute("insert into tb_fee_bill(community_id,house_id,cycle,item,amount) values(1,1,'2027-01','物业费',1200)");
        var next=List.of(db.queryForObject("select max(id) from tb_fee_bill",Long.class));
        db.execute(Files.readString(Path.of("../doc/sql/09_marketing.sql")));
        db.update("insert into tb_voucher(community_id,name,category,amount,min_spend,total,validity,per_user,description,status,creator) values(1,'券','fee',100,200,1,2,1,'','on','甲')");
        db.update("insert into tb_voucher_batch(id,community_id,request_key,voucher_id,label,operator_name,qty,owners,per_user,cost,period) values('a',1,'a',1,'甲','甲',1,1,1,100,'2026-01')");
        db.update("insert into tb_user_voucher(user_id,voucher_id,batch_id,expires_at,state) values(10,1,'a','2099-01-01','usable')");
        var voucher=new FeeService.Simulation(1,next,1100,1L);
        var discounted=s.simulate(1,10,voucher);
        assertEquals(discounted,s.simulate(1,10,voucher));
        assertEquals("used",db.queryForObject("select state from tb_user_voucher",String.class));
        assertEquals(1100,db.queryForObject("select amount from tb_fee_receipt where receipt_no=?",Long.class,discounted));
        MapperFixture.service(db,com.itguangtou.service.DevFeeReversalService.class).reverse(1,9,discounted,"测试冲销");
        assertEquals("usable",db.queryForObject("select state from tb_user_voucher",String.class));
        var confirmed=s.confirm(10,next,"real",1200,"测试");
        assertEquals(confirmed,s.confirm(10,next,"real",1200,"测试"));
        assertThrows(BusinessException.class,()->s.simulate(1,10,new FeeService.Simulation(1,next,1200)));
    }

    @Test void centerGroupsOnlyAuthorizedBills() throws Exception {
        var db=new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:feeCenter;MODE=MySQL;DB_CLOSE_DELAY=-1"));
        db.execute(Files.readString(Path.of("../doc/sql/04_fee.sql")));
        db.execute(Files.readString(Path.of("../doc/sql/21_simulation.sql")));
        db.execute(Files.readString(Path.of("../doc/sql/15_fee_standards.sql")));
        db.execute("create table tb_house(id bigint,community_id bigint,full_room varchar,deleted int,owner_name varchar)");
        db.execute("insert into tb_house values(1,1,'101',0,''),(2,1,'102',0,''),(3,2,'201',0,'')");
        db.execute("create table tb_house_member(house_id bigint, community_id bigint,user_id bigint,auth_status int,relation int,valid_until date,auth_perms varchar,deleted int)");
        db.execute("insert into tb_house_member values(1,1,10,2,1,null,'',0),(2,1,10,2,2,null,'',0),(3,2,10,2,1,null,'',0),(1,1,11,2,2,null,'order_pay',0)");
        db.execute("insert into tb_fee_receipt(receipt_no,payer_id,channel_id,amount,method,paid_at) values('R',10,'c',600,'线下',current_timestamp)");
        db.execute("insert into tb_fee_bill(community_id,house_id,cycle,item,amount,receipt_no) values (1,1,'2026-10','物业',100,'R'),(1,1,'2026-10','车位',200,'R'),(1,2,'2026-10','物业',300,'R'),(1,1,'2026-11','物业',100,null),(1,1,'2026-12','物业',100,null),(2,3,'2026-12','物业',400,null)");
        var center=MapperFixture.service(db, com.itguangtou.service.OrderCenter.class);
        assertEquals(3,center.list(1,10,"fee","all",1).rows().size());
        assertEquals(2,center.list(1,10,"fee","unpaid",1).rows().size());
        assertTrue(center.list(1,10,"fee","review",1).rows().isEmpty());
        var receipt=center.list(1,11,"fee","completed",1).rows().get(0);
        assertEquals(300,receipt.amount());
        assertTrue(MapperFixture.service(db,FeeService.class).bills(1L,11L).stream().allMatch(r->r.receiptAmount()==null));
        assertEquals(2,receipt.bills().size());
        assertEquals(5,MapperFixture.service(db, FeeService.class).bills(1L,10L).size());
        db.execute("update tb_house_member set valid_until='2000-01-01' where user_id=11");
        assertTrue(center.list(1,11,"fee","all",1).rows().isEmpty());
    }

    @Test void scopedStandardsAndHouseIsolation() throws Exception {
        var db=new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:standard;MODE=MySQL;DB_CLOSE_DELAY=-1"));
        db.execute(Files.readString(Path.of("../doc/sql/04_fee.sql")));
        db.execute(Files.readString(Path.of("../doc/sql/21_simulation.sql")));
        db.execute(Files.readString(Path.of("../doc/sql/15_fee_standards.sql")));
        db.execute("create table tb_house(id bigint,community_id bigint,full_room varchar,building varchar,deleted int,owner_name varchar, area decimal(9,2))");
        db.execute("insert into tb_house values(1,1,'101','A',0,'',99.99),(2,1,'102','B',0,'',100),(3,2,'201','A',0,'',100)");
        db.execute("create table tb_house_member(house_id bigint, community_id bigint,user_id bigint,auth_status int,relation int,valid_until date,auth_perms varchar,deleted int)");
        db.execute("insert into tb_house_member values(1,1,10,2,1,null,'',0),(2,1,10,2,2,null,'',0),(3,2,10,2,1,null,'',0)");
        var s = MapperFixture.service(db, FeeService.class);
        assertEquals(2,s.homes(1,10L).size());
        s.saveStandard(1,1,new FeeService.Standard(null,"物业费",200,true,"building","A",null,"2026-01",null,true,0));
        assertTrue(s.standards(2).isEmpty());
        var req = new FeeService.Batch("2026-02","改价",1,null,false,null,1L,1);
        var preview = s.issue(1,req,true);
        assertEquals(1,preview.added());
        assertEquals(19998,preview.total());
        assertThrows(BusinessException.class,()->s.issue(2,req,true));
        assertThrows(BusinessException.class,()->s.issue(1,new FeeService.Batch("2025-12",null,0,null,false,null,1L,1),true));
        s.issue(1,new FeeService.Batch("2026-02",null,0,null,false,preview.previewKey(),1L,1),false);
        var extra = s.issue(1,new FeeService.Batch("2026-02","临时维修费",500,null,false,null),true);
        assertEquals(2,extra.households());
        assertEquals(2,extra.added());
        assertEquals(1000,extra.total());
        var partial = s.issue(1,new FeeService.Batch("2026-02","物业费",300,null,false,null),true);
        assertEquals(2,partial.households());
        assertEquals(1,partial.existing());
        assertEquals(1,partial.added());
        assertEquals(300,partial.total());
        assertEquals("99.99㎡ × 2.00元/㎡",s.bills(1L,10L).get(0).basis());
        assertThrows(BusinessException.class,()->s.saveStandard(1,1,new FeeService.Standard("1","物业费",300,false,"houses",null,List.of(3L),"2026-01",null,true,1)));
        s.saveStandard(1,1,new FeeService.Standard("1","物业费",300,false,"houses",null,List.of(2L),"2026-01",null,true,1));
        assertThrows(BusinessException.class,()->s.issue(1,req,true));
        var next = s.issue(1,new FeeService.Batch("2026-02",null,0,null,false,null,1L,2),true);
        assertEquals(1,next.added());
        s.issue(1,new FeeService.Batch("2026-02",null,0,null,false,next.previewKey(),1L,2),false);
        var request=new FeeService.Review(2,List.of(2L));
        for (int relation=1;relation<=5;relation++) {
            db.update("update tb_house_member set relation=?,valid_until=current_date where house_id=2",relation);
            assertEquals(1,s.review(1,10,request).size());
        }
        for (String change:List.of("auth_status=1","auth_status=3","deleted=1","valid_until='2000-01-01'","community_id=2")) {
            db.update("update tb_house_member set "+change+" where house_id=2");
            assertEquals(1,s.homes(1,10L).size());
            assertThrows(BusinessException.class,()->s.review(1,10,request));
            db.update("update tb_house_member set auth_status=2,deleted=0,valid_until=null,community_id=1 where house_id=2");
        }
        assertThrows(BusinessException.class,()->s.review(1,10,new FeeService.Review(1,List.of(1L,2L))));
        assertThrows(BusinessException.class,()->s.confirm(10,List.of(1L,2L),"mixed",20298,"test"));
        assertEquals(0,db.queryForObject("select count(*) from tb_fee_receipt",Integer.class));
    }
}
