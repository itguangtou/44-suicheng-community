package com.itguangtou.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.itguangtou.pojo.dto.NoticeDto;
import com.itguangtou.pojo.entity.Announcement;
import com.itguangtou.pojo.vo.NoticeVo;

import java.util.List;

public interface NoticeService extends IService<Announcement> {
    List<NoticeVo> listNotices();

    record PublicNotice(String id, String title, String type, String content, boolean top, String time, String servicePhone) {}
    List<PublicNotice> publicNotices(long community);

    record NoticeRemindVo(String id, String noticeId, String channel, int targetHouses, int sentCount,
                          int skippedCount, String operatorName, String note, String time, boolean simulated) {}

    record NoticeCategoryVo(String id, String name, int sortOrder, boolean enabled, boolean isPublic, int noticeCount) {}

    record NoticeCategoryDto(String id, String name, Integer sortOrder, Boolean enabled, Boolean isPublic) {}

    void publish(NoticeDto notice);

    void withdraw(long id);

    void markRead(long id);

    NoticeRemindVo remind(long id, String note);

    List<NoticeRemindVo> listReminds(long id);

    List<NoticeCategoryVo> listCategories(boolean includeDisabled);

    List<NoticeCategoryVo> publicCategories(long community);

    NoticeCategoryVo saveCategory(NoticeCategoryDto dto);

    void toggleCategoryStatus(long id, boolean enabled);

    void deleteCategory(long id);
}
