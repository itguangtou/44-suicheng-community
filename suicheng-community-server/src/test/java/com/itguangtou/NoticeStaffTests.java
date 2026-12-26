package com.itguangtou;

import com.itguangtou.exception.BusinessException;
import com.itguangtou.pojo.dto.NoticeDto;
import com.itguangtou.service.MarketingService.Staff;
import com.itguangtou.service.MarketingStaffService;
import com.itguangtou.service.NoticeService;
import com.itguangtou.utils.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;


@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:noticeStaff;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=never",
        "community.deadlines.enabled=false"
})
class NoticeStaffTests {
    @Autowired NoticeService notices;
    @Autowired MarketingStaffService staff;

    @BeforeAll
    static void schema(@Autowired JdbcTemplate db) throws Exception {
        String operations = Files.readString(Path.of("../doc/sql/08_operations.sql"));
        db.execute(operations.substring(operations.indexOf("CREATE TABLE IF NOT EXISTS tb_announcement ")));
        db.execute(Files.readString(Path.of("../doc/sql/09_marketing.sql")));
        db.execute("create table tb_user(id bigint primary key, community_id bigint, role int, deleted int)");
        db.execute("insert into tb_user values (1,1,3,0),(2,1,1,0),(3,2,3,0),(4,1,3,1)");
    }

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    private void login(long user, long community, String role) {
        UserContext.set(new UserContext.LoginUser(user, community, "MP", role, "测试", List.of()));
    }

    @Test
    void announcementScopeAndReadCount() {
        login(1, 1, "property");
        notices.publish(new NoticeDto(null, "公告", "通知", "正文", false));
        var first = notices.listNotices().get(0);
        assertTrue(notices.publicNotices(1).isEmpty());
        assertEquals(2, first.total());
        assertEquals(0, first.read());
        long id = Long.parseLong(first.id());
        NoticeDto edit = new NoticeDto(first.id(), "更新", "通知", "正文", true);
        login(3, 2, "property");
        assertTrue(notices.listNotices().isEmpty());
        assertThrows(BusinessException.class, () -> notices.markRead(id));
        assertThrows(BusinessException.class, () -> notices.publish(edit));
        assertThrows(BusinessException.class, () -> notices.withdraw(id));
        login(2, 1, "owner");
        assertThrows(BusinessException.class, () -> notices.publish(edit));
        notices.markRead(id);
        notices.markRead(id);
        login(1, 1, "property");
        notices.publish(edit);
        var updated = notices.listNotices().get(0);
        assertEquals(1, updated.read());
        assertTrue(updated.top());
        assertEquals("更新", updated.title());
        notices.publish(new NoticeDto(first.id(), "更新", "公开公告", "正文", true));
        assertEquals(1, notices.publicNotices(1).size());
        assertTrue(notices.publicNotices(2).isEmpty());
        notices.withdraw(id);
        assertTrue(notices.publicNotices(1).isEmpty());
        assertTrue(notices.listNotices().isEmpty());
        assertThrows(BusinessException.class, () -> notices.markRead(id));
    }

    @Test
    void onlyManagerCanAssignLocalActivePropertyStaff() {
        Staff manager = new Staff(1, 10, "经理", "manager");
        Staff operator = new Staff(1, 11, "运营", "operator");
        assertThrows(BusinessException.class, () -> staff.assign(operator, 1, "manager"));
        for (long id : List.of(2L, 3L, 4L)) {
            assertThrows(BusinessException.class, () -> staff.assign(manager, id, "operator"));
        }
        staff.assign(manager, 1, "operator");
        assertEquals("operator", staff.role(1, 1));
        assertEquals("service", staff.role(2, 1));
        staff.assign(manager, 1, "manager");
        assertEquals("manager", staff.role(1, 1));
    }
}
