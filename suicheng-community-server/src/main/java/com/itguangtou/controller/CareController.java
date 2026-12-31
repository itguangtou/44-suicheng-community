package com.itguangtou.controller;

import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.Result;
import com.itguangtou.handler.PageResult;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.interceptor.RequireSysPerm;
import com.itguangtou.service.CareService;
import com.itguangtou.service.CareService.*;
import com.itguangtou.service.VisitService;
import com.itguangtou.mapper.VisitRosterMapper;
import com.itguangtou.service.VisitRoster;
import com.itguangtou.service.VisitService.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import static com.itguangtou.utils.UserContext.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/care")
@RequireLogin
public class CareController {
    private final CareService care;
    private final VisitService visits;

    public record ProfileForm(String id, String userId, String houseId, String name, LocalDate birth,
                              String ability, String emergencyName, String emergencyPhone,
                              int monthLimit, int visitLimit, LocalDate benefitUntil) {
        public Profile profile() {
            // 采集和共享权限只能由档案本人通过独立的授权接口变更。
            return new Profile(id, userId, houseId, name, birth, ability, null, emergencyName,
                    emergencyPhone, monthLimit, visitLimit, benefitUntil, false, false);
        }
    }

    public record ReadingForm(String metric, BigDecimal value) {}

    private long staff() {
        var user=require();
        boolean ok = user.can("elder");
        if (!ok || user.getCommunityId()==null) throw new BusinessException(ResultCodeEnum.FORBIDDEN);
        return user.getCommunityId();
    }
    @GetMapping("/mine")
    public Result<List<Profile>> mine() { return Result.ok(care.profiles(currentCommunityId(),requireMpUserId())); }

    @GetMapping("/profiles") @RequireSysPerm("elder")
    public Result<List<Profile>> profiles() { return Result.ok(care.profiles(staff(),null)); }

    @PostMapping("/profiles") @RequireSysPerm("elder")
    public Result<Void> register(@RequestBody ProfileForm p) {
        care.register(staff(),p.profile());
        return Result.ok();
    }

    @GetMapping("/grants/{id}")
    public Result<List<Grant>> grants(@PathVariable long id) {
        return Result.ok(care.grants(currentCommunityId(),requireMpUserId(),id));
    }

    @DeleteMapping("/readings/{id}")
    public Result<Void> erase(@PathVariable long id) {
        care.erase(currentCommunityId(),requireMpUserId(),id);
        return Result.ok();
    }

    @PutMapping("/consent/{id}")
    public Result<Void> consent(@PathVariable long id,@RequestBody Consent c) {
        care.consent(currentCommunityId(),requireMpUserId(),id,c);
        return Result.ok();
    }

    @GetMapping("/items")
    public Result<List<Item>> items(@RequestParam(required=false) String serviceType) {
        return Result.ok(visits.items(currentCommunityId()).stream()
            .filter(i->serviceType==null || serviceType.equals(i.serviceType())).toList());
    }

    @GetMapping("/items/page") @RequireSysPerm("elder")
    public Result<PageResult<Item>> itemPage(@ModelAttribute ItemFilter filter,
            @RequestParam(defaultValue="1") int current, @RequestParam(defaultValue="10") int size) {
        return Result.ok(visits.itemPage(staff(),filter,current,size));
    }

    @PutMapping("/items/{id}/enabled") @RequireSysPerm("elder")
    public Result<Void> setEnabled(@PathVariable long id, @RequestParam boolean enabled) {
        visits.setEnabled(staff(),id,enabled);
        return Result.ok();
    }

    @GetMapping("/workers/page") @RequireSysPerm("elder")
    public Result<PageResult<Worker>> workerPage(@ModelAttribute WorkerFilter filter,
            @RequestParam(defaultValue="1") int current, @RequestParam(defaultValue="10") int size) {
        return Result.ok(visits.workerPage(staff(),filter,current,size));
    }

    @PostMapping("/items") @RequireSysPerm("elder")
    public Result<Void> save(@RequestBody Item item) {
        visits.save(staff(),item);
        return Result.ok();
    }

    @GetMapping("/workers")
    public Result<List<Worker>> workers() { return Result.ok(visits.workers(staff())); }

    @PostMapping("/workers") @RequireSysPerm("elder")
    public Result<Void> worker(@RequestBody Worker worker) {
        visits.worker(staff(),worker);
        return Result.ok();
    }

    @PutMapping("/workers/{id}/status") @RequireSysPerm("elder")
    public Result<Void> setWorkerEnabled(@PathVariable long id, @RequestParam boolean enabled) {
        visits.setWorkerEnabled(staff(), id, enabled);
        return Result.ok();
    }

    @GetMapping("/workers/wechat/search") @RequireSysPerm("elder")
    public Result<PageResult<com.itguangtou.service.StaffWechatService.Candidate>> searchWorkerWechat(
            @RequestParam String keyword, @RequestParam(defaultValue = "1") int page) {
        return Result.ok(visits.searchWechatCandidates(staff(), keyword, page));
    }

    @PutMapping("/workers/{id}/wechat/{userId}") @RequireSysPerm("elder")
    public Result<Void> bindWorkerWechat(@PathVariable long id, @PathVariable long userId) {
        visits.bindWechat(staff(), requirePcUserId(), id, userId);
        return Result.ok();
    }

    @DeleteMapping("/workers/{id}/wechat") @RequireSysPerm("elder")
    public Result<Void> unbindWorkerWechat(@PathVariable long id) {
        visits.unbindWechat(staff(), id);
        return Result.ok();
    }

    /* -------- 小程序服务人员专属工作台接口（便民 / 养老） -------- */
    @GetMapping("/worker/summary")
    public Result<CareWorkerSummary> careWorkerSummary() {
        return Result.ok(visits.careWorkerSummary(currentCommunityId(), requireMpUserId()));
    }

    @GetMapping("/worker/page")
    public Result<CareWorkerPage> careWorkerPage(@RequestParam(defaultValue = "all") String scope,
                                                 @RequestParam(defaultValue = "assigned") String status,
                                                 @RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "5") int size) {
        return Result.ok(visits.careWorkerPage(currentCommunityId(), requireMpUserId(), scope, status, page, size));
    }

    @GetMapping("/worker/{id}")
    public Result<CareWorkerVisit> careWorkerDetail(@PathVariable String id) {
        return Result.ok(visits.careWorkerDetail(currentCommunityId(), requireMpUserId(), id));
    }

    @PostMapping("/worker/{id}")
    public Result<Void> careWorkerAct(@PathVariable String id, @RequestBody Command command) {
        visits.careWorkerAct(currentCommunityId(), requireMpUserId(), id, command);
        return Result.ok();
    }

    @GetMapping("/visits")
    public Result<List<Visit>> list(@RequestParam(required=false) String serviceType,@RequestParam(required=false) String state) {
        return filtered(visits.list(currentCommunityId(),requireMpUserId()),serviceType,state);
    }

    private Result<List<Visit>> filtered(List<Visit> rows,String type,String state) {
        return Result.ok(rows.stream().filter(v->type==null || type.equals(v.serviceType()))
            .filter(v->state==null || state.equals(v.state())).toList());
    }

    @GetMapping("/visits/{id}")
    public Result<Visit> detail(@PathVariable String id) {
        return Result.ok(visits.detail(currentCommunityId(),requireMpUserId(),id));
    }

    private final VisitRosterMapper roster;
    private final com.itguangtou.service.SettlementCenter branches;

    @GetMapping("/available-staff")
    public Result<List<VisitRoster.Agency>> available(@RequestParam long itemId,@RequestParam java.time.LocalDateTime slot,
            @RequestParam(required=false) Long profileId,@RequestParam(defaultValue="1") int days,
            @RequestParam(defaultValue="1") int interval,@RequestParam(defaultValue="false") boolean pair,
            @RequestParam(defaultValue="不限") String gender) {
        return Result.ok(visits.choices(currentCommunityId(),requireMpUserId(),itemId,slot,profileId,days,interval,pair,gender));
    }

    @GetMapping("/agencies") @RequireSysPerm("elder")
    public Result<List<VisitRosterMapper.Shop>> agencies() {
        return Result.ok(roster.shops(staff()));
    }

    @GetMapping("/applications") @RequireSysPerm("elder")
    public Result<List<VisitRosterMapper.Link>> applications() {
        return Result.ok(roster.links(staff(),null));
    }

    public record Review(boolean approved,String reason) {}
    @PutMapping("/applications/{service}/{shop}") @RequireSysPerm("settle")
    public Result<Void> review(@PathVariable long service,@PathVariable long shop,@RequestBody Review review) {
        var reason=review.approved()?"":java.util.Objects.toString(review.reason(),"").strip();
        if(!review.approved() && (reason.isEmpty() || reason.length()>160)) throw new BusinessException("请填写驳回原因，最多160字");
        if(roster.review(staff(),service,shop,requirePcUserId(),review.approved()?"approved":"rejected",reason)!=1)
            throw new BusinessException("申请状态已变更，请刷新");
        return Result.ok();
    }

    @GetMapping("/merchant/visits")
    public Result<List<VisitRosterMapper.Appointment>> appointments(@RequestParam long branch) {
        var shop=branches.resolve(branch,requireMpUserId(),currentCommunityId());
        return Result.ok(roster.appointments(shop.communityId(),shop.shopId()));
    }

    @GetMapping("/merchant/projects")
    public Result<List<VisitRosterMapper.Link>> projects(@RequestParam long branch) {
        var shop=branches.resolve(branch,requireMpUserId(),currentCommunityId());
        if(!roster.serviceShop(shop.shopId())) throw new BusinessException("请切换至服务机构");
        return Result.ok(roster.links(shop.communityId(),shop.shopId()));
    }

    @PutMapping("/merchant/projects/{service}")
    public Result<Void> apply(@PathVariable long service,@RequestParam long branch,@RequestParam(required=false) Boolean accepting) {
        var shop=branches.resolve(branch,requireMpUserId(),currentCommunityId());
        if(!roster.serviceShop(shop.shopId())) throw new BusinessException("请切换至服务机构");
        int updates=accepting==null ? roster.apply(shop.communityId(),service,shop.shopId()) :
                roster.toggle(service,shop.shopId(),accepting);
        if(updates==0) throw new BusinessException("服务项目已变更，请刷新");
        return Result.ok();
    }

    @GetMapping("/booking-options")
    public Result<Options> bookingOptions(@RequestParam long itemId, @RequestParam java.time.LocalDate date,
                                          @RequestParam(required=false) Long profileId) {
        return Result.ok(visits.options(currentCommunityId(),requireMpUserId(),itemId,date,profileId));
    }

    @PostMapping("/visits")
    public Result<String> book(@RequestBody Booking booking) {
        return Result.ok(visits.book(currentCommunityId(),requireMpUserId(),booking));
    }

    @PutMapping("/visits/{id}")
    public Result<Void> act(@PathVariable String id,@RequestBody Command command) {
        visits.action(currentCommunityId(),requireMpUserId(),false,id,command);
        return Result.ok();
    }

    @GetMapping("/desk")
    public Result<List<Visit>> desk(@RequestParam(required=false) String serviceType,@RequestParam(required=false) String state) {
        return filtered(visits.list(staff(),null),serviceType,state);
    }

    @PutMapping("/desk/{id}")
    public Result<Void> handle(@PathVariable String id,@RequestBody Command command) {
        visits.action(staff(),require().getUserId(),true,id,command);
        return Result.ok();
    }

    @GetMapping("/sos/{id}")
    public Result<String> response(@PathVariable long id) {
        return Result.ok(care.response(currentCommunityId(),requireMpUserId(),id));
    }
    @GetMapping("/plans/{id}")
    public Result<?> plans(@PathVariable long id) {
        return Result.ok(care.plans(currentCommunityId(),requireMpUserId(),id));
    }
    @PutMapping("/plans/{id}")
    public Result<Void> plan(@PathVariable long id,@RequestBody com.itguangtou.pojo.CarePlan plan) {
        care.plan(currentCommunityId(),requireMpUserId(),id,plan);
        return Result.ok();
    }
    @PostMapping("/packs/quote")
    public Result<?> quote(@RequestBody Pack pack) {
        return Result.ok(visits.quote(currentCommunityId(),requireMpUserId(),pack));
    }
    @PostMapping("/packs")
    public Result<?> pack(@RequestBody Pack pack) {
        return Result.ok(visits.pack(currentCommunityId(),requireMpUserId(),pack));
    }
    @PostMapping("/sos/{id}")
    public Result<Void> sos(@PathVariable long id) {
        care.sos(currentCommunityId(),requireMpUserId(),id);
        return Result.ok();
    }

    @GetMapping("/alerts")
    public Result<List<Alert>> alerts() { return Result.ok(care.alerts(staff())); }

    @PutMapping("/alerts/{id}")
    public Result<Void> close(@PathVariable long id,@RequestBody Command command) {
        care.handle(staff(),require().getUserId(),id,command.note());
        return Result.ok();
    }

    @PutMapping("/limit") @RequireSysPerm("elder")
    public Result<Void> limit(@RequestBody Limit limit) {
        care.limit(staff(),limit);
        return Result.ok();
    }

    @GetMapping("/baths/{id}")
    public Result<?> baths(@PathVariable long id) {
        return Result.ok(care.baths(currentCommunityId(),requireMpUserId(),id));
    }

    @PostMapping("/baths/{id}")
    public Result<Void> pressure(@PathVariable long id,@RequestBody Pressure request) {
        care.pressure(currentCommunityId(),requireMpUserId(),id,request);
        return Result.ok();
    }

    @PostMapping("/readings/{id}")
    public Result<Void> add(@PathVariable long id,@RequestBody ReadingForm reading) {
        care.record(currentCommunityId(), requireMpUserId(), id,
                new Reading(reading.metric(), reading.value(), false, null));
        return Result.ok();
    }

    @GetMapping("/readings/{id}")
    public Result<List<Reading>> readings(@PathVariable long id,@RequestParam int days) {
        return Result.ok(care.readings(currentCommunityId(),requireMpUserId(),id,false,days));
    }

    @GetMapping("/archive/{id}") @RequireSysPerm("elder")
    public Result<List<Reading>> archive(@PathVariable long id,@RequestParam int days) {
        return Result.ok(care.readings(staff(),requirePcUserId(),id,true,days));
    }
}
