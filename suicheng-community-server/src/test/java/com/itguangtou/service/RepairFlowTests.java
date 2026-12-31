package com.itguangtou.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.mapper.RepairEventMapper;
import com.itguangtou.mapper.RepairMapper;
import com.itguangtou.mapper.RepairQueryMapper;
import com.itguangtou.mapper.RepairWorkerMapper;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RepairFlowTests {
    private SqlSession session;
    private RepairService service;

    @BeforeEach void setup() throws Exception {
        var source = new UnpooledDataSource("org.h2.Driver", "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL", "sa", "");
        var config = new MybatisConfiguration(new Environment("test",new JdbcTransactionFactory(),source));
        config.setMapUnderscoreToCamelCase(true);
        config.addMapper(RepairMapper.class);
        config.addMapper(RepairWorkerMapper.class);
        config.addMapper(RepairEventMapper.class);
        var path = "mapper/RepairQueryMapper.xml";
        try (var in = getClass().getClassLoader().getResourceAsStream(path)) {
            new XMLMapperBuilder(in,config,path,config.getSqlFragments()).parse();
        }
        session = new MybatisSqlSessionFactoryBuilder().build(config).openSession();
        service = new RepairService(session.getMapper(RepairEventMapper.class), session.getMapper(RepairMapper.class),
            session.getMapper(RepairWorkerMapper.class), session.getMapper(RepairQueryMapper.class));
        try (var db = session.getConnection().createStatement()) {
            db.execute(Files.readString(Path.of("../doc/sql/05_repair.sql")));
            db.execute("""
                create table tb_house(id bigint, community_id bigint, full_room varchar, deleted int);
                create table tb_house_member(house_id bigint, community_id bigint, user_id bigint,
                    auth_status int, deleted int, valid_until date);
                insert into tb_house values(1,2,'101',0);
                insert into tb_house_member values(1,2,3,2,0,null);
                insert into tb_repair_worker(community_id,name,skill,phone) values(2,'师傅','水电','13800000000');
                """);
        }
        service.submit(3, new RepairService.Form(1L,"indoor","水电","漏水","周末任意时段",List.of()));
    }

    @AfterEach void close() { if (session != null) session.close(); }

    private void staff(String action) {
        service.act(1,4,"PC",2L,new RepairService.Action(action,1L,null));
    }

    private void owner(String action) {
        service.act(1,3,"MP",null,new RepairService.Action(action,null,5));
    }

    @Test void dispatchFinishAndRateOnce() {
        assertThrows(BusinessException.class, () -> staff("finish"));
        assertThrows(BusinessException.class, () -> staff("urge"));
        owner("urge");
        staff("assign");
        assertEquals("serving",service.list(2,true).get(0).status());
        assertEquals(1,service.workers(2).get(0).load());
        assertThrows(BusinessException.class, () -> staff("assign"));
        assertThrows(BusinessException.class, () -> owner("rate"));
        staff("urge");
        staff("finish");
        assertEquals(0,service.workers(2).get(0).load());
        assertThrows(BusinessException.class, () -> staff("finish"));
        assertThrows(BusinessException.class, () -> owner("urge"));
        owner("rate");
        assertThrows(BusinessException.class, () -> owner("rate"));
        var ticket = service.list(3,false).get(0);
        assertEquals("completed",ticket.status());
        assertEquals(5,ticket.score());
        assertEquals(6,ticket.timeline().size());
        assertEquals(1,service.ownerPage(3,"completed",1,3).summary().completed());
    }

    @Test void oldAssignedTicketCanFinishWithoutRetiredActions() throws Exception {
        try (var db = session.getConnection().createStatement()) {
            db.execute("update tb_repair set status='assigned',worker_id=1 where id=1");
            db.execute("insert into tb_repair_event(repair_id,actor,actor_type,action_name,note) values(1,3,'MP','dispute','old')");
        }
        assertEquals("serving",service.list(2,true).get(0).status());
        assertThrows(BusinessException.class, () -> staff("arrive"));
        assertThrows(BusinessException.class, () -> staff("assign"));
        assertThrows(BusinessException.class, () -> owner("finish"));
        assertThrows(BusinessException.class, () -> service.act(1,4,"PC",9L,new RepairService.Action("finish",null,null)));
        staff("finish");
        assertThrows(BusinessException.class, () -> staff("visit"));
        assertThrows(BusinessException.class, () -> owner("dispute"));
        assertThrows(BusinessException.class, () -> staff("resolve"));
        assertEquals(2,service.list(3,false).get(0).timeline().size());
    }
}
