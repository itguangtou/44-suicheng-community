package com.itguangtou.controller;

import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.interceptor.RequireSysPerm;
import com.itguangtou.service.ShopCollectionService;
import com.itguangtou.service.ApplymentForm;
import com.itguangtou.service.ShopCollectionService.Status;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.web.multipart.MultipartFile;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import static com.itguangtou.utils.UserContext.*;
import static com.itguangtou.constant.SecurityConstants.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/merchant/collections")
public class ShopCollectionController {
    private final ShopCollectionService service;
    public record Action(int revision) {}

    @ExceptionHandler(ApplymentForm.FieldError.class)
    public Result<Map<String,String>> fieldError(ApplymentForm.FieldError error) {
        return new Result<>(error.getCode(),error.getMessage(),Map.of("field",error.field()));
    }

    @RequireLogin(userType = USER_TYPE_MP)
    @PostMapping("/{shopId}/images/{slot}")
    public Result<Map<String,String>> upload(@PathVariable long shopId, @PathVariable String slot,
                                              @RequestParam("file") MultipartFile file) {
        var name = service.upload(shopId,requireMpUserId(),slot,file);
        return Result.ok(Map.of("filename",name,"url","/merchant/collections/"+shopId+"/images/"+slot+"/"+name));
    }

    @RequireLogin(userType = USER_TYPE_MP)
    @GetMapping("/{shopId}/images/{slot}/{name}")
    public ResponseEntity<FileSystemResource> photo(@PathVariable long shopId, @PathVariable String slot,
                                                     @PathVariable String name) {
        var file = service.photo(shopId,requireMpUserId(),slot,name);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(name.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG)
                .body(new FileSystemResource(file));
    }

    @RequireLogin(userType = USER_TYPE_MP)
    @GetMapping("/{shopId}")
    public Result<Status> mine(@PathVariable long shopId) {
        return Result.ok(service.mine(shopId, requireMpUserId()));
    }

    @RequireLogin(userType = USER_TYPE_MP)
    @PostMapping("/{shopId}/simulate")
    public Result<Void> submit(@PathVariable long shopId, @RequestBody ApplymentForm request) {
        service.save(shopId, requireMpUserId(), request, true);
        return Result.ok();
    }

    @RequireLogin(userType = USER_TYPE_MP)
    @PostMapping("/{shopId}/simulate-sign")
    public Result<Void> sign(@PathVariable long shopId, @RequestBody Action action) {
        service.sign(shopId, requireMpUserId(), action.revision());
        return Result.ok();
    }

    @RequireLogin(userType = USER_TYPE_PC)
    @RequireSysPerm("mall")
    @GetMapping
    public Result<List<ShopCollectionService.Summary>> list() {
        return Result.ok(service.list(currentCommunityId()));
    }

    @RequireLogin(userType = USER_TYPE_PC)
    @RequireSysPerm("mall")
    @GetMapping("/{shopId}/detail")
    public Result<Status> detail(@PathVariable long shopId) {
        return Result.ok(service.detail(shopId,currentCommunityId()));
    }

    @RequireLogin(userType = USER_TYPE_MP)
    @PutMapping("/{shopId}/draft")
    public Result<Void> draft(@PathVariable long shopId, @RequestBody ApplymentForm form) {
        service.save(shopId,requireMpUserId(),form,false);
        return Result.ok();
    }

    @RequireLogin(userType = USER_TYPE_MP)
    @PostMapping("/{shopId}/revise")
    public Result<Void> revise(@PathVariable long shopId, @RequestBody Action action) {
        service.revise(shopId,requireMpUserId(),action.revision());
        return Result.ok();
    }

    @RequireLogin(userType = USER_TYPE_MP)
    @PostMapping("/{shopId}/simulate-verify")
    public Result<Void> verify(@PathVariable long shopId, @RequestBody Action action) {
        service.verify(shopId,requireMpUserId(),action.revision());
        return Result.ok();
    }
}
