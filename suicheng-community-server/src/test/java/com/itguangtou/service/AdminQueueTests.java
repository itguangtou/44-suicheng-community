package com.itguangtou.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.itguangtou.MapperFixture;
import com.itguangtou.mapper.HouseMemberMapper;
import com.itguangtou.pojo.entity.HouseMember;
import com.itguangtou.pojo.entity.ShopApplication;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.time.LocalDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AdminQueueTests {
    private final LocalDateTime start = LocalDateTime.of(2026, 3, 1, 9, 0);

    private ShopApplication row(long id, String status, int minute) {
        return new ShopApplication().setId(id).setStatus(status).setSubmittedAt(start.plusMinutes(minute));
    }

    @Test void paymentDoesNotAffectShopApprovalOrder() {
        var rows = List.of(row(8,"pending",3), row(5,"approved",0).setPayState("pending")
                        .setReviewedAt(start).setPayUpdatedAt(start.plusMinutes(2)),
                row(2,"pending",1),row(1,"pending",3),
                row(3,"approved",0).setReviewedAt(start.plusMinutes(4)),
                row(4,"rejected",0).setReviewedAt(start.plusMinutes(4)),
                row(6,"approved",0).setReviewedAt(start.plusMinutes(5)));
        assertEquals(List.of(2L,1L,8L,6L,4L,3L,5L), rows.stream().sorted(AdminQueue.applications())
                .map(ShopApplication::getId).toList());
    }

    public record Fixture(HouseMemberMapper mapper) {}

    @Test void houseResubmissionQueuesAgainBeforePagination() {
        var db = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:queue;MODE=MySQL;DB_CLOSE_DELAY=-1"));
        db.execute("create table tb_house_member(id bigint,created_at int,audit_time int,auth_status int,deleted int default 0)");
        db.execute("create table tb_house_audit_log(member_id bigint,action varchar,created_at int)");
        db.execute("insert into tb_house_member(id,created_at,audit_time,auth_status) values (1,1,2,1),(2,2,null,1),(3,3,9,3),(4,4,8,2),(5,2,null,1)");
        db.execute("insert into tb_house_audit_log values(1,'RESUBMIT',7)");
        var mapper = MapperFixture.service(db, Fixture.class).mapper();
        var query = Wrappers.<HouseMember>lambdaQuery().select(HouseMember::getId);
        mapper.orderForReview(query);
        var results = new java.util.ArrayList<Long>();
        for (int page=1; page<=3; page++) {
            var data = mapper.selectPage(new Page<>(page,2), query);
            assertEquals(5, data.getTotal());
            data.getRecords().forEach(r -> results.add(r.getId()));
        }
        assertEquals(List.of(2L,5L,1L,3L,4L),results);
    }
}
