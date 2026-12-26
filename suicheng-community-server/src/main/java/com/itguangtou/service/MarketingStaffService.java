package com.itguangtou.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.enums.MpRoleEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.mapper.MarketingStaffMapper;
import com.itguangtou.pojo.entity.MarketingStaff;
import com.itguangtou.pojo.entity.User;
import com.itguangtou.service.MarketingService.Staff;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@RequiredArgsConstructor
public class MarketingStaffService {
    private static final Set<String> ROLES = Set.of("manager", "operator", "service");
    private final MarketingStaffMapper staffMapper;
    private final UserService users;

    private MarketingStaff find(long community, long user) {
        return staffMapper.selectOne(Wrappers.<MarketingStaff>lambdaQuery()
                .eq(MarketingStaff::getCommunityId, community)
                .eq(MarketingStaff::getUserId, user));
    }

    public String role(long community, long user) {
        MarketingStaff staff = find(community, user);
        return staff == null ? "service" : staff.getRoleName();
    }

    @Transactional
    public void assign(Staff actor, long userId, String role) {
        actor.manager();
        if (role == null || !ROLES.contains(role) || users.lambdaQuery()
                .select(User::getId)
                .eq(User::getId, userId)
                .eq(User::getCommunityId, actor.community())
                .eq(User::getRole, MpRoleEnum.PROPERTY)
                .last("FOR UPDATE").one() == null) {
            throw new BusinessException("请指定本小区的物业人员");
        }
        MarketingStaff existing = find(actor.community(), userId);
        if (existing == null) {
            MarketingStaff staff = new MarketingStaff();
            staff.setCommunityId(actor.community());
            staff.setUserId(userId);
            staff.setRoleName(role);
            staffMapper.insert(staff);
        } else if (!role.equals(existing.getRoleName())) {
            staffMapper.update(Wrappers.<MarketingStaff>lambdaUpdate()
                    .eq(MarketingStaff::getCommunityId, actor.community())
                    .eq(MarketingStaff::getUserId, userId)
                    .set(MarketingStaff::getRoleName, role));
        }
    }
}
