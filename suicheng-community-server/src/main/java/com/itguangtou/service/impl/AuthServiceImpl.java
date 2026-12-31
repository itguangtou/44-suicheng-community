package com.itguangtou.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.itguangtou.constant.MessageConstants;
import com.itguangtou.constant.SecurityConstants;
import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.enums.MpRoleEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.pojo.dto.AuthDto;
import com.itguangtou.pojo.entity.SysRole;
import com.itguangtou.pojo.entity.SysUser;
import com.itguangtou.pojo.entity.User;
import com.itguangtou.pojo.vo.AuthVo;
import com.itguangtou.pojo.vo.SysUserVo;
import com.itguangtou.pojo.vo.UserVo;
import com.itguangtou.service.AuthService;
import com.itguangtou.service.SysUserService;
import com.itguangtou.service.UserService;
import com.itguangtou.utils.JwtUtils;
import com.itguangtou.utils.UserContext;
import com.itguangtou.utils.WechatMiniAppUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 统一认证服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final WechatMiniAppUtils wechatMiniAppUtils;
    private final JwtUtils jwtUtils;
    private final PasswordEncoder passwordEncoder;
    private final UserService userService;
    private final SysUserService sysUserService;

    @Override
    public AuthVo wxLogin(AuthDto dto) {
        String openid = wechatMiniAppUtils.code2Openid(dto.getCode());
        User user = userService.lambdaQuery().eq(User::getOpenid, openid).one();
        if (Boolean.TRUE.equals(dto.getExistingOnly()) && (user == null
                || !Boolean.TRUE.equals(user.getAgreedTerms()) || StrUtil.isBlank(user.getNickname()))) {
            AuthVo pending = new AuthVo();
            pending.setNeedCompleteProfile(true);
            return pending;
        }
        if (user == null) {
            user = new User();
            user.setCommunityId(dto.getCommunityId() != null ? dto.getCommunityId() : SecurityConstants.DEFAULT_COMMUNITY_ID);
            user.setCommunityName(SecurityConstants.DEFAULT_COMMUNITY_NAME);
            user.setOpenid(openid);
            String suffix = openid.length() > 4 ? openid.substring(openid.length() - 4) : openid;
            user.setNickname("绥城用户" + suffix);
            user.setAvatarUrl("");
            user.setRealName("");
            user.setIdCard("");
            user.setPhone("");
            user.setAddress("");
            user.setAgreedTerms(false);
            user.setRole(MpRoleEnum.GUEST);
            user.setVerified(false);
            user.setPoints(0);
            user.setStatus(EnableStatusEnum.ENABLED);
            userService.save(user);
            log.info("新微信小程序用户自动建档成功, userId={}, openid={}", user.getId(), openid);
        } else if (EnableStatusEnum.DISABLED.equals(user.getStatus())) {
            throw new BusinessException(MessageConstants.USER_DISABLED);
        }

        UserVo userVo = userService.toUserVo(user);
        String token = buildToken(SecurityConstants.USER_TYPE_MP, user.getId(), user.getCommunityId(),
                user.getRole() != null ? user.getRole().getValue() : MpRoleEnum.GUEST.getValue());

        AuthVo vo = new AuthVo();
        vo.setToken(token);
        vo.setUserType(SecurityConstants.USER_TYPE_MP);
        vo.setMpUser(userVo);
        vo.setNeedCompleteProfile(!Boolean.TRUE.equals(userVo.getProfileCompleted()));
        return vo;
    }

    @Override
    public UserVo bindWxPhone(Long userId, AuthDto dto) {
        String phone = wechatMiniAppUtils.getPhoneNumber(dto.getPhoneCode());
        User user = userService.getById(userId);
        if (user == null) {
            throw new BusinessException(MessageConstants.USER_NOT_EXIST);
        }
        user.setPhone(phone);
        userService.updateById(user);
        return userService.toUserVo(user);
    }

    @Override
    public String resolveWxPhone(AuthDto dto) {
        return wechatMiniAppUtils.getPhoneNumber(dto.getPhoneCode());
    }

    @Override
    public AuthVo adminLogin(AuthDto dto) {
        if (StrUtil.isBlank(dto.getUsername()) || StrUtil.isBlank(dto.getPassword())) {
            throw new BusinessException("请输入管理员账号与密码");
        }
        SysUser sysUser = sysUserService.lambdaQuery()
                .eq(SysUser::getUsername, dto.getUsername().trim())
                .one();
        if (sysUser == null || !passwordEncoder.matches(dto.getPassword(), sysUser.getPassword())) {
            throw new BusinessException(MessageConstants.PASSWORD_ERROR);
        }
        if (EnableStatusEnum.DISABLED.equals(sysUser.getStatus())) {
            throw new BusinessException(MessageConstants.USER_DISABLED);
        }

        sysUser.setLastLoginAt(LocalDateTime.now());
        sysUserService.updateById(sysUser);

        List<String> permKeys = loadPcPermKeys(sysUser);
        SysUserVo sysUserVo = sysUserService.toSysUserVo(sysUser);
        String roleVal = sysUser.getRoleCode() != null ? sysUser.getRoleCode().getValue() : "";
        String token = buildToken(SecurityConstants.USER_TYPE_PC, sysUser.getId(), sysUser.getCommunityId(), roleVal);
        log.info("PC后台登录成功, sysUserId={}, username={}, role={}", sysUser.getId(), sysUser.getUsername(), roleVal);

        AuthVo vo = new AuthVo();
        vo.setToken(token);
        vo.setUserType(SecurityConstants.USER_TYPE_PC);
        vo.setSysUser(sysUserVo);
        vo.setPermKeys(permKeys);
        return vo;
    }

    @Override
    public AuthVo getCurrentAuthInfo() {
        UserContext.LoginUser current = UserContext.require();
        AuthVo vo = new AuthVo();
        vo.setUserType(current.getUserType());
        if (SecurityConstants.USER_TYPE_MP.equals(current.getUserType())) {
            User user = userService.getById(current.getUserId());
            if (user == null) {
                throw new BusinessException(MessageConstants.USER_NOT_EXIST);
            }
            UserVo userVo = userService.toUserVo(user);
            if (current.staffRole() != null) {
                userVo.setStaffRole(current.getRole());
                userVo.setStaffLabel(current.staffRole().getLabel());
                userVo.setStaffPermissions(current.getPermKeys());
            }
            var repairWorker = Db.lambdaQuery(com.itguangtou.pojo.entity.RepairWorker.class)
                    .eq(com.itguangtou.pojo.entity.RepairWorker::getCommunityId, user.getCommunityId())
                    .eq(com.itguangtou.pojo.entity.RepairWorker::getUserId, user.getId())
                    .eq(com.itguangtou.pojo.entity.RepairWorker::getEnabled, true)
                    .last("LIMIT 1").one();
            if (repairWorker != null) {
                userVo.setRepairWorker(new UserVo.WorkerIdentity(
                        String.valueOf(repairWorker.getId()), repairWorker.getName(), repairWorker.getSkill()));
            }
            var careStaff = Db.lambdaQuery(com.itguangtou.pojo.entity.CareStaff.class)
                    .eq(com.itguangtou.pojo.entity.CareStaff::getCommunityId, user.getCommunityId())
                    .eq(com.itguangtou.pojo.entity.CareStaff::getUserId, user.getId())
                    .eq(com.itguangtou.pojo.entity.CareStaff::getEnabled, true)
                    .last("LIMIT 1").one();
            if (careStaff != null) {
                String scope = StrUtil.blankToDefault(careStaff.getServiceScope(), "BOTH");
                var agency = careStaff.getShopId()==null ? null : Db.lambdaQuery(com.itguangtou.pojo.entity.ShopApplication.class)
                        .eq(com.itguangtou.pojo.entity.ShopApplication::getCommunityId,user.getCommunityId())
                        .eq(com.itguangtou.pojo.entity.ShopApplication::getId,careStaff.getShopId()).one();
                userVo.setCareStaff(new UserVo.CareIdentity(
                        String.valueOf(careStaff.getId()), careStaff.getName(), scope, careStaff.getSkills(),agency==null?null:agency.getShop()));
            }
            vo.setMpUser(userVo);
            vo.setNeedCompleteProfile(!Boolean.TRUE.equals(userVo.getProfileCompleted()));
        } else {
            SysUser sysUser = sysUserService.getById(current.getUserId());
            if (sysUser == null) {
                throw new BusinessException(MessageConstants.USER_NOT_EXIST);
            }
            vo.setSysUser(sysUserService.toSysUserVo(sysUser));
            vo.setPermKeys(loadPcPermKeys(sysUser));
        }
        return vo;
    }

    private String buildToken(String userType, Long userId, Long communityId, String role) {
        Map<String, Object> claims = new HashMap<>(4);
        claims.put(SecurityConstants.CLAIM_USER_TYPE, userType);
        claims.put(SecurityConstants.CLAIM_USER_ID, userId);
        claims.put(SecurityConstants.CLAIM_COMMUNITY_ID, communityId);
        claims.put(SecurityConstants.CLAIM_ROLE, role);
        return jwtUtils.generateToken(userType + ":" + userId, claims);
    }

    private List<String> loadPcPermKeys(SysUser sysUser) {
        SysRole sysRole = Db.lambdaQuery(SysRole.class)
                .eq(SysRole::getCommunityId, sysUser.getCommunityId())
                .eq(SysRole::getRoleCode, sysUser.getRoleCode())
                .one();
        if (sysRole == null || StrUtil.isBlank(sysRole.getPermKeys())) {
            return List.of();
        }
        return StrUtil.splitTrim(sysRole.getPermKeys(), ',');
    }
}
