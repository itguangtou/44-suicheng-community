package com.itguangtou.controller;

import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.service.MarketingService;
import com.itguangtou.service.MarketingService.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;
import static com.itguangtou.utils.UserContext.*;

@RestController
@RequestMapping("/marketing")
@RequiredArgsConstructor
@RequireLogin
public class MarketingController {
    private final MarketingService service;

    private Staff staff() {
        var u=require();
        if (u.getCommunityId()==null) throw new BusinessException(ResultCodeEnum.FORBIDDEN);
        String role=u.getRole();
        if (!List.of("manager","operator","service").contains(role)) throw new BusinessException(ResultCodeEnum.FORBIDDEN);
        return new Staff(u.getCommunityId(),u.getUserId(),u.getDisplayName(),role);
    }

    public record Command(String action,String note) {}

    // 创建和编辑只接收表单字段。统计数据、创建人与审批历史由服务端维护。
    public record VoucherForm(String name, String type, long amount, long threshold, int total,
                              int validDays, int perUser, String desc, String status) {
        public Voucher voucher() {
            return new Voucher(null, name, type, amount, threshold, total, validDays, perUser,
                    desc, status, null, null, null, null, null, 0, 0);
        }
    }

    public record PromoForm(String id, String name, String type, String rule, LocalDate start,
                            LocalDate end, String scope, long budget, String status) {
        public Promo promo() {
            return new Promo(id, name, type, rule, start, end, scope, budget, status, null, 0, 0, 0);
        }
    }

    @GetMapping("/wallet")
    public Result<List<Wallet>> wallet() { return Result.ok(service.wallet(currentCommunityId(),requireMpUserId())); }

    @GetMapping("/center")
    public Result<Center> center() {
        return Result.ok(service.center(currentCommunityId(),requireMpUserId()));
    }

    @PostMapping("/vouchers/{id}/claim")
    public Result<Void> claim(@PathVariable long id,@RequestParam int received) {
        service.claim(currentCommunityId(),requireMpUserId(),id,received);
        return Result.ok();
    }

    @GetMapping("/dashboard")
    public Result<Dashboard> dashboard() { return Result.ok(service.dashboard(staff())); }

    @PostMapping("/vouchers")
    public Result<Void> create(@RequestBody VoucherForm v) { service.create(staff(),v.voucher()); return Result.ok(); }

    @PutMapping("/vouchers/{id}")
    public Result<Void> change(@PathVariable long id,@RequestBody Command c) {
        service.change(staff(),id,c.action,c.note);
        return Result.ok();
    }

    @PostMapping("/grant")
    public Result<Integer> grant(@RequestBody Grant g) { return Result.ok(service.grant(staff(),g)); }

    @PostMapping("/promos")
    public Result<Void> promo(@RequestBody PromoForm p) { service.promo(staff(),p.promo()); return Result.ok(); }

    @PutMapping("/policy")
    public Result<Void> configure(@RequestBody Policy p) { service.configure(staff(),p); return Result.ok(); }
}
