package com.itguangtou.mapper;

import java.util.List;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.*;

@Mapper
public interface SimulationQueryMapper {
    @Select("""
        select v.amount from tb_user_voucher u join tb_voucher v on u.voucher_id=v.id
        where u.id=#{id} and u.user_id=#{user} and u.state='usable' and u.expires_at>current_timestamp
          and v.category='fee' and v.community_id=#{community} and v.min_spend<=#{gross}
          and v.amount>0 for update
        """)
    Long feeVoucher(long id,long user,long community,long gross);
    @Update("update tb_user_voucher set state='used',trade_id=#{ref} where id=#{id} and state='usable'")
    int redeem(long id,String ref);
    @Insert("insert into tb_sim_fee_discount(receipt_no,voucher_id,discount) values(#{receipt},#{id},#{discount})")
    void discount(String receipt,long id,long discount);
    @Insert("insert into tb_sim_fee_reversal(receipt_no,community_id) values(#{receipt},#{community})")
    void reversal(String receipt,long community);
    @Select("select voucher_id from tb_sim_fee_discount where receipt_no=#{receipt}")
    Long redeemed(String receipt);
    @Select("select discount from tb_sim_fee_discount where receipt_no=#{receipt}")
    Long saved(String receipt);
    @Update("update tb_user_voucher set state='usable',trade_id=null where id=#{id} and trade_id=#{ref} and state='used'")
    int undo(long id,String ref);

    record Payee(String id,String shop) {}
    @Select("""
        select a.id,a.shop from tb_visit v left join tb_service_provider p on p.service_id=v.service_id
        join tb_shop_application a on a.id=coalesce(v.provider_shop_id,p.shop_id) and a.community_id=v.community_id
        where v.id=#{visit} and v.community_id=#{community} and v.booked_by=#{user} and v.status='unpaid'
          and a.status='approved' and a.pay_state in ('active','simulated') and not exists(select 1 from tb_shop_pause paused where paused.shop_id=a.id)
        """)
    Payee payee(long community,long user,String visit);
    record Provider(long id,String name,String category,Long shopId) {}
    record Credit(String reference,String account,long amount,String state) {}
    @Select("select s.id,s.name,s.category,p.shop_id from tb_visit_service s left join tb_service_provider p on p.service_id=s.id where s.community_id=#{community} order by s.id")
    List<Provider> providers(long community);
    @Select("select s.id from tb_visit_service s join tb_shop_application a on a.community_id=s.community_id where s.community_id=#{community} and s.id=#{service} and a.id=#{shop} and a.status='approved' for update")
    Long valid(long community,long service,long shop);
    @Delete("delete from tb_service_provider where service_id=#{service}")
    void clear(long service);
    @Insert("insert into tb_service_provider(service_id,shop_id,staff_id) values(#{service},#{shop},#{staff})")
    void bind(long service,long shop,long staff);
    @Select("select p.shop_id from tb_service_provider p join tb_shop_application a on a.id=p.shop_id where p.service_id=#{service} and a.community_id=#{community} and a.status='approved' and a.pay_state in ('active','simulated') and not exists(select 1 from tb_shop_pause where shop_id=a.id) for update")
    Long provider(long service,long community);
    @Select("""
        select a.id from tb_shop_application a join tb_visit_agency p on p.shop_id=a.id
        join tb_care_staff w on w.shop_id=a.id and w.community_id=a.community_id
        where a.id=#{shop} and a.community_id=#{community} and p.service_id=#{service}
          and a.status='approved' and a.pay_state in ('active','simulated') and p.state='approved'
          and w.id=#{staff} and w.enabled=1 and w.user_id is not null
          and not exists(select 1 from tb_shop_pause where shop_id=a.id)
          and not exists(select 1 from tb_visit_partner t join tb_care_staff z on z.id=t.staff_id
              where t.visit_id=#{visit} and (z.enabled=0 or z.user_id is null or z.shop_id is null or z.shop_id!=a.id))
        for update
        """)
    Long selectedShop(long community,long service,long shop,long staff,String visit);

    @Select("select shop_id from tb_sim_visit where visit_id=#{id} and payer_id=#{user} and amount=#{amount}")
    Long paid(String id,long user,long amount);
    @Insert("insert into tb_sim_visit(visit_id,payer_id,shop_id,amount) values(#{id},#{user},#{shop},#{amount})")
    void pay(String id,long user,long shop,long amount);
    @Insert("insert into tb_visit_event(visit_id,actor,action_name,note) values(#{id},#{user},'paid',#{message})")
    void event(String id,long user,String message);
    @Update("update tb_user_voucher set state='used' where trade_id=#{id} and state='locked'")
    int consume(String id);
    @Select("select p.visit_id id,p.amount,0 fee from tb_sim_visit p join tb_visit v on v.id=p.visit_id where p.shop_id=#{shop} and p.settlement_id is null and v.status='completed' and v.confirmed_at<=#{cutoff} order by p.visit_id for update")
    List<OperationsQueryMapper.LockUnsettledRow> due(long shop,LocalDateTime cutoff);
    @Update("update tb_sim_visit set settlement_id=#{bill},commission=#{fee} where visit_id=#{id} and settlement_id is null")
    int settle(String id,String bill,long fee);
    @Select("select t.id from tb_trade t join tb_shop_order o on t.id=o.trade_id where o.id=#{order} and t.channel_id=concat('SIM-M-',t.id) and t.state='paid' for update")
    String simulated(String order);
    @Update("update tb_shop_order set state='refunded' where id=#{order} and state='refund_pending'")
    int refund(String order);
    @Update("update tb_user_voucher set state='usable',trade_id=null where trade_id=#{id} and state='used' and not exists(select 1 from tb_shop_order where trade_id=#{id} and state!='refunded')")
    void restore(String id);
    default boolean refundSimulated(String order) {
        String id=simulated(order);
        if(id==null || refund(order)!=1) return false;
        restore(id);
        return true;
    }
    @Select("select id from tb_shop_application where id=#{shop} and community_id=#{community} and status='approved' and pay_state in ('active','simulated') for update")
    Long active(long community,long shop);
    @Delete("delete from tb_shop_pause where shop_id=#{shop}")
    void resume(long shop);
    @Insert("insert into tb_shop_pause(shop_id,staff_id) values(#{shop},#{staff})")
    void pause(long shop,long staff);
    @Select("""
        select r.receipt_no as ref, '物业' as account,r.amount as amount,'已到账' as state
        from tb_fee_receipt r where r.receipt_no like 'SIM-%' and r.reversed_at is null and exists
          (select 1 from tb_fee_bill b where b.receipt_no=r.receipt_no and b.community_id=#{community})
        union all
        select r.receipt_no,'物业',r.amount,'已退回付款人'
        from tb_fee_receipt r join tb_sim_fee_reversal x on r.receipt_no=x.receipt_no
        where x.community_id=#{community} and r.reversed_at is not null
        """)
    List<Credit> property(long community);
    @Select("""
        select o.id as ref,concat(a.shop,' #',a.id) as account,o.amount-coalesce(l.commission,0) amount,
          case when o.state='refunded' then '已退回付款人' when s.state='approved' then '已到账' else '冻结' end as state
        from tb_shop_order o join tb_trade t on t.id=o.trade_id join tb_shop_application a on a.id=o.shop_id
        left join tb_settlement_line l on l.order_id=o.id left join tb_settlement s on s.id=l.settlement_id
        where t.community_id=#{community} and t.channel_id=concat('SIM-M-',t.id)
        union all
        select v.id,concat(a.shop,' #',a.id),p.amount-coalesce(p.commission,0),
          case when v.status in ('cancelled','aborted','refunded') then '已退回付款人' when s.state='approved' then '已到账' else '冻结' end
        from tb_sim_visit p join tb_visit v on v.id=p.visit_id join tb_shop_application a on a.id=p.shop_id
        left join tb_settlement s on s.id=p.settlement_id where v.community_id=#{community}
        union all
        select l.order_id,'平台服务费',l.commission,case when s.state='approved' then '已到账' else '冻结' end
        from tb_settlement_line l join tb_settlement s on l.settlement_id=s.id join tb_shop_order o on o.id=l.order_id
        join tb_trade t on t.id=o.trade_id where t.community_id=#{community} and t.channel_id=concat('SIM-M-',t.id)
        union all
        select p.visit_id,'平台服务费',p.commission,case when s.state='approved' then '已到账' else '冻结' end
        from tb_sim_visit p join tb_visit v on v.id=p.visit_id join tb_settlement s on s.id=p.settlement_id where v.community_id=#{community}
        """)
    List<Credit> credits(long community);

    record Statement(String kind,String reference,String title,long amount,String state,String created) {}
    @Select("""
        select 'mall' kind,trim(cast(t.id as char(40))) ref,o.shop title,o.amount,
           case when o.state='refunded' then '已退款' else '已支付' end as state,
           coalesce((select max(e.created_at) from tb_trade_event e where e.order_id=o.id and e.action_name='paid'),t.created_at) as created
        from tb_shop_order o join tb_trade t on t.id=o.trade_id
        where t.community_id=#{community} and t.user_id=#{user} and t.channel_id=concat('SIM-M-',t.id)
        union all
        select 'visit',trim(cast(v.id as char(40))),v.name,p.amount,case when v.status in ('aborted','cancelled','refunded') then '已退款' else '已支付' end,p.paid_at
        from tb_visit v join tb_sim_visit p on v.id=p.visit_id
        where v.community_id=#{community} and p.payer_id=#{user}
        union all
        select 'fee',trim(cast(min(b.id) as char(40))),'物业缴费',r.amount,'已支付',r.paid_at
        from tb_fee_receipt r join tb_fee_bill b on b.receipt_no=r.receipt_no
        where r.receipt_no like 'SIM-%' and r.payer_id=#{user} and b.community_id=#{community} and r.reversed_at is null
        group by r.receipt_no,r.amount,r.paid_at
        union all
        select 'reversal',trim(cast(r.receipt_no as char(48))),'物业缴费冲销',r.amount,'已退款',r.reversed_at
        from tb_fee_receipt r join tb_sim_fee_reversal x on r.receipt_no=x.receipt_no
        where x.community_id=#{community} and r.payer_id=#{user} and r.reversed_at is not null
        order by created desc
        """)
    List<Statement> mine(long community,long user);

    record Candidate(long community,long shop) {}
    @Select("""
        select distinct a.community_id,a.id from tb_shop_application a join tb_shop_contract c on c.shop_id=a.id
        where a.status='approved' and (
            exists(select 1 from tb_visit v join tb_sim_visit p on p.visit_id=v.id
                   where p.shop_id=a.id and p.settlement_id is null and v.status='completed' and v.confirmed_at<=#{cutoff})
            or exists(select 1 from tb_shop_order o join tb_trade t on t.id=o.trade_id
                   where o.shop_id=a.id and o.state='completed' and o.completed_at<=#{cutoff}
                    and t.channel_id=concat('SIM-M-',t.id)
                    and not exists(select 1 from tb_settlement_line l where l.order_id=o.id)))
        """)
    List<Candidate> candidates(LocalDateTime cutoff);

}
