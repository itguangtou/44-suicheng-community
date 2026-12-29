package com.itguangtou.controller;

import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.interceptor.RequireSysPerm;
import com.itguangtou.service.PersonalService;
import com.itguangtou.service.PersonalService.Address;
import com.itguangtou.service.PersonalService.Application;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import static com.itguangtou.utils.UserContext.*;
import static com.itguangtou.constant.SecurityConstants.*;

@RestController
@RequiredArgsConstructor
public class PersonalController {
    private final PersonalService service;
    @RequireLogin(userType = USER_TYPE_MP)
    @GetMapping("/inbox")
    public Result<?> inbox() {
        return Result.ok(service.inbox(currentCommunityId(),requireMpUserId()));
    }

    @RequireLogin(userType = USER_TYPE_MP)
    @GetMapping("/address")
    public Result<List<Address>> list() {
        return Result.ok(service.addresses(requireMpUserId()));
    }

    @RequireLogin(userType = USER_TYPE_MP)
    @PostMapping("/address")
    public Result<Void> save(@RequestBody Address data) {
        service.save(requireMpUserId(), data);
        return Result.ok();
    }

    @RequireLogin(userType = USER_TYPE_MP)
    @DeleteMapping("/address/{id}")
    public Result<Void> remove(@PathVariable long id) {
        service.remove(requireMpUserId(), id);
        return Result.ok();
    }

    @RequireLogin(userType = USER_TYPE_MP)
    @GetMapping("/merchant/onboarding")
    public Result<List<PersonalService.Onboarding>> onboarding() {
        return Result.ok(service.onboarding(requireMpUserId()));
    }

    @RequireLogin(userType = USER_TYPE_MP)
    @PostMapping("/merchant/onboarding/{communityId}")
    public Result<Void> applyTo(@PathVariable long communityId, @RequestBody Application data) {
        service.applyTo(communityId, requireMpUserId(), data);
        return Result.ok();
    }

    @RequireLogin(userType = USER_TYPE_MP)
    @GetMapping("/merchant/application")
    public Result<Application> mine() {
        return Result.ok(service.mine(currentCommunityId(), requireMpUserId()));
    }

    @RequireLogin(userType = USER_TYPE_MP)
    @PostMapping("/merchant/application")
    public Result<Void> submit(@RequestBody Application data) {
        service.submit(currentCommunityId(), requireMpUserId(), data);
        return Result.ok();
    }

    @RequireLogin(userType = USER_TYPE_PC)
    @RequireSysPerm("mall")
    @GetMapping("/merchant/applications")
    public Result<List<Application>> applications() {
        return Result.ok(service.approvalQueue(currentCommunityId()));
    }

    public record Review(boolean approve, String reason) {}

    @RequireLogin(userType = USER_TYPE_PC)
    @RequireSysPerm("mall")
    @PutMapping("/merchant/applications/{id}")
    public Result<Void> review(@PathVariable long id, @RequestBody Review data) {
        service.review(currentCommunityId(), requirePcUserId(), id, data.approve(), data.reason());
        return Result.ok();
    }
}
