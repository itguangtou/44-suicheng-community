package com.itguangtou.controller;

import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import com.itguangtou.pojo.dto.NoticeDto;
import com.itguangtou.pojo.vo.NoticeVo;
import com.itguangtou.service.NoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 社区公告管理控制器
 *
 * 接口清单:
 * GET    /api/notices              查询当前小区已发布公告列表（含按户触达率、小区服务电话及提醒统计）
 * POST   /api/notices              发布或编辑社区公告
 * DELETE /api/notices/{id}         下架社区公告
 * POST   /api/notices/{id}/read    业主记录已读
 * POST   /api/notices/{id}/remind  向未读户发起短信二次提醒（当前走模拟推送）
 * GET    /api/notices/{id}/reminds 查询单条公告的二次提醒记录
 * GET    /api/notices/categories             查询当前小区公告分类列表（all=true含停用）
 * POST   /api/notices/categories             新增或编辑公告分类
 * PUT    /api/notices/categories/{id}/status 启用或停用公告分类
 * DELETE /api/notices/categories/{id}        删除公告分类（有在架公告时拦截）
 */
@RestController
@RequestMapping("/notices")
@RequiredArgsConstructor
@RequireLogin
public class NoticeController {
    private final NoticeService service;

    public record RemindRequest(String note) {}
    public record CategoryStatusRequest(boolean enabled) {}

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

    @PostMapping("/{id}/remind")
    public Result<NoticeService.NoticeRemindVo> remind(@PathVariable long id,
                                                       @RequestBody(required = false) RemindRequest req) {
        return Result.ok(service.remind(id, req != null ? req.note() : null));
    }

    @GetMapping("/{id}/reminds")
    public Result<List<NoticeService.NoticeRemindVo>> reminds(@PathVariable long id) {
        return Result.ok(service.listReminds(id));
    }

    @GetMapping("/categories")
    public Result<List<NoticeService.NoticeCategoryVo>> categories(@RequestParam(defaultValue = "false") boolean all) {
        return Result.ok(service.listCategories(all));
    }

    @PostMapping("/categories")
    public Result<NoticeService.NoticeCategoryVo> saveCategory(@RequestBody NoticeService.NoticeCategoryDto dto) {
        return Result.ok(service.saveCategory(dto));
    }

    @PutMapping("/categories/{id}/status")
    public Result<Void> toggleCategoryStatus(@PathVariable long id, @RequestBody CategoryStatusRequest req) {
        service.toggleCategoryStatus(id, req.enabled());
        return Result.ok();
    }

    @DeleteMapping("/categories/{id}")
    public Result<Void> deleteCategory(@PathVariable long id) {
        service.deleteCategory(id);
        return Result.ok();
    }
}
