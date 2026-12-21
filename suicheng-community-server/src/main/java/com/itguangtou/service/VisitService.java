package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import static com.itguangtou.service.CareService.*;

@Service
@RequiredArgsConstructor
public class VisitService {
    private final JdbcTemplate db;
    private final CareService care;
    public record Item(String id,String category,String name,int price,int minutes,int capacity,String levels,boolean risky,boolean enabled) {}
    public record Worker(String id,String name,String gender,String skills,String qualification,int workload) {}
    public record Booking(long itemId,Long profileId,Long houseId,LocalDateTime slot,String remark,boolean benefit) {}
    public record Command(String action,Long workerId,String note,Integer stars,String photo) {}
    public record Visit(String id,String name,String category,String room,String profileId,String person,String scheduled,
                        String state,String staff,int price,int benefit,boolean risky,boolean selfOk,boolean contactOk,
                        Integer stars,String complaint,String remark,List<Trace> events) {}
    public record Trace(String note,String time,String photo) {}

    public List<Item> items(long community) {
        return db.query("select * from tb_visit_service where community_id=? order by category,id",
            (r,i)->new Item(r.getString("id"),r.getString("category"),r.getString("name"),r.getInt("price"),
                r.getInt("duration_minutes"),r.getInt("capacity"),r.getString("levels"),r.getBoolean("risky"),r.getBoolean("enabled")),community);
    }
    public void save(long community,Item p) {
        check(valid(p.category,16) && Set.of("上门服务","助餐","助洁","助浴","助医","健康监测","助行代办","助急慰藉").contains(p.category)
            && valid(p.name,64) && p.price>=0 && p.capacity>0 && p.minutes>0 && p.minutes<=720 && valid(p.levels,64),"请检查服务项目和容量");
        boolean risk=p.risky || "助浴".equals(p.category) || "助医".equals(p.category) || p.name.contains("协助进食");
        if (p.id==null || p.id.isBlank())
            db.update("""
                insert into tb_visit_service(category,name,price,duration_minutes,capacity,levels,risky,enabled,community_id)
                values(?,?,?,?,?,?,?,?,?)
                """,p.category,p.name,p.price,p.minutes,p.capacity,p.levels,risk,p.enabled,community);
        else check(db.update("""
            update tb_visit_service set name=?,price=?,duration_minutes=?,capacity=?,levels=?,risky=?,enabled=?
            where id=? and community_id=? and category=?
            """,p.name,p.price,p.minutes,p.capacity,p.levels,risk,p.enabled,p.id,community,p.category)==1,"服务不存在或分类已修改");
    }
    public void worker(long community,Worker w) {
        check(valid(w.name,40)&&valid(w.gender,8)&&valid(w.skills,120)&&valid(w.qualification,80),"请填写人员和资质");
        db.update("insert into tb_care_staff(community_id,name,gender,skills,qualification) values(?,?,?,?,?)",
            community,w.name,w.gender,w.skills,w.qualification);
    }
    public List<Worker> workers(long community) {
        return db.query("""
            select w.*,(select count(*) from tb_visit v where v.staff_id=w.id and v.status in ('assigned','serving')) workload
            from tb_care_staff w where w.community_id=? and enabled=1 order by workload,id
            """,(r,i)->new Worker(r.getString("id"),r.getString("name"),r.getString("gender"),r.getString("skills"),
                r.getString("qualification"),r.getInt("workload")),community);
    }
    private void event(String id,long actor,String action,String note,String photo) {
        if (photo!=null && !photo.isBlank()) check(photo.matches("/api/uploads/[0-9]{8}/[a-fA-F0-9]{32}[.](jpg|jpeg|png|webp)"),"照片无效");
        db.update("insert into tb_visit_event(visit_id,actor,action_name,note,photo) values(?,?,?,?,?)",id,actor,action,note,photo);
    }

    @Transactional
    public String book(long community,long actor,Booking b) {
        check(b.slot!=null && b.slot.isAfter(LocalDateTime.now()) && b.slot.getMinute()==0 && b.slot.getSecond()==0
            && b.slot.getNano()==0 && b.slot.getHour()>=8 && b.slot.getHour()<=18,"请选择未来有效的整点时段");
        check(b.remark==null || b.remark.length()<=200,"备注过长");
        check(!db.queryForList("select id from tb_visit_service where id=? and community_id=? and enabled=1 for update",b.itemId,community).isEmpty(),"项目未开放");
        var item=items(community).stream().filter(v->v.id.equals(String.valueOf(b.itemId))).findFirst().orElseThrow();
        boolean regular="上门服务".equals(item.category);
        check(regular==(b.profileId==null),"服务对象错误");
        int benefit=0;
        long house;
        if (!regular) {
            var profile=care.profile(community,b.profileId,true);
            check(actor==Long.parseLong(profile.userId()) || care.allowed(b.profileId,actor,"booking"),"家属未获预约授权");
            check(Arrays.asList(item.levels.split(",")).contains(profile.ability()),"当前能力等级不适用");
            house=Long.parseLong(profile.houseId());
            check(care.member(community,Long.parseLong(profile.userId()),house),"房屋授权已失效");
            if (b.benefit && profile.benefitUntil()!=null && !profile.benefitUntil().isBefore(b.slot.toLocalDate())) {
                var month=b.slot.toLocalDate().withDayOfMonth(1);
                long used=db.queryForObject("""
                    select coalesce(sum(benefit),0) from tb_visit where profile_id=? and scheduled_at>=? and scheduled_at<?
                    and status not in ('closed','aborted')
                    """,Long.class,b.profileId,month,month.plusMonths(1));
                benefit=(int)Math.min(Math.min(item.price,profile.visitLimit()),Math.max(0L,profile.monthLimit()-used));
            }
        } else {
            check(b.houseId!=null && care.member(community,actor,b.houseId),"请先认证房屋");
            house=b.houseId;
        }
        var starts=db.queryForList("""
            select scheduled_at from tb_visit where service_id=? and status not in ('closed','aborted')
            and scheduled_at>? and scheduled_at<?
            """,LocalDateTime.class,b.itemId,b.slot.minusMinutes(item.minutes),b.slot.plusMinutes(item.minutes));
        check(starts.size()<item.capacity,"预约时段已满");
        String id=UUID.randomUUID().toString().replace("-","");
        String state=item.price>benefit?"unpaid":"pending";
        db.update("""
            insert into tb_visit(id,community_id,profile_id,house_id,booked_by,service_id,category,name,scheduled_at,
            duration_minutes,price,benefit,risky,remark,status) values(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """,id,community,b.profileId,house,actor,b.itemId,item.category,item.name,b.slot,item.minutes,item.price,benefit,
            item.risky,b.remark==null?"":b.remark,state);
        event(id,actor,"book",state.equals("pending")?"已预约，等待调度":"订单待付款，30 分钟后自动关闭",null);
        return id;
    }

    public List<Visit> list(long community,Long user) {
        String scope=user==null?"":"""
            and ((v.profile_id is null and v.booked_by=?) or p.user_id=? or exists(
            select 1 from tb_care_grant g where g.profile_id=p.id and g.enabled=1 and g.delegate_id=?
            and g.scope_name in ('booking','confirm','contact')
            """+VALID_GRANT+"))";
        return db.query("""
            select v.*,p.name person,h.full_room,w.name staff from tb_visit v join tb_house h on v.house_id=h.id
            left join tb_care_profile p on v.profile_id=p.id left join tb_care_staff w on w.id=v.staff_id
            where v.community_id=?
            """+scope+" order by v.created_at desc",(r,i)->{
            String id=r.getString("id");
            var events=db.query("select note,created_at,photo from tb_visit_event where visit_id=? order by id",
                (e,j)->new Trace(e.getString(1),e.getString(2),e.getString(3)),id);
            return new Visit(id,r.getString("name"),r.getString("category"),r.getString("full_room"),r.getString("profile_id"),
                r.getString("person"),r.getString("scheduled_at"),r.getString("status"),r.getString("staff"),
                r.getInt("price"),r.getInt("benefit"),r.getBoolean("risky"),r.getBoolean("self_ok"),r.getBoolean("contact_ok"),
                r.getObject("stars",Integer.class),r.getString("complaint"),r.getString("remark"),events);
        },user==null?new Object[]{community}:new Object[]{community,user,user,user});
    }

    @Transactional
    public void action(long community,long actor,boolean staff,String id,Command cmd) {
        check(!db.queryForList("select id from tb_visit where id=? and community_id=? for update",id,community).isEmpty(),"工单不存在");
        var v=list(community,staff?null:actor).stream().filter(t->t.id.equals(id)).findFirst()
            .orElseThrow(()->new BusinessException("无权处理工单"));
        Long profile=v.profileId==null?null:Long.valueOf(v.profileId);
        String a=cmd.action;
        String text;
        if (staff && "assign".equals(a) && Set.of("pending","assigned").contains(v.state)) {
            check(!db.queryForList("select id from tb_care_staff where id=? and community_id=? and enabled=1 for update",
                cmd.workerId,community).isEmpty(),"请指定工作人员");
            var w=workers(community).stream().filter(row->row.id.equals(String.valueOf(cmd.workerId))).findFirst().orElseThrow();
            check(Arrays.asList(w.skills.split(",")).contains(v.category),"人员不具备对应资质");
            var time=db.queryForObject("select scheduled_at from tb_visit where id=?",LocalDateTime.class,id);
            var end=time.plusMinutes(db.queryForObject("select duration_minutes from tb_visit where id=?",Integer.class,id));
            var busy=db.query("""
                select scheduled_at,duration_minutes from tb_visit where staff_id=? and id<>? and status in ('assigned','serving')
                and scheduled_at<?
                """,(r,i)->r.getTimestamp(1).toLocalDateTime().plusMinutes(r.getInt(2)),cmd.workerId,id,end);
            check(busy.stream().noneMatch(t->t.isAfter(time)),"人员排班冲突");
            db.update("update tb_visit set staff_id=?,status='assigned' where id=?",cmd.workerId,id);
            text="已派给"+w.name;
        } else if (staff && "start".equals(a) && v.state.equals("assigned")) {
            db.update("update tb_visit set started_at=current_timestamp,status='serving' where id=?",id);
            text="服务签到";
        } else if (staff && "finish".equals(a) && v.state.equals("serving")) {
            db.update("update tb_visit set finished_at=current_timestamp,status='delivered' where id=?",id);
            text="服务签退，等待确认";
        } else if (staff && "abort".equals(a) && Set.of("assigned","serving").contains(v.state)) {
            check(valid(cmd.note,200),"请填写异常原因");
            db.update("update tb_visit set status='aborted' where id=?",id);
            text="异常中止："+cmd.note;
            if (profile!=null) care.alert(profile,"interrupted",text);
        } else if (staff && "inspect".equals(a)) {
            check(valid(cmd.note,200),"请填写抽查记录");
            text="物业复核："+cmd.note;
        } else if (!staff && "confirm".equals(a) && v.state.equals("delivered")) {
            boolean self=profile==null || Long.parseLong(care.profile(community,profile,true).userId())==actor;
            boolean proxy=profile!=null && care.allowed(profile,actor,"confirm");
            boolean contact=profile!=null && care.allowed(profile,actor,"contact");
            check(self || proxy || (v.risky && contact),"未获确认授权");
            check(proxy || (self && !v.selfOk) || (contact && !v.contactOk),"已确认，请等待另一方");
            boolean complete=profile==null || proxy || !v.risky || ((v.selfOk || self) && (v.contactOk || contact));
            db.update("update tb_visit set self_ok=?,contact_ok=?,status=?,confirmed_at=? where id=?",
                v.selfOk||self,v.contactOk||contact,complete?"completed":"delivered",complete?LocalDateTime.now():null,id);
            text=(self?"本人":proxy?"授权家属":"紧急联系人")+"已确认"+(complete?"，服务完成":"，等待另一方确认");
        } else if (!staff && "rate".equals(a) && v.state.equals("completed") && v.stars==null) {
            check(cmd.stars!=null && cmd.stars>=1 && cmd.stars<=5,"评分无效");
            db.update("update tb_visit set stars=? where id=?",cmd.stars,id);
            text="服务评分 "+cmd.stars+" 星";
        } else if (!staff && "complain".equals(a)) {
            check(valid(cmd.note,200),"请填写投诉内容");
            db.update("update tb_visit set complaint=? where id=?",cmd.note,id);
            text="投诉："+cmd.note;
        } else throw new BusinessException("工单状态已变化或不允许该操作");
        event(id,actor,a,text,cmd.photo);
    }

    @Transactional
    public void expire() {
        var now=LocalDateTime.now();
        db.update("update tb_visit set status='closed' where status='unpaid' and created_at<=?",now.minusMinutes(30));
        db.update("""
            update tb_visit set status='completed',confirmed_at=? where profile_id is null
            and status='delivered' and finished_at<=?
            """,now,now.minusHours(24));
    }
}
