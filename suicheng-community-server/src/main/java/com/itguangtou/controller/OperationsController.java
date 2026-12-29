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
    private final com.itguangtou.service.SettlementCenter branches;
    private com.itguangtou.service.SettlementCenter.ShopScope merchantScope(Long branch) {
        return branches.resolve(branch,requireMpUserId(),currentCommunityId());
    }

    private final OperationsService service;
    private final TradeService trade;

    @RequireSysPerm("mall") @GetMapping("/delivery")
    public Result<TradeService.Rule> delivery() { return Result.ok(trade.rule(currentCommunityId())); }

    @RequireSysPerm("mall") @PutMapping("/delivery")
    public Result<Void> configure(@RequestBody TradeService.Rule rule) {
        trade.configure(currentCommunityId(),rule);
        return Result.ok();
    }

    @RequireSysPerm("mall") @GetMapping("/deliveries")
    public Result<List<TradeService.ShopDeliveryConfig>> deliveries() {
        return Result.ok(trade.listShopDeliveries(currentCommunityId()));
    }

    @RequireSysPerm("mall") @PutMapping("/deliveries/{shopId}")
    public Result<TradeService.ShopDeliveryConfig> saveShopDelivery(
            @PathVariable long shopId,
            @RequestBody TradeService.ShopDeliveryUpdate body) {
        return Result.ok(trade.saveShopDelivery(currentCommunityId(), shopId, body));
    }

    @RequireSysPerm("mall") @GetMapping("/performance")
    public Result<?> performance() {
        return Result.ok(branches.performance(currentCommunityId()));
    }

    @RequireSysPerm("mall") @PutMapping("/shops/{id}/pause")
    public Result<Void> pause(@PathVariable long id,@RequestParam boolean paused) {
        service.pause(currentCommunityId(),requirePcUserId(),id,paused);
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
    public Result<List<Settlement>> mySettlements(@RequestParam(required=false) Long branch) {
        var scope = merchantScope(branch);
        return Result.ok(service.settlements(scope.communityId(),scope.shopId()));
    }

    @PostMapping("/reviews")
    public Result<Void> review(@RequestBody Review review) {
        service.review(requireMpUserId(),review);
        return Result.ok();
    }

    @RequireSysPerm("mall") @GetMapping("/reviews")
    public Result<List<Review>> reviews() { return Result.ok(service.reviews(currentCommunityId(),null)); }

    public record ReviewReply(String note) {}

    @RequireSysPerm("mall") @PutMapping("/reviews/{id}")
    public Result<Void> handle(@PathVariable String id,@RequestBody ReviewReply body) {
        service.reply(currentCommunityId(),null,id,body.note());
        return Result.ok();
    }

    @GetMapping("/storefront/{shop}")
    public Result<List<StoreReview>> storefront(@PathVariable long shop) {
        return Result.ok(service.storefront(currentCommunityId(),shop));
    }

    @GetMapping("/shop/visit-refunds")
    public Result<List<Entry>> visitRefunds(@RequestParam(required=false) Long branch) {
        var scope = merchantScope(branch);
        return Result.ok(service.visitCases(scope.communityId(),scope.shopId()));
    }

    @PutMapping("/shop/visit-refunds/{id}")
    public Result<Void> acceptVisitRefund(@RequestParam(required=false) Long branch,@PathVariable String id) {
        var scope = merchantScope(branch);
        service.acceptVisitRefund(scope.communityId(),requireMpUserId(),scope.shopId(),id);
        return Result.ok();
    }

    @GetMapping("/shop/reviews")
    public Result<List<Review>> myReviews(@RequestParam(required=false) Long branch) {
        var scope = merchantScope(branch);
        return Result.ok(service.reviews(scope.communityId(),scope.shopId()));
    }

    @PutMapping("/shop/reviews/{id}")
    public Result<Void> reply(@RequestParam(required=false) Long branch, @PathVariable String id,@RequestBody ReviewReply body) {
        var scope = merchantScope(branch);
        service.reply(scope.communityId(),scope.shopId(),id,body.note());
        return Result.ok();
    }

    @GetMapping("/shop/branches")
    public Result<?> branches() { return Result.ok(branches.branches(requireMpUserId(),currentCommunityId())); }

    @GetMapping("/shop/center")
    public Result<?> center(@RequestParam(required=false) Long branch) {
        var scope = merchantScope(branch);
        return Result.ok(branches.load(scope.communityId(),scope.shopId(),false));
    }

    @PostMapping("/shop/generate/{shop}")
    public Result<Void> generateMine(@PathVariable long shop) {
        service.generate(merchantScope(shop).communityId(),shop);
        return Result.ok();
    }

    private final com.itguangtou.service.PersonalService personal;
    @PutMapping("/shop/profile")
    public Result<Void> profile(@RequestParam(required=false) Long branch,
            @RequestBody com.itguangtou.service.PersonalService.Profile profile) {
        var scope = merchantScope(branch);
        personal.profile(scope.communityId(),requireMpUserId(),scope.shopId(),profile);
        return Result.ok();
    }
}
