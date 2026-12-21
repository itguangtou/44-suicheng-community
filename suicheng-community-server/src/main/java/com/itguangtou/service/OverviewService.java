package com.itguangtou.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class OverviewService {
    private final JdbcTemplate db;

    private long count(String sql,long community) {
        return db.queryForObject("select count(*) from "+sql,Long.class,community);
    }
    @Transactional(readOnly=true)
    public Map<String,Object> report(long community,LocalDate today,Set<String> permissions) {
        var result=new LinkedHashMap<String,Object>();
        var month=YearMonth.from(today);
        if (permissions.contains("verify")) {
            result.put("pendingVerify",count("tb_house_member where community_id=? and deleted=0 and auth_status=1",community));
            result.put("houses",count("tb_house where community_id=? and deleted=0",community));
            result.put("verified",count("tb_house where community_id=? and deleted=0 and auth_status=2",community));
        }
        if (permissions.contains("bill")) {
            var trend=new LinkedHashMap<String,Double>();
            for(int i=5;i>=0;i--) trend.put(month.minusMonths(i).toString(),null);
            db.query("""
                select cycle,count(*),sum(amount),sum(case when receipt_no is null then amount else 0 end),
                sum(case when receipt_no is null then 1 else 0 end) from tb_fee_bill
                where community_id=? and cycle between ? and ? group by cycle
                """,r->{
                    long total=r.getLong(3),due=r.getLong(4);
                    double rate=total==0?0:Math.round(1000.0*(total-due)/total)/10.0;
                    trend.put(r.getString(1),rate);
                    if (month.toString().equals(r.getString(1))) {
                        result.put("bills",r.getInt(2));
                        result.put("total",total);
                        result.put("unpaidAmount",due);
                        result.put("unpaidCount",r.getInt(5));
                        result.put("feeRate",rate);
                    }
                },community,month.minusMonths(5).toString(),month.toString());
            result.put("trend",trend);
        }
        if (permissions.contains("repair")) {
            result.put("pendingRepairs",count("tb_repair where community_id=? and status='pending'",community));
            var categories=new LinkedHashMap<String,Integer>();
            db.query("""
                select category,count(*) from tb_repair where community_id=? and created_at>=? and created_at<?
                group by category order by count(*)
                """,r->{categories.put(r.getString(1),r.getInt(2));},community,month.atDay(1),month.plusMonths(1).atDay(1));
            result.put("categories",categories);
        }
        if (permissions.contains("mall")) {
            result.put("merchants",count("tb_shop_application where community_id=? and status='pending'",community));
            result.put("arbitrating",count("tb_shop_order o join tb_trade t on t.id=o.trade_id where t.community_id=? and o.state='arbitrating'",community));
            result.put("todayOrders",db.queryForObject("select count(*) from tb_trade where community_id=? and created_at>=? and created_at<?",
                Long.class,community,today,today.plusDays(1)));
            var ranks=db.query("""
                select o.shop_id,max(o.shop),sum(case when o.state='refunded' then 0 else o.amount end) net,
                sum(case when o.state='refunded' then o.amount else 0 end),
                sum(case when o.state<>'refunded' and t.created_at>=? then o.amount else 0 end)
                from tb_shop_order o join tb_trade t on t.id=o.trade_id
                where t.community_id=? and t.state='paid' and t.created_at>=? and t.created_at<?
                group by o.shop_id order by net desc
                """,(r,i)->new Rank(r.getString(2),r.getLong(3),r.getLong(4),r.getLong(5)),today,community,today.minusDays(29),today.plusDays(1));
            result.put("ranks",ranks);
            result.put("todayGmv",ranks.stream().mapToLong(Rank::today).sum());
        }
        if (permissions.contains("settle")) {
            db.query("""
                select count(*),coalesce(sum(s.amount),0) from tb_settlement s join tb_shop_application a on s.shop_id=a.id
                where a.community_id=? and s.state='pending'
                """,r->{result.put("pendingSettleCount",r.getInt(1));result.put("pendingSettle",r.getLong(2));},community);
        }
        if (permissions.contains("elder")) {
            result.put("alertsTodo",count("""
                tb_care_alert a join tb_care_profile p on p.id=a.profile_id where p.community_id=? and a.handled_at is null
                and (a.kind<>'health' or (p.share_health=1 and p.collect_health=1))
                """,community));
            result.put("pending",count("tb_visit where community_id=? and status='pending'",community));
            result.put("serving",count("tb_visit where community_id=? and status in ('assigned','serving')",community));
            result.put("delivered",count("tb_visit where community_id=? and status='delivered'",community));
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
        if (permissions.contains("bill")) db.query("""
            select cycle,sum(amount),sum(case when receipt_no is null then 0 else amount end)
            from tb_fee_bill where community_id=? and cycle between ? and ? group by cycle
            """,r->{
                var row=rows.get(r.getString(1));
                row.put("total",r.getLong(2)); row.put("paid",r.getLong(3));
            },community,start.toString(),end.toString());
        if (permissions.contains("mall")) {
            db.query("""
                select year(t.created_at),month(t.created_at),sum(o.amount),
                sum(case when o.state='refunded' then o.amount else 0 end)
                from tb_trade t join tb_shop_order o on o.trade_id=t.id
                where t.community_id=? and t.state='paid' and t.created_at>=? and t.created_at<?
                group by year(t.created_at),month(t.created_at)
                """,r->{
                    var row=rows.get(YearMonth.of(r.getInt(1),r.getInt(2)).toString());
                    row.put("sales",r.getLong(3)-r.getLong(4)); row.put("refunds",r.getLong(4));
                },community,from,until);
            db.query("""
                select b.period,count(*),sum(case when v.state='used' then 1 else 0 end)
                from tb_voucher_batch b join tb_user_voucher v on v.batch_id=b.id
                where b.community_id=? and b.period between ? and ? group by b.period
                """,r->{
                    var row=rows.get(r.getString(1));
                    row.put("issued",r.getLong(2)); row.put("used",r.getLong(3));
                },community,start.toString(),end.toString());
        }
        if (permissions.contains("repair")) db.query("""
            select year(finished_at),month(finished_at),count(*) from tb_repair
            where community_id=? and finished_at>=? and finished_at<? group by year(finished_at),month(finished_at)
            """,r->{
                rows.get(YearMonth.of(r.getInt(1),r.getInt(2)).toString()).put("finished",r.getLong(3));
            },community,from,until);
        return new ArrayList<>(rows.values());
    }

    public record Rank(String name,long monthGmv,long refunded,long today) {}
}
