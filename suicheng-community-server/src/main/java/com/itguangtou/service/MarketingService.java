package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.mapper.CommunityMapper;
import com.itguangtou.mapper.CouponMapper;
import com.itguangtou.mapper.MarketingPolicyMapper;
import com.itguangtou.mapper.MarketingQueryMapper;
import com.itguangtou.mapper.PromotionMapper;
import com.itguangtou.mapper.UserVoucherMapper;
import com.itguangtou.mapper.VoucherBatchMapper;
import com.itguangtou.pojo.entity.Community;
import com.itguangtou.pojo.entity.Coupon;
import com.itguangtou.pojo.entity.MarketingPolicy;
import com.itguangtou.pojo.entity.Promotion;
import com.itguangtou.pojo.entity.UserVoucher;
import com.itguangtou.pojo.entity.VoucherBatch;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class MarketingService {
    private final CommunityMapper communityMapper;
    private final CouponMapper couponMapper;
    private final MarketingPolicyMapper marketingPolicyMapper;
    private final PromotionMapper promotionMapper;
    private final com.itguangtou.mapper.PromotionUsageMapper usage;
    private final UserVoucherMapper userVoucherMapper;
    private final VoucherBatchMapper voucherBatchMapper;
    private final MarketingQueryMapper queries;

    public record Staff(long community,long user,String name,String role) {
        public void manager() { check("manager".equals(role),"需要物业经理权限"); }
        public void write() { check("manager".equals(role)||"operator".equals(role),"需要运营权限"); }
    }
    public record Policy(int grantLimit,long monthBudget,int approveAmount,boolean allowIndividual) {}
    public record Voucher(String id,String name,String type,long amount,long threshold,int total,int validDays,
                          int perUser,String desc,String status,String creator,String reviewer,String reviewNote,
                          String createTime,String reviewTime,int issued,int used) {}
    public record Wallet(String id,String couponId,String name,String type,long amount,long threshold,String status,String expire,String note) {}
    public record Offer(String id,String name,String type,long amount,long threshold,int validDays,
                        int perUser,int received,String note,String state) {}
    public record Center(boolean eligible,List<Offer> offers) {}
    public record Owner(String id,String name,String building,String room,String label,String phone,List<String> tags) {}
    public record Grant(long couponId,String targetType,String targetValue,List<Long> ownerIds,int perUser,String note,String key) {}
    public record Batch(String id,String couponId,String couponName,String target,int count,int ownerCount,int perUser,
                        String by,String approvedBy,String time,String note) {}
    public record Promo(String id,String name,String type,String rule,LocalDate start,LocalDate end,String scope,long budget,String status,String creator,long orders,long gmv,long saving) {}
    public record Dashboard(String role,Policy policy,long used,List<Voucher> coupons,List<Owner> owners,List<Batch> records,List<Promo> promos) {}

    private static void check(boolean ok,String message) { if (!ok) throw new BusinessException(message); }
    private static boolean valid(String s,int length) { return s!=null && !s.isBlank() && s.length()<=length; }
    private Policy policy(long community) {
        return marketingPolicyMapper.selectList(Wrappers.<MarketingPolicy>lambdaQuery()
                .eq(MarketingPolicy::getCommunityId, community)).stream().map(r -> new Policy(r.getGrantLimit(),r.getMonthBudget().longValue(),r.getApproveAmount(),r.getIndividual())).findFirst().orElse(new Policy(200,500000,3000,true));
    }
    private void lock(long community) {
        check(!communityMapper.selectList(Wrappers.<Community>lambdaQuery().select(Community::getId)
                .eq(Community::getId, community).last("FOR UPDATE")).isEmpty(),"小区不存在");
    }
    @Transactional
    public void configure(Staff staff,Policy p) {
        staff.manager();
        lock(staff.community);
        check(p.grantLimit>0 && p.monthBudget>=used(staff.community) && p.approveAmount>0,"规则或预算无效");
        marketingPolicyMapper.delete(Wrappers.<MarketingPolicy>lambdaQuery()
                .eq(MarketingPolicy::getCommunityId, staff.community));
        marketingPolicyMapper.insert(new MarketingPolicy().setCommunityId(staff.community)
                .setGrantLimit(p.grantLimit).setMonthBudget(p.monthBudget).setApproveAmount(p.approveAmount)
                .setIndividual(p.allowIndividual));
    }
    private long used(long community) {
        return queries.spent(community, YearMonth.now().toString());
    }
    private List<Owner> owners(long community) {
        var rows=queries.owners(community).stream().map(r -> new Owner(r.getUserId(),r.getName(),r.getBuilding(),r.getRoomNo(),r.getFullRoom(),
                r.getPhone().replaceFirst("^(...)[0-9]{4}","$1****"), List.of(switch(r.getRelation()){
                    case 1 -> "业主"; case 4 -> "租户"; default -> "家属"; }))).toList();
        Map<String,Owner> unique=new LinkedHashMap<>();
        rows.forEach(row->unique.putIfAbsent(row.id,row));
        return new ArrayList<>(unique.values());
    }

    public List<Wallet> wallet(long community,long user) {
        return queries.wallet(community, user).stream().map(r -> new Wallet(r.getId(),r.getVoucherId(),r.getName(),r.getCategory(),r.getAmount().longValue(),r.getMinSpend().longValue(),
            "used".equals(r.getState())?"used":r.getExpiresAt().isAfter(LocalDateTime.now())?"usable":"expired",
            r.getExpiresAt().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),r.getDescription())).toList();
    }

    private List<Voucher> coupons(long community) {
        return queries.coupons(community).stream().map(r -> new Voucher(r.getId(),r.getName(),r.getCategory(),r.getAmount().longValue(),
            r.getMinSpend().longValue(),r.getTotal(),r.getValidity(),r.getPerUser(),r.getDescription(),
            r.getStatus(),r.getCreator(),r.getReviewer(),r.getReviewNote(),
            r.getCreatedAt(),r.getReviewedAt(),r.getIssued(),r.getRedeemed())).toList();
    }

    public Dashboard dashboard(Staff s) {
        var records=queries.batches(s.community).stream().map(r -> new Batch(r.getId(),r.getVoucherId(),r.getName(),r.getLabel(),
            r.getQty(),r.getOwners(),r.getPerUser(),r.getOperatorName(),r.getReviewer(),
            r.getCreatedAt(),r.getNote())).toList();
        var promos=promotionMapper.selectList(Wrappers.<Promotion>lambdaQuery()
                .eq(Promotion::getCommunityId, s.community).ne(Promotion::getStatus, "deleted")
                .orderByDesc(Promotion::getId)).stream().map(r -> {var stats=usage.stats(r.getId()); return new Promo(r.getId().toString(),r.getName(),r.getCategory(),r.getDescription(),
                r.getStarts(),r.getEnds(),r.getScopeText(),
                r.getBudget().longValue(),r.getStatus(),r.getCreator(),stats.quantity(),stats.net(),stats.used());}).toList();
        return new Dashboard(s.role,policy(s.community),used(s.community),coupons(s.community),
            "service".equals(s.role)?List.of():owners(s.community),records,promos);
    }

    public void create(Staff s,Voucher v) {
        s.write();
        check(valid(v.name,80) && v.amount>0 && v.amount<=100000000 && v.threshold>=0 && v.total>0 && v.total<=100000 &&
            v.validDays>0 && v.validDays<=3650 && v.perUser>=1 && v.perUser<=5 && valid(v.type,16)
            && Set.of("mall","fee","service").contains(v.type),"请检查券面额、门槛、库存及有效期");
        couponMapper.insert(new Coupon().setCommunityId(s.community).setName(v.name)
                .setCategory(v.type).setAmount(v.amount).setMinSpend(v.threshold).setTotal(v.total)
                .setValidity(v.validDays).setPerUser(v.perUser).setDescription(v.desc==null?"":v.desc)
                .setStatus("draft".equals(v.status)?"draft":"pending").setCreator(s.name));
    }

    @Transactional
    public void change(Staff s,long id,String action,String reason) {
        s.write();
        lock(s.community);
        if ("publish".equals(action) || "unpublish".equals(action)) {
            s.manager();
            boolean publish="publish".equals(action);
            check(couponMapper.update(Wrappers.<Coupon>lambdaUpdate()
                    .set(Coupon::getStatus, publish?"public":"on").eq(Coupon::getCommunityId, s.community)
                    .eq(Coupon::getId, id).eq(Coupon::getStatus, publish?"on":"public"))==1,"请刷新优惠券状态");
            return;
        }
        if ("approve".equals(action)||"reject".equals(action)) {
            s.manager();
            if ("reject".equals(action)) check(valid(reason,200),"请填写驳回原因");
            check(couponMapper.update(Wrappers.<Coupon>lambdaUpdate()
                    .set(Coupon::getStatus, "approve".equals(action)?"on":"rejected")
                    .set(Coupon::getReviewer, s.name).set(Coupon::getReviewedAt, LocalDateTime.now())
                    .set(Coupon::getReviewNote, reason).eq(Coupon::getCommunityId, s.community)
                    .eq(Coupon::getId, id).eq(Coupon::getStatus, "pending"))==1,"请刷新审批状态");
        } else {
            var change = Wrappers.<Coupon>lambdaUpdate().eq(Coupon::getCommunityId, s.community)
                    .eq(Coupon::getId, id);
            switch (action) {
                case "submit", "delete" -> change.in(Coupon::getStatus, "draft", "rejected")
                        .set(Coupon::getStatus, "submit".equals(action) ? "pending" : "deleted");
                case "toggle" -> {
                    check(queries.toggleCoupon(s.community, id) == 1, "状态已变化");
                    return;
                }
                default -> throw new BusinessException("操作无效");
            }
            check(couponMapper.update(change)==1,"状态已变化");
        }
    }

    @Transactional
    public void promo(Staff s,Promo p) {
        s.write();
        check(valid(p.name,80) && valid(p.rule,255) && p.start!=null && p.end!=null && !p.end.isBefore(p.start)
            && p.budget>=0 && valid(p.scope,100) && valid(p.type,24),"活动信息不完整");
        if(!Set.of("deleted","ended").contains(Objects.toString(p.status,"")))
            check(CampaignRule.parse(p.type,p.rule)!=null,"请按示例填写规则：满80减15、8.5折或满80赠手提袋");
        if(p.id!=null && !p.id.isBlank()) {
            var old=promotionMapper.selectOne(Wrappers.<Promotion>lambdaQuery().eq(Promotion::getId,p.id)
                .eq(Promotion::getCommunityId,s.community).last("FOR UPDATE"));
            check(old!=null,"活动不存在");
            if(!old.getCategory().equals(p.type) || !old.getDescription().equals(p.rule) || !old.getScopeText().equals(p.scope)
                || !old.getEnds().equals(p.end) || !old.getStarts().equals(p.start)) usage.clear(old.getId());
            check(usage.stats(old.getId()).used()<=p.budget,"预算低于已占用优惠金额");
        }
        if (p.id==null || p.id.isBlank())
            promotionMapper.insert(new Promotion().setName(p.name).setCategory(p.type)
                    .setDescription(p.rule).setStarts(p.start).setEnds(p.end).setScopeText(p.scope)
                    .setBudget(p.budget).setStatus("pending").setCreator(s.name).setCommunityId(s.community));
        else check(promotionMapper.update(Wrappers.<Promotion>lambdaUpdate().set(Promotion::getName, p.name)
                .set(Promotion::getCategory, p.type).set(Promotion::getDescription, p.rule)
                .set(Promotion::getStarts, p.start).set(Promotion::getEnds, p.end)
                .set(Promotion::getScopeText, p.scope).set(Promotion::getBudget, p.budget)
                .set(Promotion::getStatus, Set.of("on","ended","deleted").contains(p.status)?p.status:"pending")
                .eq(Promotion::getCommunityId, s.community).eq(Promotion::getId, p.id)
                .ne(Promotion::getStatus, "deleted"))==1,"活动不存在");
    }

    @Transactional
    public int grant(Staff s,Grant g) {
        s.write();
        check(valid(g.key,64) && g.perUser>=1 && g.perUser<=5,"发放参数无效");
        lock(s.community);
        var previous=voucherBatchMapper.selectList(Wrappers.<VoucherBatch>lambdaQuery().select(VoucherBatch::getQty)
                .eq(VoucherBatch::getCommunityId, s.community).eq(VoucherBatch::getRequestKey, g.key)).stream().map(VoucherBatch::getQty).toList();
        if (!previous.isEmpty()) return previous.get(0);
        var rule=policy(s.community);
        var voucher=coupons(s.community).stream().filter(v->Long.parseLong(v.id)==g.couponId && Set.of("on","public").contains(v.status))
            .findFirst().orElseThrow(()->new BusinessException("优惠券未启用"));
        if ("custom".equals(g.targetType)) check(rule.allowIndividual,"未开放逐户发放");
        Set<Long> custom=g.ownerIds==null?Set.of():new HashSet<>(g.ownerIds);
        var selected=owners(s.community).stream().filter(o->switch(g.targetType) {
            case "all" -> true;
            case "custom" -> custom.contains(Long.valueOf(o.id));
            case "building" -> o.building.equals(g.targetValue);
            case "tag" -> o.tags.contains(g.targetValue);
            default -> false;
        }).toList();
        if ((long)selected.size()*g.perUser>rule.grantLimit) s.manager();
        int left=voucher.total-voucher.issued;
        List<String> recipients=new ArrayList<>();
        for (var owner:selected) {
            if (left<=0) break;
            int issued=Math.toIntExact(userVoucherMapper.selectCount(Wrappers.<UserVoucher>lambdaQuery()
                    .eq(UserVoucher::getUserId, owner.id).eq(UserVoucher::getVoucherId, g.couponId)));
            int count=Math.min(left,Math.min(g.perUser,Math.max(0,voucher.perUser-issued)));
            for (int i=0;i<count;i++) recipients.add(owner.id);
            left-=count;
        }
        check(!recipients.isEmpty(),"无可发放对象或库存不足");
        String target="all".equals(g.targetType)?"全体业主":"custom".equals(g.targetType)?"逐户":g.targetValue;
        issue(s.community,voucher,g.key,target,s.name,g.perUser,g.note,recipients,rule);
        return recipients.size();
    }

    private boolean eligible(long community,long user) {
        return !queries.eligibleMembers(community, user).isEmpty();
    }

    private Map<String,Integer> received(long community,long user) {
        Map<String,Integer> counts=new HashMap<>();
        queries.received(community, user).forEach(r -> { counts.put(r.getId(),r.getQuantity()); });
        return counts;
    }

    public Center center(long community,long user) {
        if (!eligible(community,user)) return new Center(false,List.of());
        var counts=received(community,user);
        long budget=policy(community).monthBudget-used(community);
        var offers=coupons(community).stream().filter(v->"public".equals(v.status)).map(v->{
            int count=counts.getOrDefault(v.id,0);
            String state=count>=v.perUser?"claimed":v.issued>=v.total?"empty":v.amount>budget?"unavailable":"available";
            return new Offer(v.id,v.name,v.type,v.amount,v.threshold,v.validDays,v.perUser,count,v.desc,state);
        }).toList();
        return new Center(true,offers);
    }

    @Transactional
    public void claim(long community,long user,long id,int expectedReceived) {
        // 与物业发放共用小区锁，串行核对库存、个人限额和预算。
        lock(community);
        check(eligible(community,user),"请先完成本小区房屋认证");
        var voucher=coupons(community).stream().filter(v->Long.toString(id).equals(v.id) && "public".equals(v.status))
            .findFirst().orElseThrow(()->new BusinessException("该券未开放领取"));
        int count=received(community,user).getOrDefault(voucher.id,0);
        check(count==expectedReceived,"领取记录已更新，请刷新");
        check(count<voucher.perUser,"已达到领取上限");
        check(voucher.issued<voucher.total,"该券已领完");
        issue(community,voucher,"claim-"+id+"-"+user+"-"+count,"领券中心","住户自领",1,"",
            List.of(Long.toString(user)),policy(community));
    }

    private void issue(long community,Voucher voucher,String key,String target,String operator,int perUser,
                       String note,List<String> recipients,Policy rule) {
        long cost=voucher.amount*recipients.size();
        check(cost<=rule.monthBudget-used(community),"超出月度预算");
        String batch=UUID.randomUUID().toString().replace("-","");
        voucherBatchMapper.insert(new VoucherBatch().setId(batch).setCommunityId(community)
                .setRequestKey(key).setVoucherId(Long.valueOf(voucher.id)).setLabel(target)
                .setOperatorName(operator).setQty(recipients.size())
                .setOwners(new HashSet<>(recipients).size()).setPerUser(perUser).setNote(note).setCost(cost)
                .setPeriod(YearMonth.now().toString()));
        for (var user:recipients) userVoucherMapper.insert(new UserVoucher().setUserId(Long.valueOf(user))
                .setVoucherId(Long.valueOf(voucher.id)).setBatchId(batch)
                .setExpiresAt(LocalDateTime.now().plusDays(voucher.validDays)).setState("usable"));
    }
}
