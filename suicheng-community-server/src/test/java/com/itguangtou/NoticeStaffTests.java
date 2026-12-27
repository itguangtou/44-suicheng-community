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
    @Autowired com.itguangtou.mapper.SysUserMapper employees;
    @Autowired com.itguangtou.service.StaffWechatService bindings;
    @Autowired MarketingStaffService staff;

    @BeforeAll
    static void schema(@Autowired JdbcTemplate db) throws Exception {
        String operations = Files.readString(Path.of("../doc/sql/08_operations.sql"));
        db.execute(operations.substring(operations.indexOf("CREATE TABLE IF NOT EXISTS tb_announcement ")));
        db.execute(Files.readString(Path.of("../doc/sql/09_marketing.sql")));
        db.execute(Files.readString(Path.of("../doc/sql/17_staff_wechat.sql")));
        db.execute("create table tb_announcement_remind(id bigint auto_increment primary key, community_id bigint not null, notice_id bigint not null, operator_id bigint not null, operator_name varchar(64), channel varchar(20), target_houses int, sent_count int, skipped_count int, note varchar(255), created_at varchar(32))");
        db.execute("create table tb_announcement_category(id bigint auto_increment primary key, community_id bigint not null, name varchar(30) not null, sort_order int default 0, status int default 1, is_public int default 0, created_at varchar(32), updated_at varchar(32))");
        db.execute("insert into tb_announcement_category(community_id,name,sort_order,status,is_public) values (1,'停水停电',10,1,0),(1,'公开公告',50,1,1)");
        db.execute("create table tb_community(id bigint primary key, name varchar(64), address varchar(255), manager_name varchar(64), manager_phone varchar(20), service_time varchar(64), status int, remark varchar(255))");
        db.execute("insert into tb_community values (1,'荷香东苑','建宁县','陈经理','0598-3980000','08:00-20:00',1,''),(2,'清风苑','建宁县','林经理','0598-3980001','08:00-20:00',1,'')");
        db.execute("create table tb_house(id bigint primary key, community_id bigint, owner_phone varchar(20), deleted int default 0)");
        db.execute("insert into tb_house values (301,1,'13800001111',0),(302,1,'13800002222',0),(303,1,'',0),(304,1,'13800009999',1)");
        db.execute("create table tb_house_member(id bigint primary key, community_id bigint, house_id bigint, user_id bigint, phone varchar(20), auth_status int, deleted int default 0)");
        db.execute("insert into tb_house_member values (401,1,301,2,'13800001111',2,0),(402,1,301,5,'13800001112',2,0),(403,1,302,6,'13900002222',2,0)");
        db.execute("create table tb_sys_user(id bigint primary key, community_id bigint, real_name varchar(50), role_code int, status int, deleted int)");
        db.execute("insert into tb_sys_user values (11,1,'工程师',5,1,0),(12,1,'客服',3,1,0),(13,2,'工程师',5,1,0)");
        db.execute("create table tb_user(id bigint primary key, community_id bigint, role int, deleted int)");
        db.execute("insert into tb_user values (1,1,3,0),(2,1,1,0),(3,2,3,0),(4,1,3,1),(5,1,1,0),(6,1,1,0)");
        db.execute("alter table tb_user add (real_name varchar(30), nickname varchar(30) default '测试', openid varchar(30) default 'wx', phone varchar(30), agreed_terms int default 1, status int default 1)");
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void directBinding(@Autowired JdbcTemplate db) {
        UserContext.set(new UserContext.LoginUser(10L,1L,"PC","manager","经理",List.of()));
        assertTrue(bindings.search("测试",1).getRecords().stream().noneMatch(r -> r.bound()));
        assertThrows(BusinessException.class, () -> bindings.bind(11,3));
        assertThrows(BusinessException.class, () -> bindings.bind(13,2));
        bindings.bind(11,2);
        var user = new com.itguangtou.pojo.entity.User();
        user.setId(2L);
        user.setCommunityId(1L);
        assertEquals("repair",bindings.employee(user).getRoleCode().getValue());
        assertTrue(bindings.search("测试",1).getRecords().stream().anyMatch(r -> r.bound()));
        assertThrows(BusinessException.class, () -> bindings.bind(12,2));
        assertThrows(BusinessException.class, () -> bindings.bind(11,1));
        var change = new com.itguangtou.pojo.entity.SysUser();
        change.setId(11L);
        change.setStatus(com.itguangtou.enums.EnableStatusEnum.DISABLED);
        employees.updateById(change);
        assertNull(bindings.employee(user));
        long id = db.queryForObject("select id from tb_staff_wechat where staff_id=11",Long.class);
        bindings.unbind(11,id);
        assertNull(bindings.employee(user));
        bindings.bind(12,2);
        assertThrows(BusinessException.class, () -> bindings.unbind(12,id));
        assertEquals("service",bindings.employee(user).getRoleCode().getValue());
        assertEquals(1,db.queryForObject("select role from tb_user where id=2",Integer.class));
        login(1,1,"property");
        assertThrows(BusinessException.class, () -> bindings.search("测试",1));
        assertThrows(BusinessException.class, () -> notices.publish(new NoticeDto(null,"测试","通知","正文",false)));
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
        login(1, 1, "manager");
        notices.publish(new NoticeDto(null, "公告", "通知", "正文", false));
        var first = notices.listNotices().get(0);
        // 所有在架公告默认未登录也可浏览（按小区隔离）
        assertEquals(1, notices.publicNotices(1).size());
        assertTrue(notices.publicNotices(2).isEmpty());
        // 小区 1 有效房屋共 3 户（301/302/303，304 为逻辑删除）
        assertEquals(3, first.total());
        assertEquals(0, first.read());
        assertEquals("0598-3980000", first.servicePhone());
        assertEquals(0, first.remindCount());
        long id = Long.parseLong(first.id());
        NoticeDto edit = new NoticeDto(first.id(), "更新", "通知", "正文", true);
        login(3, 2, "manager");
        assertTrue(notices.listNotices().isEmpty());
        assertThrows(BusinessException.class, () -> notices.markRead(id));
        assertThrows(BusinessException.class, () -> notices.publish(edit));
        assertThrows(BusinessException.class, () -> notices.withdraw(id));
        assertThrows(BusinessException.class, () -> notices.remind(id, "跨小区越权"));

        // 游客(user=1 未绑定房屋)阅读不计入已读户数
        login(1, 1, "guest");
        notices.markRead(id);
        // 301 户两名已认证成员(user=2 和 user=5)都阅读，按户去重仍计 1 户
        login(2, 1, "owner");
        assertThrows(BusinessException.class, () -> notices.publish(edit));
        notices.markRead(id);
        notices.markRead(id);
        login(5, 1, "owner");
        notices.markRead(id);

        login(1, 1, "manager");
        notices.publish(edit);
        var updated = notices.listNotices().get(0);
        assertEquals(1, updated.read());
        assertEquals(3, updated.total());
        assertTrue(updated.top());
        assertEquals("更新", updated.title());

        // 二次提醒（模拟短信推送）：未读户为 302(有手机号) 和 303(无手机号) -> targetHouses=2, sentCount=1, skippedCount=1
        var remind = notices.remind(id, "紧急停水二次提醒");
        assertTrue(remind.simulated());
        assertEquals(2, remind.targetHouses());
        assertEquals(1, remind.sentCount());
        assertEquals(1, remind.skippedCount());
        assertEquals(1, notices.listReminds(id).size());
        assertEquals(1, notices.listNotices().get(0).remindCount());

        notices.publish(new NoticeDto(first.id(), "更新", "公开公告", "正文", true));
        var pub = notices.publicNotices(1);
        assertEquals(1, pub.size());
        assertEquals("0598-3980000", pub.get(0).servicePhone());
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

    @Test
    @org.springframework.transaction.annotation.Transactional
    void categoryManagement() {
        login(1, 1, "manager");
        var created = notices.saveCategory(new NoticeService.NoticeCategoryDto(null, "电梯维保", 15, true, false));
        assertEquals("电梯维保", created.name());
        assertThrows(BusinessException.class,
                () -> notices.saveCategory(new NoticeService.NoticeCategoryDto(null, "电梯维保", 20, true, false)));

        notices.publish(new NoticeDto(null, "3栋电梯检修", "电梯维保", "周三上午检修", false));
        long catId = Long.parseLong(created.id());
        assertThrows(BusinessException.class, () -> notices.deleteCategory(catId));

        var renamed = notices.saveCategory(new NoticeService.NoticeCategoryDto(created.id(), "电梯安全", 15, true, true));
        assertEquals(1, renamed.noticeCount());
        assertTrue(notices.publicNotices(1).stream().anyMatch(n -> "电梯安全".equals(n.type())));

        notices.toggleCategoryStatus(catId, false);
        assertTrue(notices.listCategories(false).stream().noneMatch(c -> c.id().equals(created.id())));
        assertTrue(notices.listCategories(true).stream().anyMatch(c -> c.id().equals(created.id())));

        var emptyCat = notices.saveCategory(new NoticeService.NoticeCategoryDto(null, "临时分类", 99, true, false));
        notices.deleteCategory(Long.parseLong(emptyCat.id()));
        assertTrue(notices.listCategories(true).stream().noneMatch(c -> c.id().equals(emptyCat.id())));
    }
}
