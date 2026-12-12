package com.bory.system.service.impl;

import java.lang.reflect.Field;
import java.util.Collections;

import com.bory.common.utils.SecurityUtils;
import com.bory.system.domain.SysPasswordHistory;
import com.bory.system.mapper.SysPasswordHistoryMapper;
import com.bory.system.service.ISysConfigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * BORY-12-0070 密码历史校验/记录单测：
 * 次数 0/未配置/非法值必须整体旁路（不触碰 sys_password_history 表，未建表环境安全）；
 * 开启时按散列比对最近 N 条，重复拒绝、不重复放行；记录只落散列与时间。
 */
class SysUserPasswordHistoryTest
{
    private ISysConfigService configService;

    private SysPasswordHistoryMapper historyMapper;

    private SysUserServiceImpl service;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new SysUserServiceImpl();
        configService = mock(ISysConfigService.class);
        historyMapper = mock(SysPasswordHistoryMapper.class);
        inject("configService", configService);
        inject("passwordHistoryMapper", historyMapper);
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = SysUserServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }

    @Test
    void disabledWhenCountZeroOrUnsetSkipsTableEntirely()
    {
        when(configService.selectConfigByKey("sys.account.passwordHistoryCount")).thenReturn("");

        assertNull(service.checkPasswordHistory(7L, "Abcdef12"));
        service.recordPasswordHistory(7L, "whatever-hash");

        verifyNoInteractions(historyMapper);
    }

    @Test
    void invalidCountValueTreatedAsDisabled()
    {
        when(configService.selectConfigByKey("sys.account.passwordHistoryCount")).thenReturn("abc");

        assertNull(service.checkPasswordHistory(7L, "Abcdef12"));
        service.recordPasswordHistory(7L, "whatever-hash");

        verifyNoInteractions(historyMapper);
    }

    @Test
    void duplicateWithinRecentNRejected()
    {
        when(configService.selectConfigByKey("sys.account.passwordHistoryCount")).thenReturn("3");
        SysPasswordHistory used = new SysPasswordHistory();
        used.setUserId(7L);
        used.setPassword(SecurityUtils.encryptPassword("Abcdef12"));
        when(historyMapper.selectList(any())).thenReturn(Collections.singletonList(used));

        String error = service.checkPasswordHistory(7L, "Abcdef12");

        assertNotNull(error);
        assertTrue(error.contains("最近3次"));
    }

    @Test
    void nonDuplicateWithinRecentNPasses()
    {
        when(configService.selectConfigByKey("sys.account.passwordHistoryCount")).thenReturn("3");
        SysPasswordHistory used = new SysPasswordHistory();
        used.setUserId(7L);
        used.setPassword(SecurityUtils.encryptPassword("Other-pass9"));
        when(historyMapper.selectList(any())).thenReturn(Collections.singletonList(used));

        assertNull(service.checkPasswordHistory(7L, "Abcdef12"));
    }

    @Test
    void recordPersistsHashAndTimeWhenEnabled()
    {
        when(configService.selectConfigByKey("sys.account.passwordHistoryCount")).thenReturn("5");

        service.recordPasswordHistory(7L, "$2a$10$encodeddummyhashvalue0000000000000000000000000000");

        ArgumentCaptor<SysPasswordHistory> captor = ArgumentCaptor.forClass(SysPasswordHistory.class);
        verify(historyMapper).insert(captor.capture());
        SysPasswordHistory saved = captor.getValue();
        assertEquals(7L, saved.getUserId());
        assertEquals("$2a$10$encodeddummyhashvalue0000000000000000000000000000", saved.getPassword());
        assertNotNull(saved.getCreateTime());
        verify(historyMapper, never()).deleteById(any(Long.class));
    }
}
