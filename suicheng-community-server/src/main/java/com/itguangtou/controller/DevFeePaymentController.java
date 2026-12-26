package com.itguangtou.controller;

import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.service.FeeService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

import static com.itguangtou.constant.SecurityConstants.USER_TYPE_MP;
import static com.itguangtou.utils.UserContext.*;

@Profile("dev & !prod")
@RestController
@RequestMapping("/fees")
@RequiredArgsConstructor
@RequireLogin(userType = USER_TYPE_MP)
public class DevFeePaymentController {
    private final FeeService fees;

    @PostMapping("/simulate")
    public Result<String> simulate(@RequestBody FeeService.Simulation request) {
        return Result.ok(fees.simulate(currentCommunityId(), requireMpUserId(), request));
    }
}
