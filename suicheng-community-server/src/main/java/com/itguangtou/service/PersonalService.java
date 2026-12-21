package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PersonalService {
    private final JdbcTemplate db;

    public record Address(Long id, String recipient, String phone, String detail, String tag, boolean primary) {}
    public record Application(Long id, String shop, String contact, String phone, String location,
                              String license, boolean agreed, String status, String reason) {}

    private void lockUser(long user) {
        if (db.queryForList("select id from tb_user where id=? for update", user).isEmpty())
            throw new BusinessException("用户不存在");
    }

    private static String text(String value, int max) {
        if (value == null || value.isBlank() || value.strip().length() > max)
            throw new BusinessException("请检查必填信息和长度");
        return value.strip();
    }

    private static String phone(String value) {
        if (value == null || !value.matches("1[3-9][0-9]{9}")) throw new BusinessException("请填写有效手机号");
        return value;
    }

    public List<Address> addresses(long user) {
        return db.query("select * from tb_delivery_address where user_id=? order by preferred desc,id desc",
            (rs,i) -> new Address(rs.getLong("id"), rs.getString("recipient"), rs.getString("phone"),
                rs.getString("detail"), rs.getString("tag"), rs.getBoolean("preferred")), user);
    }

    @Transactional
    public void save(long user, Address a) {
        lockUser(user);
        String tag = a.tag == null || a.tag.isBlank() ? "" : text(a.tag, 10);
        String name = text(a.recipient, 30), detail = text(a.detail, 200), mobile = phone(a.phone);
        Integer preferred = a.primary || addresses(user).isEmpty() ? 1 : null;
        if (preferred != null)
            db.update("update tb_delivery_address set preferred=null where user_id=? and preferred=1", user);
        if (a.id == null) {
            db.update("insert into tb_delivery_address(user_id,recipient,phone,detail,tag,preferred) values(?,?,?,?,?,?)",
                user,name,mobile,detail,tag,preferred);
        } else if (db.update("update tb_delivery_address set recipient=?,phone=?,detail=?,tag=?,preferred=? where user_id=? and id=?",
                name,mobile,detail,tag,preferred,user,a.id) != 1) {
            throw new BusinessException("地址不存在");
        }
    }

    @Transactional
    public void remove(long user, long id) {
        lockUser(user);
        if (db.update("delete from tb_delivery_address where user_id=? and id=?",user,id) != 1)
            throw new BusinessException("地址不存在");
    }

    public List<Application> applications(long community, Long user) {
        String query = "select * from tb_shop_application where community_id=?";
        return db.query(query + (user == null ? "" : " and user_id=?") + " order by submitted_at desc",
            (r,i) -> new Application(r.getLong("id"),r.getString("shop"),r.getString("contact"),r.getString("phone"),
                r.getString("location"),r.getString("license"),true,r.getString("status"),r.getString("reason")),
            user == null ? new Object[]{community} : new Object[]{community,user});
    }

    @Transactional
    public void submit(long community, long user, Application a) {
        if (!a.agreed || a.license == null || !a.license.matches("/api/uploads/[0-9]{8}/[a-fA-F0-9]{32}[.](jpg|jpeg|png|webp)"))
            throw new BusinessException("请上传营业执照并确认入驻须知");
        String shop = text(a.shop,80), contact = text(a.contact,30), location = text(a.location,200), mobile = phone(a.phone);
        lockUser(user);
        if (applications(community, user).isEmpty()) {
            db.update("insert into tb_shop_application(shop,contact,phone,location,license,community_id,user_id) values(?,?,?,?,?,?,?)",
                shop,contact,mobile,location,a.license,community,user);
        } else if (db.update("""
            update tb_shop_application set shop=?,contact=?,phone=?,location=?,license=?,status='pending',
            reason='',submitted_at=current_timestamp,reviewer_id=null,reviewed_at=null
            where community_id=? and user_id=? and status='rejected'
            """, shop,contact,mobile,location,a.license,community,user) != 1)
            throw new BusinessException("申请已提交，不能重复提交");
    }

    @Transactional
    public void review(long community, long reviewer, long id, boolean approve, String reason) {
        if (db.update("""
            update tb_shop_application set status=?,reason=?,reviewer_id=?,reviewed_at=current_timestamp
            where community_id=? and id=? and status='pending'
            """, approve ? "approved" : "rejected", approve ? "" : text(reason,255),reviewer,community,id) != 1)
            throw new BusinessException("申请不存在或已审核");
    }
}
