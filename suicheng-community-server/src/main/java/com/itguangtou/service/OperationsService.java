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
    private final ReviewSafety safety;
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
    public record Submission(String orderId,int stars,String content,boolean anonymous,String tags,List<String> photos) {}
    public record Review(String orderId,String tradeId,String shop,String delivery,Integer stars,String content,
                         Boolean anonymous,String tags,String reply,String handling,String time,String visibility,
                         String replyVisibility,Integer replyVersion,List<String> images,int photoCount,List<Product> products,
                         String reports,Long reportThrough) {}
    public record Product(String name,String cover,int qty,String category) {}
    public record StoreReview(String shop,int stars,boolean anonymous,String content,String tags,String reply,String time,
                              List<String> images,List<String> products,String reviewId) {}
    public record ReviewSummary(String shop,long total,String score,String shopScore,String goodRate,
                                long withImages,long goodCount,long midCount,long badCount) {}
    public record StorefrontReviews(ReviewSummary summary,List<StoreReview> rows,boolean hasMore) {}

    private static void check(boolean ok,String message) { if (!ok) throw new BusinessException(message); }
    private static String note(String value,int limit) {
        check(value!=null && !value.isBlank() && value.length()<=limit,"请填写有效说明");
        return value.strip();
    }

    public List<Entry> ledger(long community,Long shopId) {
        var entries=new ArrayList<>(queries.ledger(community, shopId).stream().map(r -> new Entry(r.getId(),r.getShopId(),r.getShop(),TradeService.fulfillmentState(r.getDelivery(),r.getState()),
                r.getAmount().longValue(),r.getFee().longValue(),r.getCreatedAt(),r.getCompletedAt(),
                r.getTradeId(),r.getReason(),r.getStateTime())).toList());
        entries.addAll(visitCases(community,shopId));
        if (shopId != null) entries.sort(Comparator.comparing(Entry::created).reversed());
        else entries.sort(AdminQueue.order(e -> switch (e.state()) {
            case "arbitrating" -> 0;
            case "refunding", "refund_pending" -> 1;
            case "unpaid", "pending", "accepted", "preparing", "ready", "delivering", "delivered" -> 2;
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
        String target=d.approve?"refund_pending":TradeService.fulfillmentState(result.get(0).getDelivery(),result.get(0).getPriorState());
        LocalDateTime deadline="delivered".equals(target)?LocalDateTime.now().plusSeconds(result.get(0).getRemainingSeconds()):null;
        shopOrderMapper.update(Wrappers.<ShopOrder>lambdaUpdate().set(ShopOrder::getState, target)
                .set(d.approve, ShopOrder::getPickupCode, null)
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

    private boolean requireReviewable(long user,String order) {
        check(!queries.lockCompletedOrders(order,user).isEmpty(),"只能评价本人已完成的订单");
        var previous=orderReviewMapper.selectOne(Wrappers.<OrderReview>lambdaQuery()
                .eq(OrderReview::getOrderId,order).last("for update"));
        check(previous==null || "rejected".equals(previous.getVisibility()),"已评价");
        return previous!=null;
    }

    @Transactional
    public String uploadReview(long user,String order,int slot,org.springframework.web.multipart.MultipartFile file) {
        check(!queries.ownerReviews(user,order).isEmpty(),"订单不可评价");
        byte[] bytes=safety.normalize(file);
        requireReviewable(user,order);
        return safety.save(order,slot,bytes);
    }

    @Transactional
    public String review(long user,Submission r) {
        check(r.orderId!=null && r.stars>=1 && r.stars<=5 && r.content!=null && r.content.length()<=200 &&
                r.tags!=null && r.tags.length()<=160,"请检查评价内容");
        check(!queries.ownerReviews(user,r.orderId).isEmpty(),"只能评价本人已完成的订单");
        boolean hasPhotos=r.photos!=null && !r.photos.isEmpty();
        String status=safety.screenReview(user,r.content,r.tags.strip(),hasPhotos);
        boolean retry=requireReviewable(user,r.orderId);
        String photos=safety.validate(r.orderId,r.photos);
        String media=UUID.randomUUID().toString().replace("-","");
        var row=new OrderReview().setOrderId(r.orderId).setStars(r.stars)
                .setContent(r.content.strip()).setAnonymous(r.anonymous).setTags(r.tags.strip()).setVisibility(status)
                .setPhotos(photos).setMediaId(media);
        if (retry) check(queries.resubmit(row)==1,"评价已更新，请刷新");
        else orderReviewMapper.insert(row);
        if ("checking".equals(status)) safety.enqueue(media,r.photos.size());
        return status;
    }

    private Map<String,List<Product>> products(List<OperationsQueryMapper.ReviewsRow> rows) {
        var result=new HashMap<String,List<Product>>();
        if (!rows.isEmpty()) {
            for (var item:queries.reviewItems(rows.stream().map(OperationsQueryMapper.ReviewsRow::getOrderId).toList())) {
                result.computeIfAbsent(item.getOrderId(),k->new ArrayList<>())
                    .add(new Product(item.getName(),item.getCover(),item.getQty(),item.getCategory()));
            }
        }
        return result;
    }

    private int count(OperationsQueryMapper.ReviewsRow row) {
        return row.getPhotos()==null ? 0 : row.getPhotos().split(",").length;
    }

    private List<String> images(OperationsQueryMapper.ReviewsRow row) {
        if (row.getMediaId()==null || !"approved".equals(row.getVisibility())) return List.of();
        return java.util.stream.IntStream.range(0,count(row))
                .mapToObj(i->"/api/public/review-images/"+row.getMediaId()+"/"+i).toList();
    }

    public StorefrontReviews storefront(long community,long shop,Long productId,String filter,int page,int size) {
        int safePage=Math.max(1,page);
        int safeSize=Math.min(50,Math.max(1,size));
        String safeFilter=filter!=null && Set.of("image","good","mid","bad").contains(filter) ? filter : "all";
        int offset=(safePage-1)*safeSize;
        var stat=queries.storeReviewSummary(community,shop,productId);
        ReviewSummary summary;
        if (stat==null) {
            summary=new ReviewSummary("",0,"—","—","—",0,0,0,0);
        } else {
            String score=stat.getTotal()>0 && stat.getAvgStars()!=null
                    ? String.format(Locale.ROOT,"%.1f",stat.getAvgStars()) : "—";
            String shopScore=stat.getShopAvgStars()!=null
                    ? String.format(Locale.ROOT,"%.1f",stat.getShopAvgStars()) : "—";
            long tenth=stat.getTotal()>0 ? Math.round(stat.getGoodCount()*1000.0/stat.getTotal()) : -1;
            String goodRate=tenth<0 ? "—"
                    : (tenth%10==0 ? (tenth/10)+"%" : String.format(Locale.ROOT,"%.1f%%",tenth/10.0));
            summary=new ReviewSummary(stat.getShop()==null ? "" : stat.getShop(),stat.getTotal(),score,shopScore,
                    goodRate,stat.getWithImages(),stat.getGoodCount(),stat.getMidCount(),stat.getBadCount());
        }
        var fetched=queries.storeReviews(community,shop,productId,safeFilter,safeSize+1,offset);
        boolean hasMore=fetched.size()>safeSize;
        var pageRows=hasMore ? fetched.subList(0,safeSize) : fetched;
        var items=products(pageRows);
        var rows=pageRows.stream().map(r -> new StoreReview(r.getShop(),r.getStars(),r.getAnonymous(),r.getContent(),
                r.getTags(),r.getReply(),r.getCreatedAt(),images(r),
                items.getOrDefault(r.getOrderId(),List.of()).stream().map(Product::name).toList(),r.getMediaId())).toList();
        return new StorefrontReviews(summary,rows,hasMore);
    }

    private List<Review> reviewViews(List<OperationsQueryMapper.ReviewsRow> rows,boolean admin) {
        var items=products(rows);
        return rows.stream().map(r->new Review(r.getOrderId(),r.getTradeId(),r.getShop(),r.getDelivery(),
                r.getStars(),r.getContent(),r.getAnonymous(),r.getTags(),r.getReply(),admin?r.getHandling():null,
                r.getCreatedAt(),r.getVisibility(),r.getReplyVisibility(),r.getReplyVersion(),images(r),count(r),
                items.getOrDefault(r.getOrderId(),List.of()),admin?r.getReports():null,admin?r.getReportThrough():null)).toList();
    }

    public List<Review> reviews(long community,Long shopId) {
        return reviewViews(queries.reviews(community,shopId),shopId==null);
    }

    public List<Review> mine(long user,String order) {
        return reviewViews(queries.ownerReviews(user,order),false);
    }

    public byte[] photo(String order,Long community,Long user,String media,int index) {
        var row=queries.reviewScope(order,community,user,media);
        check(row!=null,"图片不存在");
        return safety.photo(row.getOrderId(),row.getPhotos(),index);
    }

    public String reply(long community,Long shopId,String id,String value,long user) {
        String text=note(value,400);
        String status=shopId==null ? null : safety.screen(user,text);
        check(queries.reply(status,text,id,community,shopId)==1,"没有可处理的评价");
        return status;
    }

    public void report(long community,long user,String media,String reason) {
        check(reason!=null && Set.of("广告引流","泄露隐私","辱骂骚扰","违法违规","其他不当内容").contains(reason),"请选择举报原因");
        check(queries.report(community,user,media,reason)==1,"评价已不可见或已举报");
    }

    public void resolveReports(long community,long staff,String order,long through) {
        check(queries.resolveReports(community,staff,order,through)>0,"举报已处理，请刷新");
    }

    @Transactional
    public void moderate(long community,long staff,String order,boolean reply,int version,boolean approve) {
        var row=queries.reviewScope(order,community,null,null);
        check(row!=null,"评价不存在");
        check(!"checking".equals(row.getVisibility()) && !"rejected".equals(row.getVisibility()),"当前评价不可人工更改");
        String status=approve ? "approved" : "hidden";
        var update=Wrappers.<OrderReview>lambdaUpdate().eq(OrderReview::getOrderId,order);
        if (reply) {
            check(row.getReply()!=null && "approved".equals(row.getVisibility()),"没有可审核的回复");
            update.eq(OrderReview::getReplyVersion,version).eq(OrderReview::getVisibility,"approved")
                    .eq(OrderReview::getReplyVisibility,row.getReplyVisibility())
                    .set(OrderReview::getReplyVisibility,status).set(OrderReview::getReplyModeratorId,staff)
                    .set(OrderReview::getReplyModeratedAt,LocalDateTime.now());
        } else {
            update.eq(OrderReview::getVisibility,row.getVisibility())
                    .set(OrderReview::getVisibility,status).set(OrderReview::getModeratorId,staff)
                    .set(OrderReview::getModeratedAt,LocalDateTime.now());
        }
        check(orderReviewMapper.update(update)==1,"评价或回复已变更，请刷新");
    }
}
