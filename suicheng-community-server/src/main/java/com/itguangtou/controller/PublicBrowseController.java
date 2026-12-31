package com.itguangtou.controller;

import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.Result;
import com.itguangtou.service.CatalogService;
import com.itguangtou.service.CommunityService;
import com.itguangtou.service.NoticeService;
import com.itguangtou.service.OperationsService;
import com.itguangtou.service.VisitService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/public")
public class PublicBrowseController {
    private final CommunityService communities;
    private final CatalogService catalog;
    private final VisitService visits;
    private final NoticeService notices;
    private final OperationsService operations;

    private long enabled(long id) {
        var community = communities.getById(id);
        if (community == null || community.getStatus() != EnableStatusEnum.ENABLED) {
            throw new BusinessException("小区暂未开放");
        }
        return id;
    }

    @GetMapping("/catalog/products")
    public Result<List<CatalogService.Product>> products(@RequestParam long communityId) {
        return Result.ok(catalog.products(enabled(communityId), null, true));
    }

    @GetMapping("/care/items")
    public Result<List<VisitService.Item>> items(@RequestParam long communityId) {
        return Result.ok(visits.items(enabled(communityId)).stream().filter(VisitService.Item::enabled).toList());
    }

    @GetMapping("/operations/storefront/{shop}")
    public Result<OperationsService.StorefrontReviews> reviews(@RequestParam long communityId,
                                                               @PathVariable long shop,
                                                               @RequestParam(required = false) Long productId,
                                                               @RequestParam(defaultValue = "all") String filter,
                                                               @RequestParam(defaultValue = "1") int page,
                                                               @RequestParam(defaultValue = "5") int size) {
        return Result.ok(operations.storefront(enabled(communityId), shop, productId, filter, page, size));
    }

    @GetMapping(value="/review-images/{media}/{index}",produces="image/jpeg")
    public org.springframework.http.ResponseEntity<byte[]> photo(@PathVariable String media,@PathVariable int index) {
        return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore())
                .body(operations.photo(null,null,null,media,index));
    }

    @GetMapping("/notices")
    public Result<List<NoticeService.PublicNotice>> announcements(@RequestParam long communityId) {
        return Result.ok(notices.publicNotices(enabled(communityId)));
    }

    @GetMapping("/notices/categories")
    public Result<List<NoticeService.NoticeCategoryVo>> announcementCategories(@RequestParam long communityId) {
        return Result.ok(notices.publicCategories(enabled(communityId)));
    }
}
