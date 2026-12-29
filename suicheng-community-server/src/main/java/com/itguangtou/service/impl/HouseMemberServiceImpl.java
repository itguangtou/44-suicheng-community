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
import com.itguangtou.enums.HouseTypeEnum;
import com.itguangtou.enums.MpRoleEnum;
import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.PageResult;
import com.itguangtou.mapper.HouseMemberMapper;
import com.itguangtou.pojo.dto.HouseMemberDto;
import com.itguangtou.pojo.entity.Community;
import com.itguangtou.pojo.entity.House;
import com.itguangtou.pojo.entity.HouseAuditLog;
import com.itguangtou.pojo.entity.HouseMember;
import com.itguangtou.pojo.entity.User;
import com.itguangtou.pojo.vo.HouseAuditLogVo;
import com.itguangtou.pojo.vo.HouseMemberVo;
import com.itguangtou.service.HouseMemberService;
import com.itguangtou.utils.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 房屋认证审核与成员授权服务实现类
 */
@Slf4j
@Service
public class HouseMemberServiceImpl extends ServiceImpl<HouseMemberMapper, HouseMember> implements HouseMemberService {

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HouseMemberVo apply(Long userId, HouseMemberDto dto) {
        if (StrUtil.isBlank(dto.getName()) || StrUtil.isBlank(dto.getPhone())) {
            throw new BusinessException("请填写申请人姓名与联系电话");
        }
        Long communityId = dto.getCommunityId() != null ? dto.getCommunityId() : SecurityConstants.DEFAULT_COMMUNITY_ID;
        House house = resolveOrCreateHouse(communityId, dto);

        // 防止同一用户对同一房屋重复提交待审核或已通过认证
        HouseMember existing = lambdaQuery()
                .eq(HouseMember::getUserId, userId)
                .eq(HouseMember::getHouseId, house.getId())
                .in(HouseMember::getAuthStatus, List.of(AuthStatusEnum.PENDING, AuthStatusEnum.APPROVED))
                .last("LIMIT 1")
                .one();
        if (existing != null) {
            if (AuthStatusEnum.APPROVED.equals(existing.getAuthStatus())) {
                throw new BusinessException("您已绑定该房屋，无需重复申请");
            }
            throw new BusinessException("您已提交该房屋认证申请，请等待物业审核");
        }

        HouseMember entity = BeanUtil.copyProperties(dto, HouseMember.class);
        entity.setHouseId(house.getId());
        entity.setUserId(userId);
        entity.setCommunityId(house.getCommunityId() != null ? house.getCommunityId() : communityId);
        entity.setRelation(dto.getRelation() != null ? dto.getRelation() : HouseRelationEnum.SELF);
        entity.setAuthStatus(AuthStatusEnum.PENDING);
        // 仅在物业审核通过后才能设为默认主房屋，避免未通过/已驳回显示“默认”标签
        entity.setIsMain(false);
        entity.setRejectReason("");
        entity.setAuditRemark("");
        entity.setAuditorId(null);
        entity.setAuditorName("");
        entity.setAuditTime(null);
        save(entity);
        appendLog(entity.getId(), entity.getHouseId(), userId, "SUBMIT", null, AuthStatusEnum.PENDING,
                SecurityConstants.USER_TYPE_MP, userId, entity.getName(), "");
        log.info("用户提交房屋认证申请, userId={}, houseId={}, fullRoom={}", userId, house.getId(), house.getFullRoom());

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

    private House resolveOrCreateHouse(Long communityId, HouseMemberDto dto) {
        if (dto.getHouseId() != null) {
            House house = Db.getById(dto.getHouseId(), House.class);
            if (house == null || !Objects.equals(house.getCommunityId(), communityId)) {
                throw new BusinessException("目标房屋档案不存在");
            }
            return house;
        }
        if (StrUtil.isBlank(dto.getBuilding()) || StrUtil.isBlank(dto.getRoomNo())) {
            throw new BusinessException("请选择已有房号，或完整填写楼栋与房号");
        }
        String building = dto.getBuilding().trim();
        String unit = StrUtil.blankToDefault(dto.getUnit(), "1单元").trim();
        String roomNo = dto.getRoomNo().trim();

        House existed = Db.lambdaQuery(House.class)
                .eq(House::getCommunityId, communityId)
                .eq(House::getBuilding, building)
                .eq(House::getUnit, unit)
                .eq(House::getRoomNo, roomNo)
                .last("LIMIT 1")
                .one();
        if (existed != null) {
            return existed;
        }

        Community community = Db.getById(communityId, Community.class);
        String communityName = community != null && StrUtil.isNotBlank(community.getName())
                ? community.getName()
                : SecurityConstants.DEFAULT_COMMUNITY_NAME;

        House created = new House();
        created.setCommunityId(communityId);
        created.setCommunityName(communityName);
        created.setBuilding(building);
        created.setUnit(unit);
        created.setRoomNo(roomNo);
        created.setFullRoom(communityName + " " + building + unit + roomNo);
        created.setArea(dto.getArea() != null && dto.getArea().compareTo(BigDecimal.ZERO) > 0
                ? dto.getArea()
                : new BigDecimal("100.00"));
        created.setHouseType(inferHouseType(dto.getRelation()));
        created.setOwnerName(dto.getName().trim());
        created.setOwnerPhone(dto.getPhone().trim());
        created.setAuthStatus(AuthStatusEnum.PENDING);
        created.setArrearsFen(0L);
        Db.save(created);
        log.info("手填台账外房号已自动创建待审核房屋档案, houseId={}, fullRoom={}", created.getId(), created.getFullRoom());
        return created;
    }

    private static HouseTypeEnum inferHouseType(HouseRelationEnum relation) {
        if (HouseRelationEnum.TENANT.equals(relation)) {
            return HouseTypeEnum.TENANT;
        }
        if (HouseRelationEnum.SPOUSE.equals(relation)
                || HouseRelationEnum.CHILD.equals(relation)
                || HouseRelationEnum.GUARDIAN.equals(relation)) {
            return HouseTypeEnum.FAMILY;
        }
        return HouseTypeEnum.OWNER;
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
        if (member.getValidUntil() != null && member.getValidUntil().isBefore(LocalDate.now())) {
            throw new BusinessException("房屋绑定已过期，请重新认证");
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
                .in(dto.getAuthStatus() == null && Boolean.TRUE.equals(dto.getHistoryOnly()),
                        HouseMember::getAuthStatus, List.of(AuthStatusEnum.APPROVED, AuthStatusEnum.REJECTED))
                .eq(dto.getRelation() != null, HouseMember::getRelation, dto.getRelation())
                .and(StrUtil.isNotBlank(dto.getKeyword()), w -> w
                        .like(HouseMember::getName, dto.getKeyword().trim())
                        .or().like(HouseMember::getPhone, dto.getKeyword().trim()));
        baseMapper.orderForReview(wrapper);
        Page<HouseMember> result = page(pageParam, wrapper);
        var records = enrichHouseInfo(result.getRecords());
        if (!records.isEmpty()) {
            var submitted = Db.lambdaQuery(HouseAuditLog.class)
                    .select(HouseAuditLog::getMemberId, HouseAuditLog::getCreatedAt)
                    .eq(HouseAuditLog::getAction, "RESUBMIT")
                    .in(HouseAuditLog::getMemberId, records.stream().map(HouseMemberVo::getId).toList())
                    .list().stream().collect(Collectors.toMap(HouseAuditLog::getMemberId, HouseAuditLog::getCreatedAt,
                            (a,b) -> a.isAfter(b) ? a : b));
            records.forEach(row -> row.setSubmittedAt(submitted.getOrDefault(row.getId(), row.getCreatedAt())));
        }
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long memberId, HouseMemberDto dto, Long auditorId, String auditorName) {
        HouseMember member = lambdaQuery().eq(HouseMember::getId, memberId)
                .eq(HouseMember::getCommunityId, UserContext.currentCommunityId())
                .last("FOR UPDATE").one();
        if (member == null) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        if (!AuthStatusEnum.PENDING.equals(member.getAuthStatus())) {
            throw new BusinessException("该申请已审核处理，请勿重复操作");
        }
        if (HouseRelationEnum.TENANT.equals(member.getRelation()) && dto.getValidUntil() == null && member.getValidUntil() == null) {
            throw new BusinessException("租户认证必须设定租赁有效期截止日");
        }
        LocalDate until = dto.getValidUntil() != null ? dto.getValidUntil() : member.getValidUntil();
        if (until != null && until.isBefore(LocalDate.now())) {
            throw new BusinessException("绑定期限已经过去，请重新选择");
        }
        boolean hasMain = lambdaQuery()
                .eq(HouseMember::getUserId, member.getUserId())
                .eq(HouseMember::getAuthStatus, AuthStatusEnum.APPROVED)
                .and(q -> q.isNull(HouseMember::getValidUntil).or().ge(HouseMember::getValidUntil, LocalDate.now()))
                .eq(HouseMember::getIsMain, true)
                .ne(HouseMember::getId, member.getId())
                .count() > 0;
        if (!hasMain) {
            member.setIsMain(true);
        }
        member.setAuthStatus(AuthStatusEnum.APPROVED);
        if (dto != null && dto.getValidUntil() != null) {
            member.setValidUntil(dto.getValidUntil());
        }
        String remark = dto != null ? StrUtil.trimToEmpty(dto.getAuditRemark()) : "";
        member.setRejectReason("");
        member.setAuditRemark(remark);
        member.setAuditorId(auditorId);
        member.setAuditorName(auditorName);
        member.setAuditTime(LocalDateTime.now());
        updateById(member);
        appendLog(member.getId(), member.getHouseId(), member.getUserId(), "APPROVE",
                AuthStatusEnum.PENDING, AuthStatusEnum.APPROVED, UserContext.require().getUserType(),
                auditorId, auditorName, remark);

        Db.lambdaUpdate(House.class)
                .eq(House::getId, member.getHouseId())
                .set(House::getAuthStatus, AuthStatusEnum.APPROVED)
                .update();

        // 认证通过后直接同步升级小程序用户 role 与认证标记
        if (member.getUserId() != null) {
            User user = Db.lambdaQuery(User.class).eq(User::getId, member.getUserId()).last("FOR UPDATE").one();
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
                log.info("房屋认证通过并同步更新用户角色, userId={}, houseId={}, role={}", user.getId(), member.getHouseId(), targetRole);
            }
        }
    }

    @Override
    public void reject(Long memberId, HouseMemberDto dto, Long auditorId, String auditorName) {
        String reason = dto != null
                ? StrUtil.blankToDefault(StrUtil.trim(dto.getAuditRemark()), StrUtil.trim(dto.getRejectReason()))
                : "";
        if (StrUtil.isBlank(reason)) {
            throw new BusinessException("驳回认证申请时必须填写驳回原因");
        }
        HouseMember member = lambdaQuery().eq(HouseMember::getId, memberId)
                .eq(HouseMember::getCommunityId, UserContext.currentCommunityId())
                .last("FOR UPDATE").one();
        if (member == null) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        if (!AuthStatusEnum.PENDING.equals(member.getAuthStatus())) {
            throw new BusinessException("该申请已审核处理，请勿重复操作");
        }
        member.setAuthStatus(AuthStatusEnum.REJECTED);
        member.setRejectReason(reason);
        member.setAuditRemark(reason);
        member.setAuditorId(auditorId);
        member.setAuditorName(auditorName);
        member.setAuditTime(LocalDateTime.now());
        updateById(member);
        appendLog(member.getId(), member.getHouseId(), member.getUserId(), "REJECT",
                AuthStatusEnum.PENDING, AuthStatusEnum.REJECTED, UserContext.require().getUserType(),
                auditorId, auditorName, reason);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HouseMemberVo resubmit(Long userId, Long memberId, HouseMemberDto dto) {
        if (dto == null || StrUtil.isBlank(dto.getName()) || StrUtil.isBlank(dto.getPhone())) {
            throw new BusinessException("请填写申请人姓名与联系电话");
        }
        HouseMember member = getById(memberId);
        if (member == null || !Objects.equals(member.getUserId(), userId)) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        if (!AuthStatusEnum.REJECTED.equals(member.getAuthStatus())) {
            throw new BusinessException("仅已驳回的申请支持修改重提");
        }
        Long communityId = member.getCommunityId() != null ? member.getCommunityId() : SecurityConstants.DEFAULT_COMMUNITY_ID;
        House house = (dto.getHouseId() != null || (StrUtil.isNotBlank(dto.getBuilding()) && StrUtil.isNotBlank(dto.getRoomNo())))
                ? resolveOrCreateHouse(communityId, dto)
                : Db.getById(member.getHouseId(), House.class);
        if (house == null) {
            throw new BusinessException("目标房屋档案不存在");
        }
        member.setHouseId(house.getId());
        member.setCommunityId(house.getCommunityId() != null ? house.getCommunityId() : communityId);
        member.setName(dto.getName().trim());
        member.setPhone(dto.getPhone().trim());
        member.setRelation(dto.getRelation() != null ? dto.getRelation() : member.getRelation());
        member.setCertInfo(StrUtil.blankToDefault(dto.getCertInfo(), ""));
        member.setCertUrls(dto.getCertUrls());
        member.setIsMain(false);
        member.setAuthStatus(AuthStatusEnum.PENDING);
        member.setRejectReason("");
        member.setAuditRemark("");
        member.setAuditorId(null);
        member.setAuditorName("");
        member.setAuditTime(null);
        updateById(member);

        if (AuthStatusEnum.UNVERIFIED.equals(house.getAuthStatus()) || AuthStatusEnum.REJECTED.equals(house.getAuthStatus())) {
            Db.lambdaUpdate(House.class)
                    .eq(House::getId, house.getId())
                    .set(House::getAuthStatus, AuthStatusEnum.PENDING)
                    .update();
        }
        appendLog(member.getId(), member.getHouseId(), userId, "RESUBMIT",
                AuthStatusEnum.REJECTED, AuthStatusEnum.PENDING, SecurityConstants.USER_TYPE_MP,
                userId, member.getName(), StrUtil.blankToDefault(StrUtil.trim(dto.getCertInfo()), "修改资料并重新提交"));

        HouseMemberVo vo = BeanUtil.copyProperties(member, HouseMemberVo.class);
        vo.setFullRoom(house.getFullRoom());
        vo.setArea(house.getArea());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeApplication(Long userId, Long memberId) {
        HouseMember member = getById(memberId);
        if (member == null || !Objects.equals(member.getUserId(), userId)) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        if (AuthStatusEnum.APPROVED.equals(member.getAuthStatus())) {
            throw new BusinessException("已通过认证的房屋不可在此删除");
        }
        String action = AuthStatusEnum.PENDING.equals(member.getAuthStatus()) ? "WITHDRAW" : "DELETE";
        String tip = AuthStatusEnum.PENDING.equals(member.getAuthStatus()) ? "用户撤回申请" : "用户删除已驳回记录";
        appendLog(member.getId(), member.getHouseId(), userId, action,
                member.getAuthStatus(), null, SecurityConstants.USER_TYPE_MP,
                userId, member.getName(), tip);
        removeById(memberId);
    }

    @Override
    public List<HouseAuditLogVo> listAuditLogs(Long memberId) {
        if (!lambdaQuery().eq(HouseMember::getId, memberId)
                .eq(HouseMember::getCommunityId, UserContext.currentCommunityId()).exists()) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        List<HouseAuditLog> logs = Db.lambdaQuery(HouseAuditLog.class)
                .eq(HouseAuditLog::getMemberId, memberId)
                .orderByAsc(HouseAuditLog::getCreatedAt)
                .orderByAsc(HouseAuditLog::getId)
                .list();
        return logs.stream()
                .map(l -> BeanUtil.copyProperties(l, HouseAuditLogVo.class))
                .toList();
    }

    private void appendLog(Long memberId, Long houseId, Long userId, String action,
                           AuthStatusEnum fromStatus, AuthStatusEnum toStatus,
                           String operatorType, Long operatorId, String operatorName, String remark) {
        HouseAuditLog auditLog = new HouseAuditLog();
        auditLog.setMemberId(memberId);
        auditLog.setHouseId(houseId);
        auditLog.setUserId(userId);
        auditLog.setAction(action);
        auditLog.setFromStatus(fromStatus);
        auditLog.setToStatus(toStatus);
        auditLog.setOperatorType(operatorType);
        auditLog.setOperatorId(operatorId);
        auditLog.setOperatorName(StrUtil.blankToDefault(operatorName, ""));
        auditLog.setRemark(StrUtil.blankToDefault(remark, ""));
        auditLog.setCreatedAt(LocalDateTime.now());
        Db.save(auditLog);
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
