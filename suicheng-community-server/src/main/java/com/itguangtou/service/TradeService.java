package com.itguangtou.service;

import cn.hutool.core.util.StrUtil;
import com.itguangtou.exception.BusinessException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.mapper.DeliveryRuleMapper;
import com.itguangtou.mapper.ShopApplicationMapper;
import com.itguangtou.mapper.ShopDeliveryMapper;
import com.itguangtou.mapper.ShopOrderMapper;
import com.itguangtou.mapper.ShopProductMapper;
import com.itguangtou.mapper.StockEventMapper;
import com.itguangtou.mapper.TradeEventMapper;
import com.itguangtou.mapper.TradeLineMapper;
import com.itguangtou.mapper.TradeQueryMapper;
import com.itguangtou.mapper.TradeRecordMapper;
import com.itguangtou.mapper.UserMapper;
import com.itguangtou.mapper.UserVoucherMapper;
import com.itguangtou.mapper.PromotionMapper;
import com.itguangtou.mapper.PromotionUsageMapper;
import com.itguangtou.pojo.entity.Promotion;
import com.itguangtou.pojo.entity.DeliveryRule;
import com.itguangtou.pojo.entity.ShopApplication;
import com.itguangtou.pojo.entity.ShopDelivery;
import com.itguangtou.pojo.entity.ShopOrder;
import com.itguangtou.pojo.entity.ShopProduct;
import com.itguangtou.pojo.entity.StockEvent;
import com.itguangtou.pojo.entity.TradeEvent;
import com.itguangtou.pojo.entity.TradeLine;
import com.itguangtou.pojo.entity.TradeRecord;
import com.itguangtou.pojo.entity.User;
import com.itguangtou.pojo.entity.UserVoucher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
@lombok.RequiredArgsConstructor
public class TradeService {
    private final org.springframework.core.env.Environment environment;
    private final com.itguangtou.mapper.SimulationQueryMapper sim;
    private final DeliveryRuleMapper deliveryRuleMapper;
    private final ShopDeliveryMapper shopDeliveryMapper;
    private final ShopApplicationMapper shopApplicationMapper;
    private final ShopOrderMapper shopOrderMapper;
    private final ShopProductMapper shopProductMapper;
    private final StockEventMapper stockEventMapper;
    private final TradeEventMapper tradeEventMapper;
    private final TradeLineMapper tradeLineMapper;
    private final TradeRecordMapper tradeRecordMapper;
    private final UserMapper userMapper;
    private final UserVoucherMapper userVoucherMapper;
    private final TradeQueryMapper queries;

    private final Clock clock;
    private final PromotionMapper promotions;
    private final PromotionUsageMapper usage;

    public record Offer(String id,String name,String rule,long saving,boolean joined) {}
    public record Quote(long amount,List<Long> shops) {}
    private List<Promotion> live(long community,Long id) {
        var day=now().toLocalDate();
        return promotions.selectList(Wrappers.<Promotion>lambdaQuery()
            .eq(Promotion::getCommunityId,community).eq(Promotion::getStatus,"on")
            .eq(id!=null,Promotion::getId,id).le(Promotion::getStarts,day).ge(Promotion::getEnds,day)
            .orderByAsc(Promotion::getId).last(id==null?"":"FOR UPDATE"));
    }
    public List<Offer> campaigns(long community,long user,long shop) {
        check(usage.owner(shop,user)!=null,"无权维护门店");
        return live(community,null).stream().map(p->new Offer(p.getId().toString(),p.getName(),p.getDescription(),
            0,usage.stores(p.getId()).contains(shop))).toList();
    }
    @Transactional
    public void participate(long community,long user,long shop,long id,boolean join) {
        check(usage.owner(shop,user)!=null && live(community,id).size()==1,"门店或活动不可用");
        usage.withdraw(id,shop);
        if(join) usage.join(id,shop);
    }
    public List<Offer> offers(long community,long user,Quote q) {
        check(q.amount>0 && q.amount<=100000000000L && q.shops!=null && !q.shops.isEmpty() && q.shops.size()<=100,"请核对商品");
        return live(community,null).stream().map(p->offer(p,user,q.amount,q.shops)).filter(Objects::nonNull).toList();
    }
    private Offer offer(Promotion p,long user,long amount,Collection<Long> shops) {
        if(!usage.stores(p.getId()).containsAll(shops)) return null;
        if("新客专享".equals(p.getCategory()) && usage.orders(p.getCommunityId(),user)>0) return null;
        var value=CampaignRule.parse(p.getCategory(),p.getDescription());
        if(value==null || amount<value.minimum() || (value.gift() && shops.size()!=1)) return null;
        long saving=value.percent()>0?Math.multiplyExact(amount,value.percent())/1000:value.off();
        if(saving>=amount || (!value.gift() && saving<=0) || p.getBudget()-usage.stats(p.getId()).used()<saving) return null;
        return new Offer(p.getId().toString(),p.getName(),p.getDescription(),saving,true);
    }


    public record Pick(long id,int qty) {}
    public record Checkout(String key,List<Pick> items,String delivery,String recipient,String phone,String address,String remark,long amount,Long voucherId,Long promoId,Map<String,String> shopDeliveries) {
        public Checkout(String key,List<Pick> items,String delivery,String recipient,String phone,String address,String remark,long amount,Long voucherId) {
            this(key,items,delivery,recipient,phone,address,remark,amount,voucherId,null,null);
        }
        public Checkout(String key,List<Pick> items,String delivery,String recipient,String phone,String address,String remark,long amount,Long voucherId,Long promoId) {
            this(key,items,delivery,recipient,phone,address,remark,amount,voucherId,promoId,null);
        }
    }
    public record Rule(String shopId,long fee) {}
    public record ShopDeliveryConfig(String shopId,String shop,String location,boolean deliveryEnabled,boolean pickupEnabled,long fee,String eta) {}
    public record ShopDeliveryUpdate(boolean deliveryEnabled,boolean pickupEnabled,long fee,String eta) {}
    public record Line(String id,String name,long price,int qty,String cover,String spec) {}
    public record Order(String id,String tradeId,String shopId,String shop,long amount,long fee,String state,
                        String deadline,String created,String expires,long total,String delivery,String shopLocation,String recipient,
                        String phone,String address,String remark,boolean reviewed,List<Line> lines,List<Event> events,
                        String tradeState,long remainingSeconds,String pickupCode,List<String> actions) {}

    static List<String> buyerActions(String state,boolean reviewed,String tradeState) {
        if ("paying".equals(tradeState)) return List.of("refresh");
        if ("unpaid".equals(tradeState)) return List.of("pay");
        if (!"paid".equals(tradeState)) return List.of();
        return switch(state) {
            case "completed" -> List.of(reviewed ? "viewReview" : "review");
            case "ready" -> List.of("refund","pickup");
            case "preparing","delivering" -> List.of("refund");
            case "delivered" -> List.of("refund","confirm");
            case "refunding","arbitrating","refund_pending" -> List.of("progress");
            default -> List.of();
        };
    }
    public record Event(String text,String time,String action) {}
    private record Product(long shopId,String shop,String name,long price,int stock,String cover,String spec) {}

    private static String id() { return UUID.randomUUID().toString().replace("-",""); }
    private LocalDateTime now() { return LocalDateTime.now(clock).withNano(0); }
    private static void check(boolean ok,String message) { if (!ok) throw new BusinessException(message); }
    private void event(String order,String action,String note) {
        tradeEventMapper.insert(new TradeEvent().setOrderId(order).setActionName(action).setNote(note)
                .setCreatedAt(now()));
    }

    @Transactional
    public void configure(long community,Rule rule) {
        if (rule.shopId!=null && !rule.shopId.isBlank()) {
            check(rule.fee>=0 && rule.fee<=Integer.MAX_VALUE && rule.shopId.matches("[1-9][0-9]{0,18}"),"配送配置无效");
            check(!shopApplicationMapper.selectList(Wrappers.<ShopApplication>lambdaQuery()
                    .select(ShopApplication::getId).eq(ShopApplication::getCommunityId, community)
                    .eq(ShopApplication::getId, rule.shopId).eq(ShopApplication::getStatus, "approved")
                    .last("FOR UPDATE")).isEmpty(),"请选择本小区已审核商家");
        }
        deliveryRuleMapper.delete(Wrappers.<DeliveryRule>lambdaQuery()
                .eq(DeliveryRule::getCommunityId, community));
        shopDeliveryMapper.update(Wrappers.<ShopDelivery>lambdaUpdate()
                .eq(ShopDelivery::getCommunityId, community)
                .set(ShopDelivery::getDeliveryEnabled, false)
                .set(ShopDelivery::getPickupEnabled, true));
        if (rule.shopId!=null && !rule.shopId.isBlank()) {
            long shopId = Long.parseLong(rule.shopId);
            deliveryRuleMapper.insert(new DeliveryRule().setCommunityId(community)
                    .setShopId(shopId).setFee(rule.fee));
            upsertShopDelivery(community, shopId, true, true, rule.fee, "30分钟达");
        }
    }

    private void upsertShopDelivery(long community, long shopId, boolean deliveryEnabled, boolean pickupEnabled, long fee, String eta) {
        ShopDelivery existing = shopDeliveryMapper.selectById(shopId);
        if (existing == null) {
            shopDeliveryMapper.insert(new ShopDelivery()
                    .setShopId(shopId)
                    .setCommunityId(community)
                    .setDeliveryEnabled(deliveryEnabled)
                    .setPickupEnabled(pickupEnabled)
                    .setDeliveryFee(fee)
                    .setDeliveryEta(eta)
                    .setUpdatedAt(now()));
        } else {
            shopDeliveryMapper.updateById(existing
                    .setCommunityId(community)
                    .setDeliveryEnabled(deliveryEnabled)
                    .setPickupEnabled(pickupEnabled)
                    .setDeliveryFee(fee)
                    .setDeliveryEta(eta)
                    .setUpdatedAt(now()));
        }
    }

    public List<ShopDeliveryConfig> listShopDeliveries(long community) {
        List<ShopApplication> approved = shopApplicationMapper.selectList(Wrappers.<ShopApplication>lambdaQuery()
                .select(ShopApplication::getId, ShopApplication::getShop, ShopApplication::getLocation)
                .eq(ShopApplication::getCommunityId, community)
                .eq(ShopApplication::getStatus, "approved")
                .orderByAsc(ShopApplication::getId));
        if (approved.isEmpty()) return List.of();
        Map<Long, ShopDelivery> configMap = new HashMap<>();
        for (ShopDelivery row : shopDeliveryMapper.selectList(Wrappers.<ShopDelivery>lambdaQuery()
                .eq(ShopDelivery::getCommunityId, community))) {
            configMap.put(row.getShopId(), row);
        }
        Rule legacy = rule(community);
        List<ShopDeliveryConfig> result = new ArrayList<>(approved.size());
        for (ShopApplication shop : approved) {
            ShopDelivery cfg = configMap.get(shop.getId());
            if (cfg != null) {
                result.add(new ShopDeliveryConfig(
                        shop.getId().toString(),
                        shop.getShop(),
                        StrUtil.blankToDefault(shop.getLocation(), ""),
                        Boolean.TRUE.equals(cfg.getDeliveryEnabled()),
                        cfg.getPickupEnabled() == null || cfg.getPickupEnabled(),
                        cfg.getDeliveryFee() != null ? cfg.getDeliveryFee() : 0L,
                        StrUtil.blankToDefault(cfg.getDeliveryEta(), "30分钟达")));
            } else if (legacy != null && legacy.shopId().equals(shop.getId().toString())) {
                result.add(new ShopDeliveryConfig(
                        shop.getId().toString(),
                        shop.getShop(),
                        StrUtil.blankToDefault(shop.getLocation(), ""),
                        true,
                        true,
                        legacy.fee(),
                        "30分钟达"));
            } else {
                result.add(new ShopDeliveryConfig(
                        shop.getId().toString(),
                        shop.getShop(),
                        StrUtil.blankToDefault(shop.getLocation(), ""),
                        false,
                        true,
                        0L,
                        "30分钟达"));
            }
        }
        return result;
    }

    @Transactional
    public ShopDeliveryConfig saveShopDelivery(long community, long shopId, ShopDeliveryUpdate req) {
        check(req != null && (req.deliveryEnabled() || req.pickupEnabled()), "配送到家与到店自提至少开启一种");
        check(req.fee() >= 0 && req.fee() <= Integer.MAX_VALUE, "配送费设置无效");
        String eta = StrUtil.blankToDefault(StrUtil.trim(req.eta()), "30分钟达");
        check(eta.length() <= 32, "配送时效最多 32 字");
        ShopApplication shop = shopApplicationMapper.selectOne(Wrappers.<ShopApplication>lambdaQuery()
                .select(ShopApplication::getId, ShopApplication::getShop, ShopApplication::getLocation)
                .eq(ShopApplication::getCommunityId, community)
                .eq(ShopApplication::getId, shopId)
                .eq(ShopApplication::getStatus, "approved")
                .last("FOR UPDATE"));
        check(shop != null, "请选择本小区已审核商家");
        long fee = req.deliveryEnabled() ? req.fee() : 0L;
        upsertShopDelivery(community, shopId, req.deliveryEnabled(), req.pickupEnabled(), fee, eta);
        return new ShopDeliveryConfig(
                shop.getId().toString(),
                shop.getShop(),
                StrUtil.blankToDefault(shop.getLocation(), ""),
                req.deliveryEnabled(),
                req.pickupEnabled(),
                fee,
                eta);
    }

    public Rule rule(long community) {
        return deliveryRuleMapper.selectList(Wrappers.<DeliveryRule>lambdaQuery()
                .select(DeliveryRule::getShopId, DeliveryRule::getFee)
                .eq(DeliveryRule::getCommunityId, community)).stream().map(r -> new Rule(r.getShopId().toString(),r.getFee().longValue())).findFirst().orElse(null);
    }

    @Transactional
    public String create(long community,long user,Checkout form) {
        check(form.key!=null && form.key.matches("[a-zA-Z0-9_-]{8,64}"),"请求编号无效");
        check(!userMapper.selectList(Wrappers.<User>lambdaQuery().select(User::getId)
                .eq(User::getId, user).last("FOR UPDATE")).isEmpty(),"用户不存在");
        var prev=tradeRecordMapper.selectList(Wrappers.<TradeRecord>lambdaQuery().select(TradeRecord::getId)
                .eq(TradeRecord::getUserId, user).eq(TradeRecord::getRequestKey, form.key)).stream().map(TradeRecord::getId).toList();
        if (!prev.isEmpty()) return prev.get(0);
        boolean legacyDelivery="delivery".equals(form.delivery);
        boolean legacyPickup="pickup".equals(form.delivery);
        boolean hasShopMap = form.shopDeliveries != null && !form.shopDeliveries.isEmpty();
        check(legacyDelivery || legacyPickup || "mixed".equals(form.delivery) || hasShopMap,"配送方式无效");
        check(form.phone!=null && form.phone.matches("1[3-9][0-9]{9}") && form.recipient!=null && !form.recipient.isBlank()
            && form.recipient.length()<=40 && form.address!=null && form.address.length()<=200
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
            var row=queries.lockProduct(product, community, ShopCollectionService.simulation(environment)).stream().map(r -> new Product(r.getShopId().longValue(),r.getShop(),r.getName(),r.getPrice().longValue(),r.getStock(),r.getCover(),r.getSpec())).findFirst().orElseThrow(()->new BusinessException("商品已下架、门店未开通收款或超出服务范围"));
            check(row.stock>=qty,"库存不足："+row.name);
            shops.put(row.shopId,row.shop);
            groups.computeIfAbsent(row.shopId,k->new ArrayList<>()).add(new Line(String.valueOf(product),row.name,row.price,qty,row.cover,row.spec));
            total+=row.price*qty;
        }
        long goodsTotal=total;
        long discount=0;
        Offer campaign=null;
        if(form.promoId!=null) {
            check(form.voucherId==null,"优惠券和促销请任选一种");
            var rows=live(community,form.promoId);
            campaign=rows.isEmpty()?null:offer(rows.get(0),user,goodsTotal,groups.keySet());
            check(campaign!=null,"活动已变更或预算不足，请重新选择");
            discount=campaign.saving;
            total-=discount;
        }
        if (form.voucherId!=null) {
            var amounts=queries.lockDiscount(form.voucherId, user, now(), community, goodsTotal);
            check(!amounts.isEmpty(),"所选优惠券已过期或不适用");
            discount=amounts.get(0);
            total-=discount;
        }

        // 解析每个店铺的配送规则并逐店校验履约方式与运费
        Map<Long, ShopDeliveryConfig> deliveryMap = new HashMap<>();
        for (ShopDeliveryConfig cfg : listShopDeliveries(community)) {
            deliveryMap.put(Long.valueOf(cfg.shopId()), cfg);
        }
        Map<Long, String> shopModes = new HashMap<>();
        Map<Long, Long> shopFees = new HashMap<>();
        boolean hasDelivery = false;
        boolean hasPickup = false;
        if (hasShopMap) {
            for (Long shopId : groups.keySet()) {
                ShopDeliveryConfig cfg = deliveryMap.getOrDefault(shopId,
                        new ShopDeliveryConfig(shopId.toString(), shops.get(shopId), "", false, true, 0L, "30分钟达"));
                String mode = form.shopDeliveries.get(shopId.toString());
                if (mode == null) {
                    mode = cfg.deliveryEnabled() ? "delivery" : "pickup";
                }
                check("delivery".equals(mode) || "pickup".equals(mode), "配送方式无效");
                if ("delivery".equals(mode)) {
                    check(cfg.deliveryEnabled(), shops.get(shopId) + " 暂不支持配送，请选择到店自提");
                    hasDelivery = true;
                    shopFees.put(shopId, cfg.fee());
                    total += cfg.fee();
                } else {
                    check(cfg.pickupEnabled(), shops.get(shopId) + " 仅支持配送到家");
                    hasPickup = true;
                    shopFees.put(shopId, 0L);
                }
                shopModes.put(shopId, mode);
            }
        } else {
            // 兼容旧客户端仅传整单 delivery 字段
            for (Long shopId : groups.keySet()) {
                ShopDeliveryConfig cfg = deliveryMap.getOrDefault(shopId,
                        new ShopDeliveryConfig(shopId.toString(), shops.get(shopId), "", false, true, 0L, "30分钟达"));
                if (legacyDelivery && cfg.deliveryEnabled()) {
                    hasDelivery = true;
                    shopModes.put(shopId, "delivery");
                    shopFees.put(shopId, cfg.fee());
                    total += cfg.fee();
                } else {
                    check(cfg.pickupEnabled() || legacyDelivery, shops.get(shopId) + " 仅支持配送到家");
                    hasPickup = true;
                    shopModes.put(shopId, "pickup");
                    shopFees.put(shopId, 0L);
                }
            }
            if (legacyDelivery) {
                check(hasDelivery, "本单尚未配置配送，请选择自提");
            }
        }
        check(!hasDelivery || !form.address.isBlank(), "请检查收货信息");
        String tradeDelivery = hasDelivery && hasPickup ? "mixed" : hasDelivery ? "delivery" : "pickup";
        check(total==form.amount && total>0,"金额已变化，请刷新确认");
        String trade=id();
        LocalDateTime start=now();
        tradeRecordMapper.insert(new TradeRecord().setId(trade).setCommunityId(community)
                .setUserId(user).setRequestKey(form.key).setAmount(total).setDelivery(tradeDelivery)
                .setRecipient(form.recipient).setPhone(form.phone).setAddress(hasDelivery?form.address:"")
                .setRemark(form.remark).setState("unpaid").setCreatedAt(start)
                .setExpiresAt(start.plusMinutes(30)));
        if (form.voucherId!=null) check(userVoucherMapper.update(Wrappers.<UserVoucher>lambdaUpdate()
                .set(UserVoucher::getState, "locked").set(UserVoucher::getTradeId, trade)
                .eq(UserVoucher::getId, form.voucherId).eq(UserVoucher::getUserId, user)
                .eq(UserVoucher::getState, "usable"))==1,"优惠券已锁定");
        long cumulative=0,applied=0;
        for (var entry:groups.entrySet()) {
            String order=id();
            long fee=shopFees.getOrDefault(entry.getKey(), 0L);
            String mode=shopModes.getOrDefault(entry.getKey(), "pickup");
            long subtotal=entry.getValue().stream().mapToLong(l->l.qty*l.price).sum();
            cumulative+=subtotal;
            long target=java.math.BigInteger.valueOf(cumulative).multiply(java.math.BigInteger.valueOf(discount))
                .divide(java.math.BigInteger.valueOf(goodsTotal)).longValueExact();
            long amount=subtotal+fee-(target-applied);
            applied=target;
            shopOrderMapper.insert(new ShopOrder().setId(order).setTradeId(trade).setShopId(entry.getKey())
                    .setShop(shops.get(entry.getKey())).setAmount(amount).setFee(fee).setDelivery(mode).setState("unpaid"));
            for (var line:entry.getValue()) {
                tradeLineMapper.insert(new TradeLine().setOrderId(order).setProductId(Long.valueOf(line.id))
                        .setName(line.name).setPrice(line.price).setQty(line.qty).setCover(line.cover).setSpec(line.spec));
                adjust(line.id,-line.qty,order);
            }
            if(campaign!=null) {
                usage.apply(order,form.promoId,subtotal+fee-amount);
                event(order,"promotion","参加活动："+campaign.name+" · "+campaign.rule);
            }
            event(order,"create","已提交，等待统一付款");
        }
        return trade;
    }

    private void adjust(String product,int qty,String order) {
        check(shopProductMapper.update(Wrappers.<ShopProduct>lambdaUpdate()
                .setIncrBy(ShopProduct::getStock, qty).eq(ShopProduct::getId, product)
                .ge(ShopProduct::getStock, -qty))==1,"库存更新失败");
        stockEventMapper.insert(new StockEvent().setProductId(Long.valueOf(product)).setQtyChange(qty).setNote(order));
    }

    // No client endpoint. Only the verified payment adapter may call this method.
    @Transactional
    public void paid(String trade,long amount,String channel) {
        check(channel!=null && !channel.isBlank(),"缺少渠道流水");
        var states=tradeRecordMapper.selectList(Wrappers.<TradeRecord>lambdaQuery().select(TradeRecord::getState)
                .eq(TradeRecord::getId, trade).eq(TradeRecord::getAmount, amount).last("FOR UPDATE")).stream().map(TradeRecord::getState).toList();
        check(!states.isEmpty(),"支付金额不符");
        if ("paid".equals(states.get(0))) {
            check(!tradeRecordMapper.selectList(Wrappers.<TradeRecord>lambdaQuery().select(TradeRecord::getId)
                    .eq(TradeRecord::getId, trade).eq(TradeRecord::getChannelId, channel)).isEmpty(),"渠道流水不匹配");
            return;
        }
        check(Set.of("unpaid","paying").contains(states.get(0)),"订单已关闭，需核对渠道流水");
        var shopIds = shopOrderMapper.selectList(Wrappers.<ShopOrder>lambdaQuery().select(ShopOrder::getShopId)
                .eq(ShopOrder::getTradeId, trade)).stream().map(ShopOrder::getShopId).distinct().toList();
        boolean simulated = ShopCollectionService.simulation(environment) && channel.startsWith("SIM-M-");
        check(!shopIds.isEmpty() && shopApplicationMapper.selectCount(Wrappers.<ShopApplication>lambdaQuery()
                .in(ShopApplication::getId, shopIds).eq(ShopApplication::getStatus,"approved")
                .in(ShopApplication::getPayState, simulated ? List.of("active","simulated") : List.of("active")))
                == shopIds.size(), "门店未开通对应收款方式");
        tradeRecordMapper.update(Wrappers.<TradeRecord>lambdaUpdate()
                .set(TradeRecord::getState, "paid").set(TradeRecord::getChannelId, channel)
                .eq(TradeRecord::getId, trade));
        userVoucherMapper.update(Wrappers.<UserVoucher>lambdaUpdate()
                .set(UserVoucher::getState, "used").eq(UserVoucher::getTradeId, trade)
                .eq(UserVoucher::getState, "locked"));
        shopOrderMapper.update(Wrappers.<ShopOrder>lambdaUpdate().set(ShopOrder::getState, "pending")
                .eq(ShopOrder::getTradeId, trade));
        for (String order:shopOrderMapper.selectList(Wrappers.<ShopOrder>lambdaQuery().select(ShopOrder::getId)
                .eq(ShopOrder::getTradeId, trade)).stream().map(ShopOrder::getId).toList()) {
            for (var line:lines(order)) shopProductMapper.update(Wrappers.<ShopProduct>lambdaUpdate()
                    .setIncrBy(ShopProduct::getSales, line.qty).eq(ShopProduct::getId, line.id));
            event(order,"paid","已付款，等待商家接单");
        }
    }

    private List<Line> lines(String order) {
        return tradeLineMapper.selectList(Wrappers.<TradeLine>lambdaQuery().eq(TradeLine::getOrderId, order)
                .orderByAsc(TradeLine::getProductId)).stream().map(r -> new Line(r.getProductId().toString(),r.getName(),r.getPrice().longValue(),r.getQty(),r.getCover(),r.getSpec())).toList();
    }

    public List<Order> list(long user, Long merchantShopId) {
        return list(user,merchantShopId,null);
    }

    public List<Order> list(long user, Long merchantShopId, String tradeId) {
        boolean owner=merchantShopId==null;
        var time = now();
        var format = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        return queries.orders(user, merchantShopId, tradeId).stream().map(r -> {
            String order=r.getId();
            List<Event> events=tradeEventMapper.selectList(Wrappers.<TradeEvent>lambdaQuery()
                    .select(TradeEvent::getNote, TradeEvent::getCreatedAt, TradeEvent::getActionName).eq(TradeEvent::getOrderId, order)
                    .orderByAsc(TradeEvent::getId)).stream().map(e -> new Event(e.getNote(),e.getCreatedAt().format(format),e.getActionName())).toList();
            String state=fulfillmentState(r.getDelivery(), r.getState());
            return new Order(order,r.getTradeId(),r.getShopId(),r.getShop(),
                r.getAmount().longValue(),r.getFee().longValue(),state,"preparing".equals(state) ? null : r.getDeadline(),
                r.getCreatedAt(),r.getExpiresAt().format(format),owner?r.getTotal().longValue():r.getAmount().longValue(),
                r.getDelivery(),StrUtil.blankToDefault(r.getShopLocation(), ""),r.getRecipient(),r.getPhone(),r.getAddress(),
                r.getRemark(),r.getReviewed(),lines(order),events,r.getTradeState(),
                "unpaid".equals(r.getTradeState()) ? Math.max(0,Duration.between(time,r.getExpiresAt()).getSeconds()) : 0,
                owner && tradeId != null ? r.getPickupCode() : null,
                owner ? buyerActions(state,r.getReviewed(),r.getTradeState()) : List.of());
        }).toList();
    }

    // 历史自提单没有交接凭证，保留待处理状态，由商家备妥后再核销。
    static String fulfillmentState(String delivery, String state) {
        return "pickup".equals(delivery) && Set.of("accepted","delivering","delivered").contains(state)
                ? "preparing" : state;
    }

    private static final java.security.SecureRandom PICKUP_RANDOM = new java.security.SecureRandom();
    private static final int MAX_FAILURES = 5;

    private static final class WrongPickupCode extends BusinessException {
        WrongPickupCode(String message) { super(message); }
    }

    private void preparePickup(String order) {
        for (int attempt = 0; attempt < 5; attempt++) {
            String code = Integer.toString(100000 + PICKUP_RANDOM.nextInt(900000));
            try {
                shopOrderMapper.update(Wrappers.<ShopOrder>lambdaUpdate()
                        .set(ShopOrder::getState, "ready").set(ShopOrder::getDeadline, null)
                        .set(ShopOrder::getPickupCode, code).set(ShopOrder::getPickupFailures, 0)
                        .set(ShopOrder::getPickupLockedUntil, null).eq(ShopOrder::getId, order));
                return;
            } catch (org.springframework.dao.DuplicateKeyException collision) {
                // 其他门店正在使用该码，重新分配。
            }
        }
        throw new BusinessException("取货码分配失败，请重试");
    }

    private void verifyPickup(ShopOrder row, String code) {
        var time = now();
        var lockedUntil = row.getPickupLockedUntil();
        check(lockedUntil == null || !time.isBefore(lockedUntil), "核销暂时锁定，请稍后再试");
        check(code != null && code.matches("[0-9]{6}"), "请输入六位取货码");
        if (!code.equals(row.getPickupCode())) {
            int failures = lockedUntil == null ? row.getPickupFailures() + 1 : 1;
            boolean lock = failures >= MAX_FAILURES;
            shopOrderMapper.update(Wrappers.<ShopOrder>lambdaUpdate()
                    .set(ShopOrder::getPickupFailures, failures)
                    .set(ShopOrder::getPickupLockedUntil, lock ? time.plusMinutes(5) : null)
                    .eq(ShopOrder::getId, row.getId()));
            throw new WrongPickupCode(lock ? "连续输错五次，请五分钟后重试" : "取货码不正确，请核对后重试");
        }
        check(shopOrderMapper.update(Wrappers.<ShopOrder>lambdaUpdate()
                .set(ShopOrder::getState, "completed").set(ShopOrder::getCompletedAt, time)
                .set(ShopOrder::getPickupCode, null).set(ShopOrder::getPickupFailures, 0)
                .set(ShopOrder::getPickupLockedUntil, null).set(ShopOrder::getDeadline, null)
                .eq(ShopOrder::getId, row.getId()).eq(ShopOrder::getDelivery, "pickup")
                .eq(ShopOrder::getState, "ready")) == 1, "订单状态已变化，请刷新");
        event(row.getId(), "verifyPickup", "门店已核销，取货完成");
    }

    // 仅输错取货码时提交错误次数，其他异常照常回滚。
    @Transactional(noRollbackFor = WrongPickupCode.class)
    public void act(String order,long user,Long merchantShopId,String action,String note) {
        boolean owner=merchantShopId==null;
        var current=queries.lockOrder(order, user, merchantShopId);
        check(!current.isEmpty(),"订单不存在");
        var row=current.get(0);
        boolean pickup="pickup".equals(row.getDelivery());
        String state=fulfillmentState(row.getDelivery(), row.getState());
        if (!owner && "accept".equals(action) && state.equals("pending")) {
            shopOrderMapper.update(Wrappers.<ShopOrder>lambdaUpdate().set(ShopOrder::getState, pickup ? "preparing" : "accepted")
                    .eq(ShopOrder::getId, order));
            event(order,action,pickup ? "商家已接单，正在备货" : "商家已接单");
        } else if (!owner && pickup && "ready".equals(action) && state.equals("preparing")) {
            preparePickup(order);
            event(order,action,"商品已备好，请到店出示取货码");
        } else if (!owner && pickup && "verifyPickup".equals(action) && state.equals("ready")) {
            verifyPickup(row, note);
        } else if (!owner && !pickup && "start".equals(action) && state.equals("accepted")) {
            shopOrderMapper.update(Wrappers.<ShopOrder>lambdaUpdate()
                    .set(ShopOrder::getState, "delivering").eq(ShopOrder::getId, order));
            event(order,action,"商家已开始配送");
        } else if (!owner && !pickup && "deliver".equals(action) && state.equals("delivering")) {
            shopOrderMapper.update(Wrappers.<ShopOrder>lambdaUpdate().set(ShopOrder::getState, "delivered")
                    .set(ShopOrder::getDeadline, now().plusHours(24)).eq(ShopOrder::getId, order));
            event(order,action,"商家已交付，请在 24 小时内确认");
        } else if (owner && !pickup && "confirm".equals(action) && state.equals("delivered")) {
            complete(order,false);
        } else if (owner && "refund".equals(action) &&
                (pickup ? Set.of("preparing","ready") : Set.of("delivering","delivered")).contains(state)) {
            check(note!=null && !note.isBlank() && note.length()<=200,"请填写售后原因");
            var deadline=pickup ? null : row.getDeadline();
            Long remaining=deadline==null ? null : Math.max(0,Duration.between(now(),deadline).getSeconds());
            shopOrderMapper.update(Wrappers.<ShopOrder>lambdaUpdate().set(ShopOrder::getPriorState, state)
                    .set(ShopOrder::getState, "refunding").set(ShopOrder::getRemainingSeconds, remaining)
                    .set(ShopOrder::getDeadline, now().plusHours(24)).eq(ShopOrder::getId, order));
            event(order,action,"业主申请售后："+note);
        } else if (!owner && "agree".equals(action) && state.equals("refunding")) {
            shopOrderMapper.update(Wrappers.<ShopOrder>lambdaUpdate()
                    .set(ShopOrder::getState, "refund_pending").set(ShopOrder::getDeadline, null)
                    .set(ShopOrder::getPickupCode, null)
                    .eq(ShopOrder::getId, order));
            event(order,action,sim.refundSimulated(order)?"商家同意，模拟款已退回付款人":"商家同意，等待原路退款");
        } else throw new BusinessException("当前状态不允许此操作");
    }

    private void complete(String order,boolean automatic) {
        if (shopOrderMapper.update(Wrappers.<ShopOrder>lambdaUpdate().set(ShopOrder::getState, "completed")
                .set(ShopOrder::getCompletedAt, now()).set(ShopOrder::getDeadline, null)
                .eq(ShopOrder::getDelivery, "delivery")
                .eq(ShopOrder::getId, order).eq(ShopOrder::getState, "delivered"))==1) event(order,"completed",automatic?"送达满 24 小时自动确认":"业主已确认完成");
    }

    @Transactional
    public void expire() {
        var time=now();
        // Only trades that never entered a payment channel are safe to release immediately.
        for (String trade:tradeRecordMapper.selectList(Wrappers.<TradeRecord>lambdaQuery().select(TradeRecord::getId)
                .eq(TradeRecord::getState, "unpaid").le(TradeRecord::getExpiresAt, time)
                .orderByAsc(TradeRecord::getId).last("LIMIT 100 FOR UPDATE")).stream().map(TradeRecord::getId).toList()) {
            userVoucherMapper.update(Wrappers.<UserVoucher>lambdaUpdate()
                    .set(UserVoucher::getState, "usable").set(UserVoucher::getTradeId, null)
                    .eq(UserVoucher::getTradeId, trade).eq(UserVoucher::getState, "locked"));
            tradeRecordMapper.update(Wrappers.<TradeRecord>lambdaUpdate()
                    .set(TradeRecord::getState, "closed").eq(TradeRecord::getId, trade));
            shopOrderMapper.update(Wrappers.<ShopOrder>lambdaUpdate().set(ShopOrder::getState, "closed")
                    .eq(ShopOrder::getTradeId, trade));
            for (String order:shopOrderMapper.selectList(Wrappers.<ShopOrder>lambdaQuery().select(ShopOrder::getId)
                    .eq(ShopOrder::getTradeId, trade)).stream().map(ShopOrder::getId).toList()) {
                for (Line line:lines(order)) adjust(line.id,line.qty,order);
                event(order,"closed","超过 30 分钟未付，订单已关闭");
            }
        }
        for (String order:shopOrderMapper.selectList(Wrappers.<ShopOrder>lambdaQuery().select(ShopOrder::getId)
                .and(w -> w.eq(ShopOrder::getState, "refunding")
                        .or(d -> d.eq(ShopOrder::getState, "delivered").eq(ShopOrder::getDelivery, "delivery")))
                .le(ShopOrder::getDeadline, time)
                .orderByAsc(ShopOrder::getId).last("LIMIT 100 FOR UPDATE")).stream().map(ShopOrder::getId).toList()) {
            if (shopOrderMapper.update(Wrappers.<ShopOrder>lambdaUpdate()
                    .set(ShopOrder::getState, "arbitrating").set(ShopOrder::getDeadline, null)
                    .eq(ShopOrder::getId, order).eq(ShopOrder::getState, "refunding"))==1)
                event(order,"arbitrating","售后超过 24 小时未处理，已转物业仲裁");
            else complete(order,true);
        }
    }
}
