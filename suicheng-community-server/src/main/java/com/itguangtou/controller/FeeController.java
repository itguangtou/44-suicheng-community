package com.itguangtou.controller;

import com.itguangtou.enums.MpRoleEnum;
import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.interceptor.RequireSysPerm;
import com.itguangtou.service.FeeService;
import com.itguangtou.service.FeeService.*;
import com.itguangtou.utils.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import static com.itguangtou.constant.SecurityConstants.USER_TYPE_MP;
import static com.itguangtou.utils.UserContext.*;

@RestController
@RequestMapping("/fees")
@RequiredArgsConstructor
@RequireLogin
public class FeeController {
    private final FeeService fees;
    public record Contact(List<Long> ids, String note) {}

    private UserContext.LoginUser staff(String permission) {
        var u = require();
        boolean valid = USER_TYPE_MP.equals(u.getUserType())
            ? MpRoleEnum.PROPERTY.getValue().equals(u.getRole())
            : "manager".equals(u.getRole()) || u.getPermKeys().contains(permission);
        if (!valid || u.getCommunityId()==null) throw new BusinessException(ResultCodeEnum.FORBIDDEN);
        return u;
    }

    @GetMapping("/homes")
    public Result<List<Home>> homes() {
        return Result.ok(fees.homes(currentCommunityId(),requireMpUserId()));
    }

    @RequireSysPerm("bill")
    @GetMapping("/scope")
    public Result<List<Home>> scope() {
        return Result.ok(fees.homes(staff("bill").getCommunityId(),null));
    }

    @RequireSysPerm("bill")
    @GetMapping("/standards")
    public Result<List<Standard>> standards() {
        return Result.ok(fees.standards(staff("bill").getCommunityId()));
    }

    @RequireSysPerm("bill")
    @PostMapping("/standards")
    public Result<Void> save(@RequestBody Standard standard) {
        fees.saveStandard(staff("bill").getCommunityId(),requirePcUserId(),standard);
        return Result.ok();
    }

    @GetMapping("/mine")
    public Result<List<Bill>> mine() {
        return Result.ok(fees.bills(currentCommunityId(),requireMpUserId()));
    }

    @PostMapping("/review")
    public Result<List<Bill>> review(@RequestBody Review request) {
        return Result.ok(fees.review(currentCommunityId(),requireMpUserId(),request));
    }

    @GetMapping("/ledger")
    public Result<List<Bill>> ledger() { return Result.ok(fees.bills(staff("bill").getCommunityId(),null)); }

    @RequireSysPerm("bill")
    @PostMapping("/issue")
    public Result<IssueSummary> issue(@RequestBody Batch batch, @RequestParam(defaultValue="true") boolean preview) {
        return Result.ok(fees.issue(staff("bill").getCommunityId(),batch,preview));
    }

    @RequireSysPerm("bill")
    @PutMapping("/{id}/amount")
    public Result<Void> correct(@PathVariable long id,@RequestBody Adjustment adjustment) {
        fees.correct(staff("bill").getCommunityId(),requirePcUserId(),id,adjustment);
        return Result.ok();
    }

    @GetMapping("/follow")
    public Result<List<Follow>> history() { return Result.ok(fees.history(staff("dun").getCommunityId())); }

    @PostMapping("/follow")
    public Result<Void> follow(@RequestBody Contact contact) {
        var u = staff("dun");
        fees.follow(u.getCommunityId(),u.getUserId(),u.getUserType(),contact.ids,contact.note);
        return Result.ok();
    }
}
