package com.itguangtou;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.itguangtou.config.StringToEnumConverterFactory;
import com.itguangtou.constant.SecurityConstants;
import com.itguangtou.enums.AuthStatusEnum;
import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.enums.HouseRelationEnum;
import com.itguangtou.enums.MpRoleEnum;
import com.itguangtou.enums.SysRoleEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.mapper.SysRoleMapper;
import com.itguangtou.mapper.SysUserMapper;
import com.itguangtou.mapper.UserMapper;
import com.itguangtou.pojo.dto.SysRoleDto;
import com.itguangtou.pojo.dto.UserDto;
import com.itguangtou.pojo.entity.SysUser;
import com.itguangtou.pojo.entity.User;
import com.itguangtou.pojo.vo.UserVo;
import com.itguangtou.service.impl.SysRoleServiceImpl;
import com.itguangtou.service.impl.SysUserServiceImpl;
import com.itguangtou.service.impl.UserServiceImpl;
import com.itguangtou.utils.JwtUtils;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;

/**
 * 人员与系统权限核心逻辑单元测试（不依赖本地MySQL实例）
 */
class PeopleSystemUnitTests {

    @Test
    void jwtAndSeedPasswordWorkCorrectly() {
        JwtUtils jwtUtils = new JwtUtils();
        ReflectionTestUtils.setField(jwtUtils, "secret", "suicheng-community-default-jwt-secret-key-2026-must-be-32bytes");

        String token = jwtUtils.generateToken("MP:1001", Map.of(
                SecurityConstants.CLAIM_USER_ID, 1001L,
                SecurityConstants.CLAIM_USER_TYPE, SecurityConstants.USER_TYPE_MP,
                SecurityConstants.CLAIM_COMMUNITY_ID, 1L,
                SecurityConstants.CLAIM_ROLE, MpRoleEnum.OWNER.getValue()
        ));
        Claims claims = jwtUtils.parseToken(token);
        assertEquals(1001L, claims.get(SecurityConstants.CLAIM_USER_ID, Number.class).longValue());
        assertEquals("MP", claims.get(SecurityConstants.CLAIM_USER_TYPE, String.class));
        assertEquals("owner", claims.get(SecurityConstants.CLAIM_ROLE, String.class));

        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        assertTrue(encoder.matches("123456", "$2a$10$6toefcZt1/8HSb2gCwZ9ieuu86Sn8pTvgEk2nyCRF1bHHOZ0/rPJe"));
    }

    @Test
    void enumJsonMappingWorksBothWays() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        assertEquals("\"owner\"", mapper.writeValueAsString(MpRoleEnum.OWNER));
        assertEquals(MpRoleEnum.PROPERTY, mapper.readValue("\"property\"", MpRoleEnum.class));
        assertEquals("\"manager\"", mapper.writeValueAsString(SysRoleEnum.MANAGER));
        assertEquals(SysRoleEnum.FINANCE, mapper.readValue("\"finance\"", SysRoleEnum.class));
    }

    @Test
    void userCompleteProfileRequiresAgreedTermsAndMasksIdCard() {
        UserMapper userMapper = Mockito.mock(UserMapper.class);
        UserServiceImpl service = Mockito.spy(new UserServiceImpl());
        ReflectionTestUtils.setField(service, "baseMapper", userMapper);

        User mockUser = new User();
        mockUser.setId(1L);
        mockUser.setCommunityId(1L);
        mockUser.setCommunityName("荷香东苑");
        mockUser.setNickname("绥城用户001");
        mockUser.setRole(MpRoleEnum.GUEST);
        mockUser.setVerified(false);
        mockUser.setAgreedTerms(false);
        mockUser.setStatus(EnableStatusEnum.ENABLED);
        doReturn(mockUser).when(service).getById(1L);
        doReturn(true).when(service).updateById(any(User.class));

        UserDto missingTerms = new UserDto();
        missingTerms.setAgreedTerms(false);
        missingTerms.setRealName("张先生");
        missingTerms.setIdCard("350429199001011234");
        missingTerms.setPhone("13800005501");
        missingTerms.setAddress("荷香东苑 3栋2单元501室");
        assertThrows(BusinessException.class, () -> service.completeProfile(1L, missingTerms));

        missingTerms.setAgreedTerms(true);
        UserVo vo = service.completeProfile(1L, missingTerms);
        assertTrue(Boolean.TRUE.equals(vo.getProfileCompleted()));
        assertTrue(Boolean.TRUE.equals(vo.getAgreedTerms()));
        assertEquals("3504**********1234", vo.getIdCardMasked());
        assertEquals(MpRoleEnum.GUEST, vo.getRole());
    }

    @Test
    void lightweightUpdateProfileAllowsAvatarAndNicknameWithoutIdCard() {
        UserMapper userMapper = Mockito.mock(UserMapper.class);
        UserServiceImpl service = Mockito.spy(new UserServiceImpl());
        ReflectionTestUtils.setField(service, "baseMapper", userMapper);

        User mockUser = new User();
        mockUser.setId(2L);
        mockUser.setCommunityId(1L);
        mockUser.setCommunityName("荷香东苑");
        mockUser.setNickname("绥城用户002");
        mockUser.setRole(MpRoleEnum.GUEST);
        mockUser.setVerified(false);
        mockUser.setAgreedTerms(false);
        mockUser.setStatus(EnableStatusEnum.ENABLED);
        doReturn(mockUser).when(service).getById(2L);
        doReturn(true).when(service).updateById(any(User.class));

        UserDto noTerms = new UserDto();
        noTerms.setAgreedTerms(false);
        noTerms.setNickname("邻里小王");
        assertThrows(BusinessException.class, () -> service.updateProfile(2L, noTerms));

        UserDto authDto = new UserDto();
        authDto.setAgreedTerms(true);
        authDto.setNickname("邻里小王");
        authDto.setAvatarUrl("/api/uploads/20261217/avatar.png");
        UserVo vo = service.updateProfile(2L, authDto);
        assertTrue(Boolean.TRUE.equals(vo.getProfileCompleted()));
        assertTrue(Boolean.TRUE.equals(vo.getAgreedTerms()));
        assertEquals("邻里小王", vo.getNickname());
        assertEquals("/api/uploads/20261217/avatar.png", vo.getAvatarUrl());
    }

    @Test
    void adminCannotBeDisabledAndManagerCannotBeDowngraded() {
        SysUserMapper sysUserMapper = Mockito.mock(SysUserMapper.class);
        SysUserServiceImpl sysUserService = Mockito.spy(new SysUserServiceImpl(new BCryptPasswordEncoder()));
        ReflectionTestUtils.setField(sysUserService, "baseMapper", sysUserMapper);

        SysUser admin = new SysUser();
        admin.setId(1001L);
        admin.setUsername("admin");
        admin.setStatus(EnableStatusEnum.ENABLED);
        doReturn(admin).when(sysUserService).getById(1001L);

        assertThrows(BusinessException.class, () -> sysUserService.updateStatus(1001L, EnableStatusEnum.DISABLED));

        SysRoleMapper roleMapper = Mockito.mock(SysRoleMapper.class);
        SysRoleServiceImpl roleService = Mockito.spy(new SysRoleServiceImpl());
        ReflectionTestUtils.setField(roleService, "baseMapper", roleMapper);

        SysRoleDto dto = new SysRoleDto();
        dto.setRoleCode(SysRoleEnum.MANAGER);
        dto.setPermKeys("bill");
        assertThrows(BusinessException.class, () -> roleService.updateRolePerm(dto));
        assertNotNull(dto.getRoleCode());
        assertFalse("manager".isEmpty());
    }

    @Test
    void queryParamEnumConverterMatchesJsonValueAndEnumName() {
        StringToEnumConverterFactory factory = new StringToEnumConverterFactory();
        assertEquals(AuthStatusEnum.PENDING, factory.getConverter(AuthStatusEnum.class).convert("pending"));
        assertEquals(AuthStatusEnum.APPROVED, factory.getConverter(AuthStatusEnum.class).convert("APPROVED"));
        assertEquals(HouseRelationEnum.TENANT, factory.getConverter(HouseRelationEnum.class).convert("租户"));
        assertEquals(SysRoleEnum.MANAGER, factory.getConverter(SysRoleEnum.class).convert("manager"));
        assertEquals(EnableStatusEnum.ENABLED, factory.getConverter(EnableStatusEnum.class).convert("enabled"));
        assertEquals(MpRoleEnum.OWNER, factory.getConverter(MpRoleEnum.class).convert("owner"));
    }
}
