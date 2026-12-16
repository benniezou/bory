package com.bory.web.controller.system.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Collections;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.framework.web.service.TokenService;
import com.bory.system.service.ISysUserService;

/**
 * P4-027 P1 修复：个人信息部分更新不触发 bean @Valid，
 * email/phoneNumber 的格式与长度、cnName 长度须在控制器兜底校验。
 */
class SysProfileControllerProfileValidationTest
{
    private ISysUserService userService;

    private TokenService tokenService;

    private SysProfileController controller;

    private LoginUser loginUser;

    @BeforeEach
    void setUp()
    {
        userService = mock(ISysUserService.class);
        tokenService = mock(TokenService.class);
        controller = new SysProfileController();
        ReflectionTestUtils.setField(controller, "userService", userService);
        ReflectionTestUtils.setField(controller, "tokenService", tokenService);

        SysUser cached = new SysUser();
        cached.setUserId(5L);
        cached.setUserName("tester");
        loginUser = new LoginUser(5L, 100L, cached, Collections.emptySet());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));

        when(userService.checkPhoneUnique(any(SysUser.class))).thenReturn(true);
        when(userService.checkEmailUnique(any(SysUser.class))).thenReturn(true);
        when(userService.updateUserProfile(any(SysUser.class))).thenReturn(1);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void invalidEmailRejectedBeforeAnyWrite()
    {
        SysUser form = new SysUser();
        form.setEmail("not-an-email");

        AjaxResult result = controller.updateProfile(form);

        assertEquals(500, result.get(AjaxResult.CODE_TAG));
        assertTrue(result.get(AjaxResult.MSG_TAG).toString().contains("邮箱格式不正确"));
        verify(userService, never()).updateUserProfile(any(SysUser.class));
        verifyNoInteractions(tokenService);
    }

    @Test
    void overlongEmailRejected()
    {
        SysUser form = new SysUser();
        form.setEmail("a".repeat(42) + "@example.com");

        AjaxResult result = controller.updateProfile(form);

        assertEquals(500, result.get(AjaxResult.CODE_TAG));
        assertTrue(result.get(AjaxResult.MSG_TAG).toString().contains("邮箱长度不能超过50个字符"));
        verify(userService, never()).updateUserProfile(any(SysUser.class));
    }

    @Test
    void nonNumericPhoneRejected()
    {
        SysUser form = new SysUser();
        form.setPhoneNumber("138abc");

        AjaxResult result = controller.updateProfile(form);

        assertEquals(500, result.get(AjaxResult.CODE_TAG));
        assertTrue(result.get(AjaxResult.MSG_TAG).toString().contains("手机号码只能包含数字"));
        verify(userService, never()).updateUserProfile(any(SysUser.class));
    }

    @Test
    void overlongPhoneRejected()
    {
        SysUser form = new SysUser();
        form.setPhoneNumber("138000000001");

        AjaxResult result = controller.updateProfile(form);

        assertEquals(500, result.get(AjaxResult.CODE_TAG));
        assertTrue(result.get(AjaxResult.MSG_TAG).toString().contains("手机号码长度不能超过11个字符"));
        verify(userService, never()).updateUserProfile(any(SysUser.class));
    }

    @Test
    void overlongCnNameRejected()
    {
        SysUser form = new SysUser();
        form.setCnName("名".repeat(31));

        AjaxResult result = controller.updateProfile(form);

        assertEquals(500, result.get(AjaxResult.CODE_TAG));
        assertTrue(result.get(AjaxResult.MSG_TAG).toString().contains("中文名称长度不能超过30个字符"));
        verify(userService, never()).updateUserProfile(any(SysUser.class));
    }

    @Test
    void partialUpdateWithNullFieldsStillPasses()
    {
        SysUser form = new SysUser();
        form.setPhoneNumber("13800000000");

        AjaxResult result = controller.updateProfile(form);

        assertEquals(200, result.get(AjaxResult.CODE_TAG));
        verify(userService).updateUserProfile(any(SysUser.class));
        verify(tokenService).setLoginUser(loginUser);
    }

    @Test
    void validProfilePasses()
    {
        SysUser form = new SysUser();
        form.setCnName("张三");
        form.setEmail("zhangsan@example.com");
        form.setPhoneNumber("13800000000");
        form.setSex("0");

        AjaxResult result = controller.updateProfile(form);

        assertEquals(200, result.get(AjaxResult.CODE_TAG));
        verify(userService).updateUserProfile(any(SysUser.class));
        verify(tokenService).setLoginUser(loginUser);
    }
}
