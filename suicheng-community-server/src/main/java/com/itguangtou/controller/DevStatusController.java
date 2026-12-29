package com.itguangtou.controller;

import com.itguangtou.handler.Result;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@Profile("dev")
@RestController
public class DevStatusController {
    @GetMapping("/")
    public Result<Void> status() {
        return Result.ok("本地开发服务运行中", null);
    }
}
