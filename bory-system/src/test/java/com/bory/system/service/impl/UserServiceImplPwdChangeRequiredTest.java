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

import com.bory.common.core.domain.entity.User;
import com.bory.common.utils.PasswordPolicy;
import com.bory.common.utils.SecurityUtils;
import com.bory.system.mapper.UserMapper;
import com.bory.system.service.IConfigService;
import com.bory.system.service.IDeptService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/**
 * P4-046：导入用户使用一次性随机初始密码并置首次改密标记；管理员重置置 1，自助改密清零。
 */
class UserServiceImplPwdChangeRequiredTest
{
    private static final Pattern INIT_PASSWORD = Pattern.compile("初始密码：(\\S+?)（");

    private UserServiceImpl service;

    private UserMapper userMapper;

    private IConfigService configService;

    private IDeptService deptService;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new UserServiceImpl();
        userMapper = mock(UserMapper.class);
        configService = mock(IConfigService.class);
        deptService = mock(IDeptService.class);
        Validator validator = mock(Validator.class);
        inject("userMapper", userMapper);
        inject("configService", configService);
        inject("deptService", deptService);
        inject("validator", validator);
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = UserServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }

    private User user(String userName)
    {
        User user = new User();
        user.setUserName(userName);
        user.setCnName(userName);
        return user;
    }

    @Test
    void importUserUsesOneTimeRandomPasswordAndRequiresChange()
    {
        when(userMapper.selectUserByUserName(anyString())).thenReturn(null);
        when(userMapper.insertUser(any(User.class))).thenReturn(1);

        User user = user("newbie");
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
        User user = new User();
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
