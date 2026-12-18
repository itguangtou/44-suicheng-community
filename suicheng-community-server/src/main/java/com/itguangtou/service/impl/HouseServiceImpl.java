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
import com.itguangtou.enums.HouseTypeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.PageResult;
import com.itguangtou.mapper.HouseMapper;
import com.itguangtou.pojo.dto.HouseDto;
import com.itguangtou.pojo.entity.House;
import com.itguangtou.pojo.entity.HouseMember;
import com.itguangtou.pojo.vo.HouseMemberVo;
import com.itguangtou.pojo.vo.HouseVo;
import com.itguangtou.service.HouseService;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 房屋台账服务实现类
 */
@Service
public class HouseServiceImpl extends ServiceImpl<HouseMapper, House> implements HouseService {

    @Override
    public PageResult<HouseVo> pageHouses(HouseDto dto) {
        Long communityId = dto.getCommunityId() != null ? dto.getCommunityId() : SecurityConstants.DEFAULT_COMMUNITY_ID;
        Page<House> pageParam = new Page<>(dto.getCurrent(), dto.getSize());
        LambdaQueryWrapper<House> wrapper = new LambdaQueryWrapper<House>()
                .eq(House::getCommunityId, communityId)
                .eq(StrUtil.isNotBlank(dto.getBuilding()), House::getBuilding, dto.getBuilding())
                .eq(dto.getAuthStatus() != null, House::getAuthStatus, dto.getAuthStatus())
                .gt(Boolean.TRUE.equals(dto.getOnlyArrears()), House::getArrearsFen, 0L)
                .and(StrUtil.isNotBlank(dto.getKeyword()), w -> w
                        .like(House::getFullRoom, dto.getKeyword().trim())
                        .or().like(House::getOwnerName, dto.getKeyword().trim())
                        .or().like(House::getOwnerPhone, dto.getKeyword().trim()))
                .orderByAsc(House::getBuilding)
                .orderByAsc(House::getRoomNo);
        Page<House> result = page(pageParam, wrapper);
        List<HouseVo> records = result.getRecords().stream()
                .map(h -> BeanUtil.copyProperties(h, HouseVo.class))
                .toList();
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    public Map<String, Object> getKpi(Long communityId) {
        Long cid = communityId != null ? communityId : SecurityConstants.DEFAULT_COMMUNITY_ID;
        List<House> all = lambdaQuery().eq(House::getCommunityId, cid).list();
        long approvedCount = all.stream().filter(h -> AuthStatusEnum.APPROVED.equals(h.getAuthStatus())).count();
        long totalArrears = all.stream().mapToLong(h -> h.getArrearsFen() != null ? h.getArrearsFen() : 0L).sum();

        Map<String, Object> kpi = new HashMap<>(4);
        kpi.put("totalCount", all.size());
        kpi.put("approvedCount", approvedCount);
        kpi.put("unverifiedCount", all.size() - approvedCount);
        kpi.put("totalArrearsFen", totalArrears);
        return kpi;
    }

    @Override
    public HouseVo getDetail(Long id) {
        House house = getById(id);
        if (house == null) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        HouseVo vo = BeanUtil.copyProperties(house, HouseVo.class);
        List<HouseMember> members = Db.lambdaQuery(HouseMember.class)
                .eq(HouseMember::getHouseId, id)
                .eq(HouseMember::getAuthStatus, AuthStatusEnum.APPROVED)
                .orderByDesc(HouseMember::getIsMain)
                .list();
        vo.setMembers(members.stream().map(m -> BeanUtil.copyProperties(m, HouseMemberVo.class)).toList());
        return vo;
    }

    @Override
    public HouseVo saveOrUpdateHouse(HouseDto dto, boolean isCreate) {
        if (!isCreate && dto.getId() == null) {
            throw new BusinessException(MessageConstants.PARAM_ERROR);
        }
        House house = isCreate ? new House() : getById(dto.getId());
        if (house == null) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        BeanUtil.copyProperties(dto, house, "id");
        if (house.getCommunityId() == null) {
            house.setCommunityId(SecurityConstants.DEFAULT_COMMUNITY_ID);
        }
        if (StrUtil.isBlank(house.getCommunityName())) {
            house.setCommunityName(SecurityConstants.DEFAULT_COMMUNITY_NAME);
        }
        if (StrUtil.isBlank(house.getUnit())) {
            house.setUnit("1单元");
        }
        if (house.getHouseType() == null) {
            house.setHouseType(HouseTypeEnum.OWNER);
        }
        if (house.getAuthStatus() == null) {
            house.setAuthStatus(AuthStatusEnum.UNVERIFIED);
        }
        if (house.getArrearsFen() == null) {
            house.setArrearsFen(0L);
        }
        if (StrUtil.isBlank(house.getFullRoom())) {
            house.setFullRoom(house.getCommunityName() + " "
                    + StrUtil.blankToDefault(house.getBuilding(), "")
                    + StrUtil.blankToDefault(house.getUnit(), "")
                    + StrUtil.blankToDefault(house.getRoomNo(), ""));
        }
        saveOrUpdate(house);
        return BeanUtil.copyProperties(house, HouseVo.class);
    }

    @Override
    public List<HouseVo> listMyHouses(Long userId) {
        List<HouseMember> members = Db.lambdaQuery(HouseMember.class)
                .eq(HouseMember::getUserId, userId)
                .eq(HouseMember::getAuthStatus, AuthStatusEnum.APPROVED)
                .orderByDesc(HouseMember::getIsMain)
                .list();
        if (members.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> houseIds = members.stream().map(HouseMember::getHouseId).distinct().toList();
        return listByIds(houseIds).stream()
                .map(h -> BeanUtil.copyProperties(h, HouseVo.class))
                .toList();
    }
}
