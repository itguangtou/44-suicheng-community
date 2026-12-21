package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CareService {
    private final JdbcTemplate db;
    public record Profile(String id,String userId,String houseId,String name,LocalDate birth,String ability,String room,
                          String emergencyName,String emergencyPhone,int monthLimit,int visitLimit,LocalDate benefitUntil,
                          boolean collect,boolean share) {}
    public record Consent(String scope,Long delegate,boolean enabled) {}
    public record Reading(String metric,BigDecimal value,boolean flagged,String time) {}
    public record Limit(String metric,BigDecimal lo,BigDecimal hi) {}
    public record Alert(String id,String name,String room,String kind,String note,String resolution,String time) {}
    private static final Set<String> METRICS=Set.of("收缩压","舒张压","心率","血氧","血糖","体温");
    static void check(boolean ok,String msg) { if (!ok) throw new BusinessException(msg); }
    static boolean valid(String value,int size) { return value!=null && !value.isBlank() && value.length()<=size; }
    public void log(long profile,long actor,String action,String detail) {
        db.update("insert into tb_care_log(profile_id,actor,action_name,detail) values(?,?,?,?)",profile,actor,action,detail);
    }
    public boolean member(long community,long user,long house) {
        return !db.queryForList("""
            select m.id from tb_house_member m join tb_house h on h.id=m.house_id and h.deleted=0 and h.community_id=m.community_id
            where m.house_id=? and m.community_id=? and m.user_id=? and m.deleted=0 and m.auth_status=2
            and (m.valid_until is null or m.valid_until>=current_date)
            """,house,community,user).isEmpty();
    }
    private static boolean validId(String id) {
        try { return Long.parseLong(id)>0; }
        catch (NumberFormatException ex) { return false; }
    }
    @Transactional
    public void register(long community,Profile p) {
        check(p.birth!=null && !p.birth.plusYears(60).isAfter(LocalDate.now()) && valid(p.name,40) &&
            valid(p.ability,12) && Set.of("自理","半失能","失能").contains(p.ability) && valid(p.emergencyName,40)
            && valid(p.emergencyPhone,11) && p.emergencyPhone.matches("1[3-9][0-9]{9}") &&
            p.monthLimit>=0 && p.visitLimit>=0,"请核对年龄、能力、紧急联系人和补贴");
        check(validId(p.userId) && validId(p.houseId) && (p.id==null || p.id.isBlank() || validId(p.id)),"请选择有效住户");
        check(member(community,Long.parseLong(p.userId),Long.parseLong(p.houseId)),"请先绑定认证房屋");
        if (p.id==null || p.id.isBlank()) db.update("""
            insert into tb_care_profile(community_id,user_id,house_id,name,birth,ability,emergency_name,emergency_phone,month_limit,visit_limit,benefit_until)
            values(?,?,?,?,?,?,?,?,?,?,?)
            """,community,p.userId,p.houseId,p.name,p.birth,p.ability,p.emergencyName,p.emergencyPhone,p.monthLimit,p.visitLimit,p.benefitUntil);
        else {
            var old=profile(community,Long.parseLong(p.id),true);
            if (!old.emergencyPhone.equals(p.emergencyPhone))
                db.update("update tb_care_grant set enabled=0 where profile_id=? and scope_name='contact'",p.id);
            check(db.update("""
            update tb_care_profile set name=?,birth=?,ability=?,emergency_name=?,emergency_phone=?,month_limit=?,visit_limit=?,benefit_until=?
            where id=? and community_id=? and user_id=? and house_id=?
            """,p.name,p.birth,p.ability,p.emergencyName,p.emergencyPhone,p.monthLimit,p.visitLimit,p.benefitUntil,
            p.id,community,p.userId,p.houseId)==1,"档案与房屋不匹配");
        }
    }

    static final String VALID_GRANT="""
        and ((g.scope_name='contact' and exists(select 1 from tb_user u where u.id=g.delegate_id and u.phone=p.emergency_phone and u.status=1 and u.deleted=0))
        or (g.scope_name<>'contact' and exists(select 1 from tb_house_member m where m.house_id=p.house_id and m.user_id=g.delegate_id
        and m.community_id=p.community_id and m.auth_status=2 and m.deleted=0 and (m.valid_until is null or m.valid_until>=current_date))))
        """;

    public record Grant(String scope,String delegate) {}
    public List<Grant> grants(long community,long actor,long id) {
        check(Long.parseLong(profile(community,id,false).userId)==actor,"仅本人可查看");
        return db.query("select scope_name,delegate_id from tb_care_grant where profile_id=? and enabled=1",
            (r,i)->new Grant(r.getString(1),r.getString(2)),id);
    }

    public List<Profile> profiles(long community,Long actor) {
        return db.query("""
            select p.*,h.full_room from tb_care_profile p join tb_house h on h.id=p.house_id and h.deleted=0
            where p.community_id=?
            """+(actor==null?"":"""
            and (p.user_id=? or exists(select 1 from tb_care_grant g where g.profile_id=p.id and g.delegate_id=? and g.enabled=1
            """+VALID_GRANT+"))")+" order by p.id",(r,i)->{
            boolean full=actor==null || actor==r.getLong("user_id");
            return new Profile(r.getString("id"),full?r.getString("user_id"):"",r.getString("house_id"),r.getString("name"),
                full?r.getDate("birth").toLocalDate():null,r.getString("ability"),r.getString("full_room"),
                full?r.getString("emergency_name"):"",full?r.getString("emergency_phone"):"",
                r.getInt("month_limit"),r.getInt("visit_limit"),r.getObject("benefit_until",LocalDate.class),
                r.getBoolean("collect_health"),r.getBoolean("share_health"));
        },actor==null?new Object[]{community}:new Object[]{community,actor,actor});
    }

    Profile profile(long community,long id,boolean lock) {
        if (lock) check(!db.queryForList("select id from tb_care_profile where community_id=? and id=? for update",
            community,id).isEmpty(),"档案不存在");
        return profiles(community,null).stream().filter(p->Long.parseLong(p.id)==id).findFirst()
            .orElseThrow(()->new BusinessException("档案不存在"));
    }
    boolean allowed(long profile,long actor,String scope) {
        return !db.queryForList("select g.profile_id from tb_care_grant g join tb_care_profile p on p.id=g.profile_id where g.profile_id=? and g.delegate_id=? and g.scope_name=? and g.enabled=1 "+VALID_GRANT,
            profile,actor,scope).isEmpty();
    }
    @Transactional
    public void consent(long community,long user,long id,Consent c) {
        var p=profile(community,id,true);
        check(Long.parseLong(p.userId)==user,"仅本人可修改授权");
        if ("collect".equals(c.scope)) {
            db.update("update tb_care_profile set collect_health=? where id=?",c.enabled,id);
            if (!c.enabled) {
                db.update("update tb_care_profile set share_health=0 where id=?",id);
                db.update("update tb_care_grant set enabled=0 where profile_id=? and scope_name='health'",id);
            }
        } else if ("property".equals(c.scope)) {
            check(!c.enabled || p.collect,"请先授权采集");
            db.update("update tb_care_profile set share_health=? where id=?",c.enabled,id);
        } else {
            check(c.delegate!=null && c.delegate!=user && Set.of("health","booking","contact","confirm").contains(c.scope),"请选择有效授权对象及范围");
            if (c.enabled) {
                check(!"health".equals(c.scope)||p.collect,"请先授权采集");
                if ("contact".equals(c.scope)) {
                    check(!db.queryForList("select id from tb_user where id=? and phone=? and status=1 and deleted=0",
                        c.delegate,p.emergencyPhone).isEmpty(),"账号与登记紧急联系人不匹配");
                } else check(member(community,c.delegate,Long.parseLong(p.houseId)),"家属需先绑定同一房屋");
            }
            db.update("delete from tb_care_grant where profile_id=? and delegate_id=? and scope_name=?",id,c.delegate,c.scope);
            db.update("insert into tb_care_grant values(?,?,?,?)",id,c.delegate,c.scope,c.enabled);
        }
        log(id,user,c.scope,(c.enabled?"授权":"撤销")+Objects.toString(c.delegate,""));
    }

    @Transactional
    public void erase(long community,long actor,long id) {
        var p=profile(community,id,true);
        check(Long.parseLong(p.userId)==actor && !p.collect,"请本人先撤销采集");
        db.update("delete from tb_health_reading where profile_id=?",id);
        db.update("delete from tb_care_alert where profile_id=? and kind='health'",id);
        log(id,actor,"erase","本人清除健康记录");
    }

    @Transactional
    public void limit(long community,Limit l) {
        check(METRICS.contains(l.metric) && l.lo!=null && l.hi!=null && l.lo.compareTo(l.hi)<0,"请检查预警范围");
        db.update("delete from tb_health_limit where community_id=? and metric=?",community,l.metric);
        db.update("insert into tb_health_limit values(?,?,?,?)",community,l.metric,l.lo,l.hi);
    }

    @Transactional
    public void record(long community,long actor,long id,Reading r) {
        var p=profile(community,id,true);
        check(p.collect && Long.parseLong(p.userId)==actor,"需本人单独授权采集");
        check(r.metric!=null && METRICS.contains(r.metric) && r.value!=null && r.value.signum()>0 && r.value.scale()<=2,"指标或数值无效");
        var limits=db.query("select lo,hi from tb_health_limit where community_id=? and metric=?",
            (rs,i)->new Limit(r.metric,rs.getBigDecimal(1),rs.getBigDecimal(2)),community,r.metric);
        boolean flagged=limits.stream().anyMatch(l->r.value.compareTo(l.lo)<0 || r.value.compareTo(l.hi)>0);
        db.update("insert into tb_health_reading(profile_id,metric,reading,flagged) values(?,?,?,?)",id,r.metric,r.value,flagged);
        if (flagged) alert(id,"health",r.metric+"超过已配置的提醒范围");
        log(id,actor,"record",r.metric);
    }

    @Transactional
    public List<Reading> readings(long community,long actor,long id,boolean staff,int days) {
        var p=profile(community,id,true);
        boolean self=!staff && Long.parseLong(p.userId)==actor;
        check(self || (p.collect && (staff ? p.share : allowed(id,actor,"health"))),"未获健康档案查看授权");
        check(days==7 || days==30,"仅支持近 7 或 30 天");
        log(id,actor,staff?"staff-read":"read","近 "+days+" 天");
        return db.query("""
            select metric,reading,flagged,created_at from tb_health_reading where profile_id=? and created_at>=?
            order by id desc
            """,(r,i)->new Reading(r.getString(1),r.getBigDecimal(2),r.getBoolean(3),r.getString(4)),id,LocalDateTime.now().minusDays(days));
    }

    void alert(long id,String kind,String note) {
        db.update("insert into tb_care_alert(profile_id,kind,note) values(?,?,?)",id,kind,note);
    }
    public void sos(long community,long actor,long id) {
        var p=profile(community,id,false);
        check(Long.parseLong(p.userId)==actor || allowed(id,actor,"booking"),"无权代为呼叫");
        alert(id,"sos","请求物业值班人员联系");
    }
    public List<Alert> alerts(long community) {
        return db.query("""
            select a.*,p.name,h.full_room from tb_care_alert a join tb_care_profile p on p.id=a.profile_id
            join tb_house h on h.id=p.house_id where p.community_id=? and
            (a.kind<>'health' or (p.share_health=1 and p.collect_health=1)) order by a.id desc
            """,(r,i)->new Alert(r.getString("id"),r.getString("name"),r.getString("full_room"),r.getString("kind"),
                r.getString("note"),r.getString("resolution"),r.getString("created_at")),community);
    }
    public void handle(long community,long actor,long id,String note) {
        check(valid(note,200),"请填写处置记录");
        check(db.update("""
            update tb_care_alert set resolution=?,handled_at=current_timestamp where id=? and handled_at is null and
            profile_id in (select id from tb_care_profile where community_id=? and (tb_care_alert.kind<>'health' or (share_health=1 and collect_health=1)))
            """,actor+" · "+note,id,community)==1,"事件已处理或不可见");
    }
}
