package com.itguangtou.service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.PageResult;
import com.itguangtou.mapper.RepairEventMapper;
import com.itguangtou.mapper.RepairMapper;
import com.itguangtou.mapper.RepairQueryMapper;
import com.itguangtou.mapper.RepairWorkerMapper;
import com.itguangtou.pojo.entity.Repair;
import com.itguangtou.pojo.entity.RepairEvent;
import com.itguangtou.pojo.entity.RepairWorker;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RepairService {
    private final RepairEventMapper repairEventMapper;
    private final RepairMapper repairMapper;
    private final RepairWorkerMapper repairWorkerMapper;
    private final RepairQueryMapper queries;
    private final StaffWechatService wechatService;

    @org.springframework.beans.factory.annotation.Autowired
    public RepairService(RepairEventMapper repairEventMapper, RepairMapper repairMapper,
                         RepairWorkerMapper repairWorkerMapper, RepairQueryMapper queries,
                         StaffWechatService wechatService) {
        this.repairEventMapper = repairEventMapper;
        this.repairMapper = repairMapper;
        this.repairWorkerMapper = repairWorkerMapper;
        this.queries = queries;
        this.wechatService = wechatService;
    }

    public RepairService(RepairEventMapper repairEventMapper, RepairMapper repairMapper,
                         RepairWorkerMapper repairWorkerMapper, RepairQueryMapper queries) {
        this(repairEventMapper, repairMapper, repairWorkerMapper, queries, null);
    }

    public record Form(Long houseId, String area, String type, String desc, String expect, List<String> photoUrls) {}
    public record Action(String action, Long workerId, String note, Integer score, List<String> finishPhotos) {
        public Action(String action, Long workerId, String note, Integer score) {
            this(action, workerId, note, score, null);
        }
        public Action(String action, Long workerId, Integer score) {
            this(action, workerId, null, score, null);
        }
    }
    public record Worker(String id, String name, String phone, String skill, int load,
                         Boolean enabled, String userId, String wechatLabel) {
        public Worker(String id, String name, String phone, String skill, int load) {
            this(id, name, phone, skill, load, true, null, null);
        }
    }
    public record Event(String text, String time) {}
    public record Ticket(String id, String room, String area, String areaText, String type, String desc, String expect,
                         String status, String statusText, String worker, String phone, List<String> photoUrls, int photos,
                         List<String> finishPhotos, String ownerName, String ownerPhone,
                         String createTime, String finishedAt, Integer score, boolean disputed, boolean visited, List<Event> timeline) {}
    public record Summary(long total, long processing, long completed) {}
    public record RepairPage(Summary summary, List<Ticket> rows, boolean hasMore) {}
    public record WorkerSummary(String workerId, String name, String skill, long assigned, long serving, long monthCompleted, String avgScore) {}
    public record WorkerTicketPage(WorkerSummary summary, List<Ticket> rows, boolean hasMore) {}

    private static final Map<String, String> LABELS = Map.of("pending", "待派单", "assigned", "已派单", "serving", "处理中", "completed", "已完工");

    private static String required(String value, int limit) {
        if (value == null || value.isBlank() || value.length() > limit) throw new BusinessException("请检查必填信息和长度");
        return value.strip();
    }

    private static String trim(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static List<String> splitUrls(String value) {
        if (value == null || value.isBlank()) return List.of();
        return Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    private static void validateUploadUrls(List<String> urls, int maxCount, String message) {
        if (urls.size() > maxCount || urls.stream().anyMatch(u -> u == null || !u.matches("/api/uploads/[0-9]{8}/[a-fA-F0-9]{32}[.](png|jpg|jpeg|webp)"))) {
            throw new BusinessException(message);
        }
    }

    private void log(long id, long actor, String side, String action, String text) {
        repairEventMapper.insert(new RepairEvent().setRepairId(id).setActor(actor).setActorType(side)
                .setActionName(action).setNote(text));
    }

    @Transactional
    public void submit(long user, Form f) {
        var scopes = queries.communities(f.houseId, user);
        if (scopes.isEmpty()) throw new BusinessException("请先认证报修房屋");
        if (!"indoor".equals(f.area) && !"public".equals(f.area)) throw new BusinessException("报修区域无效");
        List<String> urls = f.photoUrls == null ? List.of() : f.photoUrls;
        validateUploadUrls(urls, 3, "请重新上传报修照片");
        var repair = new Repair().setCommunityId(scopes.get(0)).setUserId(user).setHouseId(f.houseId)
                .setArea(f.area).setCategory(required(f.type, 30)).setDescription(required(f.desc, 500))
                .setExpected(required(f.expect, 60)).setImages(String.join(",", urls));
        repairMapper.insert(repair);
        log(repair.getId(), user, "MP", "submit", "业主提交报修");
    }

    public List<Worker> workers(long community) {
        var rows = queries.workers(community);
        var labels = wechatService == null ? Map.<Long, String>of()
                : wechatService.wechatLabels(rows.stream().map(RepairQueryMapper.WorkersRow::getUserId).toList());
        return rows.stream().map(r -> new Worker(
                r.getId(), r.getName(), r.getPhone(), r.getSkill(), r.getWorkload(),
                r.getEnabled(), r.getUserId() == null ? null : r.getUserId().toString(),
                r.getUserId() == null ? null : labels.getOrDefault(r.getUserId(), "用户已注销")
        )).toList();
    }

    public PageResult<Worker> workersPage(long community, String keyword, String skill, Boolean bound, Boolean enabled, int current, int size) {
        if (current < 1 || size < 1 || size > 100) throw new BusinessException("分页参数无效");
        var page = new Page<RepairQueryMapper.WorkersRow>(current, size);
        var rows = queries.workersPage(page, community, trim(keyword), trim(skill), bound, enabled);
        var labels = wechatService.wechatLabels(rows.stream().map(RepairQueryMapper.WorkersRow::getUserId).toList());
        var items = rows.stream().map(r -> new Worker(
                r.getId(), r.getName(), r.getPhone(), r.getSkill(), r.getWorkload(),
                r.getEnabled(), r.getUserId() == null ? null : r.getUserId().toString(),
                r.getUserId() == null ? null : labels.getOrDefault(r.getUserId(), "用户已注销")
        )).toList();
        return PageResult.of(page.getTotal(), (long) current, (long) size, items);
    }

    public void addWorker(long community, Worker w) {
        if (w.phone == null || !w.phone.matches("1[3-9][0-9]{9}")) throw new BusinessException("手机号有误");
        repairWorkerMapper.insert(new RepairWorker().setCommunityId(community)
                .setName(required(w.name, 40)).setSkill(required(w.skill, 40)).setPhone(w.phone).setEnabled(true));
    }

    public void updateWorker(long community, long id, Worker w) {
        if (w.phone == null || !w.phone.matches("1[3-9][0-9]{9}")) throw new BusinessException("手机号有误");
        int updated = repairWorkerMapper.update(Wrappers.<RepairWorker>lambdaUpdate()
                .set(RepairWorker::getName, required(w.name, 40))
                .set(RepairWorker::getPhone, w.phone)
                .set(RepairWorker::getSkill, required(w.skill, 40))
                .eq(RepairWorker::getId, id)
                .eq(RepairWorker::getCommunityId, community));
        if (updated != 1) throw new BusinessException("维修人员不存在");
    }

    public void setWorkerEnabled(long community, long id, boolean enabled) {
        int updated = repairWorkerMapper.update(Wrappers.<RepairWorker>lambdaUpdate()
                .set(RepairWorker::getEnabled, enabled)
                .eq(RepairWorker::getId, id)
                .eq(RepairWorker::getCommunityId, community));
        if (updated != 1) throw new BusinessException("维修人员不存在");
    }

    public PageResult<StaffWechatService.Candidate> searchWechatCandidates(long community, String keyword, int page) {
        return wechatService.searchCommunityUsers(community, keyword, page, ids ->
                repairWorkerMapper.selectList(Wrappers.<RepairWorker>lambdaQuery()
                                .eq(RepairWorker::getCommunityId, community)
                                .in(RepairWorker::getUserId, ids))
                        .stream().map(RepairWorker::getUserId).collect(Collectors.toSet()));
    }

    @Transactional
    public void bindWechat(long community, long pcStaffId, long workerId, long userId) {
        var worker = repairWorkerMapper.selectOne(Wrappers.<RepairWorker>lambdaQuery()
                .eq(RepairWorker::getId, workerId).eq(RepairWorker::getCommunityId, community).last("FOR UPDATE"));
        if (worker == null) throw new BusinessException("维修人员不存在");
        if (!Boolean.TRUE.equals(worker.getEnabled())) throw new BusinessException("请先启用该维修人员");
        wechatService.requireValidWechatUser(community, userId);
        boolean occupied = repairWorkerMapper.exists(Wrappers.<RepairWorker>lambdaQuery()
                .eq(RepairWorker::getCommunityId, community)
                .eq(RepairWorker::getUserId, userId)
                .ne(RepairWorker::getId, workerId));
        if (occupied) throw new BusinessException("该微信已绑定其他维修人员，请先解绑");
        repairWorkerMapper.update(Wrappers.<RepairWorker>lambdaUpdate()
                .set(RepairWorker::getUserId, userId)
                .set(RepairWorker::getBoundBy, pcStaffId)
                .set(RepairWorker::getBoundAt, LocalDateTime.now())
                .eq(RepairWorker::getId, workerId)
                .eq(RepairWorker::getCommunityId, community));
    }

    @Transactional
    public void unbindWechat(long community, long workerId) {
        int updated = repairWorkerMapper.update(Wrappers.<RepairWorker>lambdaUpdate()
                .set(RepairWorker::getUserId, null)
                .set(RepairWorker::getBoundBy, null)
                .set(RepairWorker::getBoundAt, null)
                .eq(RepairWorker::getId, workerId)
                .eq(RepairWorker::getCommunityId, community));
        if (updated != 1) throw new BusinessException("维修人员不存在");
    }

    private Ticket toTicket(RepairQueryMapper.TicketsRow r, List<Event> timeline, boolean rawStatus) {
        List<String> urls = splitUrls(r.getImages());
        List<String> finishUrls = splitUrls(r.getFinishImages());
        String status = r.getStatus(), area = r.getArea();
        String mappedStatus = rawStatus ? status : ("assigned".equals(status) ? "serving" : status);
        return new Ticket(r.getId().toString(), r.getFullRoom(), area, "indoor".equals(area) ? "户内" : "公共区域",
                r.getCategory(), r.getDescription(), r.getExpected(),
                mappedStatus, LABELS.getOrDefault(status, status), r.getName(), r.getPhone(),
                urls, urls.size(), finishUrls, r.getOwnerName(), r.getOwnerPhone(),
                r.getCreatedAt(), r.getFinishedAt(), r.getScore(),
                Boolean.TRUE.equals(r.getDisputed()), Boolean.TRUE.equals(r.getVisited()), timeline);
    }

    public List<Ticket> list(long scope, boolean staff) {
        Map<Long, List<Event>> events = new HashMap<>();
        queries.events(scope, staff).forEach(r -> events.computeIfAbsent(r.getRepairId(), k -> new ArrayList<>())
                .add(new Event(r.getNote(), r.getCreatedAt())));
        return queries.tickets(scope, staff).stream()
                .map(r -> toTicket(r, events.getOrDefault(r.getId(), List.of()), false)).toList();
    }

    public RepairPage ownerPage(long user, String status, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        String safeStatus = status != null && Set.of("processing", "completed").contains(status) ? status : "all";
        int offset = (safePage - 1) * safeSize;
        var stat = queries.ownerSummary(user);
        Summary summary = stat == null ? new Summary(0, 0, 0)
                : new Summary(stat.getTotal(), stat.getProcessing(), stat.getCompleted());
        var fetched = queries.ownerTicketsPage(user, safeStatus, safeSize + 1, offset);
        boolean hasMore = fetched.size() > safeSize;
        var pageRows = hasMore ? fetched.subList(0, safeSize) : fetched;
        var rows = pageRows.stream().map(r -> toTicket(r, List.of(), false)).toList();
        return new RepairPage(summary, rows, hasMore);
    }

    private RepairWorker requireBoundWorker(long community, long mpUserId) {
        var worker = repairWorkerMapper.selectOne(Wrappers.<RepairWorker>lambdaQuery()
                .eq(RepairWorker::getCommunityId, community)
                .eq(RepairWorker::getUserId, mpUserId)
                .eq(RepairWorker::getEnabled, true)
                .last("LIMIT 1"));
        if (worker == null) throw new BusinessException(ResultCodeEnum.FORBIDDEN);
        return worker;
    }

    public WorkerSummary workerSummary(long community, long mpUserId) {
        var worker = requireBoundWorker(community, mpUserId);
        var stat = queries.workerSummary(worker.getId());
        String avg = stat != null && stat.getAvgScore() != null
                ? String.format(Locale.ROOT, "%.1f", stat.getAvgScore()) : "—";
        return new WorkerSummary(
                worker.getId().toString(), worker.getName(), worker.getSkill(),
                stat == null ? 0 : stat.getAssigned(),
                stat == null ? 0 : stat.getServing(),
                stat == null ? 0 : stat.getMonthCompleted(),
                avg
        );
    }

    public WorkerTicketPage workerPageTickets(long community, long mpUserId, String status, int page, int size) {
        var worker = requireBoundWorker(community, mpUserId);
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        String safeStatus = status != null && Set.of("assigned", "serving", "completed").contains(status) ? status : "assigned";
        int offset = (safePage - 1) * safeSize;
        var summary = workerSummary(community, mpUserId);
        var fetched = queries.workerTicketsPage(worker.getId(), safeStatus, safeSize + 1, offset);
        boolean hasMore = fetched.size() > safeSize;
        var pageRows = hasMore ? fetched.subList(0, safeSize) : fetched;
        var rows = pageRows.stream().map(r -> toTicket(r, List.of(), true)).toList();
        return new WorkerTicketPage(summary, rows, hasMore);
    }

    public Ticket workerDetail(long community, long mpUserId, long repairId) {
        var worker = requireBoundWorker(community, mpUserId);
        var row = queries.workerTicketDetail(worker.getId(), repairId);
        if (row == null) throw new BusinessException("工单不存在或未指派给您");
        var evs = queries.eventsByIds(List.of(repairId)).stream()
                .map(e -> new Event(e.getNote(), e.getCreatedAt())).toList();
        return toTicket(row, evs, true);
    }

    @Transactional
    public void workerAct(long community, long mpUserId, long repairId, Action a) {
        var worker = requireBoundWorker(community, mpUserId);
        var ticket = repairMapper.selectOne(Wrappers.<Repair>lambdaQuery()
                .select(Repair::getId, Repair::getStatus, Repair::getWorkerId)
                .eq(Repair::getId, repairId)
                .eq(Repair::getCommunityId, community)
                .eq(Repair::getWorkerId, worker.getId())
                .last("FOR UPDATE"));
        if (ticket == null) throw new BusinessException("工单不存在或已改派");
        String action = required(a.action, 20);
        String status = ticket.getStatus();
        String message;
        if ("arrive".equals(action) && "assigned".equals(status)) {
            repairMapper.update(Wrappers.<Repair>lambdaUpdate()
                    .set(Repair::getStatus, "serving")
                    .eq(Repair::getId, repairId));
            message = worker.getName() + "已到场开始维修";
        } else if ("finish".equals(action) && "serving".equals(status)) {
            String note = required(a.note, 200);
            List<String> photos = a.finishPhotos == null ? List.of() : a.finishPhotos;
            validateUploadUrls(photos, 3, "请重新上传完工照片");
            repairMapper.update(Wrappers.<Repair>lambdaUpdate()
                    .set(Repair::getStatus, "completed")
                    .set(Repair::getFinishedAt, LocalDateTime.now())
                    .set(!photos.isEmpty(), Repair::getFinishImages, String.join(",", photos))
                    .eq(Repair::getId, repairId));
            message = "师傅完工（" + worker.getName() + "）：" + note;
        } else {
            throw new BusinessException("当前工单状态不允许此操作");
        }
        log(repairId, mpUserId, "MP", action, message);
    }

    @Transactional
    public void act(long id, long actor, String side, Long community, Action a) {
        boolean staff = community != null;
        var ticket = repairMapper.selectOne(Wrappers.<Repair>lambdaQuery().select(Repair::getStatus)
                .eq(Repair::getId, id).eq(staff, Repair::getCommunityId, community)
                .eq(!staff, Repair::getUserId, actor).last("FOR UPDATE"));
        if (ticket == null) throw new BusinessException("工单不存在");
        String status = ticket.getStatus();
        boolean done = status.equals("completed");
        String action = required(a.action, 20);
        String message;
        if (action.equals("urge") && !done) {
            message = staff ? "物业催办" : "业主催办";
        } else if (staff && action.equals("assign") && !done) {
            var worker = workers(community).stream().filter(w -> w.id.equals(String.valueOf(a.workerId))).findFirst()
                    .orElseThrow(() -> new BusinessException("请选择本小区已启用的维修人员"));
            repairMapper.update(Wrappers.<Repair>lambdaUpdate().set(Repair::getWorkerId, a.workerId)
                    .set(Repair::getStatus, "assigned").eq(Repair::getId, id));
            message = "派单给" + worker.name;
        } else if (staff && action.equals("arrive") && status.equals("assigned")) {
            repairMapper.update(Wrappers.<Repair>lambdaUpdate().set(Repair::getStatus, "serving")
                    .eq(Repair::getId, id));
            message = "师傅已到场";
        } else if (staff && action.equals("finish") && Set.of("assigned", "serving").contains(status)) {
            String note = a.note == null || a.note.isBlank() ? "物业确认完工" : required(a.note, 200);
            repairMapper.update(Wrappers.<Repair>lambdaUpdate().set(Repair::getStatus, "completed")
                    .set(Repair::getFinishedAt, LocalDateTime.now()).eq(Repair::getId, id));
            message = "完工记录：" + note;
        } else if (staff && action.equals("visit") && done) {
            repairMapper.update(Wrappers.<Repair>lambdaUpdate().set(Repair::getVisited, 1)
                    .eq(Repair::getId, id));
            message = "回访：" + required(a.note, 200);
        } else if (!staff && action.equals("rate") && done && a.score != null && a.score >= 1 && a.score <= 5) {
            if (repairMapper.update(Wrappers.<Repair>lambdaUpdate().set(Repair::getScore, a.score)
                    .eq(Repair::getId, id).isNull(Repair::getScore)) != 1)
                throw new BusinessException("已评价");
            message = "业主评分：" + a.score + " 星";
        } else if (!staff && action.equals("dispute")) {
            repairMapper.update(Wrappers.<Repair>lambdaUpdate().set(Repair::getDisputed, 1)
                    .eq(Repair::getId, id));
            message = "业主提出争议：" + required(a.note, 200);
        } else if (staff && action.equals("resolve")) {
            if (repairMapper.update(Wrappers.<Repair>lambdaUpdate().set(Repair::getDisputed, 0)
                    .eq(Repair::getId, id).eq(Repair::getDisputed, 1)) != 1)
                throw new BusinessException("无待处理争议");
            message = "处理结果：" + required(a.note, 200);
        } else throw new BusinessException("当前状态不允许此操作");
        log(id, actor, side, action, message);
    }
}
