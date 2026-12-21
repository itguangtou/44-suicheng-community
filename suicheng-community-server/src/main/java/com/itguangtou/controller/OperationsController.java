package com.itguangtou.controller;

import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.interceptor.RequireSysPerm;
import com.itguangtou.service.OperationsService;
import com.itguangtou.service.TradeService;
import com.itguangtou.service.OperationsService.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import static com.itguangtou.utils.UserContext.*;

@RestController
@RequestMapping("/operations")
@RequiredArgsConstructor
@RequireLogin
public class OperationsController {
    private final OperationsService service;
    private final TradeService trade;

    @RequireSysPerm("mall") @GetMapping("/delivery")
    public Result<TradeService.Rule> delivery() { return Result.ok(trade.rule(currentCommunityId())); }

    @RequireSysPerm("mall") @PutMapping("/delivery")
    public Result<Void> configure(@RequestBody TradeService.Rule rule) {
        trade.configure(currentCommunityId(),rule);
        return Result.ok();
    }

    @RequireSysPerm("mall") @GetMapping("/orders")
    public Result<List<Entry>> ledger() { return Result.ok(service.ledger(currentCommunityId(),null)); }

    @RequireSysPerm("mall") @PutMapping("/orders/{id}")
    public Result<Void> decide(@PathVariable String id,@RequestBody Decision decision) {
        service.arbitrate(currentCommunityId(),requirePcUserId(),id,decision);
        return Result.ok();
    }

    @RequireSysPerm("settle") @GetMapping("/shops")
    public Result<List<Shop>> shops() { return Result.ok(service.shops(currentCommunityId())); }

    @RequireSysPerm("settle") @PutMapping("/contract")
    public Result<Void> contract(@RequestBody Contract contract) {
        service.contract(currentCommunityId(),requirePcUserId(),contract);
        return Result.ok();
    }

    @RequireSysPerm("settle") @PostMapping("/settlements/{shop}")
    public Result<Void> generate(@PathVariable long shop) {
        service.generate(currentCommunityId(),shop);
        return Result.ok();
    }

    @RequireSysPerm("settle") @GetMapping("/settlements")
    public Result<List<Settlement>> settlements() { return Result.ok(service.settlements(currentCommunityId(),null)); }

    @RequireSysPerm("settle") @PutMapping("/settlements/{id}")
    public Result<Void> approve(@PathVariable String id) {
        service.approve(currentCommunityId(),requirePcUserId(),id);
        return Result.ok();
    }

    @GetMapping("/shop/settlements")
    public Result<List<Settlement>> mySettlements() {
        return Result.ok(service.settlements(currentCommunityId(),requireMpUserId()));
    }

    @PostMapping("/reviews")
    public Result<Void> review(@RequestBody Review review) {
        service.review(requireMpUserId(),review);
        return Result.ok();
    }

    @RequireSysPerm("mall") @GetMapping("/reviews")
    public Result<List<Review>> reviews() { return Result.ok(service.reviews(currentCommunityId(),null)); }

    @RequireSysPerm("mall") @PutMapping("/reviews/{id}")
    public Result<Void> handle(@PathVariable String id,@RequestBody Decision body) {
        service.reply(currentCommunityId(),null,id,body.note());
        return Result.ok();
    }

    @GetMapping("/storefront/{shop}")
    public Result<List<StoreReview>> storefront(@PathVariable long shop) {
        return Result.ok(service.storefront(currentCommunityId(),shop));
    }

    @GetMapping("/shop/reviews")
    public Result<List<Review>> myReviews() {
        return Result.ok(service.reviews(currentCommunityId(),requireMpUserId()));
    }

    @PutMapping("/shop/reviews/{id}")
    public Result<Void> reply(@PathVariable String id,@RequestBody Decision body) {
        service.reply(currentCommunityId(),requireMpUserId(),id,body.note());
        return Result.ok();
    }
}
