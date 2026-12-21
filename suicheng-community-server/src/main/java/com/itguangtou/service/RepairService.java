package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@RequiredArgsConstructor
public class RepairService {
    private final JdbcTemplate db;
    public record Form(Long houseId, String area, String type, String desc, String expect, List<String> photoUrls) {}
    public record Action(String action, Long workerId, String note, Integer score) {}
    public record Worker(String id, String name, String phone, String skill, int load) {}
    public record Event(String text,String time) {}
    public record Ticket(String id,String room,String area,String areaText,String type,String desc,String expect,
                         String status,String statusText,String worker,String phone,List<String> photoUrls,int photos,
                         String createTime,String finishedAt,Integer score,boolean disputed,boolean visited,List<Event> timeline) {}
    private static final Map<String,String> LABELS = Map.of("pending","待派单","assigned","已派单","serving","处理中","completed","已完工");

    private static String required(String value,int limit) {
        if (value==null || value.isBlank() || value.length()>limit) throw new BusinessException("请检查必填信息和长度");
        return value.strip();
    }
    private void log(long id,long actor,String side,String action,String text) {
        db.update("insert into tb_repair_event(repair_id,actor,actor_type,action_name,note) values(?,?,?,?,?)",
            id,actor,side,action,text);
    }

    @Transactional
    public void submit(long user, Form f) {
        var scopes = db.queryForList("""
            select h.community_id from tb_house h join tb_house_member m on m.house_id=h.id and m.community_id=h.community_id
            where h.id=? and h.deleted=0 and m.user_id=? and m.auth_status=2 and m.deleted=0
            and (m.valid_until is null or m.valid_until>=current_date)
            """,Long.class,f.houseId,user);
        if (scopes.isEmpty()) throw new BusinessException("请先认证报修房屋");
        if (!"indoor".equals(f.area) && !"public".equals(f.area)) throw new BusinessException("报修区域无效");
        List<String> urls = f.photoUrls==null ? List.of() : f.photoUrls;
        if (urls.size()>3 || urls.stream().anyMatch(u -> u==null || !u.matches("/api/uploads/[0-9]{8}/[a-fA-F0-9]{32}[.](png|jpg|jpeg|webp)")))
            throw new BusinessException("请重新上传报修照片");
        var key = new org.springframework.jdbc.support.GeneratedKeyHolder();
        db.update(conn -> {
            var ps = conn.prepareStatement("""
                insert into tb_repair(community_id,user_id,house_id,area,category,description,expected,images)
                values(?,?,?,?,?,?,?,?)
                """,new String[]{"id"});
            ps.setLong(1,scopes.get(0)); ps.setLong(2,user); ps.setLong(3,f.houseId);
            ps.setString(4,f.area); ps.setString(5,required(f.type,30)); ps.setString(6,required(f.desc,500));
            ps.setString(7,required(f.expect,60)); ps.setString(8,String.join(",",urls));
            return ps;
        },key);
        log(Objects.requireNonNull(key.getKey()).longValue(),user,"MP","submit","业主提交报修");
    }

    public List<Worker> workers(long community) {
        return db.query("""
            select w.*, (select count(*) from tb_repair r where r.worker_id=w.id and r.status<>'completed') workload
            from tb_repair_worker w where community_id=? order by workload,id
            """, (r,i)->new Worker(r.getString("id"),r.getString("name"),r.getString("phone"),r.getString("skill"),r.getInt("workload")),community);
    }

    public void addWorker(long community,Worker w) {
        if (w.phone==null || !w.phone.matches("1[3-9][0-9]{9}")) throw new BusinessException("手机号有误");
        db.update("insert into tb_repair_worker(community_id,name,skill,phone) values(?,?,?,?)",
            community,required(w.name,40),required(w.skill,40),w.phone);
    }

    public List<Ticket> list(long scope, boolean staff) {
        String filter = staff ? "r.community_id=?" : "r.user_id=?";
        Map<Long,List<Event>> events = new HashMap<>();
        db.query("select e.* from tb_repair_event e join tb_repair r on r.id=e.repair_id where "+filter+" order by e.id",
            r -> { events.computeIfAbsent(r.getLong("repair_id"),k -> new ArrayList<>())
                .add(new Event(r.getString("note"),r.getString("created_at"))); },scope);
        return db.query("""
            select r.*,h.full_room,w.name,w.phone from tb_repair r join tb_house h on h.id=r.house_id
            left join tb_repair_worker w on w.id=r.worker_id where
            """+filter+" order by r.id desc", (r,i)->{
            var images = r.getString("images");
            List<String> urls = images.isEmpty()? List.of() : Arrays.asList(images.split(","));
            String status = r.getString("status"), area = r.getString("area");
            return new Ticket(r.getString("id"),r.getString("full_room"),area,"indoor".equals(area)?"户内":"公共区域",
                r.getString("category"),r.getString("description"),r.getString("expected"),
                "assigned".equals(status)?"serving":status,LABELS.get(status),r.getString("name"),r.getString("phone"),
                urls,urls.size(),r.getString("created_at"),r.getString("finished_at"),r.getObject("score",Integer.class),
                r.getBoolean("disputed"),r.getBoolean("visited"),events.getOrDefault(r.getLong("id"),List.of()));
        },scope);
    }

    @Transactional
    public void act(long id, long actor, String side, Long community, Action a) {
        boolean staff = community!=null;
        var statuses = db.queryForList("select status from tb_repair where id=? and "+
            (staff ? "community_id" : "user_id")+"=? for update",String.class,id,staff ? community : actor);
        if (statuses.isEmpty()) throw new BusinessException("工单不存在");
        String status = statuses.get(0);
        boolean done = status.equals("completed");
        String action = required(a.action,20);
        String message;
        if (action.equals("urge") && !done) {
            message = staff ? "物业催办" : "业主催办";
        } else if (staff && action.equals("assign") && !done) {
            var worker = workers(community).stream().filter(w -> w.id.equals(String.valueOf(a.workerId))).findFirst()
                .orElseThrow(() -> new BusinessException("请选择本小区维修人员"));
            db.update("update tb_repair set worker_id=?,status='assigned' where id=?",a.workerId,id);
            message = "派单给"+worker.name;
        } else if (staff && action.equals("arrive") && status.equals("assigned")) {
            db.update("update tb_repair set status='serving' where id=?",id);
            message = "师傅已到场";
        } else if (staff && action.equals("finish") && status.equals("serving")) {
            db.update("update tb_repair set status='completed',finished_at=current_timestamp where id=?",id);
            message = "完工记录："+required(a.note,200);
        } else if (staff && action.equals("visit") && done) {
            db.update("update tb_repair set visited=1 where id=?",id);
            message = "回访："+required(a.note,200);
        } else if (!staff && action.equals("rate") && done && a.score!=null && a.score>=1 && a.score<=5) {
            if (db.update("update tb_repair set score=? where id=? and score is null",a.score,id)!=1)
                throw new BusinessException("已评价");
            message = "业主评分："+a.score+" 星";
        } else if (!staff && action.equals("dispute")) {
            db.update("update tb_repair set disputed=1 where id=?",id);
            message = "业主提出争议："+required(a.note,200);
        } else if (staff && action.equals("resolve")) {
            if (db.update("update tb_repair set disputed=0 where id=? and disputed=1",id)!=1)
                throw new BusinessException("无待处理争议");
            message = "处理结果："+required(a.note,200);
        } else throw new BusinessException("当前状态不允许此操作");
        log(id,actor,side,action,message);
    }
}
