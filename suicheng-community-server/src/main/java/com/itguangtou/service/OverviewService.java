package com.itguangtou.service;

import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.mapper.HouseMapper;
import com.itguangtou.mapper.HouseMemberMapper;
import com.itguangtou.mapper.OverviewQueryMapper;
import com.itguangtou.mapper.RepairMapper;
import com.itguangtou.mapper.ShopApplicationMapper;
import com.itguangtou.mapper.TradeRecordMapper;
import com.itguangtou.mapper.VisitOrderMapper;
import com.itguangtou.pojo.entity.House;
import com.itguangtou.pojo.entity.HouseMember;
import com.itguangtou.pojo.entity.Repair;
import com.itguangtou.pojo.entity.ShopApplication;
import com.itguangtou.pojo.entity.TradeRecord;
import com.itguangtou.pojo.entity.VisitOrder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class OverviewService {
    private final HouseMapper houseMapper;
    private final HouseMemberMapper houseMemberMapper;
    private final RepairMapper repairMapper;
    private final ShopApplicationMapper shopApplicationMapper;
    private final TradeRecordMapper tradeRecordMapper;
    private final VisitOrderMapper visitOrderMapper;
    private final OverviewQueryMapper queries;

    @Transactional(readOnly=true)
    public Map<String,Object> report(long community,LocalDate today,Set<String> permissions) {
        var result=new LinkedHashMap<String,Object>();
        var month=YearMonth.from(today);
        if (permissions.contains("verify")) {
            result.put("pendingVerify",houseMemberMapper.selectCount(Wrappers.<HouseMember>lambdaQuery()
                    .eq(HouseMember::getCommunityId, community).eq(HouseMember::getAuthStatus, 1)));
            result.put("houses",houseMapper.selectCount(Wrappers.<House>lambdaQuery().eq(House::getCommunityId, community)));
            result.put("verified",houseMapper.selectCount(Wrappers.<House>lambdaQuery().eq(House::getCommunityId, community)
                    .eq(House::getAuthStatus, 2)));
        }
        if (permissions.contains("bill")) {
            var trend=new LinkedHashMap<String,Double>();
            for(int i=5;i>=0;i--) trend.put(month.minusMonths(i).toString(),null);
            queries.feeTrend(community, month.minusMonths(5).toString(), month.toString()).forEach(r -> {
                    long total=r.getTotal().longValue(),due=r.getDue().longValue();
                    double rate=total==0?0:Math.round(1000.0*(total-due)/total)/10.0;
                    trend.put(r.getCycle(),rate);
                    if (month.toString().equals(r.getCycle())) {
                        result.put("bills",r.getBillCount());
                        result.put("total",total);
                        result.put("unpaidAmount",due);
                        result.put("unpaidCount",r.getUnpaidCount());
                        result.put("feeRate",rate);
                    }
                });
            result.put("trend",trend);
        }
        if (permissions.contains("repair")) {
            result.put("pendingRepairs",repairMapper.selectCount(Wrappers.<Repair>lambdaQuery().eq(Repair::getCommunityId, community)
                    .eq(Repair::getStatus, "pending")));
            var categories=new LinkedHashMap<String,Integer>();
            queries.repairCategories(community, month.atDay(1), month.plusMonths(1).atDay(1)).forEach(r -> {categories.put(r.getCategory(),r.getQuantity());});
            result.put("categories",categories);
        }
        if (permissions.contains("mall")) {
            result.put("merchants",shopApplicationMapper.selectCount(Wrappers.<ShopApplication>lambdaQuery()
                    .eq(ShopApplication::getCommunityId, community).eq(ShopApplication::getStatus, "pending")));
            result.put("arbitrating",queries.arbitrations(community));
            result.put("todayOrders",tradeRecordMapper.selectCount(Wrappers.<TradeRecord>lambdaQuery()
                    .eq(TradeRecord::getCommunityId, community).ge(TradeRecord::getCreatedAt, today)
                    .lt(TradeRecord::getCreatedAt, today.plusDays(1))));
            var ranks=queries.shopRanks(today, community, today.minusDays(29), today.plusDays(1)).stream().map(r -> new Rank(r.getShop(),r.getNet().longValue(),r.getRefunded().longValue(),r.getToday().longValue())).toList();
            result.put("ranks",ranks);
            result.put("todayGmv",ranks.stream().mapToLong(Rank::today).sum());
        }
        if (permissions.contains("settle")) {
            queries.settlementSummary(community).forEach(r -> {result.put("pendingSettleCount",r.getQuantity());result.put("pendingSettle",r.getTotal().longValue());});
        }
        if (permissions.contains("elder")) {
            result.put("alertsTodo",queries.pendingAlerts(community));
            result.put("pending",visitOrderMapper.selectCount(Wrappers.<VisitOrder>lambdaQuery()
                    .eq(VisitOrder::getCommunityId, community).eq(VisitOrder::getStatus, "pending")));
            result.put("serving",visitOrderMapper.selectCount(Wrappers.<VisitOrder>lambdaQuery()
                    .eq(VisitOrder::getCommunityId, community).in(VisitOrder::getStatus, "assigned", "serving")));
            result.put("delivered",visitOrderMapper.selectCount(Wrappers.<VisitOrder>lambdaQuery()
                    .eq(VisitOrder::getCommunityId, community).eq(VisitOrder::getStatus, "delivered")));
        }
        return result;
    }
    @Transactional(readOnly=true)
    public List<Map<String,Object>> monthly(long community,YearMonth end,int months,Set<String> permissions) {
        var start=end.minusMonths(months-1);
        var from=start.atDay(1);
        var until=end.plusMonths(1).atDay(1);
        Map<String,Map<String,Object>> rows=new LinkedHashMap<>();
        for (int i=0;i<months;i++) {
            Map<String,Object> row=new LinkedHashMap<>();
            String key=start.plusMonths(i).toString();
            row.put("month",key);
            if (permissions.contains("bill")) { row.put("total",0); row.put("paid",0); }
            if (permissions.contains("mall")) {
                row.put("sales",0); row.put("refunds",0); row.put("issued",0); row.put("used",0);
            }
            if (permissions.contains("repair")) row.put("finished",0);
            rows.put(key,row);
        }
        if (permissions.contains("bill")) queries.monthlyFees(community, start.toString(), end.toString()).forEach(r -> {
                var row=rows.get(r.getCycle());
                row.put("total",r.getTotal().longValue()); row.put("paid",r.getPaid().longValue());
            });
        if (permissions.contains("mall")) {
            queries.monthlySales(community, from, until).forEach(r -> {
                    var row=rows.get(YearMonth.of(r.getSaleYear(),r.getSaleMonth()).toString());
                    row.put("sales",r.getTotal().longValue()-r.getRefunded().longValue()); row.put("refunds",r.getRefunded().longValue());
                });
            queries.monthlyCoupons(community, start.toString(), end.toString()).forEach(r -> {
                    var row=rows.get(r.getPeriod());
                    row.put("issued",r.getIssued().longValue()); row.put("used",r.getUsed().longValue());
                });
        }
        if (permissions.contains("repair")) queries.monthlyRepairs(community, from, until).forEach(r -> {
                rows.get(YearMonth.of(r.getFinishYear(),r.getFinishMonth()).toString()).put("finished",r.getQuantity().longValue());
            });
        return new ArrayList<>(rows.values());
    }

    public record Rank(String name,long monthGmv,long refunded,long today) {}
}
