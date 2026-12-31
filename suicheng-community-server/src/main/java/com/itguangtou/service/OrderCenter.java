package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import com.itguangtou.mapper.OrderCenterQueryMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly=true)
public class OrderCenter {
    private final OrderCenterQueryMapper queries;

    private static final int SIZE=15;
    private static final List<String> SHORTCUTS=List.of("unpaid","serving","confirm","review","aftersale");

    public record Line(String name,String cover,int qty) {}
    public record FeeLine(String billId,String room,String cycle,String item,long amount) {}
    public record Card(String module,String id,String tradeId,String shop,String state,long amount,
                       String scheduled,String person,int benefit,String staff,List<Line> lines,List<FeeLine> bills,List<String> actions) {
        Card(String module,String id,String tradeId,String shop,String state,long amount,String scheduled,
             String person,int benefit,String staff,List<Line> lines,List<FeeLine> bills) {
            this(module,id,tradeId,shop,state,amount,scheduled,person,benefit,staff,lines,bills,List.of());
        }
    }
    public record Page(List<Card> rows,boolean more) {}
    private record Entry(String module,String id,LocalDateTime created,String state,boolean reviewed,boolean due) {
        boolean matches(String filter) {
            return switch(filter) {
                case "all" -> true;
                case "serving" -> Set.of("pending","accepted","delivering","preparing","ready","assigned","serving").contains(state);
                case "inService" -> state.equals("serving");
                case "confirm" -> state.equals("delivered");
                case "review" -> state.equals("completed") && !reviewed;
                case "inspect" -> due;
                case "aftersale" -> Set.of("refunding","arbitrating","refund_pending","refunded").contains(state);
                case "closed" -> Set.of("closed","cancelled","aborted").contains(state);
                default -> state.equals(filter);
            };
        }
    }

    // 仅合并排序和筛选需要的字段，商品、服务信息按当前页批量读取。
    private List<Entry> entries(long community,long user,String module) {
        if (!Set.of("all","mall","fee","normal","elder").contains(module)) throw new BusinessException("订单分类无效");
        var rows=new ArrayList<Entry>();
        if (module.equals("all") || module.equals("mall")) {
            rows.addAll(queries.mallEntries(user, community).stream().map(r -> new Entry("mall",r.getId(),r.getCreatedAt(),
                    TradeService.fulfillmentState(r.getDelivery(),r.getState()),r.getReviewed(),false)).toList());
        }
        if (module.equals("all") || module.equals("fee")) {
            // 未缴按账单，已缴按收据。先过滤权限，再在可见范围内选代表账单。
            rows.addAll(queries.feeEntries(community, user).stream().map(r -> new Entry("fee",r.getBillId(),r.getSortTime(),
                    r.getReceiptNo()==null?"unpaid":"completed",true,false)).toList());
        }
        if (module.equals("all") || module.equals("normal") || module.equals("elder")) {
            var cutoff=LocalDateTime.now().minusHours(24);
            rows.addAll(queries.visitEntries(community, user, module).stream().map(r -> {
                boolean elder=r.getProfileId()!=null;
                String state=r.getStatus();
                var finished=r.getFinishedAt();
                boolean due=elder && "delivered".equals(state) && r.getReviewedAt()==null &&
                    finished!=null && finished.isBefore(cutoff);
                return new Entry(elder?"elder":"normal",r.getId(),r.getCreatedAt(),
                    state,r.getStars()>0,due);
            }).toList());
        }
        return rows;
    }

    public Map<String,Integer> counts(long community,long user) {
        var entries=entries(community,user,"all");
        var counts=new HashMap<String,Integer>();
        for (String key:SHORTCUTS) counts.put(key,(int)entries.stream().filter(e->e.matches(key)).count());
        return counts;
    }

    public Page list(long community,long user,String module,String filter,int page) {
        if (page<1) throw new BusinessException("页码无效");
        var batch=entries(community,user,module).stream().filter(e->e.matches(filter))
            .sorted(Comparator.comparing(Entry::created).reversed().thenComparing(Entry::module).thenComparing(Entry::id))
            .skip((page-1L)*SIZE).limit(SIZE+1).toList();
        var selected=batch.stream().limit(SIZE).toList();
        var mall=selected.stream().filter(e->e.module.equals("mall")).map(Entry::id).toList();
        var fees=selected.stream().filter(e->e.module.equals("fee")).map(Entry::id).toList();
        var visits=selected.stream().filter(e->e.module.equals("normal") || e.module.equals("elder")).map(Entry::id).toList();
        var cards=new HashMap<String,Card>();
        var tradeStates=new HashMap<String,String>();
        if (!mall.isEmpty()) {
            queries.mallLines(mall).forEach(r -> {
                String id=r.getId();
                String key="mall"+id;
                tradeStates.put(id,r.getTradeState());
                if (!cards.containsKey(key)) cards.put(key,new Card("mall",id,r.getTradeId(),r.getShop(),
                    "",r.getAmount().longValue(),"","",0,"",new ArrayList<>(),List.of()));
                if (r.getName()!=null) cards.get(key).lines.add(new Line(r.getName(),r.getCover(),r.getQty()));
            });
        }
        if (!fees.isEmpty()) {
            var byBill=new HashMap<String,List<FeeLine>>();
            var receipts=new HashMap<String,Long>();
            queries.feeLines(fees, community, user).forEach(r -> {
                if(r.getReceiptAmount()!=null) receipts.put(r.getAnchorId(),r.getReceiptAmount());
                byBill.computeIfAbsent(r.getAnchorId(),k->new ArrayList<>()).add(
                    new FeeLine(r.getId(),r.getFullRoom(),r.getCycle(),r.getItem(),r.getAmount().longValue()));
            });
            byBill.forEach((id,bills)->cards.put("fee"+id,new Card("fee",id,"","","",
                receipts.getOrDefault(id,bills.stream().mapToLong(FeeLine::amount).sum()),"","",0,"",List.of(),bills)));
        }
        if (!visits.isEmpty()) {
            queries.visitLines(visits).forEach(r -> {
                String id=r.getId();
                String kind=r.getProfileId()==null?"normal":"elder";
                int benefit=r.getBenefit();
                cards.put(kind+id,new Card(kind,id,"","","",r.getPrice().longValue()-benefit-r.getDiscount(),
                    r.getScheduledAt().toString().replace('T',' ').substring(0,16),
                    r.getPerson(),benefit,r.getStaff(),List.of(new Line(r.getName(),r.getCover(),1)),List.of()));
            });
        }
        var rows=new ArrayList<Card>();
        for (Entry e:selected) {
            Card c=cards.get(e.module+e.id);
            if (c!=null) rows.add(new Card(c.module,c.id,c.tradeId,c.shop,e.due?"inspect":e.state,c.amount,c.scheduled,
                c.person,c.benefit,c.staff,c.lines,c.bills,
                e.module.equals("mall") ? TradeService.buyerActions(e.state,e.reviewed,tradeStates.get(e.id)) : List.of()));
        }
        return new Page(rows,batch.size()>SIZE);
    }

}
