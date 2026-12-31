package com.itguangtou.controller;

import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.service.OrderCenter;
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
    private final com.itguangtou.service.SettlementCenter branches;
    private long merchantCommunity(Long branch) {
        return branches.community(branch,requireMpUserId(),currentCommunityId());
    }

    private final TradeService trade;
    private final OrderCenter center;

    @GetMapping("/center")
    public Result<OrderCenter.Page> center(@RequestParam(defaultValue="all") String module,
                                           @RequestParam(defaultValue="all") String filter,
                                           @RequestParam(defaultValue="1") int page) {
        return Result.ok(center.list(currentCommunityId(),requireMpUserId(),module,filter,page));
    }

    @GetMapping("/center/counts")
    public Result<java.util.Map<String,Integer>> counts() {
        return Result.ok(center.counts(currentCommunityId(),requireMpUserId()));
    }

    @GetMapping("/delivery")
    public Result<Rule> rule() { return Result.ok(trade.rule(currentCommunityId())); }

    @GetMapping("/deliveries")
    public Result<List<ShopDeliveryConfig>> deliveries() {
        return Result.ok(trade.listShopDeliveries(currentCommunityId()));
    }

    @PostMapping("/offers")
    public Result<?> offers(@RequestBody Quote quote) {
        return Result.ok(trade.offers(currentCommunityId(),requireMpUserId(),quote));
    }
    @GetMapping("/campaigns/{shop}")
    public Result<?> campaigns(@PathVariable long shop) {
        return Result.ok(trade.campaigns(merchantCommunity(shop),requireMpUserId(),shop));
    }
    @PutMapping("/campaigns/{shop}/{id}")
    public Result<Void> participate(@PathVariable long shop,@PathVariable long id,@RequestParam boolean join) {
        trade.participate(merchantCommunity(shop),requireMpUserId(),shop,id,join);
        return Result.ok();
    }
    @PostMapping("/checkout")
    public Result<String> checkout(@RequestBody Checkout body) {
        return Result.ok(trade.create(currentCommunityId(),requireMpUserId(),body));
    }

    @GetMapping("/mine")
    public Result<List<Order>> mine(@RequestParam(required=false) String tradeId) {
        return Result.ok(trade.list(requireMpUserId(),null,tradeId));
    }

    @GetMapping("/shop")
    public Result<List<Order>> shop(@RequestParam(required=false) Long branch) { return Result.ok(trade.list(requireMpUserId(),branches.resolve(branch,requireMpUserId(),currentCommunityId()).shopId())); }

    public record Command(String action,String note) {}

    @PostMapping("/mine/{id}")
    public Result<Void> customer(@PathVariable String id,@RequestBody Command command) {
        trade.act(id,requireMpUserId(),null,command.action,command.note);
        return Result.ok();
    }

    @PostMapping("/shop/{id}")
    public Result<Void> shop(@RequestParam(required=false) Long branch, @PathVariable String id,@RequestBody Command command) {
        trade.act(id,requireMpUserId(),branches.resolve(branch,requireMpUserId(),currentCommunityId()).shopId(),command.action,command.note);
        return Result.ok();
    }
}
