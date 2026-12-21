package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class OperationsService {
    private final JdbcTemplate db;
    public record Shop(String id,String shop,String status) {}

    public List<Shop> shops(long community) {
        return db.query("select id,shop,status from tb_shop_application where community_id=? and status='approved'",
            (r,i)->new Shop(r.getString(1),r.getString(2),r.getString(3)),community);
    }

    public record Decision(boolean approve,String note) {}
    public record Contract(long shopId,int rateBps,long thresholdFen,boolean feeIncluded) {}
    public record Entry(String id,String shopId,String shop,String state,long amount,long fee,
                        String created,String completed,String tradeId,String reason) {}
    public record Settlement(String id,String shop,String state,long amount,long commission,String created) {}
    public record Review(String orderId,int stars,String content,boolean anonymous,String tags,String reply,String handling,String shop,String time) {}

    private static void check(boolean ok,String message) { if (!ok) throw new BusinessException(message); }
    private static String note(String value,int limit) {
        check(value!=null && !value.isBlank() && value.length()<=limit,"请填写有效说明");
        return value.strip();
    }

    public List<Entry> ledger(long community,Long merchant) {
        return db.query("""
            select o.*,t.created_at,(select max(e.note) from tb_trade_event e where e.order_id=o.id and e.action_name='refund') reason
            from tb_shop_order o join tb_trade t on t.id=o.trade_id join tb_shop_application s on s.id=o.shop_id
            where t.community_id=?
            """+(merchant==null?"":" and s.user_id=? and t.state='paid'")+" order by t.created_at desc",
            (r,i)->new Entry(r.getString("id"),r.getString("shop_id"),r.getString("shop"),r.getString("state"),
                r.getLong("amount"),r.getLong("fee"),r.getString("created_at"),r.getString("completed_at"),
                r.getString("trade_id"),r.getString("reason")),merchant==null?new Object[]{community}:new Object[]{community,merchant});
    }

    @Transactional
    public void arbitrate(long community,long operator,String order,Decision d) {
        String message=note(d.note,180);
        var result=db.query("""
            select o.prior_state,o.remaining_seconds from tb_shop_order o join tb_trade t on t.id=o.trade_id
            where t.community_id=? and o.id=? and o.state='arbitrating' for update
            """,(r,i)->new Object[]{r.getString(1),r.getLong(2)},community,order);
        check(result.size()==1,"当前无待仲裁申请");
        String target=d.approve?"refund_pending":(String)result.get(0)[0];
        LocalDateTime deadline="delivered".equals(target)?LocalDateTime.now().plusSeconds((Long)result.get(0)[1]):null;
        db.update("update tb_shop_order set state=?,deadline=? where id=?",target,deadline,order);
        db.update("insert into tb_trade_event(order_id,action_name,note,created_at) values(?,?,?,current_timestamp)",
            order,"arbitrate", "物业审核 "+operator+(d.approve?" 支持退款：":" 驳回售后：")+message);
    }

    @Transactional
    public void contract(long community,long staff,Contract c) {
        check(c.rateBps>=0 && c.rateBps<=10000 && c.thresholdFen>=0,"费率或起结金额有误");
        check(!db.queryForList("select id from tb_shop_application where community_id=? and id=? and status='approved' for update",
            community,c.shopId).isEmpty(),"未找到已通过门店");
        db.update("delete from tb_shop_contract where shop_id=?",c.shopId);
        db.update("insert into tb_shop_contract(shop_id,rate_bps,threshold_fen,fee_included,updated_by) values(?,?,?,?,?)",
            c.shopId,c.rateBps,c.thresholdFen,c.feeIncluded,staff);
    }

    @Transactional
    public void generate(long community,long shop) {
        var terms=db.query("""
            select c.* from tb_shop_contract c join tb_shop_application s on s.id=c.shop_id
            where s.community_id=? and s.id=? and s.status='approved' for update
            """,(r,i)->new Contract(shop,r.getInt("rate_bps"),r.getLong("threshold_fen"),r.getBoolean("fee_included")),community,shop);
        check(!terms.isEmpty(),"请先配置商户合同");
        Contract c=terms.get(0);
        record Line(String id,long amount,long commission) {}
        var lines=db.query("""
            select id,amount,fee from tb_shop_order o where o.shop_id=? and state='completed' and completed_at<=?
            and not exists(select 1 from tb_settlement_line l where l.order_id=o.id)
            order by id for update
            """,(r,i)->{
            long gross=r.getLong("amount");
            long base=gross-(c.feeIncluded?0:r.getLong("fee"));
            return new Line(r.getString("id"),gross,(base*c.rateBps+5000)/10000);
        },shop,LocalDateTime.now().minusDays(7));
        long gross=lines.stream().mapToLong(Line::amount).sum();
        long fee=lines.stream().mapToLong(Line::commission).sum();
        check(!lines.isEmpty() && gross-fee>=c.thresholdFen,"未达到起结条件或无到期订单");
        String id=UUID.randomUUID().toString().replace("-","");
        db.update("insert into tb_settlement(id,shop_id,amount,commission,rate_bps,fee_included,state) values(?,?,?,?,?,?,'pending')",
            id,shop,gross,fee,c.rateBps,c.feeIncluded);
        for (Line l:lines) db.update("insert into tb_settlement_line(order_id,settlement_id,amount,commission) values(?,?,?,?)",
            l.id,id,l.amount,l.commission);
    }

    public List<Settlement> settlements(long community,Long user) {
        return db.query("""
            select a.shop,s.* from tb_settlement s join tb_shop_application a on a.id=s.shop_id where a.community_id=?
            """+(user==null?"":" and a.user_id=?")+" order by s.created_at desc",
            (r,i)->new Settlement(r.getString("id"),r.getString("shop"),r.getString("state"),
                r.getLong("amount"),r.getLong("commission"),r.getString("created_at")),
            user==null?new Object[]{community}:new Object[]{community,user});
    }

    public void approve(long community,long staff,String id) {
        check(db.update("""
            update tb_settlement set state='approved',approved_by=? where id=? and state='pending'
            and shop_id in (select id from tb_shop_application where community_id=? and status='approved')
            """,staff,id,community)==1,"结算单已处理或不存在");
    }

    @Transactional
    public void review(long user,Review r) {
        check(r.stars>=1 && r.stars<=5 && r.content!=null && r.content.length()<=400 && r.tags!=null && r.tags.length()<=160,"请检查评价内容");
        check(!db.queryForList("""
            select o.id from tb_shop_order o join tb_trade t on t.id=o.trade_id
            where o.id=? and o.state='completed' and t.user_id=? for update
            """,r.orderId,user).isEmpty(),"只能评价本人已完成的订单");
        check(db.queryForList("select order_id from tb_order_review where order_id=?",r.orderId).isEmpty(),"已评价");
        db.update("insert into tb_order_review(order_id,stars,content,anonymous,tags) values(?,?,?,?,?)",
            r.orderId,r.stars,r.content,r.anonymous,r.tags);
    }

    public record StoreReview(int stars,String content,String tags,String reply,String time) {}
    public List<StoreReview> storefront(long community,long shop) {
        return db.query("""
            select r.stars,r.content,r.tags,r.reply,r.created_at from tb_order_review r
            join tb_shop_order o on o.id=r.order_id join tb_shop_application a on a.id=o.shop_id
            where a.community_id=? and a.status='approved' and a.id=? order by r.created_at desc
            """,(r,i)->new StoreReview(r.getInt(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5)),community,shop);
    }

    public List<Review> reviews(long community,Long merchant) {
        return db.query("""
            select o.shop,r.* from tb_order_review r join tb_shop_order o on o.id=r.order_id
            join tb_shop_application a on a.id=o.shop_id where a.community_id=?
            """+(merchant==null?"":" and a.user_id=?")+" order by r.created_at desc",
            (r,i)->new Review(r.getString("order_id"),r.getInt("stars"),r.getString("content"),r.getBoolean("anonymous"),
                r.getString("tags"),r.getString("reply"),merchant==null?r.getString("handling"):null,r.getString("shop"),r.getString("created_at")),
            merchant==null?new Object[]{community}:new Object[]{community,merchant});
    }

    public void reply(long community,Long merchant,String id,String value) {
        String sql="update tb_order_review set "+(merchant==null?"handling":"reply")+"=? where order_id=? and order_id in "+
            "(select o.id from tb_shop_order o join tb_shop_application s on s.id=o.shop_id where s.community_id=?"+
            (merchant==null?")":" and s.user_id=?)");
        String text=note(value,400);
        check(db.update(sql,merchant==null?new Object[]{text,id,community}:new Object[]{text,id,community,merchant})==1,"没有可处理的评价");
    }
}
