package com.itguangtou.controller;

import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.pojo.dto.NoticeDto;
import com.itguangtou.pojo.vo.NoticeVo;
import com.itguangtou.service.NoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/notices")
@RequiredArgsConstructor
@RequireLogin
public class NoticeController {
    private final NoticeService service;

    @GetMapping
    public Result<List<NoticeVo>> list() {
        return Result.ok(service.listNotices());
    }

    @PostMapping
    public Result<Void> save(@RequestBody NoticeDto notice) {
        service.publish(notice);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable long id) {
        service.withdraw(id);
        return Result.ok();
    }

    @PostMapping("/{id}/read")
    public Result<Void> read(@PathVariable long id) {
        service.markRead(id);
        return Result.ok();
    }
}
