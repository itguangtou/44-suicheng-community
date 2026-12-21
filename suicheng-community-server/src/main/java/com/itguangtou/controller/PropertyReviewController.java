package com.itguangtou.controller;

import com.itguangtou.constant.SecurityConstants;
import com.itguangtou.enums.MpRoleEnum;
import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.PageResult;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.pojo.dto.HouseMemberDto;
import com.itguangtou.pojo.vo.HouseMemberVo;
import com.itguangtou.service.HouseMemberService;
import com.itguangtou.utils.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/property/verification")
@RequireLogin(userType = SecurityConstants.USER_TYPE_MP)
public class PropertyReviewController {
    private final HouseMemberService members;

    private UserContext.LoginUser reviewer() {
        UserContext.requireMpUserId();
        var user = UserContext.require();
        if (!MpRoleEnum.PROPERTY.getValue().equals(user.getRole()) || user.getCommunityId() == null)
            throw new BusinessException(ResultCodeEnum.FORBIDDEN);
        return user;
    }

    @GetMapping("/page")
    public Result<PageResult<HouseMemberVo>> page(HouseMemberDto dto) {
        dto.setCommunityId(reviewer().getCommunityId());
        dto.setSize(Math.min(50L, Math.max(1L, dto.getSize())));
        return Result.ok(members.pageVerify(dto));
    }

    @PutMapping("/approve/{id}")
    public Result<Void> approve(@PathVariable Long id, @RequestBody HouseMemberDto dto) {
        var u = reviewer();
        members.approve(id,dto,u.getUserId(),u.getDisplayName());
        return Result.ok();
    }

    @PutMapping("/reject/{id}")
    public Result<Void> reject(@PathVariable Long id, @RequestBody HouseMemberDto dto) {
        var u = reviewer();
        members.reject(id,dto,u.getUserId(),u.getDisplayName());
        return Result.ok();
    }
}
