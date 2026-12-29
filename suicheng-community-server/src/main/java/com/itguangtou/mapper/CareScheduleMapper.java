package com.itguangtou.mapper;

import org.apache.ibatis.annotations.*;
import java.util.List;
import java.time.LocalDateTime;

@Mapper
public interface CareScheduleMapper {

    @Delete("delete from tb_care_pay_limit where profile_id=#{profile} and delegate_id=#{delegate}")
    void removeLimit(long profile,long delegate);
    @Insert("insert into tb_care_pay_limit(profile_id,delegate_id,amount) values(#{profile},#{delegate},#{amount})")
    void limit(long profile,long delegate,long amount);
    @Select("select amount from tb_care_pay_limit where profile_id=#{profile} and delegate_id=#{delegate}")
    Long ceiling(long profile,long delegate);

    @Select("select name,price from tb_visit_extra where service_id=#{id} order by name")
    List<com.itguangtou.pojo.VisitExtra> extras(long id);
    @Delete("delete from tb_visit_extra where service_id=#{id}")
    void removeExtras(long id);
    @Insert("insert into tb_visit_extra(service_id,name,price) values(#{id},#{option.name},#{option.price})")
    void addExtra(long id,com.itguangtou.pojo.VisitExtra option);
    @Insert("insert into tb_visit_bath(visit_id,informed,pair_required,preferred_gender) values(#{id},1,#{pair},#{gender})")
    void bath(String id,boolean pair,String gender);

    record BathOrder(String id,String name,String scheduled,String status) {}
    @Select("""
        select id,name,scheduled_at,status from tb_visit
        where community_id=#{community} and profile_id=#{profile} and category='助浴'
          and status in ('assigned','serving','delivered') order by scheduled_at desc
        """)
    List<BathOrder> baths(long community,long profile);
    @Select("select status from tb_visit where community_id=#{community} and profile_id=#{profile} and id=#{visit} and category='助浴' for update")
    String bathStatus(long community,long profile,String visit);
    @Insert("insert into tb_care_bath_reading(reading_id,profile_id,visit_id,phase) values(#{reading},#{profile},#{visit},#{phase})")
    void linkPressure(long reading,long profile,String visit,String phase);
    @Delete("delete from tb_care_bath_reading where profile_id=#{profile}")
    void clearPressure(long profile);
    record Measurement(String metric,java.math.BigDecimal value,boolean flagged,LocalDateTime timestamp,String phase) {}
    @Select("""
        select h.metric,h.reading,h.flagged,h.created_at,b.phase from tb_health_reading h
        left join tb_care_bath_reading b on b.reading_id=h.id and b.profile_id=h.profile_id
        where h.profile_id=#{profile} and h.created_at>=#{start} order by h.created_at desc,h.id desc
        """)
    List<Measurement> measurements(long profile,LocalDateTime start);

    @Select("select metric,at_time,weekday from tb_care_plan where profile_id=#{profile} order by at_time")
    List<com.itguangtou.pojo.CarePlan> plans(long profile);
    @Delete("delete from tb_care_plan where profile_id=#{profile} and metric=#{metric}")
    void remove(long profile,String metric);
    @Delete("delete from tb_care_plan where profile_id=#{profile}")
    void clear(long profile);
    @Insert("insert into tb_care_plan(profile_id,metric,at_time,weekday) values(#{profile},#{p.metric},#{p.atTime},#{p.weekday})")
    void add(long profile,com.itguangtou.pojo.CarePlan p);
    @Select("select case when resolution is null then '待物业处理' else '物业已处理' end from tb_care_alert where profile_id=#{profile} and kind='sos' order by id desc limit 1")
    String response(long profile);
    @Insert("insert into tb_visit_pack(visit_id,pack_id,position_no,total) values(#{visit},#{pack},#{position},#{total})")
    void link(String visit,String pack,int position,int total);
    @Select("select b.visit_id from tb_visit_pack a join tb_visit_pack b on b.pack_id=a.pack_id join tb_visit v on v.id=b.visit_id where a.visit_id=#{id} and v.community_id=#{community} and v.booked_by=#{user} and v.status='unpaid' order by b.visit_id for update")
    List<String> payable(String id,long community,long user);
    @Select("select v.scheduled_at,v.duration_minutes from tb_visit_partner p join tb_visit v on v.id=p.visit_id where p.staff_id=#{worker} and v.id!=#{id} and v.status in ('assigned','serving') and v.scheduled_at<#{end}")
    List<Window> busy(long worker,String id,LocalDateTime end);
    record Window(LocalDateTime start,int minutes) {}
    @Delete("delete from tb_visit_partner where visit_id=#{id}")
    void removePartner(String id);
    @Insert("insert into tb_visit_partner(visit_id,staff_id) values(#{id},#{worker})")
    void partner(String id,long worker);
    @Select("select count(*) from tb_visit_event where visit_id=#{id} and action_name=#{action}")
    int count(String id,String action);
}
