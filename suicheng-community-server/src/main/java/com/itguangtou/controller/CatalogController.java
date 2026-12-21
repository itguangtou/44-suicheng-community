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
    private final CatalogService catalog;

    @GetMapping("/products")
    public Result<List<Product>> list() { return Result.ok(catalog.products(currentCommunityId(),null,true)); }

    @GetMapping("/mine")
    public Result<List<Product>> mine() { return Result.ok(catalog.products(currentCommunityId(),requireMpUserId(),false)); }

    @PostMapping("/mine")
    public Result<Void> save(@RequestBody Product p) {
        catalog.save(currentCommunityId(),requireMpUserId(),p);
        return Result.ok();
    }

    @PutMapping("/mine/{id}/{target}")
    public Result<Void> change(@PathVariable long id,@PathVariable String target) {
        catalog.change(currentCommunityId(),requireMpUserId(),id,target);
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
