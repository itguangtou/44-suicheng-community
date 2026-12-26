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
    private final OrderReviewMapper orderReviewMapper;
    private final SettlementLineMapper settlementLineMapper;
    private final SettlementMapper settlementMapper;
    private final ShopApplicationMapper shopApplicationMapper;
    private final ShopContractMapper shopContractMapper;
    private final ShopOrderMapper shopOrderMapper;
    private final TradeEventMapper tradeEventMapper;
    private final OperationsQueryMapper queries;

    public record Shop(String id,String shop,String status) {}

    public List<Shop> shops(long community) {
        return shopApplicationMapper.selectList(Wrappers.<ShopApplication>lambdaQuery()
                .select(ShopApplication::getId, ShopApplication::getShop, ShopApplication::getStatus)
                .eq(ShopApplication::getCommunityId, community).eq(ShopApplication::getStatus, "approved")).stream().map(r -> new Shop(r.getId().toString(),r.getShop(),r.getStatus())).toList();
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
        return queries.ledger(community, merchant).stream().map(r -> new Entry(r.getId(),r.getShopId(),r.getShop(),r.getState(),
                r.getAmount().longValue(),r.getFee().longValue(),r.getCreatedAt(),r.getCompletedAt(),
                r.getTradeId(),r.getReason())).toList();
    }

    @Transactional
    public void arbitrate(long community,long operator,String order,Decision d) {
        String message=note(d.note,180);
        var result=queries.lockDispute(community, order);
        check(result.size()==1,"当前无待仲裁申请");
        String target=d.approve?"refund_pending":result.get(0).getPriorState();
        LocalDateTime deadline="delivered".equals(target)?LocalDateTime.now().plusSeconds(result.get(0).getRemainingSeconds()):null;
        shopOrderMapper.update(Wrappers.<ShopOrder>lambdaUpdate().set(ShopOrder::getState, target)
                .set(ShopOrder::getDeadline, deadline).eq(ShopOrder::getId, order));
        tradeEventMapper.insert(new TradeEvent().setOrderId(order).setActionName("arbitrate")
                .setNote("物业审核 "+operator+(d.approve?" 支持退款：":" 驳回售后：")+message)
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
        Contract c=terms.get(0);
        record Line(String id,long amount,long commission) {}
        var lines=queries.lockUnsettled(shop, LocalDateTime.now().minusDays(7)).stream().map(r -> {
            long gross=r.getAmount().longValue();
            long base=gross-(c.feeIncluded?0:r.getFee().longValue());
            return new Line(r.getId(),gross,(base*c.rateBps+5000)/10000);
        }).toList();
        long gross=lines.stream().mapToLong(Line::amount).sum();
        long fee=lines.stream().mapToLong(Line::commission).sum();
        check(!lines.isEmpty() && gross-fee>=c.thresholdFen,"未达到起结条件或无到期订单");
        String id=UUID.randomUUID().toString().replace("-","");
        settlementMapper.insert(new com.itguangtou.pojo.entity.Settlement().setId(id).setShopId(shop).setAmount(gross)
                .setCommission(fee).setRateBps(c.rateBps).setFeeIncluded(c.feeIncluded).setState("pending"));
        for (Line l:lines) settlementLineMapper.insert(new SettlementLine().setOrderId(l.id).setSettlementId(id)
                .setAmount(l.amount).setCommission(l.commission));
    }

    public List<Settlement> settlements(long community,Long user) {
        return queries.settlements(community, user).stream().map(r -> new Settlement(r.getId(),r.getShop(),r.getState(),
                r.getAmount().longValue(),r.getCommission().longValue(),r.getCreatedAt())).toList();
    }

    public void approve(long community,long staff,String id) {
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

    public List<Review> reviews(long community,Long merchant) {
        return queries.reviews(community, merchant).stream().map(r -> new Review(r.getOrderId(),r.getStars(),r.getContent(),r.getAnonymous(),
                r.getTags(),r.getReply(),merchant==null?r.getHandling():null,r.getShop(),r.getCreatedAt())).toList();
    }

    public void reply(long community,Long merchant,String id,String value) {
        String text=note(value,400);
        check(queries.reply(text, id, community, merchant)==1,"没有可处理的评价");
    }
}
