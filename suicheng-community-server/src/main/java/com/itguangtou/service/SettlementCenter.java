package com.itguangtou.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.mapper.SettlementQueryMapper;
import com.itguangtou.mapper.SettlementQueryMapper.*;
import com.itguangtou.mapper.ShopApplicationMapper;
import com.itguangtou.pojo.entity.ShopApplication;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SettlementCenter {
    private final org.springframework.core.env.Environment environment;
    private final SettlementQueryMapper queries;
    private final com.itguangtou.mapper.OverviewQueryMapper overview;
    private final ShopApplicationMapper shops;

    private final com.itguangtou.mapper.VisitRosterMapper roster;
    public record Branch(String id,String shop,String location,boolean current,String payState,boolean serviceStore) {}
    public List<Branch> branches(long user,long current) {
        return shops.selectList(Wrappers.<ShopApplication>lambdaQuery()
            .eq(ShopApplication::getUserId,user).eq(ShopApplication::getStatus,"approved")
            .orderByAsc(ShopApplication::getId)).stream()
            .map(a -> new Branch(a.getId().toString(),a.getShop(),a.getLocation(),a.getCommunityId()==current,ShopCollectionService.visibleState(a.getPayState(), environment),roster.serviceShop(a.getId()))).toList();
    }

    public record ShopScope(long communityId, long shopId) {}

    // 旧客户端未指定门店时，仅在当前小区恰好有一家已审核门店时自动选择。
    public ShopScope resolve(Long branch, long user, long current) {
        var matches = shops.selectList(Wrappers.<ShopApplication>lambdaQuery()
                .select(ShopApplication::getId, ShopApplication::getCommunityId)
                .eq(ShopApplication::getUserId, user).eq(ShopApplication::getStatus, "approved")
                .eq(branch != null, ShopApplication::getId, branch)
                .eq(branch == null, ShopApplication::getCommunityId, current)
                .last("LIMIT 2"));
        if (matches.isEmpty()) throw new BusinessException("无权使用该门店");
        if (matches.size() > 1) throw new BusinessException("请先选择经营门店");
        var shop = matches.get(0);
        return new ShopScope(shop.getCommunityId(), shop.getId());
    }

    public long community(Long branch,long user,long current) {
        return resolve(branch, user, current).communityId();
    }

    public record Line(String id,String date,long amount,Long commission,boolean due) {}
    public record Batch(String id,String shopId,String shop,String state,String created,Integer rateBps,
                        long amount,Long commission,List<Line> lines,boolean blocked) {}
    public record Center(List<Store> stores,List<Batch> batches) {}

    public List<Store> performance(long community) {
        var today = java.time.LocalDate.now();
        var totals = new HashMap<Long, Long>();
        overview.shopRanks(today, community, today.minusDays(29), today.plusDays(1))
                .forEach(row -> totals.put(row.getShopId(), row.getNet()));
        var result = stores(community, null);
        result.forEach(s -> {
            s.setBank(null);
            s.setTail(null);
            s.setNet30(totals.getOrDefault(s.getId(), 0L));
        });
        result.sort(Comparator.comparing(Store::getNet30).thenComparing(Store::getId).reversed());
        return result;
    }

    public List<Store> stores(long community,Long shopId) {
        return queries.stores(community,shopId,LocalDateTime.now().minusHours(24));
    }

    @Transactional(readOnly=true)
    public Center load(long community,Long shopId,boolean summary) {
        var now=LocalDateTime.now();
        var profiles=stores(community,shopId);
        var byId=new HashMap<Long,Store>();
        profiles.forEach(s -> byId.put(s.getId(),s));
        var groups=new LinkedHashMap<String,List<Item>>();
        for(var row:queries.items(community,shopId,summary)) {
            String key=row.getStatement()==null?"open-"+row.getShopId():row.getStatement();
            groups.computeIfAbsent(key,k -> new ArrayList<>()).add(row);
        }
        var batches=new ArrayList<Batch>();
        groups.forEach((key,items)->{
            var first=items.get(0);
            var store=byId.get(first.getShopId());
            boolean open=first.getStatement()==null;
            Integer rate=open?store.getRateBps():first.getRateBps();
            var lines=new ArrayList<Line>();
            long total=0,fee=0;
            for(var item:items) {
                Long cost=item.getCommission();
                if(open && rate!=null)
                    cost=OperationsService.commission(item.getAmount(),item.getFee(),store.getFeeIncluded(),rate);
                total+=item.getAmount();
                if(cost!=null) fee+=cost;
                lines.add(new Line(item.getId(),item.getCompleted().toLocalDate().toString(),item.getAmount(),cost,
                    !item.getCompleted().isAfter(now.minusDays(7))));
            }
            batches.add(new Batch(key,store.getId().toString(),store.getShop(),open?"open":first.getState(),
                first.getCreated(),rate,total,rate==null?null:fee,lines,store.getOverdue()>0));
        });
        return new Center(profiles,batches);
    }

    @Transactional(readOnly=true)
    public void addSummary(Map<String,Object> report,long community) {
        var active=load(community,null,true).batches();
        report.put("settleShops",active.stream().map(Batch::shopId).distinct().count());
        report.put("settleNet",active.stream().filter(b -> b.commission()!=null).mapToLong(b -> b.amount()-b.commission()).sum());
        report.put("missingContract",active.stream().filter(b -> b.commission()==null).count());
    }
}
