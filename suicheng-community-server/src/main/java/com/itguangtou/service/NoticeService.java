package com.itguangtou.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.itguangtou.pojo.dto.NoticeDto;
import com.itguangtou.pojo.entity.Announcement;
import com.itguangtou.pojo.vo.NoticeVo;

import java.util.List;

public interface NoticeService extends IService<Announcement> {
    List<NoticeVo> listNotices();

    record PublicNotice(String id, String title, String type, String content, boolean top, String time) {}
    List<PublicNotice> publicNotices(long community);

    void publish(NoticeDto notice);

    void withdraw(long id);

    void markRead(long id);
}
