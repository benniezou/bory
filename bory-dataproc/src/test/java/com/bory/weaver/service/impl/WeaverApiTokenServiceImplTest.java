package com.bory.weaver.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collection;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.utils.security.CredentialCipher;
import com.bory.weaver.domain.WeaverApiToken;
import com.bory.weaver.mapper.WeaverApiTokenMapper;

import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * WeaverApiTokenServiceImpl refreshToken 加密与掩码单测（Q032/BORY-12-0074）：
 * 写入 ENC: 密文、查询出参掩码、掩码回写沿用库中原密文。
 */
@ExtendWith(MockitoExtension.class)
class WeaverApiTokenServiceImplTest
{
    private static final String TEST_KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @Mock
    private WeaverApiTokenMapper weaverApiTokenMapper;
    @Spy
    private CredentialCipher credentialCipher = new CredentialCipher(TEST_KEY);

    @InjectMocks
    private WeaverApiTokenServiceImpl service;

    /** 纯单测没有 Spring 容器，LambdaWrapper 需要预先初始化实体元数据（同 bory-fms 口径） */
    @BeforeAll
    static void initMybatisPlusLambdaCache()
    {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), WeaverApiToken.class);
    }

    private WeaverApiToken token(String refreshToken)
    {
        WeaverApiToken r = new WeaverApiToken();
        r.setName("泛微测试企业");
        r.setCorpCode("corp1");
        r.setCorpUrl("http://oa.example:8081");
        r.setAppKey("app1");
        r.setGrantType("authorization_code");
        r.setRefreshToken(refreshToken);
        return r;
    }

    @Test
    @DisplayName("新增：refreshToken 密文落库，明文只在入参瞬时存在")
    void insertEncryptsRefreshToken()
    {
        when(weaverApiTokenMapper.insert(any(WeaverApiToken.class))).thenReturn(1);
        service.insert(token("rt-plain-value"));
        ArgumentCaptor<WeaverApiToken> captor = ArgumentCaptor.forClass(WeaverApiToken.class);
        verify(weaverApiTokenMapper).insert(captor.capture());
        String stored = captor.getValue().getRefreshToken();
        assertTrue(stored.startsWith(CredentialCipher.CIPHER_PREFIX));
        assertEquals("rt-plain-value", credentialCipher.decryptCompat(stored));
    }

    @Test
    @DisplayName("查询出参：selectById / selectByCode / selectPage 一律掩码")
    void readsMaskRefreshToken()
    {
        WeaverApiToken stored = token(credentialCipher.encrypt("rt-plain-value"));
        stored.setId(7L);
        stored.setVersion(0);
        when(weaverApiTokenMapper.selectById(7L)).thenReturn(stored);
        assertEquals(CredentialCipher.MASK, service.selectById(7L).getRefreshToken());

        when(weaverApiTokenMapper.selectOne(any())).thenReturn(token("legacy-plain-rt"));
        assertEquals(CredentialCipher.MASK, service.selectByCode("corp1:app1").getRefreshToken());

        Page<WeaverApiToken> page = new Page<>(1, 10);
        page.setRecords(List.of(token(credentialCipher.encrypt("rt-2"))));
        when(weaverApiTokenMapper.selectPage(any(), any())).thenReturn(page);
        service.selectPage(new Page<>(1, 10), null).getRecords()
                .forEach(r -> assertEquals(CredentialCipher.MASK, r.getRefreshToken()));
    }

    /** 提交掩码 = 未修改：全量覆盖 wrapper 里落的是库中原密文，不是掩码 */
    @Test
    @DisplayName("更新：掩码回写沿用库中原密文")
    void updateWithMaskKeepsStoredCipher()
    {
        String storedCipher = credentialCipher.encrypt("rt-in-db");
        WeaverApiToken stored = token(storedCipher);
        stored.setId(7L);
        stored.setVersion(0);
        when(weaverApiTokenMapper.selectById(7L)).thenReturn(stored);
        when(weaverApiTokenMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        WeaverApiToken edit = token(CredentialCipher.MASK);
        edit.setId(7L);
        edit.setVersion(0);
        assertEquals(1, service.update(edit));

        ArgumentCaptor<LambdaUpdateWrapper<WeaverApiToken>> captor = ArgumentCaptor.captor();
        verify(weaverApiTokenMapper).update(isNull(), captor.capture());
        Collection<Object> params = captor.getValue().getParamNameValuePairs().values();
        assertTrue(params.contains(storedCipher));
        assertFalse(params.contains(CredentialCipher.MASK));
    }

    /** 提交新值：密文落库且可还原 */
    @Test
    @DisplayName("更新：新 refreshToken 加密落库")
    void updateWithNewValueEncrypts()
    {
        WeaverApiToken stored = token(credentialCipher.encrypt("rt-in-db"));
        stored.setId(7L);
        stored.setVersion(0);
        when(weaverApiTokenMapper.selectById(7L)).thenReturn(stored);
        when(weaverApiTokenMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        WeaverApiToken edit = token("rt-new-value");
        edit.setId(7L);
        edit.setVersion(0);
        assertEquals(1, service.update(edit));

        ArgumentCaptor<LambdaUpdateWrapper<WeaverApiToken>> captor = ArgumentCaptor.captor();
        verify(weaverApiTokenMapper).update(isNull(), captor.capture());
        List<String> ciphers = captor.getValue().getParamNameValuePairs().values().stream()
                .filter(v -> v instanceof String s && s.startsWith(CredentialCipher.CIPHER_PREFIX))
                .map(String.class::cast).toList();
        assertEquals(1, ciphers.size());
        assertEquals("rt-new-value", credentialCipher.decryptCompat(ciphers.get(0)));
    }

    /** 提交空白：保持全量覆盖语义（该列置 null），且不会把空白串加密入库 */
    @Test
    @DisplayName("更新：空白 refreshToken 视为清空")
    void updateWithBlankClears()
    {
        WeaverApiToken stored = token(credentialCipher.encrypt("rt-in-db"));
        stored.setId(7L);
        stored.setVersion(0);
        when(weaverApiTokenMapper.selectById(7L)).thenReturn(stored);
        when(weaverApiTokenMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        WeaverApiToken edit = token("   ");
        edit.setId(7L);
        edit.setVersion(0);
        assertEquals(1, service.update(edit));

        ArgumentCaptor<LambdaUpdateWrapper<WeaverApiToken>> captor = ArgumentCaptor.captor();
        verify(weaverApiTokenMapper).update(isNull(), captor.capture());
        assertFalse(captor.getValue().getParamNameValuePairs().values().stream()
                .anyMatch(v -> v instanceof String s && s.startsWith(CredentialCipher.CIPHER_PREFIX)));
    }
}
