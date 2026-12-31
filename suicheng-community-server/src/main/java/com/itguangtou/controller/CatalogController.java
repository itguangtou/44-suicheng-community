package com.itguangtou.controller;

import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.interceptor.RequireSysPerm;
import com.itguangtou.service.CatalogService;
import com.itguangtou.service.CatalogService.Product;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import static com.itguangtou.utils.UserContext.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/catalog")
@RequireLogin
public class CatalogController {
    private final com.itguangtou.service.SettlementCenter branches;
    private com.itguangtou.service.SettlementCenter.ShopScope merchantScope(Long branch) {
        return branches.resolve(branch,requireMpUserId(),currentCommunityId());
    }

    private final CatalogService catalog;

    @GetMapping("/products")
    public Result<List<Product>> list() { return Result.ok(catalog.products(currentCommunityId(),null,true)); }

    @GetMapping("/mine")
    public Result<List<Product>> mine(@RequestParam(required=false) Long branch) {
        var scope = merchantScope(branch);
        return Result.ok(catalog.products(scope.communityId(),scope.shopId(),false));
    }

    public record ProductForm(String id, String name, String cat, String desc, long price,
                              String spec, String unit, int stock, String cover, List<String> images) {
        public Product product() {
            return new Product(id, null, null, name, cat, desc, price, spec, unit, stock, 0, cover, null, null, images);
        }
    }

    @PostMapping("/mine")
    public Result<Void> save(@RequestParam(required=false) Long branch, @RequestBody ProductForm p) {
        var scope = merchantScope(branch);
        catalog.save(scope.communityId(),requireMpUserId(),scope.shopId(),p.product());
        return Result.ok();
    }

    @PutMapping("/mine/{id}/{target}")
    public Result<Void> change(@RequestParam(required=false) Long branch, @PathVariable long id,@PathVariable String target) {
        var scope = merchantScope(branch);
        catalog.change(scope.communityId(),requireMpUserId(),scope.shopId(),id,target);
        return Result.ok();
    }

    @RequireSysPerm("mall")
    @GetMapping("/review")
    public Result<List<Product>> queue() { return Result.ok(catalog.products(currentCommunityId(),null,false)); }

    public record Decision(boolean approve,String reason) {}
    @RequireSysPerm("mall")
    @PutMapping("/review/{id}")
    public Result<Void> review(@PathVariable long id,@RequestBody Decision decision) {
        catalog.review(currentCommunityId(),requirePcUserId(),id,decision.approve,decision.reason);
        return Result.ok();
    }
}
