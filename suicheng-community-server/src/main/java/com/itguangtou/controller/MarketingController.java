package com.itguangtou.controller;

import com.itguangtou.enums.MpRoleEnum;
import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.interceptor.RequireSysPerm;
import com.itguangtou.service.MarketingService;
import com.itguangtou.service.MarketingService.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import static com.itguangtou.utils.UserContext.*;
import static com.itguangtou.constant.SecurityConstants.USER_TYPE_MP;

@RestController
@RequestMapping("/marketing")
@RequiredArgsConstructor
@RequireLogin
public class MarketingController {
    private final MarketingService service;
    private final JdbcTemplate db;

    private Staff staff() {
        var u=require();
        if (u.getCommunityId()==null) throw new BusinessException(ResultCodeEnum.FORBIDDEN);
        String role=u.getRole();
        if (USER_TYPE_MP.equals(u.getUserType())) {
            if (!MpRoleEnum.PROPERTY.getValue().equals(role)) throw new BusinessException(ResultCodeEnum.FORBIDDEN);
            role=service.role(u.getCommunityId(),u.getUserId());
        }
        if (!List.of("manager","operator","service").contains(role)) throw new BusinessException(ResultCodeEnum.FORBIDDEN);
        return new Staff(u.getCommunityId(),u.getUserId(),u.getDisplayName(),role);
    }

    public record Assignment(long userId,String role) {}
    public record Command(String action,String note) {}

    @PutMapping("/staff")
    @RequireSysPerm("sys")
    @Transactional
    public Result<Void> assign(@RequestBody Assignment a) {
        Staff s=staff();
        s.manager();
        if (!List.of("manager","operator","service").contains(a.role) ||
            db.queryForList("select id from tb_user where id=? and community_id=? and role=3 and deleted=0 for update",
                a.userId,s.community()).isEmpty()) throw new BusinessException("请指定本小区的物业人员");
        db.update("delete from tb_marketing_staff where community_id=? and user_id=?",s.community(),a.userId);
        db.update("insert into tb_marketing_staff values(?,?,?)",s.community(),a.userId,a.role);
        return Result.ok();
    }

    @GetMapping("/wallet")
    public Result<List<Wallet>> wallet() { return Result.ok(service.wallet(currentCommunityId(),requireMpUserId())); }

    @GetMapping("/dashboard")
    public Result<Dashboard> dashboard() { return Result.ok(service.dashboard(staff())); }

    @PostMapping("/vouchers")
    public Result<Void> create(@RequestBody Voucher v) { service.create(staff(),v); return Result.ok(); }

    @PutMapping("/vouchers/{id}")
    public Result<Void> change(@PathVariable long id,@RequestBody Command c) {
        service.change(staff(),id,c.action,c.note);
        return Result.ok();
    }

    @PostMapping("/grant")
    public Result<Integer> grant(@RequestBody Grant g) { return Result.ok(service.grant(staff(),g)); }

    @PostMapping("/promos")
    public Result<Void> promo(@RequestBody Promo p) { service.promo(staff(),p); return Result.ok(); }

    @PutMapping("/policy")
    public Result<Void> configure(@RequestBody Policy p) { service.configure(staff(),p); return Result.ok(); }
}
