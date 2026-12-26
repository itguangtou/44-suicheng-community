package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.mapper.CareAlertMapper;
import com.itguangtou.mapper.CareGrantMapper;
import com.itguangtou.mapper.CareLogMapper;
import com.itguangtou.mapper.CareProfileMapper;
import com.itguangtou.mapper.CareQueryMapper;
import com.itguangtou.mapper.HealthLimitMapper;
import com.itguangtou.mapper.HealthReadingMapper;
import com.itguangtou.mapper.UserMapper;
import com.itguangtou.pojo.entity.CareAlert;
import com.itguangtou.pojo.entity.CareGrant;
import com.itguangtou.pojo.entity.CareLog;
import com.itguangtou.pojo.entity.CareProfile;
import com.itguangtou.pojo.entity.HealthLimit;
import com.itguangtou.pojo.entity.HealthReading;
import com.itguangtou.pojo.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CareService {
    private final CareAlertMapper careAlertMapper;
    private final CareGrantMapper careGrantMapper;
    private final CareLogMapper careLogMapper;
    private final CareProfileMapper careProfileMapper;
    private final HealthLimitMapper healthLimitMapper;
    private final HealthReadingMapper healthReadingMapper;
    private final UserMapper userMapper;
    private final CareQueryMapper queries;

    public record Profile(String id,String userId,String houseId,String name,LocalDate birth,String ability,String room,
                          String emergencyName,String emergencyPhone,int monthLimit,int visitLimit,LocalDate benefitUntil,
                          boolean collect,boolean share) {}
    public record Consent(String scope,Long delegate,boolean enabled) {}
    public record Reading(String metric,BigDecimal value,boolean flagged,String time) {}
    public record Limit(String metric,BigDecimal lo,BigDecimal hi) {}
    public record Alert(String id,String name,String room,String kind,String note,String resolution,String time) {}
    private static final Set<String> METRICS=Set.of("收缩压","舒张压","心率","血氧","血糖","体温");
    static void check(boolean ok,String msg) { if (!ok) throw new BusinessException(msg); }
    static boolean valid(String value,int size) { return value!=null && !value.isBlank() && value.length()<=size; }
    public void log(long profile,long actor,String action,String detail) {
        careLogMapper.insert(new CareLog().setProfileId(profile).setActor(actor).setActionName(action)
                .setDetail(detail));
    }
    public boolean member(long community,long user,long house) {
        return !queries.memberIds(house, community, user, false).isEmpty();
    }
    private static boolean validId(String id) {
        try { return Long.parseLong(id)>0; }
        catch (NumberFormatException ex) { return false; }
    }
    @Transactional
    public void register(long community,Profile p) {
        check(p.birth!=null && !p.birth.plusYears(60).isAfter(LocalDate.now()) && valid(p.name,40) &&
            valid(p.ability,12) && Set.of("自理","半失能","失能").contains(p.ability) && valid(p.emergencyName,40)
            && valid(p.emergencyPhone,11) && p.emergencyPhone.matches("1[3-9][0-9]{9}") &&
            p.monthLimit>=0 && p.visitLimit>=0,"请核对年龄、能力、紧急联系人和补贴");
        check(validId(p.userId) && validId(p.houseId) && (p.id==null || p.id.isBlank() || validId(p.id)),"请选择有效住户");
        check(member(community,Long.parseLong(p.userId),Long.parseLong(p.houseId)),"请先绑定认证房屋");
        if (p.id==null || p.id.isBlank()) careProfileMapper.insert(new CareProfile().setCommunityId(community)
                .setUserId(Long.valueOf(p.userId)).setHouseId(Long.valueOf(p.houseId)).setName(p.name)
                .setBirth(p.birth).setAbility(p.ability).setEmergencyName(p.emergencyName)
                .setEmergencyPhone(p.emergencyPhone).setMonthLimit(p.monthLimit).setVisitLimit(p.visitLimit)
                .setBenefitUntil(p.benefitUntil));
        else {
            var old=profile(community,Long.parseLong(p.id),true);
            if (!old.emergencyPhone.equals(p.emergencyPhone))
                careGrantMapper.update(Wrappers.<CareGrant>lambdaUpdate().set(CareGrant::getEnabled, 0)
                        .eq(CareGrant::getProfileId, p.id).eq(CareGrant::getScopeName, "contact"));
            check(careProfileMapper.update(Wrappers.<CareProfile>lambdaUpdate().set(CareProfile::getName, p.name)
                    .set(CareProfile::getBirth, p.birth).set(CareProfile::getAbility, p.ability)
                    .set(CareProfile::getEmergencyName, p.emergencyName)
                    .set(CareProfile::getEmergencyPhone, p.emergencyPhone)
                    .set(CareProfile::getMonthLimit, p.monthLimit).set(CareProfile::getVisitLimit, p.visitLimit)
                    .set(CareProfile::getBenefitUntil, p.benefitUntil).eq(CareProfile::getId, p.id)
                    .eq(CareProfile::getCommunityId, community).eq(CareProfile::getUserId, p.userId)
                    .eq(CareProfile::getHouseId, p.houseId))==1,"档案与房屋不匹配");
        }
    }

    public record Grant(String scope,String delegate) {}
    public List<Grant> grants(long community,long actor,long id) {
        check(Long.parseLong(profile(community,id,false).userId)==actor,"仅本人可查看");
        return careGrantMapper.selectList(Wrappers.<CareGrant>lambdaQuery()
                .select(CareGrant::getScopeName, CareGrant::getDelegateId).eq(CareGrant::getProfileId, id)
                .eq(CareGrant::getEnabled, 1)).stream().map(r -> new Grant(r.getScopeName(),r.getDelegateId().toString())).toList();
    }

    public List<Profile> profiles(long community,Long actor) {
        return queries.profiles(community, actor).stream().map(r -> {
            boolean full=actor==null || actor==r.getUserId().longValue();
            return new Profile(r.getId(),full?r.getUserId().toString():"",r.getHouseId(),r.getName(),
                full?r.getBirth():null,r.getAbility(),r.getFullRoom(),
                full?r.getEmergencyName():"",full?r.getEmergencyPhone():"",
                r.getMonthLimit(),r.getVisitLimit(),r.getBenefitUntil(),
                r.getCollectHealth(),r.getShareHealth());
        }).toList();
    }

    Profile profile(long community,long id,boolean lock) {
        if (lock) check(!careProfileMapper.selectList(Wrappers.<CareProfile>lambdaQuery().select(CareProfile::getId)
                .eq(CareProfile::getCommunityId, community).eq(CareProfile::getId, id).last("FOR UPDATE")).isEmpty(),"档案不存在");
        return profiles(community,null).stream().filter(p->Long.parseLong(p.id)==id).findFirst()
            .orElseThrow(()->new BusinessException("档案不存在"));
    }
    boolean allowed(long profile,long actor,String scope) {
        return !queries.allowedProfiles(profile, actor, scope).isEmpty();
    }
    @Transactional
    public void consent(long community,long user,long id,Consent c) {
        var p=profile(community,id,true);
        check(Long.parseLong(p.userId)==user,"仅本人可修改授权");
        if ("collect".equals(c.scope)) {
            careProfileMapper.update(Wrappers.<CareProfile>lambdaUpdate()
                    .set(CareProfile::getCollectHealth, c.enabled).eq(CareProfile::getId, id));
            if (!c.enabled) {
                careProfileMapper.update(Wrappers.<CareProfile>lambdaUpdate()
                        .set(CareProfile::getShareHealth, 0).eq(CareProfile::getId, id));
                careGrantMapper.update(Wrappers.<CareGrant>lambdaUpdate().set(CareGrant::getEnabled, 0)
                        .eq(CareGrant::getProfileId, id).eq(CareGrant::getScopeName, "health"));
            }
        } else if ("property".equals(c.scope)) {
            check(!c.enabled || p.collect,"请先授权采集");
            careProfileMapper.update(Wrappers.<CareProfile>lambdaUpdate()
                    .set(CareProfile::getShareHealth, c.enabled).eq(CareProfile::getId, id));
        } else {
            check(c.delegate!=null && c.delegate!=user && Set.of("health","booking","booking_pay","contact","confirm").contains(c.scope),"请选择有效授权对象及范围");
            if (c.enabled) {
                check(!"health".equals(c.scope)||p.collect,"请先授权采集");
                if ("contact".equals(c.scope)) {
                    check(!userMapper.selectList(Wrappers.<User>lambdaQuery().select(User::getId)
                            .eq(User::getId, c.delegate).eq(User::getPhone, p.emergencyPhone).eq(User::getStatus, 1)).isEmpty(),"账号与登记紧急联系人不匹配");
                } else if ("booking_pay".equals(c.scope)) {
                    long house=Long.parseLong(p.houseId);
                    check(member(community,user,house),"本人房屋绑定已失效");
                    check(!queries.memberIds(house,community,c.delegate,true).isEmpty(),"请选择同一房屋已认证的配偶、子女或监护家属");
                } else check(member(community,c.delegate,Long.parseLong(p.houseId)),"家属需先绑定同一房屋");
            }
            careGrantMapper.delete(Wrappers.<CareGrant>lambdaQuery().eq(CareGrant::getProfileId, id)
                    .eq(CareGrant::getDelegateId, c.delegate).eq(CareGrant::getScopeName, c.scope));
            careGrantMapper.insert(new CareGrant().setProfileId(id).setDelegateId(c.delegate)
                    .setScopeName(c.scope).setEnabled(c.enabled));
        }
        log(id,user,c.scope,(c.enabled?"授权":"撤销")+Objects.toString(c.delegate,""));
    }

    @Transactional
    public void erase(long community,long actor,long id) {
        var p=profile(community,id,true);
        check(Long.parseLong(p.userId)==actor && !p.collect,"请本人先撤销采集");
        healthReadingMapper.delete(Wrappers.<HealthReading>lambdaQuery()
                .eq(HealthReading::getProfileId, id));
        careAlertMapper.delete(Wrappers.<CareAlert>lambdaQuery().eq(CareAlert::getProfileId, id)
                .eq(CareAlert::getKind, "health"));
        log(id,actor,"erase","本人清除健康记录");
    }

    @Transactional
    public void limit(long community,Limit l) {
        check(METRICS.contains(l.metric) && l.lo!=null && l.hi!=null && l.lo.compareTo(l.hi)<0,"请检查预警范围");
        healthLimitMapper.delete(Wrappers.<HealthLimit>lambdaQuery()
                .eq(HealthLimit::getCommunityId, community).eq(HealthLimit::getMetric, l.metric));
        healthLimitMapper.insert(new HealthLimit().setCommunityId(community).setMetric(l.metric)
                .setLo(l.lo).setHi(l.hi));
    }

    @Transactional
    public void record(long community,long actor,long id,Reading r) {
        var p=profile(community,id,true);
        check(p.collect && Long.parseLong(p.userId)==actor,"需本人单独授权采集");
        check(r.metric!=null && METRICS.contains(r.metric) && r.value!=null && r.value.signum()>0 && r.value.scale()<=2,"指标或数值无效");
        var limits=healthLimitMapper.selectList(Wrappers.<HealthLimit>lambdaQuery()
                .select(HealthLimit::getLo, HealthLimit::getHi).eq(HealthLimit::getCommunityId, community)
                .eq(HealthLimit::getMetric, r.metric)).stream().map(rs -> new Limit(r.metric,rs.getLo(),rs.getHi())).toList();
        boolean flagged=limits.stream().anyMatch(l->r.value.compareTo(l.lo)<0 || r.value.compareTo(l.hi)>0);
        healthReadingMapper.insert(new HealthReading().setProfileId(id).setMetric(r.metric)
                .setReading(r.value).setFlagged(flagged));
        if (flagged) alert(id,"health",r.metric+"超过已配置的提醒范围");
        log(id,actor,"record",r.metric);
    }

    @Transactional
    public List<Reading> readings(long community,long actor,long id,boolean staff,int days) {
        var p=profile(community,id,true);
        boolean self=!staff && Long.parseLong(p.userId)==actor;
        check(self || (p.collect && (staff ? p.share : allowed(id,actor,"health"))),"未获健康档案查看授权");
        check(days==7 || days==30,"仅支持近 7 或 30 天");
        log(id,actor,staff?"staff-read":"read","近 "+days+" 天");
        return healthReadingMapper.selectList(Wrappers.<HealthReading>lambdaQuery()
                .select(HealthReading::getMetric, HealthReading::getReading, HealthReading::getFlagged, HealthReading::getCreatedAt)
                .eq(HealthReading::getProfileId, id)
                .ge(HealthReading::getCreatedAt, LocalDateTime.now().minusDays(days))
                .orderByDesc(HealthReading::getId)).stream().map(r -> new Reading(r.getMetric(),r.getReading(),r.getFlagged(),r.getCreatedAt().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")))).toList();
    }

    void alert(long id,String kind,String note) {
        careAlertMapper.insert(new CareAlert().setProfileId(id).setKind(kind).setNote(note));
    }
    public void sos(long community,long actor,long id) {
        var p=profile(community,id,false);
        check(Long.parseLong(p.userId)==actor || allowed(id,actor,"booking"),"无权代为呼叫");
        alert(id,"sos","请求物业值班人员联系");
    }
    public List<Alert> alerts(long community) {
        return queries.alerts(community).stream().map(r -> new Alert(r.getId(),r.getName(),r.getFullRoom(),r.getKind(),
                r.getNote(),r.getResolution(),r.getCreatedAt())).toList();
    }
    public void handle(long community,long actor,long id,String note) {
        check(valid(note,200),"请填写处置记录");
        check(queries.resolveAlert(actor+" · "+note, id, community)==1,"事件已处理或不可见");
    }
}
