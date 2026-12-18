package com.itguangtou.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.itguangtou.constant.MessageConstants;
import com.itguangtou.constant.SecurityConstants;
import com.itguangtou.enums.AuthStatusEnum;
import com.itguangtou.enums.HouseRelationEnum;
import com.itguangtou.enums.MpRoleEnum;
import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.PageResult;
import com.itguangtou.mapper.HouseMemberMapper;
import com.itguangtou.pojo.dto.HouseMemberDto;
import com.itguangtou.pojo.entity.House;
import com.itguangtou.pojo.entity.HouseMember;
import com.itguangtou.pojo.entity.User;
import com.itguangtou.pojo.vo.HouseMemberVo;
import com.itguangtou.service.HouseMemberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 房屋认证审核与成员授权服务实现类
 */
@Service
public class HouseMemberServiceImpl extends ServiceImpl<HouseMemberMapper, HouseMember> implements HouseMemberService {

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HouseMemberVo apply(Long userId, HouseMemberDto dto) {
        if (dto.getHouseId() == null || StrUtil.isBlank(dto.getName()) || StrUtil.isBlank(dto.getPhone())) {
            throw new BusinessException(MessageConstants.PARAM_ERROR);
        }
        House house = Db.getById(dto.getHouseId(), House.class);
        if (house == null) {
            throw new BusinessException("目标房屋档案不存在");
        }
        HouseMember entity = BeanUtil.copyProperties(dto, HouseMember.class);
        entity.setUserId(userId);
        entity.setCommunityId(house.getCommunityId() != null ? house.getCommunityId() : SecurityConstants.DEFAULT_COMMUNITY_ID);
        entity.setRelation(dto.getRelation() != null ? dto.getRelation() : HouseRelationEnum.SELF);
        entity.setAuthStatus(AuthStatusEnum.PENDING);
        entity.setIsMain(Boolean.TRUE.equals(dto.getIsMain()));
        entity.setRejectReason("");
        entity.setAuditorName("");
        save(entity);

        if (AuthStatusEnum.UNVERIFIED.equals(house.getAuthStatus())) {
            Db.lambdaUpdate(House.class)
                    .eq(House::getId, house.getId())
                    .set(House::getAuthStatus, AuthStatusEnum.PENDING)
                    .update();
        }
        HouseMemberVo vo = BeanUtil.copyProperties(entity, HouseMemberVo.class);
        vo.setFullRoom(house.getFullRoom());
        vo.setArea(house.getArea());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setMain(Long userId, Long memberId) {
        HouseMember member = getById(memberId);
        if (member == null || !Objects.equals(member.getUserId(), userId)) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        if (!AuthStatusEnum.APPROVED.equals(member.getAuthStatus())) {
            throw new BusinessException("仅已通过认证的房屋可设为主房屋");
        }
        lambdaUpdate().eq(HouseMember::getUserId, userId).set(HouseMember::getIsMain, false).update();
        lambdaUpdate().eq(HouseMember::getId, memberId).set(HouseMember::getIsMain, true).update();
        Db.lambdaUpdate(User.class)
                .eq(User::getId, userId)
                .set(User::getCurrentHouseId, member.getHouseId())
                .update();
    }

    @Override
    public List<HouseMemberVo> listMy(Long userId) {
        List<HouseMember> list = lambdaQuery()
                .eq(HouseMember::getUserId, userId)
                .orderByDesc(HouseMember::getIsMain)
                .orderByDesc(HouseMember::getCreatedAt)
                .list();
        return enrichHouseInfo(list);
    }

    @Override
    public PageResult<HouseMemberVo> pageVerify(HouseMemberDto dto) {
        Long communityId = dto.getCommunityId() != null ? dto.getCommunityId() : SecurityConstants.DEFAULT_COMMUNITY_ID;
        Page<HouseMember> pageParam = new Page<>(dto.getCurrent(), dto.getSize());
        LambdaQueryWrapper<HouseMember> wrapper = new LambdaQueryWrapper<HouseMember>()
                .eq(HouseMember::getCommunityId, communityId)
                .eq(dto.getAuthStatus() != null, HouseMember::getAuthStatus, dto.getAuthStatus())
                .eq(dto.getRelation() != null, HouseMember::getRelation, dto.getRelation())
                .and(StrUtil.isNotBlank(dto.getKeyword()), w -> w
                        .like(HouseMember::getName, dto.getKeyword().trim())
                        .or().like(HouseMember::getPhone, dto.getKeyword().trim()))
                .orderByDesc(HouseMember::getCreatedAt);
        Page<HouseMember> result = page(pageParam, wrapper);
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), enrichHouseInfo(result.getRecords()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long memberId, HouseMemberDto dto, String auditorName) {
        HouseMember member = getById(memberId);
        if (member == null) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        if (HouseRelationEnum.TENANT.equals(member.getRelation()) && dto.getValidUntil() == null && member.getValidUntil() == null) {
            throw new BusinessException("租户认证必须设定租赁有效期截止日");
        }
        member.setAuthStatus(AuthStatusEnum.APPROVED);
        if (dto != null && dto.getValidUntil() != null) {
            member.setValidUntil(dto.getValidUntil());
        }
        member.setRejectReason("");
        member.setAuditorName(auditorName);
        member.setAuditTime(LocalDateTime.now());
        updateById(member);

        Db.lambdaUpdate(House.class)
                .eq(House::getId, member.getHouseId())
                .set(House::getAuthStatus, AuthStatusEnum.APPROVED)
                .update();

        // 认证通过后直接同步升级小程序用户 role 与认证标记
        if (member.getUserId() != null) {
            User user = Db.getById(member.getUserId(), User.class);
            if (user != null) {
                MpRoleEnum targetRole = (user.getRole() == null || MpRoleEnum.GUEST.equals(user.getRole()))
                        ? MpRoleEnum.OWNER
                        : user.getRole();
                Long targetHouseId = (Boolean.TRUE.equals(member.getIsMain()) || user.getCurrentHouseId() == null)
                        ? member.getHouseId()
                        : user.getCurrentHouseId();
                Db.lambdaUpdate(User.class)
                        .eq(User::getId, user.getId())
                        .set(User::getRole, targetRole)
                        .set(User::getVerified, true)
                        .set(User::getCurrentHouseId, targetHouseId)
                        .update();
            }
        }
    }

    @Override
    public void reject(Long memberId, HouseMemberDto dto, String auditorName) {
        if (dto == null || StrUtil.isBlank(dto.getRejectReason())) {
            throw new BusinessException("驳回认证申请时必须填写驳回原因");
        }
        HouseMember member = getById(memberId);
        if (member == null) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        member.setAuthStatus(AuthStatusEnum.REJECTED);
        member.setRejectReason(dto.getRejectReason().trim());
        member.setAuditorName(auditorName);
        member.setAuditTime(LocalDateTime.now());
        updateById(member);
    }

    @Override
    public void updatePerms(Long operatorId, boolean isPcAdmin, Long memberId, HouseMemberDto dto) {
        HouseMember member = getById(memberId);
        if (member == null) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        if (!isPcAdmin && !Objects.equals(member.getUserId(), operatorId)) {
            House house = Db.getById(member.getHouseId(), House.class);
            User operator = Db.getById(operatorId, User.class);
            boolean isHouseOwner = house != null && operator != null && StrUtil.equals(house.getOwnerPhone(), operator.getPhone());
            if (!isHouseOwner) {
                throw new BusinessException(ResultCodeEnum.FORBIDDEN.getCode(), MessageConstants.NO_PERMISSION);
            }
        }
        member.setAuthPerms(dto != null ? StrUtil.blankToDefault(dto.getAuthPerms(), "") : "");
        updateById(member);
    }

    private List<HouseMemberVo> enrichHouseInfo(List<HouseMember> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Set<Long> houseIds = list.stream().map(HouseMember::getHouseId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, House> houseMap = houseIds.isEmpty()
                ? Map.of()
                : Db.lambdaQuery(House.class).in(House::getId, houseIds).list()
                .stream().collect(Collectors.toMap(House::getId, h -> h));
        return list.stream().map(m -> {
            HouseMemberVo vo = BeanUtil.copyProperties(m, HouseMemberVo.class);
            House house = houseMap.get(m.getHouseId());
            if (house != null) {
                vo.setFullRoom(house.getFullRoom());
                vo.setArea(house.getArea());
            }
            return vo;
        }).toList();
    }
}
