package com.itguangtou.mapper;

import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface PromotionUsageMapper {
    @Select("select id from tb_shop_application where id=#{shop} and user_id=#{user} and status='approved' for update")
    Long owner(long shop,long user);
    @Select("select shop_id from tb_promo_shop where promo_id=#{id}")
    List<Long> stores(long id);
    @Delete("delete from tb_promo_shop where promo_id=#{id} and shop_id=#{shop}")
    void withdraw(long id,long shop);
    @Delete("delete from tb_promo_shop where promo_id=#{id}")
    void clear(long id);
    @Insert("insert into tb_promo_shop values(#{id},#{shop})")
    void join(long id,long shop);
    @Select("select count(*) from tb_trade where user_id=#{user} and community_id=#{community} and state in ('unpaid','paying','paid')")
    long orders(long community,long user);
    @Insert("insert into tb_promo_order values(#{order},#{id},#{saving})")
    void apply(String order,long id,long saving);
    record Stats(long used,long quantity,long net) {}
    @Select("""
        select coalesce(sum(p.saving),0),
        count(distinct case when t.state='paid' then t.id end),
        coalesce(sum(case when t.state='paid' then o.amount else 0 end),0)
        from tb_promo_order p join tb_shop_order o on o.id=p.order_id join tb_trade t on t.id=o.trade_id
        where p.promo_id=#{id} and t.state in ('unpaid','paying','paid') and o.state!='refunded'
        """)
    Stats stats(long id);
}
