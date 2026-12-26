package com.itguangtou;

import com.itguangtou.exception.BusinessException;
import com.itguangtou.service.RepairService;
import com.itguangtou.service.RepairService.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class RepairServiceTests {
    @Test void lifecycle() throws Exception {
        var db = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:repairs;MODE=MySQL;DB_CLOSE_DELAY=-1"));
        db.execute("create table tb_house(id bigint primary key,community_id bigint,full_room varchar,deleted int)");
        db.execute("insert into tb_house values(1,1,'101',0)");
        db.execute("create table tb_house_member(house_id bigint,community_id bigint,user_id bigint,auth_status int,deleted int,valid_until date)");
        db.execute("insert into tb_house_member values(1,1,10,2,0,null)");
        db.execute(Files.readString(Path.of("../doc/sql/05_repair.sql")));
        var s = MapperFixture.service(db, RepairService.class);
        var f = new Form(1L,"indoor","水电","漏水","下午",List.of());
        assertThrows(BusinessException.class, () -> s.submit(9,f));
        s.submit(10,f);
        assertTrue(s.list(2,true).isEmpty());
        s.addWorker(1,new Worker(null,"王","13800000000","水电",0));
        var assign = new Action("assign",1L,null,null);
        var rate = new Action("rate",null,null,5);
        var finish = new Action("finish",null,"已修好",null);
        assertThrows(BusinessException.class, () -> s.act(1,9,"PC",2L,assign));
        assertThrows(BusinessException.class, () -> s.act(1,10,"MP",null,assign));
        assertThrows(BusinessException.class, () -> s.act(1,10,"MP",null,rate));
        s.act(1,9,"PC",1L,assign);
        assertEquals(1,s.workers(1).get(0).load());
        s.act(1,10,"MP",null,new Action("urge",null,null,null));
        s.act(1,9,"PC",1L,new Action("arrive",null,null,null));
        s.act(1,9,"PC",1L,finish);
        assertThrows(BusinessException.class, () -> s.act(1,9,"PC",1L,finish));
        s.act(1,10,"MP",null,rate);
        assertEquals(0,s.workers(1).get(0).load());
        assertEquals(6,s.list(10,false).get(0).timeline().size());
    }
}
