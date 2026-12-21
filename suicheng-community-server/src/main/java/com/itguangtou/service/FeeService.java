package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.YearMonth;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
@RequiredArgsConstructor
public class FeeService {
    private final JdbcTemplate db;
    public record Bill(String id, String room, String owner, String cycleText, String item, long amount,
                       String status, String receiptNo, String payTime, String method, boolean urged) {}
    public record Charge(String houseId,String room,long amount) {}
    public record Batch(String cycle,String item,long amount,List<Long> houseIds,boolean byArea,List<Charge> expected) {}
    public record Adjustment(long previous,long amount,String reason) {}
    public record Follow(String room, String item, String note, String time) {}
    private static final String ACCESS = """
         exists(select 1 from tb_house_member m where m.house_id=b.house_id and m.community_id=b.community_id
          and m.user_id=? and m.deleted=0 and m.auth_status=2 and (m.valid_until is null or m.valid_until>=current_date)
          and (m.relation=1 or concat(',',m.auth_perms,',') like '%,order_pay,%'))
        """;

    public List<Bill> bills(Long community, Long user) {
        if (community == null && user == null) throw new BusinessException("缺少查询范围");
        String sql = """
            select b.*,h.full_room,h.owner_name,r.paid_at,r.method,
             exists(select 1 from tb_fee_follow f where f.bill_id=b.id) reminded
            from tb_fee_bill b join tb_house h on h.id=b.house_id and b.community_id=h.community_id
            left join tb_fee_receipt r on r.receipt_no=b.receipt_no where
            """;
        return db.query(sql + (user != null ? ACCESS : " b.community_id=?") + " order by b.cycle desc,b.id desc",
            (r,i) -> new Bill(r.getString("id"),r.getString("full_room"), user == null ? r.getString("owner_name") : "",
                r.getString("cycle"),r.getString("item"),r.getLong("amount"),
                r.getString("receipt_no")==null ? "unpaid" : "paid",r.getString("receipt_no"),
                r.getString("paid_at"),r.getString("method"),r.getBoolean("reminded")), user != null ? user : community);
    }

    @Transactional
    public List<Charge> issue(long community, Batch batch, boolean preview) {
        if (batch.amount <= 0 || batch.amount > 100000000 || batch.item == null || batch.item.isBlank()
                || batch.item.length()>60 || batch.cycle == null || !batch.cycle.matches("[0-9]{4}-(0[1-9]|1[0-2])"))
            throw new BusinessException("请检查科目、金额和账期");
        YearMonth.parse(batch.cycle);
        var houses=db.query("select id,full_room,area from tb_house where community_id=? and deleted=0 order by id"+
            (preview?"":" for update"),(r,i)->new House(r.getLong(1),r.getString(2),r.getBigDecimal(3)),community);
        if (batch.houseIds!=null) {
            if (batch.houseIds.isEmpty() || !houses.stream().map(House::id).toList().containsAll(batch.houseIds))
                throw new BusinessException("房屋范围无效");
            houses.removeIf(h->!batch.houseIds.contains(h.id));
        }
        var existing=new HashSet<>(db.queryForList("select house_id from tb_fee_bill where community_id=? and cycle=? and item=?",
            Long.class,community,batch.cycle,batch.item.strip()));
        var charges=new ArrayList<Charge>();
        for (var h:houses) {
            if (existing.contains(h.id)) continue;
            if (batch.byArea && (h.area==null || h.area.signum()<=0))
                throw new BusinessException("请先核实房屋面积 "+h.room);
            long amount=batch.byArea?h.area.multiply(BigDecimal.valueOf(batch.amount)).setScale(0,RoundingMode.HALF_UP).longValueExact():batch.amount;
            if (amount<=0 || amount>100000000) throw new BusinessException("请核实金额 "+h.room);
            charges.add(new Charge(String.valueOf(h.id),h.room,amount));
        }
        if (!preview) {
            if (!charges.equals(batch.expected)) throw new BusinessException("房屋或账单已变动，请重新预览");
            for (var c:charges) db.update("insert into tb_fee_bill(community_id,house_id,cycle,item,amount) values(?,?,?,?,?)",
                community,c.houseId,batch.cycle,batch.item.strip(),c.amount);
        }
        return charges;
    }
    private record House(long id,String room,BigDecimal area) {}

    @Transactional
    public void correct(long community,long staff,long id,Adjustment a) {
        if (a.amount<=0 || a.amount>100000000 || a.previous==a.amount || a.reason==null ||
            a.reason.isBlank() || a.reason.length()>200) throw new BusinessException("请核对更正金额和原因");
        if (db.update("update tb_fee_bill set amount=? where community_id=? and id=? and receipt_no is null and amount=?",
            a.amount,community,id,a.previous)!=1) throw new BusinessException("账单已变动或已入账，请刷新");
        db.update("insert into tb_fee_adjustment(bill_id,staff_id,previous_amount,amount,reason) values(?,?,?,?,?)",
            id,staff,a.previous,a.amount,a.reason.strip());
    }

    private static Set<Long> selected(List<Long> ids) {
        if (ids == null || ids.isEmpty() || ids.size()>500 || ids.stream().anyMatch(Objects::isNull))
            throw new BusinessException("请勾选 1 至 500 笔账单");
        return new TreeSet<>(ids);
    }

    @Transactional
    public void follow(long community, long staff, String type, List<Long> ids, String note) {
        if (note==null || note.isBlank() || note.length()>200) throw new BusinessException("请填写跟进内容");
        for (Long id : selected(ids)) {
            if (db.queryForList("select id from tb_fee_bill where id=? and community_id=? and receipt_no is null for update",
                    id,community).isEmpty()) throw new BusinessException("账单已缴或不在当前小区");
            db.update("insert into tb_fee_follow(bill_id,staff_id,staff_type,note) values(?,?,?,?)",id,staff,type,note.strip());
        }
    }

    public List<Follow> history(long community) {
        return db.query("""
            select h.full_room,b.item,f.note,f.created_at from tb_fee_follow f
            join tb_fee_bill b on b.id=f.bill_id join tb_house h on h.id=b.house_id
            where b.community_id=? order by f.id desc limit 200
            """, (r,i) -> new Follow(r.getString(1),r.getString(2),r.getString(3),r.getString(4)),community);
    }

    // Only invoked after payment confirmation. Never accept a channel result from the mini program.
    @Transactional
    public String confirm(long user, List<Long> ids, String channel, long received, String method) {
        var bills = selected(ids);
        long sum = 0;
        for (Long id : bills) {
            var amounts = db.queryForList("select b.amount from tb_fee_bill b where b.id=? and "+ACCESS+" for update",
                Long.class,id,user);
            if (amounts.size()!=1) throw new BusinessException("账单不可支付");
            sum = Math.addExact(sum,amounts.get(0));
        }
        if (sum!=received) throw new BusinessException("支付金额不符");
        var previous = db.queryForList("select receipt_no from tb_fee_receipt where channel_id=? and payer_id=? and amount=?",
            String.class,channel,user,sum);
        if (!previous.isEmpty()) {
            var linked = db.queryForList("select id from tb_fee_bill where receipt_no=?",Long.class,previous.get(0));
            if (!new TreeSet<>(linked).equals(bills)) throw new BusinessException("交易明细不符");
            return previous.get(0);
        }
        String receipt = "F"+UUID.randomUUID().toString().replace("-","");
        db.update("insert into tb_fee_receipt(receipt_no,payer_id,channel_id,amount,method) values(?,?,?,?,?)",
            receipt,user,channel,sum,method);
        for (Long id : bills)
            if (db.update("update tb_fee_bill set receipt_no=? where id=? and receipt_no is null",receipt,id)!=1)
                throw new BusinessException("账单已支付");
        return receipt;
    }
}
