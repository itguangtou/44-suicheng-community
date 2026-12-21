package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class MarketingService {
    private final JdbcTemplate db;
    public record Staff(long community,long user,String name,String role) {
        public void manager() { check("manager".equals(role),"需要物业经理权限"); }
        public void write() { check("manager".equals(role)||"operator".equals(role),"需要运营权限"); }
    }
    public record Policy(int grantLimit,long monthBudget,int approveAmount,boolean allowIndividual) {}
    public record Voucher(String id,String name,String type,long amount,long threshold,int total,int validDays,
                          int perUser,String desc,String status,String creator,String reviewer,String reviewNote,
                          String createTime,String reviewTime,int issued,int used) {}
    public record Wallet(String id,String couponId,String name,String type,long amount,long threshold,String status,String expire,String note) {}
    public record Owner(String id,String name,String building,String room,String label,String phone,List<String> tags) {}
    public record Grant(long couponId,String targetType,String targetValue,List<Long> ownerIds,int perUser,String note,String key) {}
    public record Batch(String id,String couponId,String couponName,String target,int count,int ownerCount,int perUser,
                        String by,String approvedBy,String time,String note) {}
    public record Promo(String id,String name,String type,String rule,LocalDate start,LocalDate end,String scope,long budget,String status,String creator) {}
    public record Dashboard(String role,Policy policy,long used,List<Voucher> coupons,List<Owner> owners,List<Batch> records,List<Promo> promos) {}

    private static void check(boolean ok,String message) { if (!ok) throw new BusinessException(message); }
    private static boolean valid(String s,int length) { return s!=null && !s.isBlank() && s.length()<=length; }
    public String role(long community,long user) {
        return db.queryForList("select role_name from tb_marketing_staff where community_id=? and user_id=?",
            String.class,community,user).stream().findFirst().orElse("service");
    }
    private Policy policy(long community) {
        return db.query("select * from tb_marketing_policy where community_id=?",
            (r,i)->new Policy(r.getInt("grant_limit"),r.getLong("month_budget"),r.getInt("approve_amount"),r.getBoolean("individual")),
            community).stream().findFirst().orElse(new Policy(200,500000,3000,true));
    }
    private void lock(long community) {
        check(!db.queryForList("select id from tb_community where id=? for update",community).isEmpty(),"小区不存在");
    }
    @Transactional
    public void configure(Staff staff,Policy p) {
        staff.manager();
        lock(staff.community);
        check(p.grantLimit>0 && p.monthBudget>=used(staff.community) && p.approveAmount>0,"规则或预算无效");
        db.update("delete from tb_marketing_policy where community_id=?",staff.community);
        db.update("insert into tb_marketing_policy values(?,?,?,?,?)",staff.community,p.grantLimit,p.monthBudget,p.approveAmount,p.allowIndividual);
    }
    private long used(long community) {
        return db.queryForObject("select coalesce(sum(cost),0) from tb_voucher_batch where community_id=? and period=?",
            Long.class,community,YearMonth.now().toString());
    }
    private List<Owner> owners(long community) {
        var rows=db.query("""
            select m.user_id,m.name,h.building,h.room_no,h.full_room,m.phone,m.relation
            from tb_house_member m join tb_house h on m.house_id=h.id and m.community_id=h.community_id
            join tb_user u on u.id=m.user_id and u.deleted=0 and u.status=1
            where m.community_id=? and m.deleted=0 and h.deleted=0 and m.auth_status=2 and
            (m.valid_until is null or m.valid_until>=current_date) order by m.is_main desc,m.id
            """,(r,i)->new Owner(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),
                r.getString(6).replaceFirst("^(...)[0-9]{4}","$1****"), List.of(switch(r.getInt(7)){
                    case 1 -> "业主"; case 4 -> "租户"; default -> "家属"; })),community);
        Map<String,Owner> unique=new LinkedHashMap<>();
        rows.forEach(row->unique.putIfAbsent(row.id,row));
        return new ArrayList<>(unique.values());
    }

    public List<Wallet> wallet(long community,long user) {
        return db.query("""
            select u.id,u.voucher_id,v.name,v.category,v.amount,v.min_spend,u.state,u.expires_at,v.description
            from tb_user_voucher u join tb_voucher v on u.voucher_id=v.id where v.community_id=? and u.user_id=?
            and u.state<>'locked' order by u.expires_at
            """,(r,i)->new Wallet(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getLong(5),r.getLong(6),
            "used".equals(r.getString(7))?"used":r.getTimestamp(8).toLocalDateTime().isAfter(LocalDateTime.now())?"usable":"expired",
            r.getString(8),r.getString(9)),community,user);
    }

    private List<Voucher> coupons(long community) {
        return db.query("""
            select v.*,(select count(*) from tb_user_voucher u where u.voucher_id=v.id) issued,
            (select count(*) from tb_user_voucher u where u.voucher_id=v.id and u.state='used') redeemed
            from tb_voucher v where v.community_id=? and status<>'deleted' order by id desc
            """,(r,i)->new Voucher(r.getString("id"),r.getString("name"),r.getString("category"),r.getLong("amount"),
            r.getLong("min_spend"),r.getInt("total"),r.getInt("validity"),r.getInt("per_user"),r.getString("description"),
            r.getString("status"),r.getString("creator"),r.getString("reviewer"),r.getString("review_note"),
            r.getString("created_at"),r.getString("reviewed_at"),r.getInt("issued"),r.getInt("redeemed")),community);
    }

    public Dashboard dashboard(Staff s) {
        var records=db.query("""
            select b.*,v.name,v.reviewer from tb_voucher_batch b join tb_voucher v on b.voucher_id=v.id
            where b.community_id=? order by b.created_at desc
            """,(r,i)->new Batch(r.getString("id"),r.getString("voucher_id"),r.getString("name"),r.getString("label"),
            r.getInt("qty"),r.getInt("owners"),r.getInt("per_user"),r.getString("operator_name"),r.getString("reviewer"),
            r.getString("created_at"),r.getString("note")),s.community);
        var promos=db.query("select * from tb_promotion where community_id=? and status<>'deleted' order by id desc",
            (r,i)->new Promo(r.getString("id"),r.getString("name"),r.getString("category"),r.getString("description"),
                r.getDate("starts").toLocalDate(),r.getDate("ends").toLocalDate(),r.getString("scope_text"),
                r.getLong("budget"),r.getString("status"),r.getString("creator")),s.community);
        return new Dashboard(s.role,policy(s.community),used(s.community),coupons(s.community),
            "service".equals(s.role)?List.of():owners(s.community),records,promos);
    }

    public void create(Staff s,Voucher v) {
        s.write();
        check(valid(v.name,80) && v.amount>0 && v.amount<=100000000 && v.threshold>=0 && v.total>0 && v.total<=100000 &&
            v.validDays>0 && v.validDays<=3650 && v.perUser>=1 && v.perUser<=5 && valid(v.type,16)
            && Set.of("mall","fee","service").contains(v.type),"请检查券面额、门槛、库存及有效期");
        db.update("""
            insert into tb_voucher(community_id,name,category,amount,min_spend,total,validity,per_user,description,status,creator)
            values(?,?,?,?,?,?,?,?,?,?,?)
            """,s.community,v.name,v.type,v.amount,v.threshold,v.total,v.validDays,v.perUser,
            v.desc==null?"":v.desc,"draft".equals(v.status)?"draft":"pending",s.name);
    }

    @Transactional
    public void change(Staff s,long id,String action,String reason) {
        s.write();
        lock(s.community);
        if ("approve".equals(action)||"reject".equals(action)) {
            s.manager();
            if ("reject".equals(action)) check(valid(reason,200),"请填写驳回原因");
            check(db.update("""
                update tb_voucher set status=?,reviewer=?,reviewed_at=current_timestamp,review_note=?
                where community_id=? and id=? and status='pending'
                ""","approve".equals(action)?"on":"rejected",s.name,reason,s.community,id)==1,"请刷新审批状态");
        } else {
            String clause=switch(action) {
                case "submit" -> "status='pending' where status in ('draft','rejected')";
                case "delete" -> "status='deleted' where status in ('draft','rejected')";
                case "toggle" -> "status=case when status='on' then 'paused' else 'on' end where status in ('on','paused')";
                default -> throw new BusinessException("操作无效");
            };
            check(db.update("update tb_voucher set "+clause+" and community_id=? and id=?",s.community,id)==1,"状态已变化");
        }
    }

    public void promo(Staff s,Promo p) {
        s.write();
        check(valid(p.name,80) && valid(p.rule,255) && p.start!=null && p.end!=null && !p.end.isBefore(p.start)
            && p.budget>=0 && valid(p.scope,100) && valid(p.type,24),"活动信息不完整");
        if (p.id==null || p.id.isBlank())
            db.update("""
                insert into tb_promotion(name,category,description,starts,ends,scope_text,budget,status,creator,community_id)
                values(?,?,?,?,?,?,?,'pending',?,?)
                """,p.name,p.type,p.rule,p.start,p.end,p.scope,p.budget,s.name,s.community);
        else check(db.update("""
            update tb_promotion set name=?,category=?,description=?,starts=?,ends=?,scope_text=?,budget=?,status=?
            where community_id=? and id=? and status<>'deleted'
            """,p.name,p.type,p.rule,p.start,p.end,p.scope,p.budget,
            Set.of("on","ended","deleted").contains(p.status)?p.status:"pending",s.community,p.id)==1,"活动不存在");
    }

    @Transactional
    public int grant(Staff s,Grant g) {
        s.write();
        check(valid(g.key,64) && g.perUser>=1 && g.perUser<=5,"发放参数无效");
        lock(s.community);
        var previous=db.queryForList("select qty from tb_voucher_batch where community_id=? and request_key=?",Integer.class,s.community,g.key);
        if (!previous.isEmpty()) return previous.get(0);
        var rule=policy(s.community);
        var voucher=coupons(s.community).stream().filter(v->Long.parseLong(v.id)==g.couponId && v.status.equals("on"))
            .findFirst().orElseThrow(()->new BusinessException("优惠券未启用"));
        if ("custom".equals(g.targetType)) check(rule.allowIndividual,"未开放逐户发放");
        Set<Long> custom=g.ownerIds==null?Set.of():new HashSet<>(g.ownerIds);
        var selected=owners(s.community).stream().filter(o->switch(g.targetType) {
            case "all" -> true;
            case "custom" -> custom.contains(Long.valueOf(o.id));
            case "building" -> o.building.equals(g.targetValue);
            case "tag" -> o.tags.contains(g.targetValue);
            default -> false;
        }).toList();
        if ((long)selected.size()*g.perUser>rule.grantLimit) s.manager();
        int left=voucher.total-voucher.issued;
        List<String> recipients=new ArrayList<>();
        for (var owner:selected) {
            if (left<=0) break;
            int issued=db.queryForObject("select count(*) from tb_user_voucher where user_id=? and voucher_id=?",Integer.class,owner.id,g.couponId);
            int count=Math.min(left,Math.min(g.perUser,Math.max(0,voucher.perUser-issued)));
            for (int i=0;i<count;i++) recipients.add(owner.id);
            left-=count;
        }
        check(!recipients.isEmpty(),"无可发放对象或库存不足");
        long cost=voucher.amount*recipients.size();
        check(cost<=rule.monthBudget-used(s.community),"超出月度预算");
        String batch=UUID.randomUUID().toString().replace("-","");
        db.update("""
            insert into tb_voucher_batch(id,community_id,request_key,voucher_id,label,operator_name,qty,owners,per_user,note,cost,period)
            values(?,?,?,?,?,?,?,?,?,?,?,?)
            """,batch,s.community,g.key,g.couponId,"all".equals(g.targetType)?"全体业主":"custom".equals(g.targetType)?"逐户":g.targetValue,
            s.name,recipients.size(),new HashSet<>(recipients).size(),g.perUser,g.note,cost,YearMonth.now().toString());
        for (var user:recipients) db.update("""
            insert into tb_user_voucher(user_id,voucher_id,batch_id,expires_at,state) values(?,?,?,?,'usable')
            """,user,g.couponId,batch,LocalDateTime.now().plusDays(voucher.validDays));
        return recipients.size();
    }
}
