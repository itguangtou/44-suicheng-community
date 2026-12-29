package com.itguangtou.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.itguangtou.constant.MessageConstants;
import com.itguangtou.constant.SecurityConstants;
import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.enums.SysRoleEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.PageResult;
import com.itguangtou.mapper.SysUserMapper;
import com.itguangtou.pojo.dto.SysUserDto;
import com.itguangtou.pojo.entity.SysUser;
import com.itguangtou.pojo.vo.SysUserVo;
import com.itguangtou.service.SysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * PC管理后台员工账号服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements SysUserService {

    private final PasswordEncoder passwordEncoder;

    @Override
    public SysUserVo toSysUserVo(SysUser sysUser) {
        SysUserVo vo = BeanUtil.copyProperties(sysUser, SysUserVo.class);
        vo.setRoleLabel(sysUser.getRoleCode() != null ? sysUser.getRoleCode().getLabel() : "");
        vo.setEnabled(EnableStatusEnum.ENABLED.equals(sysUser.getStatus()));
        return vo;
    }

    @Override
    public PageResult<SysUserVo> pageSysUsers(SysUserDto dto) {
        Long communityId = dto.getCommunityId() != null ? dto.getCommunityId() : SecurityConstants.DEFAULT_COMMUNITY_ID;
        Page<SysUser> pageParam = new Page<>(dto.getCurrent(), dto.getSize());
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getCommunityId, communityId)
                .eq(dto.getRoleCode() != null, SysUser::getRoleCode, dto.getRoleCode())
                .and(StrUtil.isNotBlank(dto.getKeyword()), w -> w
                        .like(SysUser::getUsername, dto.getKeyword().trim())
                        .or().like(SysUser::getRealName, dto.getKeyword().trim()))
                .orderByDesc(SysUser::getCreatedAt, SysUser::getId);
        Page<SysUser> result = page(pageParam, wrapper);
        List<SysUserVo> records = result.getRecords().stream().map(this::toSysUserVo).toList();
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    public SysUserVo createSysUser(SysUserDto dto) {
        if (StrUtil.isBlank(dto.getUsername()) || StrUtil.isBlank(dto.getRealName())) {
            throw new BusinessException("请填写登录账号和员工姓名");
        }
        String username = dto.getUsername().trim();
        boolean exists = lambdaQuery().eq(SysUser::getUsername, username).exists();
        if (exists) {
            throw new BusinessException("登录账号已存在：" + username);
        }
        SysUser sysUser = new SysUser();
        sysUser.setCommunityId(dto.getCommunityId() != null ? dto.getCommunityId() : SecurityConstants.DEFAULT_COMMUNITY_ID);
        sysUser.setUsername(username);
        sysUser.setRealName(dto.getRealName().trim());
        sysUser.setPhone(StrUtil.blankToDefault(dto.getPhone(), ""));
        sysUser.setRoleCode(dto.getRoleCode() != null ? dto.getRoleCode() : SysRoleEnum.SERVICE);
        sysUser.setStatus(EnableStatusEnum.ENABLED);
        String rawPwd = StrUtil.blankToDefault(dto.getPassword(), "123456");
        sysUser.setPassword(passwordEncoder.encode(rawPwd));
        save(sysUser);
        log.info("新增PC员工账号成功, sysUserId={}, username={}, role={}", sysUser.getId(), username, sysUser.getRoleCode());
        return toSysUserVo(sysUser);
    }

    @Override
    public void updateStatus(Long id, EnableStatusEnum status) {
        SysUser sysUser = getById(id);
        if (sysUser == null) {
            throw new BusinessException(MessageConstants.USER_NOT_EXIST);
        }
        if (com.itguangtou.utils.UserContext.get() != null &&
                !com.itguangtou.utils.UserContext.currentCommunityId().equals(sysUser.getCommunityId())) {
            throw new BusinessException(MessageConstants.USER_NOT_EXIST);
        }
        if ("admin".equals(sysUser.getUsername()) && EnableStatusEnum.DISABLED.equals(status)) {
            throw new BusinessException("默认超级管理员账号不允许停用");
        }
        sysUser.setStatus(status);
        updateById(sysUser);
        log.info("变更PC员工账号状态, sysUserId={}, username={}, status={}", id, sysUser.getUsername(), status);
    }

    @Override
    public void updatePassword(Long targetId, SysUserDto dto, boolean verifyOldPassword) {
        if (StrUtil.isBlank(dto.getPassword()) || dto.getPassword().trim().length() < 6) {
            throw new BusinessException("新密码长度不能少于6位");
        }
        SysUser sysUser = getById(targetId);
        if (sysUser == null) {
            throw new BusinessException(MessageConstants.USER_NOT_EXIST);
        }
        if (verifyOldPassword) {
            if (StrUtil.isBlank(dto.getOldPassword()) || !passwordEncoder.matches(dto.getOldPassword(), sysUser.getPassword())) {
                throw new BusinessException("原密码校验不通过");
            }
        }
        sysUser.setPassword(passwordEncoder.encode(dto.getPassword().trim()));
        updateById(sysUser);
    }
}
