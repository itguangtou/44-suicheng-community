package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.PageResult;
import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.itguangtou.mapper.CareProfileMapper;
import com.itguangtou.mapper.CareStaffMapper;
import com.itguangtou.mapper.HouseMapper;
import com.itguangtou.mapper.UserVoucherMapper;
import com.itguangtou.mapper.VisitEventMapper;
import com.itguangtou.mapper.VisitItemMapper;
import com.itguangtou.mapper.VisitOrderMapper;
import com.itguangtou.mapper.VisitQueryMapper;
import com.itguangtou.pojo.VisitExtra;
import com.itguangtou.pojo.entity.CareProfile;
import com.itguangtou.pojo.entity.CareStaff;
import com.itguangtou.pojo.entity.House;
import com.itguangtou.pojo.entity.UserVoucher;
import com.itguangtou.pojo.entity.VisitEvent;
import com.itguangtou.pojo.entity.VisitItem;
import com.itguangtou.pojo.entity.VisitOrder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import static com.itguangtou.service.CareService.*;

@Service
@RequiredArgsConstructor
public class VisitService {
    private final CareProfileMapper careProfileMapper;
    private final CareStaffMapper careStaffMapper;
    private final HouseMapper houseMapper;
    private final UserVoucherMapper userVoucherMapper;
    private final VisitEventMapper visitEventMapper;
    private final VisitItemMapper visitItemMapper;
    private final VisitOrderMapper visitOrderMapper;
    private final VisitQueryMapper queries;
    private final com.itguangtou.mapper.VisitRefundMapper refunds;

    private final CareService care;
    private final com.itguangtou.mapper.CareScheduleMapper schedule;
    public record Item(String id,String category,String name,int price,int minutes,int capacity,String levels,boolean risky,boolean enabled,
                       String serviceType,String coverUrl,String recommendUrl,String description,String detail,String unit,
                       int sortOrder,boolean recommended,List<VisitExtra> extras) {
        public Item(String id,String category,String name,int price,int minutes,int capacity,String levels,boolean risky,boolean enabled) {
            this(id,category,name,price,minutes,capacity,levels,risky,enabled,null,"","","","","次",0,false,List.of());
        }
    }
    public record Worker(String id,String name,String gender,String skills,String qualification,int workload) {}
    public record Bath(boolean informed,boolean pair,String gender) {}
    public record Booking(long itemId,Long profileId,Long houseId,LocalDateTime slot,String remark,boolean benefit,Integer expectedPayable,
                          String contact,String phone,Long voucherId,List<VisitExtra> extras,Bath bath) {
        public Booking(long itemId,Long profileId,Long houseId,LocalDateTime slot,String remark,boolean benefit,Integer expectedPayable,
                       String contact,String phone,Long voucherId) {
            this(itemId,profileId,houseId,slot,remark,benefit,expectedPayable,contact,phone,voucherId,List.of(),null);
        }
        public Booking(long itemId,Long profileId,Long houseId,LocalDateTime slot,String remark,boolean benefit,Integer expectedPayable) {
            this(itemId,profileId,houseId,slot,remark,benefit,expectedPayable,null,null,null);
        }
        public Booking(long itemId,Long profileId,Long houseId,LocalDateTime slot,String remark,boolean benefit) {
            this(itemId,profileId,houseId,slot,remark,benefit,null);
        }
    }
    public record Recipient(String id,String name,String room,boolean self,int subsidy) {}
    public record Options(Item item,List<Recipient> recipients,List<String> hours,String reason) {}
    public record Command(String action,Long workerId,String note,Integer stars,String photo,Long partnerId) {
        public Command(String action,Long workerId,String note,Integer stars,String photo) {
            this(action,workerId,note,stars,photo,null);
        }
    }
    public record Visit(String id,String name,String category,String room,String profileId,String person,String scheduled,
                        String state,String staff,int price,int benefit,boolean risky,boolean selfOk,boolean contactOk,
                        Integer stars,String complaint,String remark,List<Trace> events,
                        String serviceType,String coverUrl,int minutes,String contact,String phone,int discount,
                        boolean canCancel,boolean reviewDue,String packId,Integer positionNo,Integer total,
                        Integer remaining,Long packDue,boolean followed,boolean pairRequired,String preferredGender,boolean canRefund) {}
    public record Trace(String note,String time,String photo) {}

    private Item toItem(VisitItem row) {
        return new Item(row.getId().toString(), row.getCategory(), row.getName(), row.getPrice(),
                row.getDurationMinutes(), row.getCapacity(), row.getLevels(), row.getRisky(), row.getEnabled(),
                row.getServiceType(), row.getCoverUrl(), row.getRecommendUrl(), row.getDescription(),
                row.getDetail(), row.getUnit(), row.getSortOrder(), row.getRecommended(),
                "助洁".equals(row.getCategory()) ? schedule.extras(row.getId()) : List.of());
    }

    public List<Item> items(long community) {
        return visitItemMapper.selectList(Wrappers.<VisitItem>lambdaQuery()
                .eq(VisitItem::getCommunityId, community)
                .orderByAsc(VisitItem::getSortOrder, VisitItem::getId)).stream().map(this::toItem).toList();
    }

    public record ItemFilter(String keyword, String serviceType, String category, Boolean enabled, Boolean recommended) {}
    public record WorkerFilter(String keyword, String gender, String skill, String qualification) {}

    private static String trim(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public PageResult<Item> itemPage(long community, ItemFilter query, int current, int size) {
        check(current >= 1 && size >= 1 && size <= 100, "分页参数无效");
        String keyword = trim(query.keyword);
        String type = trim(query.serviceType);
        String category = trim(query.category);
        var page = visitItemMapper.selectPage(new Page<>(current, size), VisitItemMapper.matchName(keyword)
                .eq(VisitItem::getCommunityId, community)
                .eq(type != null, VisitItem::getServiceType, type)
                .eq(category != null, VisitItem::getCategory, category)
                .eq(query.enabled != null, VisitItem::getEnabled, query.enabled)
                .eq(query.recommended != null, VisitItem::getRecommended, query.recommended)
                .orderByDesc(VisitItem::getEnabled).orderByAsc(VisitItem::getSortOrder, VisitItem::getId));
        return PageResult.of(page.getTotal(), (long) current, (long) size,
                page.getRecords().stream().map(this::toItem).toList());
    }

    public void setEnabled(long community, long id, boolean enabled) {
        check(visitItemMapper.update(Wrappers.<VisitItem>lambdaUpdate().set(VisitItem::getEnabled, enabled)
                .eq(VisitItem::getCommunityId, community).eq(VisitItem::getId, id)) == 1, "服务不存在");
    }

    @Transactional
    public void save(long community,Item p) {
        check(valid(p.category,16) && Set.of("上门服务","助餐","助洁","助浴","助医","健康监测","助行代办","助急慰藉").contains(p.category)
            && valid(p.name,64) && p.price>=0 && p.capacity>0 && p.minutes>0 && p.minutes<=720 && valid(p.levels,64),"请检查服务项目和容量");
        boolean normal="上门服务".equals(p.category);
        String type=normal?"NORMAL":"ELDER";
        check(p.serviceType==null || type.equals(p.serviceType),"业务类型与分类不符");
        boolean risk=!normal && (p.risky || "助浴".equals(p.category) || "助医".equals(p.category) || p.name.contains("协助进食"));
        String unit=p.unit==null?"次":p.unit.trim();
        String desc=Objects.toString(p.description,"").trim();
        String detail=Objects.toString(p.detail,"").trim();
        check(valid(unit,20)&&desc.length()<=500&&detail.length()<=5000,"请检查单位、简介与详情");
        String cover=coverPath(p.coverUrl),recommend=coverPath(p.recommendUrl);
        List<VisitExtra> extras=p.extras==null ? List.of() : p.extras;
        var names=new HashSet<String>();
        check(extras.isEmpty() || "助洁".equals(p.category) && extras.size()<=12,"仅助洁支持配置最多 12 个耗材和加价项");
        long max=p.price;
        for(var extra:extras) {
            check(extra!=null && valid(extra.name(),32) && extra.name().equals(extra.name().trim())
                && names.add(extra.name().toLowerCase(Locale.ROOT)) && extra.price()>=0,"请核对附加项目名称和金额，名称不能重复");
            max+=extra.price();
        }
        check(max<=Integer.MAX_VALUE,"费用合计超出范围");
        long itemId;
        if (p.id==null || p.id.isBlank()) {
            var entity=new VisitItem().setCategory(p.category).setName(p.name)
                    .setPrice(p.price).setDurationMinutes(p.minutes).setCapacity(p.capacity).setLevels(p.levels)
                    .setRisky(risk).setEnabled(p.enabled).setCommunityId(community).setServiceType(type)
                    .setCoverUrl(cover).setRecommendUrl(recommend).setDescription(desc).setDetail(detail)
                    .setUnit(unit).setSortOrder(p.sortOrder).setRecommended(p.recommended);
            visitItemMapper.insert(entity);
            itemId=entity.getId();
        } else {
            itemId=Long.parseLong(p.id);
            check(visitItemMapper.update(Wrappers.<VisitItem>lambdaUpdate().set(VisitItem::getName, p.name)
                .set(VisitItem::getPrice, p.price).set(VisitItem::getDurationMinutes, p.minutes)
                .set(VisitItem::getCapacity, p.capacity).set(VisitItem::getLevels, p.levels)
                .set(VisitItem::getRisky, risk).set(VisitItem::getEnabled, p.enabled)
                .set(VisitItem::getCoverUrl, cover).set(VisitItem::getRecommendUrl, recommend)
                .set(VisitItem::getDescription, desc).set(VisitItem::getDetail, detail)
                .set(VisitItem::getUnit, unit).set(VisitItem::getSortOrder, p.sortOrder)
                .set(VisitItem::getRecommended, p.recommended).eq(VisitItem::getId, p.id)
                .eq(VisitItem::getCommunityId, community).eq(VisitItem::getCategory, p.category))==1,"服务不存在或分类已修改");
        }
        if ("助洁".equals(p.category) && p.extras!=null) {
            schedule.removeExtras(itemId);
            for(var extra:extras) schedule.addExtra(itemId,extra);
        }
    }
    private String coverPath(String value) {
        if (value==null || value.isBlank()) return "";
        check(value.length()<=500 && value.matches("/api/uploads/[a-zA-Z0-9_-]+/[a-zA-Z0-9_-]+[.](?i:jpg|jpeg|png|webp)"),"封面路径无效");
        return value;
    }
    public void worker(long community,Worker w) {
        check(valid(w.name,40)&&valid(w.gender,8)&&valid(w.skills,120)&&valid(w.qualification,80),"请填写人员和资质");
        if (w.id == null || w.id.isBlank()) {
            careStaffMapper.insert(new CareStaff().setCommunityId(community).setName(w.name.trim())
                    .setGender(w.gender).setSkills(w.skills).setQualification(w.qualification.trim()));
        } else {
            check(careStaffMapper.update(Wrappers.<CareStaff>lambdaUpdate()
                    .set(CareStaff::getName, w.name.trim()).set(CareStaff::getGender, w.gender)
                    .set(CareStaff::getSkills, w.skills).set(CareStaff::getQualification, w.qualification.trim())
                    .eq(CareStaff::getCommunityId, community).eq(CareStaff::getId, w.id)
                    .eq(CareStaff::getEnabled, 1))==1,"备案人员不存在");
        }
    }

    public List<Worker> workers(long community) {
        return queries.workers(null, community, null, null, null, null).stream().map(this::toWorker).toList();
    }

    private Worker toWorker(VisitQueryMapper.WorkerRow row) {
        return new Worker(row.id(), row.name(), row.gender(), row.skills(), row.qualification(), row.workload());
    }

    public PageResult<Worker> workerPage(long community, WorkerFilter query, int current, int size) {
        check(current >= 1 && size >= 1 && size <= 100, "分页参数无效");
        var page = new Page<VisitQueryMapper.WorkerRow>(current, size);
        var rows = queries.workers(page, community, trim(query.keyword), trim(query.gender),
                trim(query.skill), trim(query.qualification));
        return PageResult.of(page.getTotal(), (long) current, (long) size, rows.stream().map(this::toWorker).toList());
    }

    private void event(String id,long actor,String action,String note,String photo) {
        if (photo!=null && !photo.isBlank()) check(photo.matches("/api/uploads/[0-9]{8}/[a-fA-F0-9]{32}[.](jpg|jpeg|png|webp)"),"照片无效");
        visitEventMapper.insert(new VisitEvent().setVisitId(id).setActor(actor).setActionName(action)
                .setNote(note).setPhoto(photo));
    }

    private int subsidy(Item item, Profile profile, LocalDate date) {
        if (item.price==0 || profile.benefitUntil()==null || profile.benefitUntil().isBefore(date)) return 0;
        var month=date.withDayOfMonth(1);
        long used=queries.subsidyUsed(Long.parseLong(profile.id()), month, month.plusMonths(1));
        return (int)Math.min(Math.min(item.price,profile.visitLimit()),Math.max(0L,profile.monthLimit()-used));
    }

    // 预览不创建工单、不占用时段。提交时重新校验授权、费用与容量。
    public Options options(long community,long actor,long itemId,LocalDate date,Long profileId) {
        check(!date.isBefore(LocalDate.now()),"请选择今天或以后的日期");
        var item=items(community).stream()
            .filter(i -> i.enabled && i.id.equals(String.valueOf(itemId)))
            .findFirst().orElseThrow(() -> new BusinessException("该服务已下架"));
        var recipients=new ArrayList<Recipient>();
        String reason="profile";
        if ("NORMAL".equals(item.serviceType)) {
            check(profileId==null,"便民服务请选择房屋");
            reason="house";
            recipients.addAll(queries.homes(community, actor).stream().map(r -> new Recipient(r.getId(),"",r.getFullRoom(),true,0)).toList());
        } else for (var p:care.profiles(community,actor)) {
            long id=Long.parseLong(p.id());
            if (profileId!=null && profileId!=id) continue;
            boolean self=String.valueOf(actor).equals(p.userId());
            if (!self && !care.allowed(id,actor,"booking_pay") && !care.allowed(id,actor,"booking")) {
                if ("profile".equals(reason)) reason="permission";
                continue;
            }
            if (!Arrays.asList(item.levels.split(",")).contains(p.ability())) {
                reason="ability";
                continue;
            }
            // 家属查询时本人账号已脱敏，不能用代订人的账号替代长者。
            long owner=self ? actor : careProfileMapper.selectOne(Wrappers.<CareProfile>lambdaQuery().select(CareProfile::getUserId)
                    .eq(CareProfile::getCommunityId, community).eq(CareProfile::getId, id)).getUserId();
            if (!care.member(community,owner,Long.parseLong(p.houseId()))) {
                reason="house";
                continue;
            }
            recipients.add(new Recipient(p.id(),p.name(),p.room(),self,subsidy(item,p,date)));
        }
        if (recipients.isEmpty()) return new Options(item,recipients,List.of(),reason);
        var windows=occupied(item,date);
        var hours=new ArrayList<String>();
        var now=LocalDateTime.now();
        for (int h=8;h<=18;h++) {
            var slot=date.atTime(h,0);
            if (slot.isAfter(now) && hasCapacity(windows,item,slot))
                hours.add(slot.toLocalTime().toString());
        }
        return new Options(item,recipients,hours,"");
    }

    private record Window(LocalDateTime start,LocalDateTime end) {}
    private List<Window> occupied(Item item,LocalDate day) {
        return visitOrderMapper.selectList(Wrappers.<VisitOrder>lambdaQuery()
                .select(VisitOrder::getScheduledAt, VisitOrder::getDurationMinutes)
                .eq(VisitOrder::getServiceId, Long.parseLong(item.id))
                .notIn(VisitOrder::getStatus, "closed", "aborted", "cancelled", "refunded")
                .ge(VisitOrder::getScheduledAt, day.minusDays(1).atStartOfDay())
                .lt(VisitOrder::getScheduledAt, day.plusDays(2).atStartOfDay())).stream().map(r -> {
                var start=r.getScheduledAt();
                return new Window(start,start.plusMinutes(r.getDurationMinutes()));
            }).toList();
    }
    private boolean hasCapacity(List<Window> windows,Item item,LocalDateTime slot) {
        var end=slot.plusMinutes(item.minutes);
        var points=new TreeMap<LocalDateTime,Integer>();
        for (var w:windows) {
            if (!w.start.isBefore(end) || !w.end.isAfter(slot)) continue;
            points.merge(w.start.isBefore(slot)?slot:w.start,1,Integer::sum);
            points.merge(w.end,-1,Integer::sum);
        }
        int active=0;
        for (int change:points.values()) if ((active+=change)>=item.capacity) return false;
        return true;
    }
    private int discount(Booking b,long actor,long community,int price) {
        if (b.voucherId==null) return 0;
        check(b.profileId==null && price>0,"该服务不可用券");
        var amounts=queries.lockDiscount(b.voucherId, actor, community, price);
        check(!amounts.isEmpty(),"所选服务券已失效或不适用");
        return (int)Math.min(price,amounts.get(0));
    }

    private int price(Item item, Booking b) {
        if(b.extras==null || b.extras.isEmpty()) return item.price;
        check(b.extras.size()<=item.extras.size() && new HashSet<>(b.extras).size()==b.extras.size()
            && b.extras.stream().allMatch(e -> e!=null && item.extras.contains(e)),"耗材或加价项已变动，请重新选择");
        return item.price+b.extras.stream().mapToInt(VisitExtra::price).sum();
    }
    private void checkCeiling(Profile p,long actor,long payable) {
        if(payable<=0 || Long.parseLong(p.userId())==actor) return;
        Long max=schedule.ceiling(Long.parseLong(p.id()),actor);
        check(max!=null && payable<=max,"应付金额超过家属代付上限，请联系本人核对授权");
    }
    public record Pack(Booking booking,int days,int interval,Long total) {}
    public record Quote(int count,long gross,long subsidy,long net,List<Integer> amounts) {}

    // 逐月计算剩余额度，每次到家服务独立核销。
    public Quote quote(long community,long actor,Pack request) {
        Booking b=request.booking;
        check(b!=null && b.profileId!=null && b.slot!=null && b.voucherId==null &&
            (request.days==7 || request.days==30) && (request.interval==1 || request.interval==7),"请选择周包或月包和有效频次");
        var p=care.profile(community,b.profileId,false);
        check(Long.parseLong(p.userId())==actor || care.allowed(b.profileId,actor,"booking_pay")
            || care.allowed(b.profileId,actor,"booking"),"未获代订授权");
        var item=items(community).stream().filter(i->i.id.equals(String.valueOf(b.itemId)) && i.enabled &&
            Set.of("助餐","助洁").contains(i.category)).findFirst().orElseThrow(()->new BusinessException("项目不支持服务包"));
        int price=price(item,b);
        var amounts=new ArrayList<Integer>();
        Map<LocalDate,Long> remaining=new HashMap<>();
        long gross=0,sub=0;
        for(int d=0;d<request.days;d+=request.interval) {
            var slot=b.slot.plusDays(d);
            var date=slot.toLocalDate();
            check(hasCapacity(occupied(item,date),item,slot),date+" 的服务时段已满");
            var month=date.withDayOfMonth(1);
            var budget=remaining.computeIfAbsent(month,m->Math.max(0L,p.monthLimit()-queries.subsidyUsed(b.profileId,m,m.plusMonths(1))));
            int benefit=!b.benefit || p.benefitUntil()==null || p.benefitUntil().isBefore(date) ? 0 :
                (int)Math.min(budget,Math.min(item.price,p.visitLimit()));
            remaining.put(month,budget-benefit);
            gross+=price;
            sub+=benefit;
            amounts.add(price-benefit);
        }
        checkCeiling(p,actor,gross-sub);
        return new Quote(amounts.size(),gross,sub,gross-sub,amounts);
    }
    @Transactional
    public String pack(long community,long actor,Pack request) {
        Quote q=quote(community,actor,request);
        check(request.total!=null && request.total==q.net,"报价已变动，请重新确认");
        String pack=UUID.randomUUID().toString().replace("-","");
        var b=request.booking;
        String first=null;
        for(int i=0;i<q.count;i++) {
            String id=book(community,actor,new Booking(b.itemId,b.profileId,null,b.slot.plusDays((long)i*request.interval),
                b.remark,b.benefit,q.amounts.get(i),null,null,null,b.extras,null));
            schedule.link(id,pack,i+1,q.count);
            if(first==null || q.amounts.get(i)>0) first=id;
        }
        return first;
    }

    @Transactional
    public String book(long community,long actor,Booking b) {
        check(b.slot!=null && b.slot.isAfter(LocalDateTime.now()) && b.slot.getMinute()==0 && b.slot.getSecond()==0
            && b.slot.getNano()==0 && b.slot.getHour()>=8 && b.slot.getHour()<=18,"请选择未来有效的整点时段");
        check(b.remark==null || b.remark.length()<=200,"备注过长");
        check(!visitItemMapper.selectList(Wrappers.<VisitItem>lambdaQuery().select(VisitItem::getId)
                .eq(VisitItem::getId, b.itemId).eq(VisitItem::getCommunityId, community)
                .eq(VisitItem::getEnabled, 1).last("FOR UPDATE")).isEmpty(),"项目未开放");
        var item=toItem(visitItemMapper.selectById(b.itemId));
        int price=price(item,b);
        if ("助浴".equals(item.category)) {
            check(b.bath!=null && b.bath.informed,"请确认家属已知情");
            check(b.bath.gender!=null && Set.of("不限","男","女").contains(b.bath.gender),"请核对助浴人员偏好");
        } else check(b.bath==null,"请核对项目分类");
        boolean regular="NORMAL".equals(item.serviceType);
        check(regular==(b.profileId==null),"服务对象错误");
        int benefit=0;
        long house;
        boolean bookingOnly=false;
        if (!regular) {
            var profile=care.profile(community,b.profileId,true);
            bookingOnly=actor!=Long.parseLong(profile.userId()) && !care.allowed(b.profileId,actor,"booking_pay");
            check(!bookingOnly || care.allowed(b.profileId,actor,"booking"),"家属未获预约授权");
            check(Arrays.asList(item.levels.split(",")).contains(profile.ability()),"当前能力等级不适用");
            house=Long.parseLong(profile.houseId());
            check(care.member(community,Long.parseLong(profile.userId()),house),"房屋授权已失效");
            if (b.benefit) benefit=subsidy(item,profile,b.slot.toLocalDate());
            if(!bookingOnly) checkCeiling(profile,actor,price-benefit);
        } else {
            check(b.houseId!=null && care.member(community,actor,b.houseId),"请先认证房屋");
            check(valid(b.contact,40) && b.phone!=null && b.phone.matches("1[3-9][0-9]{9}"),"请填写联系人和手机号码");
            house=b.houseId;
        }
        int discount=discount(b,actor,community,item.price);
        int payable=price-benefit-discount;
        check(!bookingOnly || payable==0,"请先由档案本人授权养老代订代付");
        check(b.expectedPayable==null || b.expectedPayable==payable,"费用已变化，请重新核对后预约");
        check(queries.duplicates(b.itemId, house, b.slot, regular?0L:b.profileId)==0,"该服务已预约，请勿重复提交");
        check(hasCapacity(occupied(item,b.slot.toLocalDate()),item,b.slot),"预约时段已满");
        String id=UUID.randomUUID().toString().replace("-","");
        String state=payable>0?"unpaid":"pending";
        String room=houseMapper.selectOne(Wrappers.<House>lambdaQuery().select(House::getFullRoom)
                .eq(House::getId, house).eq(House::getCommunityId, community)).getFullRoom();
        if (b.voucherId!=null) check(userVoucherMapper.update(Wrappers.<UserVoucher>lambdaUpdate()
                .set(UserVoucher::getState, payable>0?"locked":"used").set(UserVoucher::getTradeId, id)
                .eq(UserVoucher::getId, b.voucherId).eq(UserVoucher::getUserId, actor)
                .eq(UserVoucher::getState, "usable"))==1,"优惠券已使用");
        visitOrderMapper.insert(new VisitOrder().setId(id).setCommunityId(community)
                .setProfileId(b.profileId).setHouseId(house).setBookedBy(actor).setServiceId(b.itemId)
                .setCategory(item.category).setName(item.name).setScheduledAt(b.slot)
                .setDurationMinutes(item.minutes).setPrice(price).setBenefit(benefit).setRisky(item.risky)
                .setRemark(b.remark==null?"":b.remark).setStatus(state).setContactName(regular?b.contact:"")
                .setContactPhone(regular?b.phone:"").setRoomSnapshot(room).setCoverSnapshot(item.coverUrl)
                .setVoucherId(b.voucherId).setDiscount(discount));
        if(b.bath!=null) {
            schedule.bath(id,b.bath.pair,b.bath.gender);
            event(id,actor,"bath","预约人已确认家属知情 · "+(b.bath.pair?"双人上门":"单人上门")+" · 人员偏好 "+b.bath.gender,null);
        }
        if(b.extras!=null) for(var extra:b.extras)
            event(id,actor,"extra","加选 "+extra.name()+" ¥"+java.math.BigDecimal.valueOf(extra.price(),2),null);
        event(id,actor,"book",state.equals("pending")?"已预约，等待调度":"订单待付款，30 分钟后自动关闭",null);
        return id;
    }

    public List<Visit> list(long community,Long user) {
        return queryVisits(community,user,null);
    }
    public Visit detail(long community,Long user,String id) {
        return queryVisits(community,user,id).stream().findFirst().orElseThrow(()->new BusinessException("工单不存在或无权查看"));
    }
    private List<Visit> queryVisits(long community,Long user,String visitId) {
        var rows = queries.visits(community, user, visitId);
        if (user == null && visitId == null) {
            var cutoff = LocalDateTime.now().minusHours(24);
            rows.sort(AdminQueue.order(r -> {
                if ("delivered".equals(r.getStatus()) && r.getProfileId()!=null && r.getReviewedAt()==null
                        && r.getFinishedAt()!=null && r.getFinishedAt().isBefore(cutoff)) return 0;
                return switch (r.getStatus()) {
                    case "arbitrating" -> 0;
                    case "pending" -> 1;
                    case "assigned" -> 2;
                    case "serving", "refunding" -> 3;
                    case "delivered" -> 4;
                    case "unpaid" -> 5;
                    default -> 6;
                };
            }, 6, com.itguangtou.mapper.VisitQueryMapper.VisitsRow::getStateTime,
                    com.itguangtou.mapper.VisitQueryMapper.VisitsRow::getId));
        }
        return rows.stream().map(r -> {
            String id=r.getId();
            var events=visitEventMapper.selectList(Wrappers.<VisitEvent>lambdaQuery()
                    .select(VisitEvent::getNote, VisitEvent::getCreatedAt, VisitEvent::getPhoto)
                    .eq(VisitEvent::getVisitId, id).orderByAsc(VisitEvent::getId)).stream().map(e -> new Trace(e.getNote(),e.getCreatedAt().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),e.getPhoto())).toList();
            return new Visit(id,r.getName(),r.getCategory(),r.getFullRoom(),r.getProfileId(),
                r.getPerson(),r.getScheduledAt(),r.getStatus(),r.getStaff(),
                r.getPrice(),r.getBenefit(),r.getRisky(),r.getSelfOk(),r.getContactOk(),
                r.getStars(),r.getComplaint(),r.getRemark(),events,
                r.getProfileId()==null?"NORMAL":"ELDER",r.getCoverUrl(),r.getDurationMinutes(),
                r.getContactName(),r.getContactPhone(),r.getDiscount(),
                user!=null && user==r.getBookedBy().longValue() && Set.of("pending","unpaid").contains(r.getStatus()),
                r.getProfileId()!=null && "delivered".equals(r.getStatus()) && r.getReviewedAt()==null
                && r.getFinishedAt()!=null && r.getFinishedAt().isBefore(LocalDateTime.now().minusHours(24)),
                r.getPackId(),r.getPositionNo(),r.getTotal(),r.getRemaining(),r.getPackDue(),r.getFollowed(),Boolean.TRUE.equals(r.getPairRequired()),r.getPreferredGender(),
                user!=null && user.equals(r.getBookedBy()) && Set.of("serving","delivered").contains(r.getStatus())
                    && Boolean.TRUE.equals(r.getSimPaid()));
        }).toList();
    }

    @Transactional
    public void action(long community,long actor,boolean staff,String id,Command cmd) {
        check(!visitOrderMapper.selectList(Wrappers.<VisitOrder>lambdaQuery().select(VisitOrder::getId)
                .eq(VisitOrder::getId, id).eq(VisitOrder::getCommunityId, community).last("FOR UPDATE")).isEmpty(),"工单不存在");
        var v=detail(community,staff?null:actor,id);
        Long profile=v.profileId==null?null:Long.valueOf(v.profileId);
        String a=cmd.action;
        String text;
        if (!staff && "refund".equals(a) && v.canRefund) {
            check(valid(cmd.note,180) && refunds.paid(id,actor)!=null,"请填写退款原因并核实付款人");
            var now=LocalDateTime.now();
            Long remaining=null;
            if(profile==null && "delivered".equals(v.state)) {
                var deadline=refunds.resumed(id);
                if(deadline==null) deadline=visitOrderMapper.selectById(id).getFinishedAt().plusHours(24);
                check(deadline.isAfter(now),"确认期限已过，请刷新");
                remaining=Math.max(1,Duration.between(now,deadline).getSeconds());
            }
            refunds.clear(id);
            refunds.open(id,v.state,cmd.note.strip(),now,now.plusHours(24),remaining);
            check(refunds.move(id,v.state,"refunding")==1,"工单状态已变化");
            text="申请退款："+cmd.note;
        } else if (!staff && "cancel".equals(a) && v.canCancel) {
            visitOrderMapper.update(Wrappers.<VisitOrder>lambdaUpdate()
                    .set(VisitOrder::getStatus, "cancelled").eq(VisitOrder::getId, id));
            releaseVoucher(id);
            text="预约人取消预约";
        } else if (staff && "assign".equals(a) && Set.of("pending","assigned").contains(v.state)) {
            check(cmd.workerId!=null && !cmd.workerId.equals(cmd.partnerId),"请选择不同的服务人员");
            var workers=new TreeSet<Long>();
            workers.add(cmd.workerId);
            if(cmd.partnerId!=null) workers.add(cmd.partnerId);
            if(v.pairRequired) check(workers.size()==2,"此单要求双人上门");
            var names=new ArrayList<String>();
            for(Long worker:workers) {
                check(!careStaffMapper.selectList(Wrappers.<CareStaff>lambdaQuery().select(CareStaff::getId)
                        .eq(CareStaff::getId, worker).eq(CareStaff::getCommunityId, community)
                        .eq(CareStaff::getEnabled, 1).last("FOR UPDATE")).isEmpty(),"请指定工作人员");
                var w=workers(community).stream().filter(row->row.id.equals(String.valueOf(worker))).findFirst().orElseThrow();
                check(Arrays.asList(w.skills.split(",")).contains(v.category),"人员不具备对应资质");
                var time=visitOrderMapper.selectOne(Wrappers.<VisitOrder>lambdaQuery()
                        .select(VisitOrder::getScheduledAt).eq(VisitOrder::getId, id)).getScheduledAt();
                var end=time.plusMinutes(visitOrderMapper.selectOne(Wrappers.<VisitOrder>lambdaQuery()
                        .select(VisitOrder::getDurationMinutes).eq(VisitOrder::getId, id)).getDurationMinutes());
                var busy=visitOrderMapper.selectList(Wrappers.<VisitOrder>lambdaQuery()
                        .select(VisitOrder::getScheduledAt, VisitOrder::getDurationMinutes)
                        .eq(VisitOrder::getStaffId, worker).ne(VisitOrder::getId, id)
                        .in(VisitOrder::getStatus, "assigned", "serving").lt(VisitOrder::getScheduledAt, end)).stream().map(r -> r.getScheduledAt().plusMinutes(r.getDurationMinutes())).toList();
                check(schedule.busy(worker,id,end).stream().noneMatch(x->x.start().plusMinutes(x.minutes()).isAfter(time)),"协同人员排班冲突");
                check(busy.stream().noneMatch(t->t.isAfter(time)),"人员排班冲突");
                names.add(w.name);
            }
            schedule.removePartner(id);
            if(cmd.partnerId!=null) schedule.partner(id,cmd.partnerId);
            visitOrderMapper.update(Wrappers.<VisitOrder>lambdaUpdate()
                    .set(VisitOrder::getStaffId, cmd.workerId).set(VisitOrder::getStatus, "assigned")
                    .eq(VisitOrder::getId, id));
            text="已派给"+String.join("、",names);
        } else if (staff && "start".equals(a) && v.state.equals("assigned")) {
            visitOrderMapper.update(Wrappers.<VisitOrder>lambdaUpdate()
                    .set(VisitOrder::getStartedAt, LocalDateTime.now()).set(VisitOrder::getStatus, "serving")
                    .eq(VisitOrder::getId, id));
            text="服务签到";
        } else if (staff && "finish".equals(a) && v.state.equals("serving")) {
            visitOrderMapper.update(Wrappers.<VisitOrder>lambdaUpdate()
                    .set(VisitOrder::getFinishedAt, LocalDateTime.now()).set(VisitOrder::getStatus, "delivered")
                    .eq(VisitOrder::getId, id));
            text="服务签退，等待确认";
        } else if (staff && "abort".equals(a) && Set.of("assigned","serving").contains(v.state)) {
            check(valid(cmd.note,200),"请填写异常原因");
            visitOrderMapper.update(Wrappers.<VisitOrder>lambdaUpdate()
                    .set(VisitOrder::getStatus, "aborted").eq(VisitOrder::getId, id));
            releaseVoucher(id);
            text="异常中止："+cmd.note;
            if (profile!=null) care.alert(profile,"interrupted",text);
        } else if (staff && "progress".equals(a) && v.state.equals("serving")) {
            check(valid(cmd.note,200),"请填写服务过程");
            text="过程记录："+cmd.note;
        } else if (staff && "follow".equals(a) && v.complaint!=null && !v.followed) {
            check(valid(cmd.note,200),"请填写处理与回访情况");
            text="投诉回访："+cmd.note;
        } else if (staff && "inspect".equals(a)) {
            check(valid(cmd.note,200),"请填写抽查记录");
            if (v.reviewDue) visitOrderMapper.update(Wrappers.<VisitOrder>lambdaUpdate()
                    .set(VisitOrder::getReviewedAt, LocalDateTime.now()).eq(VisitOrder::getId, id));
            text="物业复核："+cmd.note;
        } else if (!staff && "confirm".equals(a) && v.state.equals("delivered")) {
            boolean self=profile==null || Long.parseLong(care.profile(community,profile,true).userId())==actor;
            boolean proxy=profile!=null && care.allowed(profile,actor,"confirm");
            boolean contact=profile!=null && care.allowed(profile,actor,"contact");
            check(self || proxy || (v.risky && contact),"未获确认授权");
            check(proxy || (self && !v.selfOk) || (contact && !v.contactOk),"已确认，请等待另一方");
            boolean complete=profile==null || proxy || !v.risky || ((v.selfOk || self) && (v.contactOk || contact));
            visitOrderMapper.update(Wrappers.<VisitOrder>lambdaUpdate()
                    .set(VisitOrder::getSelfOk, v.selfOk||self).set(VisitOrder::getContactOk, v.contactOk||contact)
                    .set(VisitOrder::getStatus, complete?"completed":"delivered")
                    .set(VisitOrder::getConfirmedAt, complete?LocalDateTime.now():null)
                    .eq(VisitOrder::getId, id));
            text=(self?"本人":proxy?"授权家属":"紧急联系人")+"已确认"+(complete?"，服务完成":"，等待另一方确认");
        } else if (!staff && "rate".equals(a) && v.state.equals("completed") && v.stars==null) {
            check(cmd.stars!=null && cmd.stars>=1 && cmd.stars<=5,"评分无效");
            visitOrderMapper.update(Wrappers.<VisitOrder>lambdaUpdate()
                    .set(VisitOrder::getStars, cmd.stars).eq(VisitOrder::getId, id));
            text="服务评分 "+cmd.stars+" 星";
        } else if (!staff && "complain".equals(a)) {
            check(v.complaint==null && valid(cmd.note,200),"请填写投诉内容，已提交请等待回访");
            visitOrderMapper.update(Wrappers.<VisitOrder>lambdaUpdate()
                    .set(VisitOrder::getComplaint, cmd.note).eq(VisitOrder::getId, id));
            text="投诉："+cmd.note;
        } else throw new BusinessException("工单状态已变化或不允许该操作");
        if(staff && ("start".equals(a)||"finish".equals(a)) && valid(cmd.note,180)) text+=" · "+cmd.note;
        event(id,actor,a,text,cmd.photo);
    }

    private void releaseVoucher(String id) {
        Long voucher=visitOrderMapper.selectOne(Wrappers.<VisitOrder>lambdaQuery().select(VisitOrder::getId, VisitOrder::getVoucherId)
                .eq(VisitOrder::getId, id)).getVoucherId();
        if (voucher!=null) userVoucherMapper.update(Wrappers.<UserVoucher>lambdaUpdate()
                .set(UserVoucher::getState, "usable").set(UserVoucher::getTradeId, null)
                .eq(UserVoucher::getId, voucher).eq(UserVoucher::getTradeId, id)
                .in(UserVoucher::getState, "locked", "used"));
    }

    @Transactional
    public void expire() {
        var now=LocalDateTime.now();
        var overdue=visitOrderMapper.selectList(Wrappers.<VisitOrder>lambdaQuery().select(VisitOrder::getId)
                .eq(VisitOrder::getStatus, "unpaid").le(VisitOrder::getCreatedAt, now.minusMinutes(30))
                .last("FOR UPDATE")).stream().map(VisitOrder::getId).toList();
        for (var id:overdue) {
            visitOrderMapper.update(Wrappers.<VisitOrder>lambdaUpdate()
                    .set(VisitOrder::getStatus, "closed").eq(VisitOrder::getId, id));
            releaseVoucher(id);
        }
        for (var id:refunds.expired(now)) {
            if(refunds.move(id,"refunding","arbitrating")==1)
                refunds.event(id,0,"服务商超过 24 小时未处理，已转物业仲裁");
        }
        refunds.confirmDue(now,now.minusHours(24));
    }
}
