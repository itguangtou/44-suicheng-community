package com.itguangtou.controller;

import com.itguangtou.enums.MpRoleEnum;
import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.service.OperationsService;
import com.itguangtou.service.OperationsService.*;
import com.itguangtou.service.PersonalService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import static com.itguangtou.utils.UserContext.*;
import static com.itguangtou.constant.SecurityConstants.USER_TYPE_MP;

@RestController
@RequiredArgsConstructor
@RequestMapping("/property/shop")
@RequireLogin(userType=USER_TYPE_MP)
public class PropertyShopController {
    private final OperationsService ops;
    private final PersonalService personal;

    private long community() {
        if (!MpRoleEnum.PROPERTY.getValue().equals(require().getRole()) || require().getCommunityId()==null)
            throw new BusinessException(ResultCodeEnum.FORBIDDEN);
        return currentCommunityId();
    }

    @GetMapping("/merchant")
    public Result<List<PersonalService.Application>> applications() {
        return Result.ok(personal.applications(community(),null));
    }
    @PutMapping("/merchant/{id}")
    public Result<Void> review(@PathVariable long id,@RequestBody Decision decision) {
        personal.review(community(),requireMpUserId(),id,decision.approve(),decision.note());
        return Result.ok();
    }
    @GetMapping("/orders")
    public Result<List<Entry>> orders() { return Result.ok(ops.ledger(community(),null)); }
    @PutMapping("/orders/{id}")
    public Result<Void> decide(@PathVariable String id,@RequestBody Decision decision) {
        ops.arbitrate(community(),requireMpUserId(),id,decision);
        return Result.ok();
    }
    @GetMapping("/review")
    public Result<List<Review>> reviews() { return Result.ok(ops.reviews(community(),null)); }
    @PutMapping("/review/{id}")
    public Result<Void> reply(@PathVariable String id,@RequestBody Decision decision) {
        ops.reply(community(),null,id,decision.note());
        return Result.ok();
    }
    @GetMapping("/settle")
    public Result<List<Settlement>> settlements() { return Result.ok(ops.settlements(community(),null)); }
}
