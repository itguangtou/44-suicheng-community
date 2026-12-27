package com.itguangtou.controller;

import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.*;
import com.itguangtou.service.DevFeeReversalService;
import com.itguangtou.service.SimulationService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import static com.itguangtou.utils.UserContext.*;
import static com.itguangtou.constant.SecurityConstants.USER_TYPE_MP;

@Profile("dev & !prod")
@RestController
@RequestMapping("/simulation")
@RequiredArgsConstructor
@RequireLogin
public class SimulationController {
    private final SimulationService service;
    private final DevFeeReversalService reversals;
    @RequireLogin(userType=USER_TYPE_MP) @GetMapping("/mine")
    public Result<?> mine() { return Result.ok(service.mine(currentCommunityId(),requireMpUserId())); }

    @RequireLogin(userType=USER_TYPE_MP) @PostMapping("/mall")
    public Result<Void> mall(@RequestBody SimulationService.Payment p) {
        service.mall(currentCommunityId(),requireMpUserId(),p);
        return Result.ok();
    }
    @RequireLogin(userType=USER_TYPE_MP) @PostMapping("/pack")
    public Result<Void> pack(@RequestBody SimulationService.Payment p) {
        service.pack(currentCommunityId(),requireMpUserId(),p);
        return Result.ok();
    }
    @RequireLogin(userType=USER_TYPE_MP) @GetMapping("/payee/{id}")
    public Result<?> payee(@PathVariable String id) {
        return Result.ok(service.payee(currentCommunityId(),requireMpUserId(),id));
    }
    @RequireLogin(userType=USER_TYPE_MP) @PostMapping("/visit")
    public Result<Void> visit(@RequestBody SimulationService.Payment p) {
        service.visit(currentCommunityId(),requireMpUserId(),p);
        return Result.ok();
    }
    @RequireSysPerm("settle") @GetMapping("/providers")
    public Result<?> providers(){return Result.ok(service.providers(currentCommunityId()));}
    @RequireSysPerm("settle") @PutMapping("/providers/{id}/{shop}")
    public Result<Void> bind(@PathVariable long id,@PathVariable long shop){
        service.bind(currentCommunityId(),requirePcUserId(),id,shop);
        return Result.ok();
    }
    @RequireSysPerm("settle") @GetMapping("/accounts")
    public Result<?> accounts(){return Result.ok(service.credits(currentCommunityId()));}
    @RequireSysPerm("bill") @GetMapping("/property")
    public Result<?> property(){return Result.ok(service.property(currentCommunityId()));}

    public record Reversal(String reason) {}

    @RequireSysPerm("bill") @PostMapping("/property/{receipt}/reverse")
    public Result<Void> reverse(@PathVariable String receipt, @RequestBody Reversal request) {
        reversals.reverse(currentCommunityId(), requirePcUserId(), receipt, request.reason());
        return Result.ok();
    }
}
