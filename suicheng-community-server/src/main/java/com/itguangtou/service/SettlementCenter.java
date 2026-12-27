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
    private final SettlementQueryMapper queries;
    private final ShopApplicationMapper shops;

    public record Branch(String id,String shop,String location,boolean current) {}
    public List<Branch> branches(long user,long current) {
        return shops.selectList(Wrappers.<ShopApplication>lambdaQuery()
            .eq(ShopApplication::getUserId,user).eq(ShopApplication::getStatus,"approved")
            .orderByAsc(ShopApplication::getId)).stream()
            .map(a -> new Branch(a.getId().toString(),a.getShop(),a.getLocation(),a.getCommunityId()==current)).toList();
    }

    // 同一小区每个用户唯一一间店。只从已审核的本人门店解析业务范围。
    public long community(Long branch,long user,long current) {
        if (branch==null) return current;
        var a=shops.selectById(branch);
        if (a==null || a.getUserId()!=user || !"approved".equals(a.getStatus()))
            throw new BusinessException("无权使用该门店");
        return a.getCommunityId();
    }

    public record Line(String id,String date,long amount,Long commission,boolean due) {}
    public record Batch(String id,String shopId,String shop,String state,String created,Integer rateBps,
                        long amount,Long commission,List<Line> lines,boolean blocked) {}
    public record Center(List<Store> stores,List<Batch> batches) {}

    public List<Store> stores(long community,Long owner) {
        return queries.stores(community,owner,LocalDateTime.now().minusHours(24));
    }

    @Transactional(readOnly=true)
    public Center load(long community,Long owner,boolean summary) {
        var now=LocalDateTime.now();
        var profiles=stores(community,owner);
        var byId=new HashMap<Long,Store>();
        profiles.forEach(s -> byId.put(s.getId(),s));
        var groups=new LinkedHashMap<String,List<Item>>();
        for(var row:queries.items(community,owner,summary)) {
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
