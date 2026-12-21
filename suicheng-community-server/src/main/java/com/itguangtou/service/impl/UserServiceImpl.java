package com.itguangtou.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.DesensitizedUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.itguangtou.constant.MessageConstants;
import com.itguangtou.constant.SecurityConstants;
import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.enums.MpRoleEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.PageResult;
import com.itguangtou.mapper.UserMapper;
import com.itguangtou.pojo.dto.UserDto;
import com.itguangtou.pojo.entity.User;
import com.itguangtou.pojo.vo.UserVo;
import com.itguangtou.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 小程序统一用户服务实现类
 */
@Slf4j
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");

    @Override
    public UserVo toUserVo(User user) {
        UserVo vo = BeanUtil.copyProperties(user, UserVo.class);
        if (StrUtil.isNotBlank(user.getIdCard())) {
            vo.setIdCardMasked(DesensitizedUtil.idCardNum(user.getIdCard(), 4, 4));
        }
        vo.setRoleLabel(user.getRole() != null ? user.getRole().getLabel() : MpRoleEnum.GUEST.getLabel());
        boolean completed = Boolean.TRUE.equals(user.getAgreedTerms())
                && StrUtil.isNotBlank(user.getNickname());
        vo.setProfileCompleted(completed);
        return vo;
    }

    @Override
    public UserVo completeProfile(Long userId, UserDto dto) {
        User user = getById(userId);
        if (user == null) {
            throw new BusinessException(MessageConstants.USER_NOT_EXIST);
        }
        if (!Boolean.TRUE.equals(dto.getAgreedTerms())) {
            throw new BusinessException("请先阅读并勾选同意用户服务协议与隐私条款");
        }
        if (StrUtil.isBlank(dto.getRealName()) || StrUtil.isBlank(dto.getIdCard())
                || StrUtil.isBlank(dto.getPhone()) || StrUtil.isBlank(dto.getAddress())) {
            throw new BusinessException("实名姓名、身份证号、联系电话和默认地址均为必填项");
        }
        String phone = dto.getPhone().trim();
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw new BusinessException("请输入有效的11位手机号码");
        }
        String idCard = dto.getIdCard().trim();
        if (idCard.length() != 15 && idCard.length() != 18) {
            throw new BusinessException("请输入15位或18位身份证号码");
        }

        user.setAgreedTerms(true);
        user.setAgreedTermsAt(LocalDateTime.now());
        user.setRealName(dto.getRealName().trim());
        user.setIdCard(idCard.toUpperCase());
        user.setPhone(phone);
        user.setAddress(dto.getAddress().trim());
        if (StrUtil.isNotBlank(dto.getNickname())) {
            user.setNickname(dto.getNickname().trim());
        }
        if (StrUtil.isNotBlank(dto.getAvatarUrl())) {
            user.setAvatarUrl(dto.getAvatarUrl().trim());
        }
        updateById(user);
        return toUserVo(user);
    }

    @Override
    public UserVo updateProfile(Long userId, UserDto dto) {
        User user = getById(userId);
        if (user == null) {
            throw new BusinessException(MessageConstants.USER_NOT_EXIST);
        }
        if (Boolean.FALSE.equals(dto.getAgreedTerms()) && !Boolean.TRUE.equals(user.getAgreedTerms())) {
            throw new BusinessException("请先阅读并勾选同意用户服务协议与隐私条款");
        }
        if (Boolean.TRUE.equals(dto.getAgreedTerms())) {
            user.setAgreedTerms(true);
            if (user.getAgreedTermsAt() == null) {
                user.setAgreedTermsAt(LocalDateTime.now());
            }
        }
        if (StrUtil.isNotBlank(dto.getNickname())) {
            user.setNickname(dto.getNickname().trim());
        }
        if (StrUtil.isNotBlank(dto.getAvatarUrl())) {
            user.setAvatarUrl(dto.getAvatarUrl().trim());
        }
        if (StrUtil.isNotBlank(dto.getPhone())) {
            String phone = dto.getPhone().trim();
            if (!PHONE_PATTERN.matcher(phone).matches()) {
                throw new BusinessException("请输入有效的11位手机号码");
            }
            user.setPhone(phone);
        }
        if (StrUtil.isNotBlank(dto.getAddress())) {
            user.setAddress(dto.getAddress().trim());
        }
        if (StrUtil.isNotBlank(dto.getRealName())) {
            user.setRealName(dto.getRealName().trim());
        }
        if (StrUtil.isNotBlank(dto.getIdCard())) {
            String idCard = dto.getIdCard().trim();
            if (idCard.length() != 15 && idCard.length() != 18) {
                throw new BusinessException("请输入15位或18位身份证号码");
            }
            user.setIdCard(idCard.toUpperCase());
        }
        if (dto.getCommunityId() != null) {
            user.setCommunityId(dto.getCommunityId());
            user.setCommunityName(StrUtil.blankToDefault(dto.getCommunityName(), SecurityConstants.DEFAULT_COMMUNITY_NAME));
        }
        updateById(user);
        return toUserVo(user);
    }

    @Override
    public PageResult<UserVo> pageUsers(UserDto dto) {
        Long communityId = dto.getCommunityId() != null ? dto.getCommunityId() : SecurityConstants.DEFAULT_COMMUNITY_ID;
        Page<User> pageParam = new Page<>(dto.getCurrent(), dto.getSize());
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>()
                .eq(User::getCommunityId, communityId)
                .eq(dto.getRole() != null, User::getRole, dto.getRole())
                .eq(dto.getStatus() != null, User::getStatus, dto.getStatus())
                .and(StrUtil.isNotBlank(dto.getKeyword()), w -> w
                        .like(User::getRealName, dto.getKeyword().trim())
                        .or().like(User::getNickname, dto.getKeyword().trim())
                        .or().like(User::getPhone, dto.getKeyword().trim()))
                .orderByDesc(User::getCreatedAt);
        Page<User> result = page(pageParam, wrapper);
        List<UserVo> records = result.getRecords().stream().map(this::toUserVo).toList();
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    public void updateRole(Long userId, MpRoleEnum role) {
        if (role == null) {
            throw new BusinessException(MessageConstants.PARAM_ERROR);
        }
        User user = getById(userId);
        if (user == null) {
            throw new BusinessException(MessageConstants.USER_NOT_EXIST);
        }
        user.setRole(role);
        user.setVerified(!MpRoleEnum.GUEST.equals(role));
        updateById(user);
        log.info("小程序用户角色已更新, userId={}, role={}, verified={}", userId, role, user.getVerified());
    }

    @Override
    public void updateStatus(Long userId, EnableStatusEnum status) {
        if (status == null) {
            throw new BusinessException(MessageConstants.PARAM_ERROR);
        }
        User user = getById(userId);
        if (user == null) {
            throw new BusinessException(MessageConstants.USER_NOT_EXIST);
        }
        user.setStatus(status);
        updateById(user);
        log.info("小程序用户账号状态已变更, userId={}, status={}", userId, status);
    }
}
