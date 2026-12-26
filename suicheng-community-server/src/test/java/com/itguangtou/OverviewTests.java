package com.itguangtou;

import com.itguangtou.service.OverviewService;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class OverviewTests {
    @Test void reportsRespectScopeAndMonth() throws Exception {
        var db=new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:overview;MODE=MySQL;DB_CLOSE_DELAY=-1"));
        db.execute("create table tb_house(id bigint,community_id bigint,auth_status int,deleted int)");
        db.execute("create table tb_house_member(id bigint,community_id bigint,auth_status int,deleted int)");
        db.execute("create table tb_user(id bigint primary key)");
        for(String sql:List.of("03_personal","04_fee","05_repair","06_catalog","07_trade","08_operations","09_marketing","10_care"))
            db.execute(Files.readString(Path.of("../doc/sql/"+sql+".sql")));
        db.update("""
            insert into tb_fee_bill(community_id,house_id,cycle,item,amount,receipt_no) values
            (1,1,'2026-01','物业',100,'abc'),(1,2,'2026-01','物业',300,null),
            (2,1,'2026-01','物业',900,null),(1,1,'2025-12','物业',500,null)
            """);
        var service=MapperFixture.service(db, OverviewService.class);
        var day=LocalDate.of(2026,1,2);
        var report=service.report(1,day,Set.of("verify","bill","repair","mall","settle","elder"));
        assertEquals(25.0,report.get("feeRate"));
        assertEquals(300L,report.get("unpaidAmount"));
        assertEquals(0L,report.get("todayGmv"));
        assertEquals(0L,report.get("pendingSettle"));
        assertEquals(6,((Map<?,?>)report.get("trend")).size());
        var months=service.monthly(1,java.time.YearMonth.of(2026,1),3,Set.of("bill","repair","mall"));
        assertEquals("2025-11",months.get(0).get("month"));
        assertEquals(500L,months.get(1).get("total"));
        assertEquals(100L,months.get(2).get("paid"));
        assertFalse(service.monthly(1,java.time.YearMonth.of(2026,1),1,Set.of("repair")).get(0).containsKey("sales"));
        assertFalse(service.report(1,day,Set.of("repair")).containsKey("total"));
    }
}
