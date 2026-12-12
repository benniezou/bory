package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.utils.security.CredentialCipher;
import com.bory.dataproc.domain.DispatchSource;
import com.bory.dataproc.mapper.DispatchSourceColumnMapper;
import com.bory.dataproc.mapper.DispatchSourceMapper;
import com.bory.dataproc.mapper.DispatchSourceTableMapper;
import com.bory.system.helper.UserInfoHelper;
import com.bory.system.service.IBusinessCodeService;

/**
 * DispatchSourceServiceImpl 密码加密单测（Q032/BORY-12-0074）：
 * 新增/修改写密文，空密码保持原列不动。
 */
@ExtendWith(MockitoExtension.class)
class DispatchSourceServiceImplTest
{
    private static final String TEST_KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @Mock
    private DispatchSourceMapper sysSourceMapper;
    @Mock
    private DispatchSourceTableMapper sysSourceTableMapper;
    @Mock
    private DispatchSourceColumnMapper sysSourceColumnMapper;
    @Mock
    private UserInfoHelper userInfoHelper;
    @Mock
    private IBusinessCodeService businessCodeService;
    @Spy
    private CredentialCipher credentialCipher = new CredentialCipher(TEST_KEY);

    @InjectMocks
    private DispatchSourceServiceImpl service;

    private DispatchSource source(String password)
    {
        DispatchSource s = new DispatchSource();
        s.setName("测试库");
        s.setDbType("MYSQL");
        s.setHost("10.0.0.1");
        s.setPort(3306);
        s.setUserName("reader");
        s.setPassword(password);
        return s;
    }

    @Test
    @DisplayName("新增：密码 ENC: 密文落库，可还原且非明文")
    void insertEncryptsPassword()
    {
        when(businessCodeService.generate(any())).thenReturn("DS20260001");
        when(sysSourceMapper.selectCount(any())).thenReturn(0L);
        when(sysSourceMapper.insert(any(DispatchSource.class))).thenReturn(1);
        assertEquals(1, service.insertDispatchSource(source("pwd-12345678")));
        ArgumentCaptor<DispatchSource> captor = ArgumentCaptor.forClass(DispatchSource.class);
        verify(sysSourceMapper).insert(captor.capture());
        String stored = captor.getValue().getPassword();
        assertTrue(stored.startsWith(CredentialCipher.CIPHER_PREFIX));
        assertEquals("pwd-12345678", credentialCipher.decryptCompat(stored));
    }

    @Test
    @DisplayName("修改：空密码不覆盖原列；提交新密码加密落库")
    void updateKeepsBlankAndEncryptsNew()
    {
        when(sysSourceMapper.updateById(any(DispatchSource.class))).thenReturn(1);

        DispatchSource blank = source("");
        blank.setId(9L);
        assertEquals(1, service.updateDispatchSource(blank));

        DispatchSource fresh = source("rotated-pwd");
        fresh.setId(9L);
        assertEquals(1, service.updateDispatchSource(fresh));

        ArgumentCaptor<DispatchSource> captor = ArgumentCaptor.forClass(DispatchSource.class);
        verify(sysSourceMapper, org.mockito.Mockito.times(2)).updateById(captor.capture());
        assertNull(captor.getAllValues().get(0).getPassword());
        String stored = captor.getAllValues().get(1).getPassword();
        assertTrue(stored.startsWith(CredentialCipher.CIPHER_PREFIX));
        assertEquals("rotated-pwd", credentialCipher.decryptCompat(stored));
    }
}
