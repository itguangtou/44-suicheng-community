package com.itguangtou.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.mapper.CareStaffMapper;
import com.itguangtou.mapper.VisitRosterMapper;
import com.itguangtou.mapper.VisitRosterMapper.*;
import com.itguangtou.pojo.entity.CareStaff;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.*;
import java.util.*;
import static com.itguangtou.service.CareService.check;

@Service
@RequiredArgsConstructor
public class VisitRoster {
    private final VisitRosterMapper mapper;
    private final CareStaffMapper staff;
    public record Person(String id,String name,String gender,long completed,Double score) {}
    public record Agency(String id,String name,List<Person> people) {}

    static boolean available(String id,String days,int from,int until,LocalDateTime start,int minutes,List<Occupation> busy) {
        var end=start.plusMinutes(minutes);
        if (!days.contains(String.valueOf(start.getDayOfWeek().getValue())) ||
            start.getHour()<from || end.isAfter(start.toLocalDate().atStartOfDay().plusHours(until))) return false;
        return busy.stream().noneMatch(w -> (id.equals(w.staffId()) || id.equals(w.partnerId()))
            && w.start().isBefore(end) && w.start().plusMinutes(w.minutes()).isAfter(start));
    }

    public List<String> hours(long community,VisitService.Item item,LocalDate day) {
        var candidates=mapper.members(community,Long.parseLong(item.id()),item.price()>0,item.serviceType(),item.category());
        if(candidates.isEmpty()) return List.of();
        var busy=mapper.occupied(community,"",day.atStartOfDay(),day.plusDays(1).atStartOfDay());
        var hours=new ArrayList<String>();
        var now=LocalDateTime.now();
        for(int h=8;h<=18;h++) {
            var slot=day.atTime(h,0);
            if(slot.isAfter(now) && candidates.stream().anyMatch(w ->
                    available(w.id(),w.workDays(),w.startHour(),w.endHour(),slot,item.minutes(),busy)))
                hours.add(slot.toLocalTime().toString());
        }
        return hours;
    }

    public List<Agency> choices(long community, VisitService.Item item, LocalDateTime start, int days, int interval,
                                 String gender, boolean pair, boolean paid) {
        check((days==1 || days==7 || days==30) && (interval==1 || interval==7),"服务周期无效");
        var busy=mapper.occupied(community,"",start,start.plusDays(days-1).plusMinutes(item.minutes()));
        Map<String,Agency> result=new LinkedHashMap<>();
        for(var w:mapper.members(community,Long.parseLong(item.id()),paid,item.serviceType(),item.category())) {
            if (!"不限".equals(gender) && !w.gender().equals(gender)) continue;
            boolean free=true;
            for(int i=0;i<days;i+=interval) {
                if(!available(w.id(),w.workDays(),w.startHour(),w.endHour(),start.plusDays(i),item.minutes(),busy)) {
                    free=false;
                    break;
                }
            }
            if(free) result.computeIfAbsent(w.shopId(),k->new Agency(k,w.shop(),new ArrayList<>()))
                .people().add(new Person(w.id(),w.name(),w.gender(),w.completed(),w.score()));
        }
        return result.values().stream().filter(a->!pair || a.people.size()>=2).toList();
    }

    public CareStaff lock(long community,long id) {
        var w=staff.selectOne(Wrappers.<CareStaff>lambdaQuery().eq(CareStaff::getCommunityId,community)
                .eq(CareStaff::getId,id).last("FOR UPDATE"));
        check(w!=null,"备案人员不存在");
        return w;
    }

    public void checkFree(long community,CareStaff w,LocalDateTime start,int minutes,String exclude) {
        var busy=mapper.occupied(community,exclude,start,start.plusMinutes(minutes));
        check(available(w.getId().toString(),w.getWorkDays(),w.getStartHour(),w.getEndHour(),start,minutes,busy),
              "该人员不在班或时段已占用，请重新选择");
    }

    public Agency reserve(long community, VisitService.Item item, VisitService.Booking b,boolean paid) {
        var ids=new TreeSet<Long>();
        boolean pair=b.bath()!=null && b.bath().pair();
        check(b.shopId()!=null && b.workerId()!=null,"请选择服务机构和人员");
        check(pair ? b.partnerId()!=null && !b.workerId().equals(b.partnerId()) : b.partnerId()==null,"请核对双人上门人员");
        ids.add(b.workerId());
        if(pair) ids.add(b.partnerId());
        // 所有预约、改派都按同一顺序锁定人员，等锁后重新读取跨项目占用。
        for(long id:ids) lock(community,id);
        var options=choices(community,item,b.slot(),1,1,b.bath()==null?"不限":b.bath().gender(),pair,paid);
        var selected=options.stream().filter(a->a.id().equals(b.shopId().toString())).findFirst().orElse(null);
        check(selected!=null && ids.stream().allMatch(id->selected.people().stream().anyMatch(p->p.id().equals(id.toString()))),
                "机构或人员已不可约，请重新选择");
        return selected;
    }
}
