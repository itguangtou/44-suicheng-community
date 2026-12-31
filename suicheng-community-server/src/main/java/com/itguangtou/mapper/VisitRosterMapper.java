package com.itguangtou.mapper;

import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface VisitRosterMapper {
    @Select("""
        select exists(select 1 from tb_shop_profile where shop_id=#{shop} and category in ('家政服务','养老服务','维修服务'))
            or exists(select 1 from tb_visit_agency where shop_id=#{shop})
            or exists(select 1 from tb_care_staff where shop_id=#{shop})
        """)
    boolean serviceShop(long shop);

    record Appointment(String id,String name,LocalDateTime slot,String worker,String partner,String status,
                       long amount,Integer stars,LocalDateTime paidAt) {}
    @Select("""
        select v.id,v.name,v.scheduled_at,w.name worker,h.name partner,v.status,
               coalesce(t.amount,0),v.stars,t.paid_at
        from tb_visit v left join tb_sim_visit t on t.visit_id=v.id
        left join tb_care_staff w on w.id=v.staff_id
        left join tb_visit_partner p on p.visit_id=v.id left join tb_care_staff h on h.id=p.staff_id
        where v.community_id=#{community} and coalesce(v.provider_shop_id,t.shop_id)=#{shop}
          and v.status not in ('unpaid','closed','cancelled')
        order by v.status in ('assigned','serving','pending') desc,
          case when v.status in ('assigned','serving','pending') then v.scheduled_at end, v.scheduled_at desc,v.id
        """)
    List<Appointment> appointments(long community,long shop);

    record Shop(String id, String name) {}
    record Member(String shopId,String shop,String id,String name,String gender,String workDays,int startHour,int endHour,
                  long completed,Double score) {}
    record Occupation(String staffId,String partnerId,LocalDateTime start,int minutes) {}

    @Select("""
        select a.id,a.shop from tb_shop_application a left join tb_shop_profile p on p.shop_id=a.id
        where a.community_id=#{community} and a.status='approved'
          and (p.category in ('家政服务','养老服务','维修服务')
            or exists(select 1 from tb_visit_agency x where x.shop_id=a.id)
            or exists(select 1 from tb_care_staff w where w.shop_id=a.id)
            or (coalesce(p.category,'') in ('','其他') and not exists(select 1 from tb_product g where g.shop_id=a.id)))
        order by a.shop,a.id
        """)
    List<Shop> shops(long community);

    @Select("""
        select a.id shop_id,a.shop,w.id,w.name,w.gender,w.work_days,w.start_hour,w.end_hour,
            (select count(*) from tb_visit v where v.staff_id=w.id and v.status='completed'),
            (select round(avg(v.stars),1) from tb_visit v where v.staff_id=w.id and v.status='completed')
        from tb_visit_agency p join tb_shop_application a on a.id=p.shop_id
        join tb_care_staff w on w.shop_id=a.id and w.community_id=a.community_id
        where a.community_id=#{community} and p.service_id=#{service}
        and p.state='approved' and p.accepting=1 and a.status='approved'
        and (#{paid}=0 or a.pay_state in ('active','simulated'))
        and not exists(select 1 from tb_shop_pause x where x.shop_id=a.id)
        and w.enabled=1 and w.user_id is not null and trim(w.qualification)!=''
        and w.service_scope in ('BOTH',#{scope}) and find_in_set(#{category},w.skills)>0
        order by a.id,w.id
        """)
    List<Member> members(long community,long service,boolean paid,String scope,String category);

    @Select("""
        select v.staff_id,p.staff_id partner_id,v.scheduled_at,v.duration_minutes
        from tb_visit v left join tb_visit_partner p on p.visit_id=v.id
        where v.community_id=#{community} and v.id!=#{exclude} and v.staff_id is not null
          and v.status in ('unpaid','pending','assigned','serving','refunding','arbitrating')
          and v.scheduled_at < #{end} and timestampadd(minute,v.duration_minutes,v.scheduled_at)>#{start}
        """)
    List<Occupation> occupied(long community,String exclude,LocalDateTime start,LocalDateTime end);

    @Select("""
        select count(*) from tb_visit v left join tb_visit_partner p on p.visit_id=v.id
        where (v.staff_id=#{id} or p.staff_id=#{id}) and v.status in ('unpaid','assigned','serving','refunding','arbitrating')
        """)
    int active(long id);

    record Link(String serviceId,String project,String shopId,String shop,String state,String reason,int accepting,
                String scope,int price,int minutes) {}
    @Select("""
        select s.id service_id,s.name,a.id shop_id,a.shop,coalesce(p.state,'available'),coalesce(p.reason,''),coalesce(p.accepting,0),
               s.service_type,s.price,s.duration_minutes
        from tb_visit_service s join tb_shop_application a on a.community_id=s.community_id
        left join tb_visit_agency p on p.service_id=s.id and p.shop_id=a.id
        where s.community_id=#{community} and a.status='approved'
        and ((#{shop} is not null and a.id=#{shop} and (s.enabled=1 or p.state is not null))
          or (#{shop} is null and p.state is not null))
        order by p.state='pending' desc, case when p.state='pending' then p.applied_at end,
                 p.reviewed_at desc,s.id,a.id
        """)
    List<Link> links(long community,Long shop);

    @Insert("""
        insert into tb_visit_agency(service_id,shop_id)
        select s.id,#{shop} from tb_visit_service s join tb_shop_application a on a.community_id=s.community_id
        where s.id=#{service} and s.community_id=#{community} and s.enabled=1 and a.id=#{shop} and a.status='approved'
        on duplicate key update applied_at=if(state='rejected',now(),applied_at),
          reason=if(state='rejected','',tb_visit_agency.reason),state=if(state='rejected','pending',state)
        """)
    int apply(long community,long service,long shop);

    @Update("""
        update tb_visit_agency p join tb_visit_service s on s.id=p.service_id
        join tb_shop_application a on a.id=p.shop_id and a.community_id=s.community_id
        set p.state=#{state},p.reason=#{reason},p.reviewed_by=#{actor},p.reviewed_at=now(),p.accepting=1
        where s.community_id=#{community} and a.status='approved' and p.service_id=#{service}
        and p.shop_id=#{shop} and p.state='pending'
        """)
    int review(long community,long service,long shop,long actor,String state,String reason);

    @Update("update tb_visit_agency set accepting=#{accepting} where service_id=#{service} and shop_id=#{shop} and state='approved'")
    int toggle(long service,long shop,boolean accepting);
}
