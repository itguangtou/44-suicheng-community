package com.itguangtou.interceptor;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.itguangtou.constant.MessageConstants;
import com.itguangtou.constant.SecurityConstants;
import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.enums.SysRoleEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.pojo.entity.SysRole;
import com.itguangtou.pojo.entity.SysUser;
import com.itguangtou.pojo.entity.User;
import com.itguangtou.utils.JwtUtils;
import com.itguangtou.utils.UserContext;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Collections;
import java.util.List;

/**
 * JWT 鉴权与岗位权限校验拦截器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtils jwtUtils;
    private final com.itguangtou.service.StaffWechatService bindings;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (HttpMethod.OPTIONS.matches(request.getMethod()) || !(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        if (handlerMethod.getBeanType() == com.itguangtou.controller.DemoController.class) return true;
        var identity = request.getAttribute(com.itguangtou.demo.DemoContext.Identity.class.getName());
        if (identity instanceof com.itguangtou.demo.DemoContext.Identity demo) {
            var user = loadLoginUser(demo.id(), demo.type());
            checkAnnotations(handlerMethod, user);
            UserContext.set(user);
            return true;
        }
        String header = request.getHeader(SecurityConstants.TOKEN_HEADER);
        if (StrUtil.isBlank(header) || !header.startsWith(SecurityConstants.TOKEN_PREFIX)) {
            throw new BusinessException(ResultCodeEnum.UNAUTHORIZED);
        }

        String token = header.substring(SecurityConstants.TOKEN_PREFIX.length()).trim();
        Claims claims;
        try {
            claims = jwtUtils.parseToken(token);
        } catch (Exception e) {
            log.warn("JWT 解析失败: {}", e.getMessage());
            throw new BusinessException(ResultCodeEnum.UNAUTHORIZED);
        }

        Long userId = claims.get(SecurityConstants.CLAIM_USER_ID, Number.class) != null
                ? claims.get(SecurityConstants.CLAIM_USER_ID, Number.class).longValue()
                : null;
        String userType = claims.get(SecurityConstants.CLAIM_USER_TYPE, String.class);
        if (userId == null || StrUtil.isBlank(userType)) {
            throw new BusinessException(ResultCodeEnum.UNAUTHORIZED);
        }

        UserContext.LoginUser loginUser = loadLoginUser(userId, userType);
        checkAnnotations(handlerMethod, loginUser);
        UserContext.set(loginUser);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }

    private UserContext.LoginUser loadLoginUser(Long userId, String userType) {
        if (SecurityConstants.USER_TYPE_MP.equals(userType)) {
            User user = Db.getById(userId, User.class);
            if (user == null) {
                throw new BusinessException(ResultCodeEnum.UNAUTHORIZED);
            }
            if (EnableStatusEnum.DISABLED.equals(user.getStatus())) {
                throw new BusinessException(ResultCodeEnum.UNAUTHORIZED.getCode(), MessageConstants.USER_DISABLED);
            }
            String displayName = StrUtil.blankToDefault(user.getRealName(), user.getNickname());
            SysUser employee = bindings.employee(user);
            if (employee != null) return staffSession(employee, userId, userType);
            return new UserContext.LoginUser(userId, user.getCommunityId(), userType,
                    user.getRole() == null ? "" : user.getRole().getValue(), displayName, Collections.emptyList());
        }

        if (SecurityConstants.USER_TYPE_PC.equals(userType)) {
            SysUser employee = Db.getById(userId, SysUser.class);
            if (employee == null || employee.getStatus() != EnableStatusEnum.ENABLED)
                throw new BusinessException(ResultCodeEnum.UNAUTHORIZED);
            return staffSession(employee, userId, userType);
        }
        throw new BusinessException(ResultCodeEnum.UNAUTHORIZED);
    }

    private UserContext.LoginUser staffSession(SysUser sysUser, Long principalId, String type) {
            SysRole sysRole = Db.lambdaQuery(SysRole.class)
                    .eq(SysRole::getCommunityId, sysUser.getCommunityId())
                    .eq(SysRole::getRoleCode, sysUser.getRoleCode())
                    .one();
            List<String> permKeys = sysRole != null && StrUtil.isNotBlank(sysRole.getPermKeys())
                    ? StrUtil.splitTrim(sysRole.getPermKeys(), ',')
                    : Collections.emptyList();
            String roleVal = sysUser.getRoleCode() != null ? sysUser.getRoleCode().getValue() : "";
            return new UserContext.LoginUser(
                    principalId,
                    sysUser.getCommunityId(),
                    type,
                    roleVal,
                    sysUser.getRealName(),
                    permKeys
            );
    }

    private void checkAnnotations(HandlerMethod handlerMethod, UserContext.LoginUser loginUser) {
        RequireLogin requireLogin = handlerMethod.getMethodAnnotation(RequireLogin.class);
        if (requireLogin == null) {
            requireLogin = handlerMethod.getBeanType().getAnnotation(RequireLogin.class);
        }
        if (requireLogin != null && StrUtil.isNotBlank(requireLogin.userType())
                && !requireLogin.userType().equals(loginUser.getUserType())) {
            throw new BusinessException(ResultCodeEnum.FORBIDDEN.getCode(), MessageConstants.NO_PERMISSION);
        }

        RequireSysPerm requireSysPerm = handlerMethod.getMethodAnnotation(RequireSysPerm.class);
        if (requireSysPerm == null) {
            requireSysPerm = handlerMethod.getBeanType().getAnnotation(RequireSysPerm.class);
        }
        if (requireSysPerm != null) {
            if (!SecurityConstants.USER_TYPE_PC.equals(loginUser.getUserType())) {
                throw new BusinessException(ResultCodeEnum.FORBIDDEN.getCode(), MessageConstants.NO_PERMISSION);
            }
            boolean isManager = SysRoleEnum.MANAGER.getValue().equals(loginUser.getRole());
            if (!isManager && !loginUser.getPermKeys().contains(requireSysPerm.value())) {
                throw new BusinessException(ResultCodeEnum.FORBIDDEN.getCode(), MessageConstants.NO_PERMISSION);
            }
        }
    }
}
