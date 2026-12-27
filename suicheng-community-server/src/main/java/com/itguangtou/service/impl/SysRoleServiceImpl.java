package com.itguangtou.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.itguangtou.constant.MessageConstants;
import com.itguangtou.constant.SecurityConstants;
import com.itguangtou.enums.SysRoleEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.mapper.SysRoleMapper;
import com.itguangtou.pojo.dto.SysRoleDto;
import com.itguangtou.pojo.entity.SysRole;
import com.itguangtou.pojo.vo.SysRoleVo;
import com.itguangtou.service.SysRoleService;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PC端岗位角色权限矩阵服务实现类
 */
@Service
public class SysRoleServiceImpl extends ServiceImpl<SysRoleMapper, SysRole> implements SysRoleService {

    private static final List<String> ALL_PERM_KEYS = List.of("bill", "dun", "repair", "verify", "mall", "settle", "elder", "notice", "sys");

    @Override
    public List<SysRoleVo> listRoles(Long communityId) {
        Long cid = communityId != null ? communityId : SecurityConstants.DEFAULT_COMMUNITY_ID;
        List<SysRole> roles = lambdaQuery()
                .eq(SysRole::getCommunityId, cid)
                .orderByAsc(SysRole::getRoleCode)
                .list();
        return roles.stream().map(this::toSysRoleVo).toList();
    }

    @Override
    public SysRoleVo updateRolePerm(SysRoleDto dto) {
        if (dto.getRoleCode() == null) {
            throw new BusinessException(MessageConstants.PARAM_ERROR);
        }
        if (SysRoleEnum.MANAGER.equals(dto.getRoleCode()) && StrUtil.isNotBlank(dto.getPermKeys())) {
            throw new BusinessException("物业经理保留全部系统权限，不允许降权操作");
        }
        Long cid = dto.getCommunityId() != null ? dto.getCommunityId() : SecurityConstants.DEFAULT_COMMUNITY_ID;
        SysRole role = lambdaQuery()
                .eq(SysRole::getCommunityId, cid)
                .eq(SysRole::getRoleCode, dto.getRoleCode())
                .one();
        if (role == null) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        if (dto.getPermKeys() != null) {
            role.setPermKeys(dto.getPermKeys().trim());
        }
        if (StrUtil.isNotBlank(dto.getMarketingRule())) {
            role.setMarketingRule(dto.getMarketingRule().trim());
        }
        updateById(role);
        return toSysRoleVo(role);
    }

    private SysRoleVo toSysRoleVo(SysRole role) {
        SysRoleVo vo = BeanUtil.copyProperties(role, SysRoleVo.class);
        List<String> permList = StrUtil.isNotBlank(role.getPermKeys())
                ? StrUtil.splitTrim(role.getPermKeys(), ',')
                : List.of();
        vo.setPermList(permList);
        Map<String, Boolean> perms = new LinkedHashMap<>(ALL_PERM_KEYS.size());
        for (String key : ALL_PERM_KEYS) {
            perms.put(key, permList.contains(key));
        }
        vo.setPerms(perms);
        return vo;
    }
}
