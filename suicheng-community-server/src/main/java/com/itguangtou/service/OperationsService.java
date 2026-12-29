package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.mapper.OperationsQueryMapper;
import com.itguangtou.mapper.OrderReviewMapper;
import com.itguangtou.mapper.SettlementLineMapper;
import com.itguangtou.mapper.SettlementMapper;
import com.itguangtou.mapper.ShopApplicationMapper;
import com.itguangtou.mapper.ShopContractMapper;
import com.itguangtou.mapper.ShopOrderMapper;
import com.itguangtou.mapper.TradeEventMapper;
import com.itguangtou.pojo.entity.OrderReview;
import com.itguangtou.pojo.entity.SettlementLine;
import com.itguangtou.pojo.entity.ShopApplication;
import com.itguangtou.pojo.entity.ShopContract;
import com.itguangtou.pojo.entity.ShopOrder;
import com.itguangtou.pojo.entity.TradeEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class OperationsService {
    private final com.itguangtou.mapper.SimulationQueryMapper sim;
    private final com.itguangtou.mapper.VisitRefundMapper refunds;
    private final OrderReviewMapper orderReviewMapper;
    private final SettlementLineMapper settlementLineMapper;
    private final SettlementMapper settlementMapper;
    private final ShopApplicationMapper shopApplicationMapper;
    private final ShopContractMapper shopContractMapper;
    private final ShopOrderMapper shopOrderMapper;
    private final TradeEventMapper tradeEventMapper;
    private final OperationsQueryMapper queries;
    private final com.itguangtou.mapper.SettlementQueryMapper settlementQueries;

    static long commission(long gross,long delivery,boolean included,int rate) {
        long base=included?gross:Math.max(0,gross-delivery);
        return (base*rate+5000)/10000;
    }

    private void checkReviews(long shop) {
        check(settlementQueries.overdue(shop,LocalDateTime.now().minusHours(24))==0,"存在超过24小时未跟进的低分评价，暂缓结算");
    }

    @Transactional
    public void pause(long community,long staff,long shop,boolean paused) {
        check(sim.active(community,shop)!=null,"请选择本小区已审核门店");
        sim.resume(shop);
        if(paused) sim.pause(shop,staff);
    }

    public record Shop(String id,String shop,String status) {}

    public List<Shop> shops(long community) {
        return shopApplicationMapper.selectList(Wrappers.<ShopApplication>lambdaQuery()
                .select(ShopApplication::getId, ShopApplication::getShop, ShopApplication::getStatus)
                .eq(ShopApplication::getCommunityId, community).eq(ShopApplication::getStatus, "approved")).stream().map(r -> new Shop(r.getId().toString(),r.getShop(),r.getStatus())).toList();
    }

    public record Decision(boolean approve,String note) {}
    public record Contract(long shopId,int rateBps,long thresholdFen,boolean feeIncluded) {}
    public record Entry(String id,String shopId,String shop,String state,long amount,long fee,
                        String created,String completed,String tradeId,String reason,String stateTime) {}
    public record Settlement(String id,String shop,String state,long amount,long commission,String created) {}
    public record Review(String orderId,int stars,String content,boolean anonymous,String tags,String reply,String handling,String shop,String time) {}

    private static void check(boolean ok,String message) { if (!ok) throw new BusinessException(message); }
    private static String note(String value,int limit) {
        check(value!=null && !value.isBlank() && value.length()<=limit,"请填写有效说明");
        return value.strip();
    }

    public List<Entry> ledger(long community,Long shopId) {
        var entries=new ArrayList<>(queries.ledger(community, shopId).stream().map(r -> new Entry(r.getId(),r.getShopId(),r.getShop(),r.getState(),
                r.getAmount().longValue(),r.getFee().longValue(),r.getCreatedAt(),r.getCompletedAt(),
                r.getTradeId(),r.getReason(),r.getStateTime())).toList());
        entries.addAll(visitCases(community,shopId));
        if (shopId != null) entries.sort(Comparator.comparing(Entry::created).reversed());
        else entries.sort(AdminQueue.order(e -> switch (e.state()) {
            case "arbitrating" -> 0;
            case "refunding", "refund_pending" -> 1;
            case "unpaid", "pending", "accepted", "delivering", "delivered" -> 2;
            default -> 3;
        }, 3, Entry::stateTime, Entry::id));
        return entries;
    }

    public List<Entry> visitCases(long community,Long shopId) {
        return refunds.cases(community,shopId).stream().map(r -> new Entry("V-"+r.id(),r.shopId(),r.shop(),
            r.state(),r.amount(),0L,r.opened(),null,r.id(),"上门服务 · "+r.reason(),r.stateTime())).toList();
    }

    @Transactional
    public void acceptVisitRefund(long community,long user,long shopId,String order) {
        check(order.startsWith("V-"),"请选择服务工单");
        resolveVisit(community,user,order.substring(2),shopId,true,"服务商同意退款");
    }

    private void resolveVisit(long community,long actor,String id,Long shopId,boolean approve,String text) {
        boolean merchant = shopId != null;
        var state=merchant?"refunding":"arbitrating";
        var dispute=refunds.lock(id,community,merchant?actor:null,shopId,state);
        check(dispute!=null,"无权处理或售后状态已变化");
        var now=LocalDateTime.now();
        check(!merchant || dispute.deadline().isAfter(now),"已超过处理期限，请等待物业仲裁");
        check(refunds.move(id,state,approve?"refunded":dispute.prior())==1,"售后状态已变化");
        if(approve) refunds.restoreCoupon(id);
        else if(dispute.remaining()!=null) refunds.restore(id,now.plusSeconds(dispute.remaining()));
        refunds.event(id,actor,(approve?"模拟款已退回付款人 · ":"驳回售后，恢复服务 · ")+text);
    }

    @Transactional
    public void arbitrate(long community,long operator,String order,Decision d) {
        String message=note(d.note,180);
        if (order.startsWith("V-")) {
            resolveVisit(community,operator,order.substring(2),null,d.approve,message);
            return;
        }
        var result=queries.lockDispute(community, order);
        check(result.size()==1,"当前无待仲裁申请");
        String target=d.approve?"refund_pending":result.get(0).getPriorState();
        LocalDateTime deadline="delivered".equals(target)?LocalDateTime.now().plusSeconds(result.get(0).getRemainingSeconds()):null;
        shopOrderMapper.update(Wrappers.<ShopOrder>lambdaUpdate().set(ShopOrder::getState, target)
                .set(ShopOrder::getDeadline, deadline).eq(ShopOrder::getId, order));
        boolean refunded=d.approve && sim.refundSimulated(order);
        tradeEventMapper.insert(new TradeEvent().setOrderId(order).setActionName("arbitrate")
                .setNote("物业审核 "+operator+(d.approve?" 支持退款：":" 驳回售后：")+message+(refunded?"（模拟已退款）":""))
                .setCreatedAt(java.time.LocalDateTime.now()));
    }

    @Transactional
    public void contract(long community,long staff,Contract c) {
        check(c.rateBps>=0 && c.rateBps<=10000 && c.thresholdFen>=0,"费率或起结金额有误");
        check(!shopApplicationMapper.selectList(Wrappers.<ShopApplication>lambdaQuery()
                .select(ShopApplication::getId).eq(ShopApplication::getCommunityId, community)
                .eq(ShopApplication::getId, c.shopId).eq(ShopApplication::getStatus, "approved")
                .last("FOR UPDATE")).isEmpty(),"未找到已通过门店");
        shopContractMapper.delete(Wrappers.<ShopContract>lambdaQuery()
                .eq(ShopContract::getShopId, c.shopId));
        shopContractMapper.insert(new ShopContract().setShopId(c.shopId).setRateBps(c.rateBps)
                .setThresholdFen(c.thresholdFen).setFeeIncluded(c.feeIncluded).setUpdatedBy(staff));
    }

    @Transactional
    public void generate(long community,long shop) {
        var terms=queries.lockContract(community, shop).stream().map(r -> new Contract(shop,r.getRateBps(),r.getThresholdFen().longValue(),r.getFeeIncluded())).toList();
        check(!terms.isEmpty(),"请先配置商户合同");
        checkReviews(shop);
        Contract c=terms.get(0);
        record Line(String id,long amount,long commission,boolean visit) {}
        var cutoff=LocalDateTime.now().minusDays(7);
        var lines=new ArrayList<>(queries.lockUnsettled(shop, cutoff).stream().map(r -> {
            long gross=r.getAmount().longValue();
            return new Line(r.getId(),gross,commission(gross,r.getFee(),c.feeIncluded,c.rateBps),false);
        }).toList());
        for(var r:sim.due(shop,cutoff))
            lines.add(new Line(r.getId(),r.getAmount(),commission(r.getAmount(),0L,false,c.rateBps),true));
        long gross=lines.stream().mapToLong(Line::amount).sum();
        long fee=lines.stream().mapToLong(Line::commission).sum();
        check(!lines.isEmpty() && gross-fee>=c.thresholdFen,"未达到起结条件或无到期订单");
        String id=UUID.randomUUID().toString().replace("-","");
        settlementMapper.insert(new com.itguangtou.pojo.entity.Settlement().setId(id).setShopId(shop).setAmount(gross)
                .setCommission(fee).setRateBps(c.rateBps).setFeeIncluded(c.feeIncluded).setState("pending"));
        for (Line l:lines) if(l.visit) check(sim.settle(l.id,id,l.commission)==1,"服务单已入账");
        else settlementLineMapper.insert(new SettlementLine().setOrderId(l.id).setSettlementId(id)
                .setAmount(l.amount).setCommission(l.commission));
    }

    public List<Settlement> settlements(long community,Long shopId) {
        return queries.settlements(community, shopId).stream().map(r -> new Settlement(r.getId(),r.getShop(),r.getState(),
                r.getAmount().longValue(),r.getCommission().longValue(),r.getCreatedAt())).toList();
    }

    @Transactional
    public void approve(long community,long staff,String id) {
        var bill=settlementMapper.selectById(id);
        check(bill!=null && !queries.lockContract(community,bill.getShopId()).isEmpty(),"结算单不可复核");
        checkReviews(bill.getShopId());
        check(queries.approve(staff, id, community)==1,"结算单已处理或不存在");
    }

    @Transactional
    public void review(long user,Review r) {
        check(r.stars>=1 && r.stars<=5 && r.content!=null && r.content.length()<=400 && r.tags!=null && r.tags.length()<=160,"请检查评价内容");
        check(!queries.lockCompletedOrders(r.orderId, user).isEmpty(),"只能评价本人已完成的订单");
        check(orderReviewMapper.selectList(Wrappers.<OrderReview>lambdaQuery()
                .select(OrderReview::getOrderId).eq(OrderReview::getOrderId, r.orderId)).isEmpty(),"已评价");
        orderReviewMapper.insert(new OrderReview().setOrderId(r.orderId).setStars(r.stars)
                .setContent(r.content).setAnonymous(r.anonymous).setTags(r.tags));
    }

    public record StoreReview(int stars,String content,String tags,String reply,String time) {}
    public List<StoreReview> storefront(long community,long shop) {
        return queries.storeReviews(community, shop).stream().map(r -> new StoreReview(r.getStars(),r.getContent(),r.getTags(),r.getReply(),r.getCreatedAt())).toList();
    }

    public List<Review> reviews(long community,Long shopId) {
        return queries.reviews(community, shopId).stream().map(r -> new Review(r.getOrderId(),r.getStars(),r.getContent(),r.getAnonymous(),
                r.getTags(),r.getReply(),shopId==null?r.getHandling():null,r.getShop(),r.getCreatedAt())).toList();
    }

    public void reply(long community,Long shopId,String id,String value) {
        String text=note(value,400);
        check(queries.reply(text, id, community, shopId)==1,"没有可处理的评价");
    }
}
