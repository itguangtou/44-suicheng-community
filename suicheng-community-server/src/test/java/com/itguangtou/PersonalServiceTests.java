package com.itguangtou;

import com.itguangtou.exception.BusinessException;
import com.itguangtou.service.PersonalService;
import com.itguangtou.service.PersonalService.Address;
import com.itguangtou.service.PersonalService.Application;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class PersonalServiceTests {
    PersonalService service;
    TransactionTemplate tx;

    @BeforeEach void init() throws Exception {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:personal;MODE=MySQL;DB_CLOSE_DELAY=-1");
        tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        var db = new JdbcTemplate(ds);
        db.execute("DROP ALL OBJECTS");
        db.execute("CREATE TABLE tb_user(id BIGINT PRIMARY KEY,deleted int default 0)");
        db.execute("INSERT INTO tb_user(id) values (1),(2)");
        db.execute(Files.readString(Path.of("../doc/sql/03_personal.sql")));
        service = MapperFixture.service(db, PersonalService.class);
    }

    @Test void addressIsolationAndDefault() {
        var a = new Address(null,"张","13800000001","一栋","家",true);
        service.save(1,a);
        service.save(1,a);
        service.save(2,a);
        var rows = service.addresses(1);
        assertEquals(2, rows.size());
        assertTrue(rows.get(0).primary());
        assertFalse(rows.get(1).primary());
        var foreign = rows.get(0);
        assertThrows(BusinessException.class, () -> tx.executeWithoutResult(t -> service.save(2,foreign)));
        assertTrue(service.addresses(2).get(0).primary());
        assertThrows(BusinessException.class, () -> service.remove(2,foreign.id()));
        service.remove(1,foreign.id());
        assertEquals(1,service.addresses(1).size());
    }

    @Test void reviewAndResubmit() {
        var a = new Application(null,"店","张","13800000001","一栋","/api/uploads/20261211/"+"a".repeat(32)+".png",true,"approved","");
        service.submit(1,1,a);
        var row = service.applications(1,1L).get(0);
        assertEquals("pending",row.status());
        assertTrue(service.applications(2,null).isEmpty());
        assertTrue(service.applications(1,2L).isEmpty());
        assertThrows(BusinessException.class, () -> service.submit(1,1,a));
        assertThrows(BusinessException.class, () -> service.review(2,9,row.id(),true,""));
        service.review(1,9,row.id(),false,"请补充");
        service.submit(1,1,a);
        service.review(1,9,row.id(),true,"");
        assertEquals("approved",service.applications(1,1L).get(0).status());
        assertThrows(BusinessException.class, () -> service.review(1,9,row.id(),true,""));
    }
}
