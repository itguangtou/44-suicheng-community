package com.itguangtou.controller;

import com.itguangtou.enums.MpRoleEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import static com.itguangtou.constant.SecurityConstants.USER_TYPE_MP;
import static com.itguangtou.utils.UserContext.*;

@RestController
@RequestMapping("/notices")
@RequiredArgsConstructor
@RequireLogin
public class NoticeController {
    private final JdbcTemplate db;
    public record Notice(String id,String title,String type,String content,boolean top,String time,int read,int total) {}

    private void staff() {
        var u=require();
        boolean ok=USER_TYPE_MP.equals(u.getUserType())?MpRoleEnum.PROPERTY.getValue().equals(u.getRole())
            :"manager".equals(u.getRole()) || u.getPermKeys().contains("notice");
        if (!ok || u.getCommunityId()==null) throw new BusinessException("无权管理公告");
    }

    @GetMapping
    public Result<List<Notice>> list() {
        return Result.ok(db.query("""
            select a.*,(select count(*) from tb_announcement_read r where r.notice_id=a.id) readers,
            (select count(*) from tb_user u where u.community_id=a.community_id and u.deleted=0) recipients
            from tb_announcement a where a.community_id=? and active=1 order by pinned desc,id desc
            """,(r,i)->new Notice(r.getString("id"),r.getString("title"),r.getString("category"),r.getString("content"),
                r.getBoolean("pinned"),r.getString("created_at"),r.getInt("readers"),r.getInt("recipients")),currentCommunityId()));
    }

    @PostMapping
    public Result<Void> save(@RequestBody Notice n) {
        staff();
        if (n.title==null || n.title.isBlank() || n.title.length()>100 || n.content==null || n.content.isBlank() ||
            n.content.length()>5000 || n.type==null || n.type.isBlank() || n.type.length()>30)
            throw new BusinessException("请核对标题、类型和正文");
        if (n.id==null || n.id.isBlank()) {
            db.update("insert into tb_announcement(community_id,author,title,category,content,pinned) values(?,?,?,?,?,?)",
                currentCommunityId(),require().getUserId(),n.title,n.type,n.content,n.top);
        } else if (db.update("update tb_announcement set title=?,category=?,content=?,pinned=? where id=? and community_id=? and active=1",
                n.title,n.type,n.content,n.top,n.id,currentCommunityId())!=1) throw new BusinessException("公告不存在");
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable long id) {
        staff();
        if (db.update("update tb_announcement set active=0 where id=? and community_id=? and active=1",id,currentCommunityId())!=1)
            throw new BusinessException("公告已下架或不存在");
        return Result.ok();
    }

    @Transactional
    @PostMapping("/{id}/read")
    public Result<Void> read(@PathVariable long id) {
        long user=requireMpUserId();
        if (db.queryForList("select id from tb_announcement where id=? and community_id=? and active=1 for update",id,currentCommunityId()).isEmpty())
            throw new BusinessException("公告不存在");
        if (db.queryForList("select notice_id from tb_announcement_read where notice_id=? and user_id=?",id,user).isEmpty())
            db.update("insert into tb_announcement_read(notice_id,user_id) values(?,?)",id,user);
        return Result.ok();
    }
}
