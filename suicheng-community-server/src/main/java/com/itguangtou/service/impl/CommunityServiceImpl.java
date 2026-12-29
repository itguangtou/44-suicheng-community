package com.itguangtou.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.itguangtou.constant.MessageConstants;
import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.PageResult;
import com.itguangtou.mapper.CommunityMapper;
import com.itguangtou.pojo.dto.CommunityDto;
import com.itguangtou.pojo.entity.Community;
import com.itguangtou.pojo.entity.House;
import com.itguangtou.pojo.entity.User;
import com.itguangtou.pojo.vo.CommunityVo;
import com.itguangtou.service.CommunityService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 小区管理服务实现类
 */
@Slf4j
@Service
public class CommunityServiceImpl extends ServiceImpl<CommunityMapper, Community> implements CommunityService {

    @Override
    public List<CommunityVo> listEnabled() {
        List<Community> list = lambdaQuery()
                .eq(Community::getStatus, EnableStatusEnum.ENABLED)
                .orderByAsc(Community::getId)
                .list();
        return list.stream().map(c -> toVo(c, 0L)).toList();
    }

    @Override
    public PageResult<CommunityVo> pageCommunities(CommunityDto dto) {
        Page<Community> pageParam = new Page<>(dto.getCurrent(), dto.getSize());
        LambdaQueryWrapper<Community> wrapper = new LambdaQueryWrapper<Community>()
                .eq(dto.getStatus() != null, Community::getStatus, dto.getStatus())
                .and(StrUtil.isNotBlank(dto.getKeyword()), w -> w
                        .like(Community::getName, dto.getKeyword().trim())
                        .or().like(Community::getManagerName, dto.getKeyword().trim())
                        .or().like(Community::getManagerPhone, dto.getKeyword().trim()))
                .orderByDesc(Community::getCreatedAt, Community::getId);
        Page<Community> result = page(pageParam, wrapper);
        List<Community> rows = result.getRecords();
        if (rows.isEmpty()) {
            return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), List.of());
        }
        List<Long> ids = rows.stream().map(Community::getId).toList();
        Map<Long, Long> houseCountMap = Db.lambdaQuery(House.class)
                .in(House::getCommunityId, ids)
                .list()
                .stream()
                .collect(Collectors.groupingBy(House::getCommunityId, Collectors.counting()));
        List<CommunityVo> records = rows.stream()
                .map(c -> toVo(c, houseCountMap.getOrDefault(c.getId(), 0L)))
                .toList();
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    public CommunityVo saveOrUpdateCommunity(CommunityDto dto, boolean isCreate) {
        if (!isCreate && dto.getId() == null) {
            throw new BusinessException(MessageConstants.PARAM_ERROR);
        }
        if (StrUtil.isBlank(dto.getName())) {
            throw new BusinessException("小区名称不能为空");
        }
        String name = dto.getName().trim();
        Community sameName = lambdaQuery().eq(Community::getName, name).one();
        if (sameName != null && (isCreate || !Objects.equals(sameName.getId(), dto.getId()))) {
            throw new BusinessException("小区名称已存在：" + name);
        }

        Community entity = isCreate ? new Community() : getById(dto.getId());
        if (entity == null) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        entity.setName(name);
        entity.setAddress(StrUtil.blankToDefault(dto.getAddress(), ""));
        entity.setManagerName(StrUtil.blankToDefault(dto.getManagerName(), ""));
        entity.setManagerPhone(StrUtil.blankToDefault(dto.getManagerPhone(), ""));
        entity.setServiceTime(StrUtil.blankToDefault(dto.getServiceTime(), "08:00-20:00"));
        entity.setStatus(dto.getStatus() != null ? dto.getStatus() : EnableStatusEnum.ENABLED);
        entity.setRemark(StrUtil.blankToDefault(dto.getRemark(), ""));
        saveOrUpdate(entity);
        log.info("{}小区信息, id={}, name={}, manager={}", isCreate ? "新增" : "更新", entity.getId(), entity.getName(), entity.getManagerName());
        return toVo(entity, 0L);
    }

    @Override
    public void deleteCommunity(Long id) {
        Community entity = getById(id);
        if (entity == null) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        long houseCount = Db.lambdaQuery(House.class).eq(House::getCommunityId, id).count();
        if (houseCount > 0) {
            throw new BusinessException("该小区下仍有 " + houseCount + " 户房屋档案，无法删除");
        }
        long userCount = Db.lambdaQuery(User.class).eq(User::getCommunityId, id).count();
        if (userCount > 0) {
            throw new BusinessException("该小区下仍有 " + userCount + " 位注册用户，无法删除");
        }
        removeById(id);
        log.info("删除小区, id={}, name={}", id, entity.getName());
    }

    private CommunityVo toVo(Community entity, long houseCount) {
        CommunityVo vo = BeanUtil.copyProperties(entity, CommunityVo.class);
        vo.setEnabled(EnableStatusEnum.ENABLED.equals(entity.getStatus()));
        vo.setHouseCount(houseCount);
        return vo;
    }
}
