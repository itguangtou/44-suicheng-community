package com.itguangtou.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.itguangtou.enums.MpRoleEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.mapper.AnnouncementMapper;
import com.itguangtou.mapper.AnnouncementReadMapper;
import com.itguangtou.pojo.dto.NoticeDto;
import com.itguangtou.pojo.entity.Announcement;
import com.itguangtou.pojo.entity.AnnouncementRead;
import com.itguangtou.pojo.entity.User;
import com.itguangtou.pojo.vo.NoticeVo;
import com.itguangtou.service.NoticeService;
import com.itguangtou.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

import static com.itguangtou.constant.SecurityConstants.USER_TYPE_MP;
import static com.itguangtou.utils.UserContext.*;

@Service
@RequiredArgsConstructor
public class NoticeServiceImpl extends ServiceImpl<AnnouncementMapper, Announcement> implements NoticeService {
    private final AnnouncementReadMapper reads;
    private final UserService users;

    private void requireStaff() {
        var user = require();
        boolean allowed = USER_TYPE_MP.equals(user.getUserType())
                ? MpRoleEnum.PROPERTY.getValue().equals(user.getRole())
                : "manager".equals(user.getRole()) || user.getPermKeys().contains("notice");
        if (!allowed || user.getCommunityId() == null) {
            throw new BusinessException("无权管理公告");
        }
    }

    @Override
    public List<PublicNotice> publicNotices(long community) {
        return lambdaQuery().eq(Announcement::getCommunityId, community)
                .eq(Announcement::getActive, true).eq(Announcement::getCategory, "公开公告")
                .orderByDesc(Announcement::getPinned, Announcement::getId).list().stream()
                .map(n -> new PublicNotice(n.getId().toString(), n.getTitle(), n.getCategory(),
                        n.getContent(), n.getPinned(), n.getCreatedAt())).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<NoticeVo> listNotices() {
        long community = currentCommunityId();
        var notices = lambdaQuery().eq(Announcement::getCommunityId, community)
                .eq(Announcement::getActive, true)
                .orderByDesc(Announcement::getPinned, Announcement::getId).list();
        if (notices.isEmpty()) {
            return List.of();
        }
        int total = Math.toIntExact(users.lambdaQuery().eq(User::getCommunityId, community).count());
        var readers = reads.selectList(Wrappers.<AnnouncementRead>query()
                        .select("notice_id", "COUNT(*) AS readers").lambda()
                        .in(AnnouncementRead::getNoticeId, notices.stream().map(Announcement::getId).toList())
                        .groupBy(AnnouncementRead::getNoticeId))
                .stream().collect(Collectors.toMap(AnnouncementRead::getNoticeId, AnnouncementRead::getReaders));
        return notices.stream().map(n -> new NoticeVo(n.getId().toString(), n.getTitle(), n.getCategory(),
                n.getContent(), n.getPinned(), n.getCreatedAt(), readers.getOrDefault(n.getId(), 0), total)).toList();
    }

    @Override
    public void publish(NoticeDto notice) {
        requireStaff();
        if (notice.title() == null || notice.title().isBlank() || notice.title().length() > 100
                || notice.content() == null || notice.content().isBlank() || notice.content().length() > 5000
                || notice.type() == null || notice.type().isBlank() || notice.type().length() > 30) {
            throw new BusinessException("请核对标题、类型和正文");
        }
        Announcement item = new Announcement();
        item.setTitle(notice.title());
        item.setCategory(notice.type());
        item.setContent(notice.content());
        item.setPinned(notice.top());
        if (notice.id() == null || notice.id().isBlank()) {
            item.setCommunityId(currentCommunityId());
            item.setAuthor(require().getUserId());
            save(item);
            return;
        }
        long id;
        try {
            id = Long.parseLong(notice.id());
        } catch (NumberFormatException e) {
            throw new BusinessException("公告不存在");
        }
        if (!lambdaUpdate().eq(Announcement::getCommunityId, currentCommunityId())
                .eq(Announcement::getActive, true).eq(Announcement::getId, id).update(item)) {
            throw new BusinessException("公告不存在");
        }
    }

    @Override
    public void withdraw(long id) {
        requireStaff();
        if (!lambdaUpdate().eq(Announcement::getCommunityId, currentCommunityId())
                .eq(Announcement::getActive, true).eq(Announcement::getId, id)
                .set(Announcement::getActive, false).update()) {
            throw new BusinessException("公告已下架或不存在");
        }
    }

    @Override
    @Transactional
    public void markRead(long id) {
        long user = requireMpUserId();
        // 锁定公告，串行处理重复已读请求和下架操作。
        if (lambdaQuery().select(Announcement::getId).eq(Announcement::getId, id)
                .eq(Announcement::getCommunityId, currentCommunityId())
                .eq(Announcement::getActive, true).last("FOR UPDATE").one() == null) {
            throw new BusinessException("公告不存在");
        }
        AnnouncementRead read = new AnnouncementRead();
        read.setNoticeId(id);
        read.setUserId(user);
        if (!reads.exists(Wrappers.lambdaQuery(read))) {
            reads.insert(read);
        }
    }
}
