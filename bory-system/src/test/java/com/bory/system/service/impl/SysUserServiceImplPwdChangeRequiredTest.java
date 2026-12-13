package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.validation.Validator;

import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.utils.PasswordPolicy;
import com.bory.common.utils.SecurityUtils;
import com.bory.system.mapper.SysUserMapper;
import com.bory.system.service.ISysConfigService;
import com.bory.system.service.ISysDeptService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/**
 * P4-046：导入用户使用一次性随机初始密码并置首次改密标记；管理员重置置 1，自助改密清零。
 */
class SysUserServiceImplPwdChangeRequiredTest
{
    private static final Pattern INIT_PASSWORD = Pattern.compile("初始密码：(\\S+?)（");

    private SysUserServiceImpl service;

    private SysUserMapper userMapper;

    private ISysConfigService configService;

    private ISysDeptService deptService;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new SysUserServiceImpl();
        userMapper = mock(SysUserMapper.class);
        configService = mock(ISysConfigService.class);
        deptService = mock(ISysDeptService.class);
        Validator validator = mock(Validator.class);
        inject("userMapper", userMapper);
        inject("configService", configService);
        inject("deptService", deptService);
        inject("validator", validator);
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = SysUserServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }

    private SysUser user(String userName)
    {
        SysUser user = new SysUser();
        user.setUserName(userName);
        user.setCnName(userName);
        return user;
    }

    @Test
    void importUserUsesOneTimeRandomPasswordAndRequiresChange()
    {
        when(userMapper.selectUserByUserName(anyString())).thenReturn(null);
        when(userMapper.insertUser(any(SysUser.class))).thenReturn(1);

        SysUser user = user("newbie");
        String message;
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(() -> SecurityUtils.encryptPassword(anyString()))
                    .thenAnswer(invocation -> "hashed:" + invocation.getArgument(0, String.class));

            message = service.importUser(Collections.singletonList(user), false, "tester");
        }

        assertEquals("1", user.getPwdChangeRequired(), "导入用户必须置首次改密标记");
        verify(configService, never()).selectConfigByKey("sys.user.initPassword");

        Matcher matcher = INIT_PASSWORD.matcher(message);
        assertTrue(matcher.find(), "导入结果必须回显一次性初始密码，实际消息：" + message);
        String generated = matcher.group(1);
        assertFalse("123456".equals(generated), "不得再使用 123456 作为初始密码");
        assertNull(PasswordPolicy.check(generated), "一次性初始密码必须通过 PasswordPolicy");
        assertEquals("hashed:" + generated, user.getPassword(), "入库散列必须对应回显的初始密码");
    }

    @Test
    void adminResetPasswordRequiresChangeAtNextLogin()
    {
        SysUser user = new SysUser();
        user.setUserId(9L);
        user.setPassword("encoded");
        when(userMapper.resetUserPwd(9L, "encoded")).thenReturn(1);

        assertEquals(1, service.resetPwd(user));

        verify(userMapper).updatePwdChangeRequired(9L, "1");
    }

    @Test
    void selfPasswordChangeClearsRequiredFlag()
    {
        when(userMapper.resetUserPwd(5L, "encoded")).thenReturn(1);

        assertEquals(1, service.resetUserPwd(5L, "encoded"));

        verify(userMapper).updatePwdChangeRequired(5L, "0");
    }
}
