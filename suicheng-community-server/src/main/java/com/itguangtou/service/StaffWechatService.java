package com.itguangtou.service;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.PageResult;
import com.itguangtou.mapper.*;
import com.itguangtou.pojo.entity.*;
import com.itguangtou.pojo.vo.SysUserVo;
import com.itguangtou.utils.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StaffWechatService {
    private final StaffWechatMapper links;
    private final SysUserMapper employees;
    private final UserMapper users;

    public record Candidate(String id, String nickname, String name, String phone, boolean bound) {}

    private long scope() {
        UserContext.requirePcUserId();
        var actor = UserContext.require();
        if (actor.getCommunityId() == null || !"manager".equals(actor.getRole()))
            throw new BusinessException(ResultCodeEnum.FORBIDDEN);
        return actor.getCommunityId();
    }

    public SysUser employee(User user) {
        var link = links.selectOne(Wrappers.<StaffWechat>lambdaQuery()
                .eq(StaffWechat::getCommunityId, user.getCommunityId())
                .eq(StaffWechat::getUserId, user.getId()).eq(StaffWechat::getActive, 1));
        if (link == null) return null;
        return employees.selectOne(Wrappers.<SysUser>lambdaQuery()
                .select(SysUser::getId, SysUser::getRealName, SysUser::getCommunityId, SysUser::getRoleCode)
                .eq(SysUser::getId, link.getStaffId()).eq(SysUser::getCommunityId, user.getCommunityId())
                .eq(SysUser::getStatus, EnableStatusEnum.ENABLED));
    }

    public PageResult<Candidate> search(String keyword, int page) {
        long community = scope();
        return searchCommunityUsers(community, keyword, page, ids -> links.selectList(Wrappers.<StaffWechat>lambdaQuery()
                .eq(StaffWechat::getCommunityId, community).eq(StaffWechat::getActive, 1)
                .in(StaffWechat::getUserId, ids))
                .stream().map(StaffWechat::getUserId).collect(Collectors.toSet()));
    }

    public PageResult<Candidate> searchCommunityUsers(long community, String keyword, int page,
                                                      Function<List<Long>, Set<Long>> boundLoader) {
        String key = StrUtil.trimToEmpty(keyword);
        if (key.isEmpty() || key.length() > 64 || key.matches(".*[%_\\\\].*") || page < 1 || page > 1000)
            throw new BusinessException("请输入有效的手机号、姓名或昵称");
        var query = Wrappers.<User>lambdaQuery()
                .select(User::getId, User::getNickname, User::getRealName, User::getPhone)
                .eq(User::getCommunityId, community).eq(User::getStatus, EnableStatusEnum.ENABLED)
                .eq(User::getAgreedTerms, true).ne(User::getOpenid, "").ne(User::getNickname, "");
        if (key.matches("1[0-9]{10}")) query.eq(User::getPhone, key);
        else query.and(w -> w.like(User::getRealName, key).or().like(User::getNickname, key));
        var result = users.selectPage(new Page<>(page, 8), query.orderByAsc(User::getId));
        var rows = result.getRecords();
        Set<Long> bound = rows.isEmpty() ? Set.of() : boundLoader.apply(rows.stream().map(User::getId).toList());
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), rows.stream()
                .map(u -> new Candidate(u.getId().toString(), u.getNickname(), u.getRealName(),
                        masked(u.getPhone()), bound.contains(u.getId()))).toList());
    }

    public User requireValidWechatUser(long community, long userId) {
        var user = users.selectOne(Wrappers.<User>lambdaQuery()
                .select(User::getId, User::getNickname, User::getOpenid, User::getPhone)
                .eq(User::getId, userId)
                .eq(User::getCommunityId, community)
                .eq(User::getStatus, EnableStatusEnum.ENABLED)
                .eq(User::getAgreedTerms, true).last("FOR UPDATE"));
        if (user == null || StrUtil.hasBlank(user.getOpenid(), user.getNickname()))
            throw new BusinessException("请选择本小区已登录的有效微信用户");
        return user;
    }

    public Map<Long, String> wechatLabels(Collection<Long> userIds) {
        List<Long> ids = userIds == null ? List.of() : userIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        return users.selectList(Wrappers.<User>lambdaQuery()
                        .select(User::getId, User::getNickname, User::getPhone)
                        .in(User::getId, ids)).stream()
                .collect(Collectors.toMap(User::getId, u -> {
                    String m = masked(u.getPhone());
                    return m.isEmpty() ? u.getNickname() : u.getNickname() + " " + m;
                }));
    }

    private String masked(String phone) {
        return phone != null && phone.matches("[0-9]{11}") ? phone.substring(0,3)+"****"+phone.substring(7) : "";
    }

    public void populate(List<SysUserVo> rows) {
        if (rows.isEmpty()) return;
        var active = links.selectList(Wrappers.<StaffWechat>lambdaQuery()
                .eq(StaffWechat::getCommunityId, UserContext.currentCommunityId()).eq(StaffWechat::getActive, 1)
                .in(StaffWechat::getStaffId, rows.stream().map(SysUserVo::getId).toList()));
        if (active.isEmpty()) return;
        var byId = users.selectList(Wrappers.<User>lambdaQuery().select(User::getId, User::getNickname, User::getPhone)
                .in(User::getId, active.stream().map(StaffWechat::getUserId).toList()))
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));
        var staff = rows.stream().collect(Collectors.toMap(SysUserVo::getId, Function.identity()));
        for (var link : active) {
            var vo = staff.get(link.getStaffId());
            var user = byId.get(link.getUserId());
            vo.setBindingId(link.getId().toString());
            vo.setWechatLabel(user == null ? "用户已注销" : user.getNickname()+" "+masked(user.getPhone()));
        }
    }

    private SysUser lock(long id) {
        var employee = employees.selectOne(Wrappers.<SysUser>lambdaQuery().select(SysUser::getId,SysUser::getStatus,SysUser::getCommunityId).eq(SysUser::getId,id)
                .eq(SysUser::getCommunityId, scope()).last("FOR UPDATE"));
        if (employee == null) throw new BusinessException("员工不存在");
        return employee;
    }

    @Transactional
    public void bind(long staffId, long userId) {
        var staff = lock(staffId);
        if (staff.getStatus() != EnableStatusEnum.ENABLED) throw new BusinessException("请先启用员工账号");
        var user = users.selectOne(Wrappers.<User>lambdaQuery().select(User::getId,User::getNickname,User::getOpenid).eq(User::getId,userId)
                .eq(User::getCommunityId,staff.getCommunityId()).eq(User::getStatus, EnableStatusEnum.ENABLED)
                .eq(User::getAgreedTerms,true).last("FOR UPDATE"));
        if (user == null || StrUtil.hasBlank(user.getOpenid(),user.getNickname()))
            throw new BusinessException("请选择本小区已登录的有效微信用户");
        if (links.exists(Wrappers.<StaffWechat>lambdaQuery().eq(StaffWechat::getActive,1)
                .eq(StaffWechat::getCommunityId,staff.getCommunityId())
                .and(w -> w.eq(StaffWechat::getStaffId,staffId).or().eq(StaffWechat::getUserId,userId))))
            throw new BusinessException("员工或微信用户已绑定，请刷新后核对");
        StaffWechat link = new StaffWechat();
        link.setStaffId(staffId);
        link.setCommunityId(staff.getCommunityId());
        link.setUserId(userId);
        link.setActive(1);
        link.setBoundBy(UserContext.requirePcUserId());
        links.insert(link);
    }

    @Transactional
    public void unbind(long staffId, long bindingId) {
        var staff = lock(staffId);
        int changed = links.update(Wrappers.<StaffWechat>lambdaUpdate()
                .eq(StaffWechat::getCommunityId,staff.getCommunityId()).eq(StaffWechat::getStaffId,staffId)
                .eq(StaffWechat::getId,bindingId).eq(StaffWechat::getActive,1)
                .set(StaffWechat::getActive,null).set(StaffWechat::getUnboundBy,UserContext.requirePcUserId())
                .set(StaffWechat::getUnboundAt,LocalDateTime.now()));
        if (changed != 1) throw new BusinessException("绑定已变更，请刷新后核对");
    }
}
