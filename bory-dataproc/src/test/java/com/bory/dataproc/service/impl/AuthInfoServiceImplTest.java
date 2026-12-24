package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.security.CredentialCipher;
import com.bory.dataproc.domain.AuthInfo;
import com.bory.dataproc.mapper.AuthCorpMapper;
import com.bory.dataproc.mapper.AuthDefinitionMapper;
import com.bory.dataproc.mapper.AuthInfoMapper;
import com.bory.system.helper.UserInfoHelper;

/**
 * AuthInfoServiceImpl 凭据口径单测（Q032/BORY-12-0074）：
 * 写路径密文落库、读路径掩码出参、掩码回写不覆盖原值。
 */
@ExtendWith(MockitoExtension.class)
class AuthInfoServiceImplTest
{
    private static final String TEST_KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @Mock
    private AuthInfoMapper apiAppMapper;
    @Mock
    private AuthCorpMapper apiCorpMapper;
    @Mock
    private AuthDefinitionMapper definitionMapper;
    @Mock
    private UserInfoHelper userInfoHelper;
    @Mock
    private AuthInfoTxService authInfoTxService;
    @Spy
    private CredentialCipher credentialCipher = new CredentialCipher(TEST_KEY);

    @InjectMocks
    private AuthInfoServiceImpl service;

    private AuthInfo row(String storedSecret)
    {
        AuthInfo app = new AuthInfo();
        app.setId(1L);
        app.setAppKey("key-1");
        app.setAppName("测试应用");
        app.setAppSecret(storedSecret);
        return app;
    }

    @Test
    @DisplayName("详情出参掩码：密文行与存量明文行都不回明文")
    void selectByIdMasksCipherAndLegacyPlaintext()
    {
        // 先算好密文再打桩：@Spy 的 encrypt 不能出现在 when(...) 桩体内，否则触发 UnfinishedStubbing
        String cipherSecret = credentialCipher.encrypt("very-secret");
        when(apiAppMapper.selectById(1L)).thenReturn(row(cipherSecret));
        when(apiAppMapper.selectById(2L)).thenReturn(row("legacy-plain"));
        assertEquals(CredentialCipher.MASK, service.selectApiAppById(1L).getAppSecret());
        assertEquals(CredentialCipher.MASK, service.selectApiAppById(2L).getAppSecret());
    }

    @Test
    @DisplayName("分页/列表出参掩码（导出与列表共用分页查询）")
    void selectPageAndListMask()
    {
        String c1 = credentialCipher.encrypt("s1");
        String c2 = credentialCipher.encrypt("s2");
        Page<AuthInfo> page = new Page<>(1, 10);
        page.setRecords(List.of(row(c1), row(c2)));
        when(apiAppMapper.selectPage(any(), any())).thenReturn(page);
        service.selectApiAppPage(new Page<>(1, 10), new AuthInfo())
                .getRecords()
                .forEach(r -> assertEquals(CredentialCipher.MASK, r.getAppSecret()));

        when(apiAppMapper.selectList(any())).thenReturn(List.of(row("legacy-plain")));
        List<AuthInfo> list = service.selectApiAppList(new AuthInfo());
        assertEquals(CredentialCipher.MASK, list.get(0).getAppSecret());
    }

    @Test
    @DisplayName("新增：明文加密落库（ENC: 前缀，可还原）")
    void insertEncryptsSecret()
    {
        try (MockedStatic<SecurityUtils> su = mockStatic(SecurityUtils.class))
        {
            su.when(SecurityUtils::getUsername).thenReturn("tester");
            when(apiAppMapper.insert(any(AuthInfo.class))).thenReturn(1);
            assertEquals(1, service.insertApiApp(row("brand-new-secret")));
            ArgumentCaptor<AuthInfo> captor = ArgumentCaptor.forClass(AuthInfo.class);
            verify(apiAppMapper).insert(captor.capture());
            String stored = captor.getValue().getAppSecret();
            assertTrue(stored.startsWith(CredentialCipher.CIPHER_PREFIX));
            assertEquals("brand-new-secret", credentialCipher.decryptCompat(stored));
        }
    }

    @Test
    @DisplayName("修改：空值/掩码回写保留原列（置 null 走 NOT_NULL 策略），新值加密落库")
    void updateKeepsOnBlankOrMaskAndEncryptsNew()
    {
        try (MockedStatic<SecurityUtils> su = mockStatic(SecurityUtils.class))
        {
            su.when(SecurityUtils::getUsername).thenReturn("tester");
            when(apiAppMapper.updateById(any(AuthInfo.class))).thenReturn(1);

            service.updateApiApp(row(""));
            service.updateApiApp(row(CredentialCipher.MASK));
            service.updateApiApp(row("rotated-secret"));

            ArgumentCaptor<AuthInfo> captor = ArgumentCaptor.forClass(AuthInfo.class);
            verify(apiAppMapper, org.mockito.Mockito.times(3)).updateById(captor.capture());
            List<AuthInfo> updates = captor.getAllValues();
            assertNull(updates.get(0).getAppSecret());
            assertNull(updates.get(1).getAppSecret());
            String stored = updates.get(2).getAppSecret();
            assertNotEquals("rotated-secret", stored);
            assertTrue(stored.startsWith(CredentialCipher.CIPHER_PREFIX));
            assertEquals("rotated-secret", credentialCipher.decryptCompat(stored));
        }
    }
}
