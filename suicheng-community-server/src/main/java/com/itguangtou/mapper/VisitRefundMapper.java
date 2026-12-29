package com.itguangtou.mapper;

import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface VisitRefundMapper {
    @Select("select shop_id from tb_sim_visit where visit_id=#{id} and payer_id=#{payer} and settlement_id is null for update")
    Long paid(String id,long payer);

    @Delete("delete from tb_visit_dispute where visit_id=#{id}")
    void clear(String id);

    @Insert("""
        insert into tb_visit_dispute(visit_id,prior_state,reason,opened_at,deadline,remaining_seconds)
        values(#{id},#{state},#{reason},#{opened},#{deadline},#{remaining})
        """)
    void open(String id,String state,String reason,LocalDateTime opened,LocalDateTime deadline,Long remaining);

    @Select("select resume_until from tb_visit_dispute where visit_id=#{id}")
    LocalDateTime resumed(String id);

    @Select("""
        select v.id from tb_visit v join tb_visit_dispute d on d.visit_id=v.id
        where v.status='refunding' and d.deadline<=#{now} order by v.id for update
        """)
    List<String> expired(LocalDateTime now);

    @Update("update tb_visit set status=#{next} where id=#{id} and status=#{prior}")
    int move(String id,String prior,String next);

    @Update("""
        update tb_visit set status='completed',confirmed_at=#{now}
        where profile_id is null and status='delivered'
          and finished_at<=#{cutoff} and not exists (
            select 1 from tb_visit_dispute d where d.visit_id=tb_visit.id and d.resume_until>#{now})
        """)
    int confirmDue(LocalDateTime now,LocalDateTime cutoff);

    record Row(String id,String shopId,String shop,String state,long amount,String opened,String reason,String stateTime) {}
    @Select("""
        select v.id,a.id as shop_id,a.shop,v.status,p.amount,d.opened_at,d.reason,
               coalesce((select max(e.created_at) from tb_visit_event e where e.visit_id=v.id
                         and e.created_at>=d.opened_at),d.opened_at) state_time
        from tb_visit_dispute d join tb_visit v on v.id=d.visit_id
        join tb_sim_visit p on p.visit_id=v.id join tb_shop_application a on a.id=p.shop_id
        where v.community_id=#{community} and a.community_id=v.community_id
          and (#{shopId} is null or (a.id=#{shopId} and a.status='approved'))
          and v.status in ('refunding','arbitrating','refunded')
        order by d.opened_at desc
        """)
    List<Row> cases(long community,Long shopId);

    record Locked(String prior,Long remaining,LocalDateTime deadline) {}
    @Select("""
        select d.prior_state,d.remaining_seconds,d.deadline
        from tb_visit v join tb_visit_dispute d on d.visit_id=v.id
        join tb_sim_visit p on p.visit_id=v.id join tb_shop_application a on a.id=p.shop_id
        where v.id=#{id} and v.community_id=#{community} and a.community_id=v.community_id
          and p.settlement_id is null and v.status=#{state}
          and (#{owner} is null or (a.id=#{shopId} and a.user_id=#{owner} and a.status='approved'))
        for update
        """)
    Locked lock(String id,long community,Long owner,Long shopId,String state);

    @Update("update tb_visit_dispute set resume_until=#{until} where visit_id=#{id}")
    void restore(String id,LocalDateTime until);

    @Update("update tb_user_voucher set state='usable',trade_id=null where trade_id=#{id} and state='used'")
    int restoreCoupon(String id);

    @Insert("insert into tb_visit_event(visit_id,actor,action_name,note) values(#{id},#{actor},'after_sale',#{note})")
    void event(String id,long actor,String note);
}
