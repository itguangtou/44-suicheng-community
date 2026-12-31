package com.itguangtou.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.mapper.*;
import com.itguangtou.pojo.entity.*;
import com.itguangtou.exception.BusinessException;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("dev & !prod")
@RequiredArgsConstructor
public class SimulationService {
    private final SimulationQueryMapper sim;
    public List<SimulationQueryMapper.Statement> mine(long community,long user) {
        return sim.mine(community,user);
    }
    public List<SimulationQueryMapper.Candidate> due() {
        return sim.candidates(LocalDateTime.now().minusDays(7));
    }
    private final TradeRecordMapper trades;
    private final VisitOrderMapper visits;
    private final TradeService trade;
    private final CareScheduleMapper schedule;
    @Transactional
    public void pack(long community,long user,Payment p) {
        var ids=schedule.payable(p.id,community,user);
        check(ids.contains(p.id),"请刷新服务包状态");
        long total=0;
        for(String id:ids) {
            var v=visits.selectById(id);
            total+=v.getPrice()-v.getBenefit()-v.getDiscount();
        }
        check(total==p.amount,"服务包金额变化，请重新核对");
        var first=visits.selectById(p.id);
        checkLimit(first,user,total);
        for(String id:ids) {
            var v=visits.selectById(id);
            visit(community,user,new Payment(id,v.getPrice()-v.getBenefit()-v.getDiscount(),p.expectedShop));
        }
    }
    private void checkLimit(VisitOrder visit,long user,long amount) {
        if(visit.getProfileId()==null) return;
        var owner=profiles.selectOne(Wrappers.<CareProfile>lambdaQuery()
            .eq(CareProfile::getId,visit.getProfileId()).eq(CareProfile::getCommunityId,visit.getCommunityId()).last("FOR UPDATE"));
        check(owner!=null,"档案不存在");
        if(owner.getUserId()!=user) {
            check(!grants.allowedProfiles(visit.getProfileId(),user,"booking_pay").isEmpty(),"未获代付授权或授权已撤销");
            var max=schedule.ceiling(visit.getProfileId(),user);
            check(max!=null && amount<=max,"超过单笔代付上限，请联系本人核对授权");
        }
    }
    private final CareQueryMapper grants;
    private final CareProfileMapper profiles;

    public record Payment(String id,long amount,Long expectedShop) {
        public Payment(String id,long amount) { this(id,amount,null); }
    }
    public SimulationQueryMapper.Payee payee(long community,long user,String id) {
        var result=sim.payee(community,user,id);
        check(result!=null,"未找到本人待付工单或收款方不可用，请刷新或联系物业");
        return result;
    }
    private static void check(boolean ok,String message) {
        if(!ok) throw new BusinessException(message);
    }
    @Transactional
    public void mall(long community,long user,Payment p) {
        var t=trades.selectOne(Wrappers.<TradeRecord>lambdaQuery().eq(TradeRecord::getId,p.id)
            .eq(TradeRecord::getCommunityId,community).eq(TradeRecord::getUserId,user).last("FOR UPDATE"));
        check(t!=null && t.getAmount()==p.amount,"请核对本人订单和应付金额");
        check("paid".equals(t.getState()) || ("unpaid".equals(t.getState()) && t.getExpiresAt().isAfter(LocalDateTime.now())),"订单已过期");
        trade.paid(t.getId(),p.amount,"SIM-M-"+t.getId());
    }
    @Transactional
    public void visit(long community,long user,Payment p) {
        var v=visits.selectOne(Wrappers.<VisitOrder>lambdaQuery().eq(VisitOrder::getId,p.id)
            .eq(VisitOrder::getCommunityId,community).eq(VisitOrder::getBookedBy,user).last("FOR UPDATE"));
        check(v!=null && p.amount>0 && v.getPrice()-v.getBenefit()-v.getDiscount()==p.amount,"仅预约人可按核定金额付款");
        if(("pending".equals(v.getStatus()) || "assigned".equals(v.getStatus())) && p.expectedShop!=null && p.expectedShop.equals(sim.paid(p.id,user,p.amount))) return;
        check("unpaid".equals(v.getStatus()) && v.getCreatedAt().plusMinutes(30).isAfter(LocalDateTime.now()),"预约已过期或已处理");
        checkLimit(v,user,p.amount);
        boolean selected=v.getProviderShopId()!=null;
        Long shop=selected ? sim.selectedShop(community,v.getServiceId(),v.getProviderShopId(),v.getStaffId(),p.id)
                : sim.provider(v.getServiceId(),community);
        if(selected) check(shop!=null,"机构或服务人员已停用，请取消后重新预约");
        check(shop!=null,"请联系物业在结算中心设置该项目的收款商家");
        check(shop.equals(p.expectedShop),"收款方已变动，请重新确认后支付");
        sim.pay(p.id,user,shop,p.amount);
        if(v.getVoucherId()!=null) check(sim.consume(p.id)==1,"服务券状态异常");
        visits.update(Wrappers.<VisitOrder>lambdaUpdate().eq(VisitOrder::getId,p.id).set(VisitOrder::getStatus,selected?"assigned":"pending"));
        sim.event(p.id,user,selected?"付款成功，等待上门":"付款成功，等待派单");
    }
    @Transactional
    public void bind(long community,long staff,long service,long shop) {
        check(sim.valid(community,service,shop)!=null,"请选择本小区的服务项目和已审核商家");
        sim.clear(service);
        sim.bind(service,shop,staff);
    }
    public List<SimulationQueryMapper.Provider> providers(long community) {return sim.providers(community);}
    public List<SimulationQueryMapper.Credit> credits(long community){return sim.credits(community);}
    public List<SimulationQueryMapper.Credit> property(long community){return sim.property(community);}
}
