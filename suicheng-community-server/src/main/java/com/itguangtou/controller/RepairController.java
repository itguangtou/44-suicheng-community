package com.itguangtou.controller;

import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.PageResult;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.interceptor.RequireSysPerm;
import com.itguangtou.service.RepairService;
import com.itguangtou.service.RepairService.*;
import com.itguangtou.service.StaffWechatService;
import com.itguangtou.utils.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import static com.itguangtou.constant.SecurityConstants.USER_TYPE_MP;
import static com.itguangtou.utils.UserContext.*;

@RestController
@RequestMapping("/repairs")
@RequiredArgsConstructor
@RequireLogin
public class RepairController {
    private final RepairService repairs;

    private UserContext.LoginUser staff() {
        var u = require();
        boolean allowed = u.can("repair");
        if (!allowed || u.getCommunityId() == null) throw new BusinessException(ResultCodeEnum.FORBIDDEN);
        return u;
    }

    @GetMapping("/mine")
    public Result<List<Ticket>> mine() { return Result.ok(repairs.list(requireMpUserId(), false)); }

    @GetMapping("/mine/page")
    public Result<RepairPage> minePage(@RequestParam(defaultValue = "all") String status,
                                       @RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "5") int size) {
        return Result.ok(repairs.ownerPage(requireMpUserId(), status, page, size));
    }

    @PostMapping("/mine")
    public Result<Void> submit(@RequestBody Form form) {
        repairs.submit(requireMpUserId(), form);
        return Result.ok();
    }

    @PostMapping("/mine/{id}")
    public Result<Void> owner(@PathVariable long id, @RequestBody Action action) {
        repairs.act(id, requireMpUserId(), USER_TYPE_MP, null, action);
        return Result.ok();
    }

    @GetMapping("/desk")
    public Result<List<Ticket>> list() { return Result.ok(repairs.list(staff().getCommunityId(), true)); }

    @PostMapping("/desk/{id}")
    public Result<Void> manage(@PathVariable long id, @RequestBody Action action) {
        var u = staff();
        repairs.act(id, u.getUserId(), u.getUserType(), u.getCommunityId(), action);
        return Result.ok();
    }

    @GetMapping("/workers")
    public Result<List<Worker>> workers() { return Result.ok(repairs.workers(staff().getCommunityId())); }

    @GetMapping("/workers/page")
    @RequireSysPerm("repair")
    public Result<PageResult<Worker>> workersPage(@RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) String skill,
                                                  @RequestParam(required = false) Boolean bound,
                                                  @RequestParam(required = false) Boolean enabled,
                                                  @RequestParam(defaultValue = "1") int current,
                                                  @RequestParam(defaultValue = "10") int size) {
        return Result.ok(repairs.workersPage(currentCommunityId(), keyword, skill, bound, enabled, current, size));
    }

    @PostMapping("/workers")
    @RequireSysPerm("repair")
    public Result<Void> add(@RequestBody Worker worker) {
        repairs.addWorker(currentCommunityId(), worker);
        return Result.ok();
    }

    @PutMapping("/workers/{id}")
    @RequireSysPerm("repair")
    public Result<Void> update(@PathVariable long id, @RequestBody Worker worker) {
        repairs.updateWorker(currentCommunityId(), id, worker);
        return Result.ok();
    }

    @PutMapping("/workers/{id}/status")
    @RequireSysPerm("repair")
    public Result<Void> setEnabled(@PathVariable long id, @RequestParam boolean enabled) {
        repairs.setWorkerEnabled(currentCommunityId(), id, enabled);
        return Result.ok();
    }

    @GetMapping("/workers/wechat/search")
    @RequireSysPerm("repair")
    public Result<PageResult<StaffWechatService.Candidate>> searchWechat(@RequestParam String keyword,
                                                                         @RequestParam(defaultValue = "1") int page) {
        return Result.ok(repairs.searchWechatCandidates(currentCommunityId(), keyword, page));
    }

    @PutMapping("/workers/{id}/wechat/{userId}")
    @RequireSysPerm("repair")
    public Result<Void> bindWechat(@PathVariable long id, @PathVariable long userId) {
        repairs.bindWechat(currentCommunityId(), requirePcUserId(), id, userId);
        return Result.ok();
    }

    @DeleteMapping("/workers/{id}/wechat")
    @RequireSysPerm("repair")
    public Result<Void> unbindWechat(@PathVariable long id) {
        repairs.unbindWechat(currentCommunityId(), id);
        return Result.ok();
    }

    /* -------- 小程序维修师傅专属工作台接口 -------- */
    @GetMapping("/worker/summary")
    public Result<WorkerSummary> workerSummary() {
        return Result.ok(repairs.workerSummary(currentCommunityId(), requireMpUserId()));
    }

    @GetMapping("/worker/page")
    public Result<WorkerTicketPage> workerPage(@RequestParam(defaultValue = "assigned") String status,
                                               @RequestParam(defaultValue = "1") int page,
                                               @RequestParam(defaultValue = "5") int size) {
        return Result.ok(repairs.workerPageTickets(currentCommunityId(), requireMpUserId(), status, page, size));
    }

    @GetMapping("/worker/{id}")
    public Result<Ticket> workerDetail(@PathVariable long id) {
        return Result.ok(repairs.workerDetail(currentCommunityId(), requireMpUserId(), id));
    }

    @PostMapping("/worker/{id}")
    public Result<Void> workerAct(@PathVariable long id, @RequestBody Action action) {
        repairs.workerAct(currentCommunityId(), requireMpUserId(), id, action);
        return Result.ok();
    }
}
