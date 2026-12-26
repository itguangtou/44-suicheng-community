package com.itguangtou;

import com.itguangtou.exception.BusinessException;
import com.itguangtou.service.MarketingService;
import com.itguangtou.service.MarketingService.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.nio.file.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class MarketingTests {
    private MarketingService setup(String database) throws Exception {
        var db=new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:"+database+";MODE=MySQL;DB_CLOSE_DELAY=-1"));
        db.execute(Files.readString(Path.of("../doc/sql/09_marketing.sql")));
        db.execute("create table tb_community(id bigint primary key)");
        db.execute("insert into tb_community values(1)");
        db.execute("create table tb_user(id bigint,deleted int,status int)");
        db.execute("insert into tb_user select x,0,1 from system_range(1,201)");
        db.execute("create table tb_house(id bigint,community_id bigint,building varchar,room_no varchar,full_room varchar,deleted int)");
        db.execute("insert into tb_house values(1,1,'一栋','101','一栋101',0)");
        db.execute("create table tb_house_member as select id, id user_id, '用户' name,'13800000000' phone,1 relation,1 house_id,1 community_id,0 deleted,2 auth_status,1 is_main,cast(null as date) valid_until from tb_user");
        return MapperFixture.service(db, MarketingService.class);
    }

    @Test void residentClaimsRespectPublicationAndSharedLimits() throws Exception {
        var s=setup("claim");
        var manager=new Staff(1,1,"甲","manager");
        var operator=new Staff(1,2,"乙","operator");
        s.create(manager,new Voucher(null,"服务券","service",500,1000,3,7,2,"","pending","",null,null,null,null,0,0));
        assertThrows(BusinessException.class,()->s.change(manager,1,"publish",""));
        s.change(manager,1,"approve","");
        assertTrue(s.center(1,1).offers().isEmpty());
        assertThrows(BusinessException.class,()->s.claim(1,1,1,0));
        assertThrows(BusinessException.class,()->s.change(operator,1,"publish",""));
        s.change(manager,1,"publish","");
        assertFalse(s.center(1,202).eligible());
        assertThrows(BusinessException.class,()->s.claim(1,202,1,0));
        s.configure(manager,new Policy(200,500,3000,true));
        s.claim(1,1,1,0);
        assertEquals("usable",s.wallet(1,1).get(0).status());
        assertThrows(BusinessException.class,()->s.claim(1,1,1,0));
        assertThrows(BusinessException.class,()->s.claim(1,1,1,1));
        s.configure(manager,new Policy(200,5000,3000,true));
        assertThrows(BusinessException.class,()->s.claim(1,1,1,0));
        s.grant(manager,new Grant(1,"custom","",List.of(1L),1,"","grant"));
        assertEquals("claimed",s.center(1,1).offers().get(0).state());
        assertThrows(BusinessException.class,()->s.claim(1,1,1,2));
        s.claim(1,2,1,0);
        assertEquals("empty",s.center(1,3).offers().get(0).state());
        assertThrows(BusinessException.class,()->s.claim(1,3,1,0));
        assertEquals(1500,s.dashboard(manager).used());
        s.change(manager,1,"unpublish","");
        s.change(manager,1,"toggle","");
        assertEquals("paused", s.dashboard(manager).coupons().get(0).status());
        s.change(manager,1,"toggle","");
        assertEquals("on", s.dashboard(manager).coupons().get(0).status());
        assertTrue(s.center(1,1).offers().isEmpty());
    }

    @Test void limitsBeforeInventoryAndBudget() throws Exception {
        var s=setup("marketing");
        var manager=new Staff(1,1,"甲","manager");
        var operator=new Staff(1,2,"乙","operator");
        for (int amount:List.of(2999,3000)) {
            var v=new Voucher(null,"折扣券","mall",amount,5000,1,7,1,"","pending","",null,null,null,null,0,0);
            s.create(operator,v);
        }
        for (long id:List.of(1L,2L)) s.change(manager,id,"approve","");
        var all=new Grant(2,"all","",List.of(),1,"","request1");
        assertThrows(BusinessException.class,()->s.grant(operator,all));
        s.configure(manager,new Policy(200,3000,3000,true));
        assertEquals(1,s.grant(manager,all));
        assertEquals(1,s.grant(manager,all));
        assertEquals(3000,s.dashboard(manager).used());
        assertEquals(1,s.wallet(1,1).size());
        assertThrows(BusinessException.class,()->s.grant(manager,new Grant(1,"custom","",List.of(2L),1,"","request2")));
    }
}
