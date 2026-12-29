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
        db.execute(Files.readString(Path.of("../doc/sql/20_shop_profile.sql")));
        db.execute("CREATE TABLE tb_community(id BIGINT PRIMARY KEY,name VARCHAR(32),status INT)");
        db.execute("INSERT INTO tb_community VALUES (1,'甲',1),(2,'乙',1),(3,'丙',0)");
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

    @Test void onboardingKeepsApprovedShopAndScopesResubmission() {
        var a = new Application(null,"一店","张","13800000001","一栋","/api/uploads/20261211/"+"a".repeat(32)+".png",
                true,"approved","","生鲜","","");
        service.applyTo(1,1,a);
        var id = service.mine(1,1).id();
        service.review(1,2,id,true,"");
        assertThrows(BusinessException.class, () -> service.applyTo(1,1,a));
        assertThrows(BusinessException.class, () -> service.applyTo(3,1,a));
        var b = new Application(null,"二店","李","13800000002","二栋",a.license(),true,"approved","","百货","","");
        service.applyTo(2,1,b);
        var second = service.mine(2,1).id();
        assertNotEquals(id,second);
        assertThrows(BusinessException.class, () -> service.applyTo(2,1,b));
        service.review(2,2,second,false,"补充资料");
        var rejected = service.mine(2,1);
        assertThrows(BusinessException.class, () -> service.applyTo(1,1,rejected));
        assertThrows(BusinessException.class, () -> service.applyTo(2,2,rejected));
        service.applyTo(2,1,rejected);
        var rows = service.onboarding(1);
        assertEquals(2,rows.size());
        assertEquals("approved",rows.get(0).application().status());
        assertEquals("生鲜",rows.get(0).application().category());
        assertEquals("pending",rows.get(1).application().status());
        assertEquals(second,rows.get(1).application().id());
        assertEquals("百货",rows.get(1).application().category());
        service.applyTo(1,1,b);
        var third = service.mine(1,1).id();
        assertNotEquals(id,third);
        assertEquals(3,service.onboarding(1).size());
        assertThrows(BusinessException.class, () -> service.applyTo(1,1,b));
        service.review(1,2,third,false,"补充");
        var revision = service.mine(1,1);
        service.applyTo(1,1,revision);
        assertEquals("pending", service.mine(1,1).status());
        assertTrue(service.onboarding(1).stream().anyMatch(r -> r.application().id().equals(id)
                && r.application().status().equals("approved") && r.application().category().equals("生鲜")));
        assertTrue(service.onboarding(2).stream().allMatch(row -> row.application() == null));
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
