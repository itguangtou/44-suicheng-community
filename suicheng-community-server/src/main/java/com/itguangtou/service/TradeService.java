package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
public class TradeService {
    private final JdbcTemplate db;
    private final Clock clock;
    @org.springframework.beans.factory.annotation.Autowired public TradeService(JdbcTemplate db) { this(db, Clock.systemDefaultZone()); }
    TradeService(JdbcTemplate db, Clock clock) { this.db=db; this.clock=clock; }

    public record Pick(long id,int qty) {}
    public record Checkout(String key,List<Pick> items,String delivery,String recipient,String phone,String address,String remark,long amount,Long voucherId) {}
    public record Rule(String shopId,long fee) {}
    public record Line(String id,String name,long price,int qty,String cover) {}
    public record Order(String id,String tradeId,String shopId,String shop,long amount,long fee,String state,
                        String deadline,String created,String expires,long total,String delivery,String recipient,
                        String phone,String address,String remark,boolean reviewed,List<Line> lines,List<Event> events) {}
    public record Event(String text,String time) {}
    private record Product(long shopId,String shop,String name,long price,int stock,String cover) {}

    private static String id() { return UUID.randomUUID().toString().replace("-",""); }
    private LocalDateTime now() { return LocalDateTime.now(clock).withNano(0); }
    private static void check(boolean ok,String message) { if (!ok) throw new BusinessException(message); }
    private void event(String order,String action,String note) {
        db.update("insert into tb_trade_event(order_id,action_name,note,created_at) values(?,?,?,?)",order,action,note,now());
    }

    @Transactional
    public void configure(long community,Rule rule) {
        if (rule.shopId!=null && !rule.shopId.isBlank()) {
            check(rule.fee>=0 && rule.fee<=Integer.MAX_VALUE && rule.shopId.matches("[1-9][0-9]{0,18}"),"配送配置无效");
            check(!db.queryForList("select id from tb_shop_application where community_id=? and id=? and status='approved' for update",
                community,rule.shopId).isEmpty(),"请选择本小区已审核商家");
        }
        db.update("delete from tb_delivery_rule where community_id=?",community);
        if (rule.shopId!=null && !rule.shopId.isBlank())
            db.update("insert into tb_delivery_rule(community_id,shop_id,fee) values(?,?,?)",community,rule.shopId,rule.fee);
    }

    public Rule rule(long community) {
        return db.query("select shop_id,fee from tb_delivery_rule where community_id=?",
            (r,i)->new Rule(r.getString(1),r.getLong(2)),community).stream().findFirst().orElse(null);
    }

    @Transactional
    public String create(long community,long user,Checkout form) {
        check(form.key!=null && form.key.matches("[a-zA-Z0-9_-]{8,64}"),"请求编号无效");
        check(!db.queryForList("select id from tb_user where id=? for update",user).isEmpty(),"用户不存在");
        var prev=db.queryForList("select id from tb_trade where user_id=? and request_key=?",String.class,user,form.key);
        if (!prev.isEmpty()) return prev.get(0);
        boolean delivery="delivery".equals(form.delivery);
        check(delivery || "pickup".equals(form.delivery),"配送方式无效");
        check(form.phone!=null && form.phone.matches("1[3-9][0-9]{9}") && form.recipient!=null && !form.recipient.isBlank()
            && form.recipient.length()<=40 && form.address!=null && form.address.length()<=200 && (!delivery || !form.address.isBlank())
            && form.remark!=null && form.remark.length()<=200,"请检查收货信息");
        check(form.items!=null && !form.items.isEmpty() && form.items.size()<=100,"请选择商品");
        var selected=new TreeMap<Long,Integer>();
        for (var p:form.items) check(p!=null && p.qty>0 && p.qty<=999 && selected.put(p.id,p.qty)==null,"购买数量无效");
        var groups=new TreeMap<Long,List<Line>>();
        var shops=new HashMap<Long,String>();
        long total=0;
        for (var entry:selected.entrySet()) {
            long product=entry.getKey();
            int qty=entry.getValue();
            var row=db.query("""
                select p.shop_id,s.shop,p.name,p.price,p.stock,p.cover from tb_product p join tb_shop_application s on s.id=p.shop_id
                where p.id=? and s.community_id=? and s.status='approved' and p.status='on' for update
                """,(r,i)->new Product(r.getLong(1),r.getString(2),r.getString(3),r.getLong(4),r.getInt(5),r.getString(6)),
                product,community).stream().findFirst().orElseThrow(()->new BusinessException("商品已下架或超出服务范围"));
            check(row.stock>=qty,"库存不足："+row.name);
            shops.put(row.shopId,row.shop);
            groups.computeIfAbsent(row.shopId,k->new ArrayList<>()).add(new Line(String.valueOf(product),row.name,row.price,qty,row.cover));
            total+=row.price*qty;
        }
        long goodsTotal=total;
        long discount=0;
        if (form.voucherId!=null) {
            var amounts=db.queryForList("""
                select v.amount from tb_user_voucher u join tb_voucher v on u.voucher_id=v.id
                where u.id=? and u.user_id=? and u.state='usable' and u.expires_at>? and v.category='mall'
                and v.community_id=? and v.min_spend<=? and v.amount<? for update
                """,Long.class,form.voucherId,user,now(),community,goodsTotal,goodsTotal);
            check(!amounts.isEmpty(),"所选优惠券已过期或不适用");
            discount=amounts.get(0);
            total-=discount;
        }
        Rule rule=delivery ? rule(community) : null;
        if (delivery) {
            check(rule!=null && rule.fee>=0 && groups.containsKey(Long.valueOf(rule.shopId)),"本单尚未配置配送，请选择自提");
            total+=rule.fee;
        }
        check(total==form.amount && total>0,"金额已变化，请刷新确认");
        String trade=id();
        LocalDateTime start=now();
        db.update("""
            insert into tb_trade(id,community_id,user_id,request_key,amount,delivery,recipient,phone,address,remark,state,created_at,expires_at)
            values(?,?,?,?,?,?,?,?,?,?,'unpaid',?,?)
            """,trade,community,user,form.key,total,form.delivery,form.recipient,form.phone,delivery?form.address:"",form.remark,start,start.plusMinutes(30));
        if (form.voucherId!=null) check(db.update("""
            update tb_user_voucher set state='locked',trade_id=? where id=? and user_id=? and state='usable'
            """,trade,form.voucherId,user)==1,"优惠券已锁定");
        long cumulative=0,applied=0;
        for (var entry:groups.entrySet()) {
            String order=id();
            long fee=rule!=null && rule.shopId.equals(entry.getKey().toString()) ? rule.fee : 0;
            long subtotal=entry.getValue().stream().mapToLong(l->l.qty*l.price).sum();
            cumulative+=subtotal;
            long target=java.math.BigInteger.valueOf(cumulative).multiply(java.math.BigInteger.valueOf(discount))
                .divide(java.math.BigInteger.valueOf(goodsTotal)).longValueExact();
            long amount=subtotal+fee-(target-applied);
            applied=target;
            db.update("insert into tb_shop_order(id,trade_id,shop_id,shop,amount,fee,state) values(?,?,?,?,?,?,'unpaid')",
                order,trade,entry.getKey(),shops.get(entry.getKey()),amount,fee);
            for (var line:entry.getValue()) {
                db.update("insert into tb_trade_line(order_id,product_id,name,price,qty,cover) values(?,?,?,?,?,?)",
                    order,line.id,line.name,line.price,line.qty,line.cover);
                adjust(line.id,-line.qty,order);
            }
            event(order,"create","已提交，等待统一付款");
        }
        return trade;
    }

    private void adjust(String product,int qty,String order) {
        check(db.update("update tb_product set stock=stock+? where id=? and stock+?>=0",qty,product,qty)==1,"库存更新失败");
        db.update("insert into tb_stock_event(product_id,qty_change,note) values(?,?,?)",product,qty,order);
    }

    // No client endpoint. Only the verified payment adapter may call this method.
    @Transactional
    public void paid(String trade,long amount,String channel) {
        check(channel!=null && !channel.isBlank(),"缺少渠道流水");
        var states=db.queryForList("select state from tb_trade where id=? and amount=? for update",String.class,trade,amount);
        check(!states.isEmpty(),"支付金额不符");
        if ("paid".equals(states.get(0))) {
            check(!db.queryForList("select id from tb_trade where id=? and channel_id=?",trade,channel).isEmpty(),"渠道流水不匹配");
            return;
        }
        check(Set.of("unpaid","paying").contains(states.get(0)),"订单已关闭，需核对渠道流水");
        db.update("update tb_trade set state='paid',channel_id=? where id=?",channel,trade);
        db.update("update tb_user_voucher set state='used' where trade_id=? and state='locked'",trade);
        db.update("update tb_shop_order set state='pending' where trade_id=?",trade);
        for (String order:db.queryForList("select id from tb_shop_order where trade_id=?",String.class,trade)) {
            for (var line:lines(order)) db.update("update tb_product set sales=sales+? where id=?",line.qty,line.id);
            event(order,"paid","已付款，等待商家接单");
        }
    }

    private List<Line> lines(String order) {
        return db.query("select * from tb_trade_line where order_id=? order by product_id",
            (r,i)->new Line(r.getString("product_id"),r.getString("name"),r.getLong("price"),r.getInt("qty"),r.getString("cover")),order);
    }

    public List<Order> list(long user, Long merchantCommunity) {
        boolean owner=merchantCommunity==null;
        String scope=owner ? "t.user_id=?" : "s.user_id=? and s.community_id=? and s.status='approved' and t.state='paid'";
        return db.query("""
            select o.*,exists(select 1 from tb_order_review v where v.order_id=o.id) reviewed,t.amount total,t.created_at,t.expires_at,t.delivery,t.recipient,t.phone,t.address,t.remark
            from tb_shop_order o join tb_trade t on t.id=o.trade_id join tb_shop_application s on s.id=o.shop_id
            where
            """+scope+" order by t.created_at desc,o.trade_id,o.shop_id",(r,i)->{
            String order=r.getString("id");
            List<Event> events=db.query("select note,created_at from tb_trade_event where order_id=? order by id",
                (e,j)->new Event(e.getString(1),e.getString(2)),order);
            return new Order(order,r.getString("trade_id"),r.getString("shop_id"),r.getString("shop"),
                r.getLong("amount"),r.getLong("fee"),r.getString("state"),r.getString("deadline"),
                r.getString("created_at"),r.getString("expires_at"),owner?r.getLong("total"):r.getLong("amount"),
                r.getString("delivery"),r.getString("recipient"),r.getString("phone"),r.getString("address"),
                r.getString("remark"),r.getBoolean("reviewed"),lines(order),events);
        },owner?new Object[]{user}:new Object[]{user,merchantCommunity});
    }

    @Transactional
    public void act(String order,long user,Long merchantCommunity,String action,String note) {
        boolean owner=merchantCommunity==null;
        String scope=owner ? "t.user_id=?" : "s.user_id=? and s.community_id=? and s.status='approved'";
        var current=db.queryForList("""
            select o.state from tb_shop_order o join tb_trade t on o.trade_id=t.id
            join tb_shop_application s on o.shop_id=s.id where o.id=? and t.state='paid' and
            """+scope+" for update",String.class,owner?new Object[]{order,user}:new Object[]{order,user,merchantCommunity});
        check(!current.isEmpty(),"订单不存在");
        String state=current.get(0);
        if (!owner && "accept".equals(action) && state.equals("pending")) {
            db.update("update tb_shop_order set state='accepted' where id=?",order);
            event(order,action,"商家已接单");
        } else if (!owner && "start".equals(action) && state.equals("accepted")) {
            db.update("update tb_shop_order set state='delivering' where id=?",order);
            event(order,action,"备货或配送中");
        } else if (!owner && "deliver".equals(action) && state.equals("delivering")) {
            db.update("update tb_shop_order set state='delivered',deadline=? where id=?",now().plusHours(24),order);
            event(order,action,"商家已交付，请在 24 小时内确认");
        } else if (owner && "confirm".equals(action) && state.equals("delivered")) {
            complete(order,false);
        } else if (owner && "refund".equals(action) && Set.of("delivering","delivered").contains(state)) {
            check(note!=null && !note.isBlank() && note.length()<=200,"请填写售后原因");
            var deadline=db.queryForObject("select deadline from tb_shop_order where id=?",LocalDateTime.class,order);
            Long remaining=deadline==null ? null : Math.max(0,Duration.between(now(),deadline).getSeconds());
            db.update("update tb_shop_order set prior_state=state,state='refunding',remaining_seconds=?,deadline=? where id=?",
                remaining,now().plusHours(24),order);
            event(order,action,"业主申请售后："+note);
        } else if (!owner && "agree".equals(action) && state.equals("refunding")) {
            db.update("update tb_shop_order set state='refund_pending',deadline=null where id=?",order);
            event(order,action,"商家同意，等待原路退款");
        } else throw new BusinessException("当前状态不允许此操作");
    }

    private void complete(String order,boolean automatic) {
        if (db.update("update tb_shop_order set state='completed',completed_at=?,deadline=null where id=? and state='delivered'",
            now(),order)==1) event(order,"completed",automatic?"送达满 24 小时自动确认":"业主已确认完成");
    }

    @Transactional
    public void expire() {
        var time=now();
        // Only trades that never entered a payment channel are safe to release immediately.
        for (String trade:db.queryForList("select id from tb_trade where state='unpaid' and expires_at<=? order by id limit 100 for update",String.class,time)) {
            db.update("update tb_user_voucher set state='usable',trade_id=null where trade_id=? and state='locked'",trade);
            db.update("update tb_trade set state='closed' where id=?",trade);
            db.update("update tb_shop_order set state='closed' where trade_id=?",trade);
            for (String order:db.queryForList("select id from tb_shop_order where trade_id=?",String.class,trade)) {
                for (Line line:lines(order)) adjust(line.id,line.qty,order);
                event(order,"closed","超过 30 分钟未付，订单已关闭");
            }
        }
        for (String order:db.queryForList("select id from tb_shop_order where state in ('delivered','refunding') and deadline<=? order by id limit 100 for update",String.class,time)) {
            if (db.update("update tb_shop_order set state='arbitrating',deadline=null where id=? and state='refunding'",order)==1)
                event(order,"arbitrating","售后超过 24 小时未处理，已转物业仲裁");
            else complete(order,true);
        }
    }
}
