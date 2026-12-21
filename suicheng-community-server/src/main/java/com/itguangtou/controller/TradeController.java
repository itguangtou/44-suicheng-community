package com.itguangtou.controller;

import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.service.TradeService;
import com.itguangtou.service.TradeService.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import static com.itguangtou.utils.UserContext.*;
import static com.itguangtou.constant.SecurityConstants.USER_TYPE_MP;

@RestController
@RequiredArgsConstructor
@RequestMapping("/trade")
@RequireLogin(userType = USER_TYPE_MP)
public class TradeController {
    private final TradeService trade;

    @GetMapping("/delivery")
    public Result<Rule> rule() { return Result.ok(trade.rule(currentCommunityId())); }

    @PostMapping("/checkout")
    public Result<String> checkout(@RequestBody Checkout body) {
        return Result.ok(trade.create(currentCommunityId(),requireMpUserId(),body));
    }

    @GetMapping("/mine")
    public Result<List<Order>> mine() { return Result.ok(trade.list(requireMpUserId(),null)); }

    @GetMapping("/shop")
    public Result<List<Order>> shop() { return Result.ok(trade.list(requireMpUserId(),currentCommunityId())); }

    public record Command(String action,String note) {}

    @PostMapping("/mine/{id}")
    public Result<Void> customer(@PathVariable String id,@RequestBody Command command) {
        trade.act(id,requireMpUserId(),null,command.action,command.note);
        return Result.ok();
    }

    @PostMapping("/shop/{id}")
    public Result<Void> shop(@PathVariable String id,@RequestBody Command command) {
        trade.act(id,requireMpUserId(),currentCommunityId(),command.action,command.note);
        return Result.ok();
    }
}
