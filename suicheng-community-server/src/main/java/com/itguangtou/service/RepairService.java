package com.itguangtou.service;

import java.time.LocalDateTime;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.mapper.RepairEventMapper;
import com.itguangtou.mapper.RepairMapper;
import com.itguangtou.mapper.RepairQueryMapper;
import com.itguangtou.mapper.RepairWorkerMapper;
import com.itguangtou.pojo.entity.Repair;
import com.itguangtou.pojo.entity.RepairEvent;
import com.itguangtou.pojo.entity.RepairWorker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@RequiredArgsConstructor
public class RepairService {
    private final RepairEventMapper repairEventMapper;
    private final RepairMapper repairMapper;
    private final RepairWorkerMapper repairWorkerMapper;
    private final RepairQueryMapper queries;

    public record Form(Long houseId, String area, String type, String desc, String expect, List<String> photoUrls) {}
    public record Action(String action, Long workerId, String note, Integer score) {}
    public record Worker(String id, String name, String phone, String skill, int load) {}
    public record Event(String text,String time) {}
    public record Ticket(String id,String room,String area,String areaText,String type,String desc,String expect,
                         String status,String statusText,String worker,String phone,List<String> photoUrls,int photos,
                         String createTime,String finishedAt,Integer score,boolean disputed,boolean visited,List<Event> timeline) {}
    private static final Map<String,String> LABELS = Map.of("pending","待派单","assigned","已派单","serving","处理中","completed","已完工");

    private static String required(String value,int limit) {
        if (value==null || value.isBlank() || value.length()>limit) throw new BusinessException("请检查必填信息和长度");
        return value.strip();
    }
    private void log(long id,long actor,String side,String action,String text) {
        repairEventMapper.insert(new RepairEvent().setRepairId(id).setActor(actor).setActorType(side)
                .setActionName(action).setNote(text));
    }

    @Transactional
    public void submit(long user, Form f) {
        var scopes = queries.communities(f.houseId, user);
        if (scopes.isEmpty()) throw new BusinessException("请先认证报修房屋");
        if (!"indoor".equals(f.area) && !"public".equals(f.area)) throw new BusinessException("报修区域无效");
        List<String> urls = f.photoUrls==null ? List.of() : f.photoUrls;
        if (urls.size()>3 || urls.stream().anyMatch(u -> u==null || !u.matches("/api/uploads/[0-9]{8}/[a-fA-F0-9]{32}[.](png|jpg|jpeg|webp)")))
            throw new BusinessException("请重新上传报修照片");
        var repair = new Repair().setCommunityId(scopes.get(0)).setUserId(user).setHouseId(f.houseId)
                .setArea(f.area).setCategory(required(f.type,30)).setDescription(required(f.desc,500))
                .setExpected(required(f.expect,60)).setImages(String.join(",", urls));
        repairMapper.insert(repair);
        log(repair.getId(),user,"MP","submit","业主提交报修");
    }

    public List<Worker> workers(long community) {
        return queries.workers(community).stream().map(r -> new Worker(r.getId(),r.getName(),r.getPhone(),r.getSkill(),r.getWorkload())).toList();
    }

    public void addWorker(long community,Worker w) {
        if (w.phone==null || !w.phone.matches("1[3-9][0-9]{9}")) throw new BusinessException("手机号有误");
        repairWorkerMapper.insert(new RepairWorker().setCommunityId(community)
                .setName(required(w.name,40)).setSkill(required(w.skill,40)).setPhone(w.phone));
    }

    public List<Ticket> list(long scope, boolean staff) {
        Map<Long,List<Event>> events = new HashMap<>();
        queries.events(scope, staff).forEach(r -> { events.computeIfAbsent(r.getRepairId().longValue(),k -> new ArrayList<>())
                .add(new Event(r.getNote(),r.getCreatedAt())); });
        return queries.tickets(scope, staff).stream().map(r -> {
            var images = r.getImages();
            List<String> urls = images.isEmpty()? List.of() : Arrays.asList(images.split(","));
            String status = r.getStatus(), area = r.getArea();
            return new Ticket(r.getId().toString(),r.getFullRoom(),area,"indoor".equals(area)?"户内":"公共区域",
                r.getCategory(),r.getDescription(),r.getExpected(),
                "assigned".equals(status)?"serving":status,LABELS.get(status),r.getName(),r.getPhone(),
                urls,urls.size(),r.getCreatedAt(),r.getFinishedAt(),r.getScore(),
                r.getDisputed(),r.getVisited(),events.getOrDefault(r.getId().longValue(),List.of()));
        }).toList();
    }

    @Transactional
    public void act(long id, long actor, String side, Long community, Action a) {
        boolean staff = community!=null;
        var ticket = repairMapper.selectOne(Wrappers.<Repair>lambdaQuery().select(Repair::getStatus)
                .eq(Repair::getId, id).eq(staff, Repair::getCommunityId, community)
                .eq(!staff, Repair::getUserId, actor).last("FOR UPDATE"));
        if (ticket == null) throw new BusinessException("工单不存在");
        String status = ticket.getStatus();
        boolean done = status.equals("completed");
        String action = required(a.action,20);
        String message;
        if (action.equals("urge") && !done) {
            message = staff ? "物业催办" : "业主催办";
        } else if (staff && action.equals("assign") && !done) {
            var worker = workers(community).stream().filter(w -> w.id.equals(String.valueOf(a.workerId))).findFirst()
                .orElseThrow(() -> new BusinessException("请选择本小区维修人员"));
            repairMapper.update(Wrappers.<Repair>lambdaUpdate().set(Repair::getWorkerId, a.workerId)
                    .set(Repair::getStatus, "assigned").eq(Repair::getId, id));
            message = "派单给"+worker.name;
        } else if (staff && action.equals("arrive") && status.equals("assigned")) {
            repairMapper.update(Wrappers.<Repair>lambdaUpdate().set(Repair::getStatus, "serving")
                    .eq(Repair::getId, id));
            message = "师傅已到场";
        } else if (staff && action.equals("finish") && status.equals("serving")) {
            repairMapper.update(Wrappers.<Repair>lambdaUpdate().set(Repair::getStatus, "completed")
                    .set(Repair::getFinishedAt, LocalDateTime.now()).eq(Repair::getId, id));
            message = "完工记录："+required(a.note,200);
        } else if (staff && action.equals("visit") && done) {
            repairMapper.update(Wrappers.<Repair>lambdaUpdate().set(Repair::getVisited, 1)
                    .eq(Repair::getId, id));
            message = "回访："+required(a.note,200);
        } else if (!staff && action.equals("rate") && done && a.score!=null && a.score>=1 && a.score<=5) {
            if (repairMapper.update(Wrappers.<Repair>lambdaUpdate().set(Repair::getScore, a.score)
                    .eq(Repair::getId, id).isNull(Repair::getScore))!=1)
                throw new BusinessException("已评价");
            message = "业主评分："+a.score+" 星";
        } else if (!staff && action.equals("dispute")) {
            repairMapper.update(Wrappers.<Repair>lambdaUpdate().set(Repair::getDisputed, 1)
                    .eq(Repair::getId, id));
            message = "业主提出争议："+required(a.note,200);
        } else if (staff && action.equals("resolve")) {
            if (repairMapper.update(Wrappers.<Repair>lambdaUpdate().set(Repair::getDisputed, 0)
                    .eq(Repair::getId, id).eq(Repair::getDisputed, 1))!=1)
                throw new BusinessException("无待处理争议");
            message = "处理结果："+required(a.note,200);
        } else throw new BusinessException("当前状态不允许此操作");
        log(id,actor,side,action,message);
    }
}
