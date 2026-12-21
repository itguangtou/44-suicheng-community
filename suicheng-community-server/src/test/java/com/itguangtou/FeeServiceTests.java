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
        var s = new FeeService(db);
        var a = new FeeService.Batch("2026-12","物业费",1200,null,false,null);
        var quote=s.issue(1,a,true);
        assertEquals(1,quote.size());
        assertTrue(s.bills(1L,null).isEmpty());
        var approved=new FeeService.Batch(a.cycle(),a.item(),a.amount(),null,false,quote);
        assertEquals(1,s.issue(1,approved,false).size());
        assertThrows(BusinessException.class,()->s.issue(1,approved,false));
        var area=s.issue(1,new FeeService.Batch("2026-12","公摊",50,null,true,null),true);
        assertEquals(5001,area.get(0).amount());
        s.issue(1,new FeeService.Batch("2026-12","公摊",50,null,true,area),false);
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
        var receipt = s.confirm(10,ids,"test",1300,"测试");
        assertThrows(BusinessException.class,()->s.correct(1,8,2,new FeeService.Adjustment(100,90,"更正")));
        assertEquals(receipt,s.confirm(10,ids,"test",1300,"测试"));
        assertEquals(2,s.bills(null,10L).stream().filter(b -> receipt.equals(b.receiptNo())).count());
        assertThrows(BusinessException.class, () -> s.follow(1,8,"PC",ids,"催缴"));
    }
}
