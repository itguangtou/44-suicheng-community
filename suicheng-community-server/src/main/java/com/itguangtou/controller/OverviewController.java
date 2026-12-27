package com.itguangtou.controller;

import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.service.OverviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;
import static com.itguangtou.utils.UserContext.*;
import static com.itguangtou.constant.SecurityConstants.USER_TYPE_MP;

@RestController
@RequiredArgsConstructor
@RequireLogin
public class OverviewController {
    private final OverviewService overview;
    private final com.itguangtou.service.SettlementCenter center;
    @GetMapping("/overview/monthly")
    public Result<List<Map<String,Object>>> monthly(@RequestParam String end,@RequestParam int months) {
        requirePcUserId();
        var u=require();
        if (u.getCommunityId()==null) throw new BusinessException(ResultCodeEnum.FORBIDDEN);
        if (!Set.of(1,3,12).contains(months) || !end.matches("[1-9][0-9]{3}-(0[1-9]|1[0-2])"))
            throw new BusinessException("请选择有效的月份和统计范围");
        var scope="manager".equals(u.getRole()) ? Set.of("bill","repair","mall") : Set.copyOf(u.getPermKeys());
        return Result.ok(overview.monthly(u.getCommunityId(),java.time.YearMonth.parse(end),months,scope));
    }

    @GetMapping("/overview")
    public Result<Map<String,Object>> report() {
        var u=require();
        boolean mp=USER_TYPE_MP.equals(u.getUserType());
        if (u.getCommunityId()==null || (mp && u.staffRole()==null))
            throw new BusinessException(ResultCodeEnum.FORBIDDEN);
        var scope= "manager".equals(u.getRole()) ? Set.of("verify","bill","repair","mall","settle","elder")
            : Set.copyOf(u.getPermKeys());
        var result=overview.report(u.getCommunityId(),LocalDate.now(),scope);
        if(mp && u.can("settle")) center.addSummary(result,u.getCommunityId());
        return Result.ok(result);
    }
}
