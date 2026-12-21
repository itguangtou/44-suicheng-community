package com.itguangtou.controller;

import com.itguangtou.enums.MpRoleEnum;
import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.interceptor.RequireSysPerm;
import com.itguangtou.service.RepairService;
import com.itguangtou.service.RepairService.*;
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
        boolean allowed = USER_TYPE_MP.equals(u.getUserType()) ? MpRoleEnum.PROPERTY.getValue().equals(u.getRole())
            : "manager".equals(u.getRole()) || u.getPermKeys().contains("repair");
        if (!allowed || u.getCommunityId()==null) throw new BusinessException(ResultCodeEnum.FORBIDDEN);
        return u;
    }

    @GetMapping("/mine")
    public Result<List<Ticket>> mine() { return Result.ok(repairs.list(requireMpUserId(),false)); }

    @PostMapping("/mine")
    public Result<Void> submit(@RequestBody Form form) {
        repairs.submit(requireMpUserId(),form);
        return Result.ok();
    }

    @PostMapping("/mine/{id}")
    public Result<Void> owner(@PathVariable long id,@RequestBody Action action) {
        repairs.act(id,requireMpUserId(),USER_TYPE_MP,null,action);
        return Result.ok();
    }

    @GetMapping("/desk")
    public Result<List<Ticket>> list() { return Result.ok(repairs.list(staff().getCommunityId(),true)); }

    @PostMapping("/desk/{id}")
    public Result<Void> manage(@PathVariable long id,@RequestBody Action action) {
        var u = staff();
        repairs.act(id,u.getUserId(),u.getUserType(),u.getCommunityId(),action);
        return Result.ok();
    }

    @GetMapping("/workers")
    public Result<List<Worker>> workers() { return Result.ok(repairs.workers(staff().getCommunityId())); }

    @PostMapping("/workers")
    @RequireSysPerm("repair")
    public Result<Void> add(@RequestBody Worker worker) {
        repairs.addWorker(currentCommunityId(),worker);
        return Result.ok();
    }
}
