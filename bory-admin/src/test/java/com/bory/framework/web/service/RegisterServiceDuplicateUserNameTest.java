package com.bory.framework.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.RegisterBody;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.ServiceException;
import com.bory.system.service.IConfigService;
import com.bory.system.service.IUserService;

/**
 * P4-030：注册预检发现同名账号时返回 409，而不是泛化的 500。
 */
class RegisterServiceDuplicateUserNameTest
{
    private RegisterService service;

    private IUserService userService;

    private IConfigService configService;

    @BeforeEach
    void setUp()
    {
        service = new RegisterService();
        userService = mock(IUserService.class);
        configService = mock(IConfigService.class);
        ReflectionTestUtils.setField(service, "userService", userService);
        ReflectionTestUtils.setField(service, "configService", configService);
        ReflectionTestUtils.setField(service, "redisCache", mock(RedisCache.class));

        when(configService.selectPasswordComplexityEnabled()).thenReturn(false);
        when(configService.selectCaptchaEnabled()).thenReturn(false);
    }

    @Test
    void duplicateUserNameRejectedWith409()
    {
        when(userService.checkUserNameUnique(any(User.class))).thenReturn(false);

        RegisterBody body = new RegisterBody();
        body.setUsername("duplicate_user");
        body.setPassword("Str0ngPass!");

        ServiceException e = assertThrows(ServiceException.class, () -> service.register(body));

        assertEquals(409, e.getCode());
        assertEquals("注册账号已存在，请更换后重试", e.getMessage());
        assertFalse(e.getMessage().contains("sys_user"));
        verify(userService, never()).registerUser(any(User.class));
    }
}
