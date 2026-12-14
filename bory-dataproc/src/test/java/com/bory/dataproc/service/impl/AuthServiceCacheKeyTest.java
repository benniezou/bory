package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.core.redis.RedisCache;
import com.bory.common.utils.security.CredentialCipher;
import com.bory.dataproc.domain.AuthCorp;
import com.bory.dataproc.domain.AuthDefinition;
import com.bory.dataproc.domain.AuthInfo;
import com.bory.dataproc.mapper.AuthCorpMapper;
import com.bory.dataproc.mapper.AuthInfoMapper;
import com.bory.dataproc.mapper.AuthParamMapper;
import com.bory.weaver.http.AuthService;
import com.bory.weaver.http.EsbTableService;
import com.bory.weaver.pojo.auth.res.AccessToken;
import com.bory.weaver.pojo.auth.res.Code;

/**
 * P4-038：dataproc 授权缓存键必须带命名空间前缀，令牌无 expiresIn 时设置保守 TTL。
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceCacheKeyTest
{
    private static final String CORP_CODE_KEY = "dataproc:corp:code:5";
    private static final String APP_TOKEN_KEY = "dataproc:app:token:7";
    private static final String BASE_URL = "https://open.example.com";

    @Mock
    private RedisCache redisCache;
    @Mock
    private AuthService authService;
    @Mock
    private EsbTableService esbTableService;
    @Mock
    private AuthInfoMapper apiAppMapper;
    @Mock
    private AuthCorpMapper apiCorpMapper;
    @Mock
    private AuthParamMapper apiParamMapper;
    @Mock
    private CredentialCipher credentialCipher;

    @InjectMocks
    private AuthServiceImpl service;

    @Test
    @DisplayName("取数令牌从 dataproc:app:token 命名空间读取，不再读裸数字键")
    void getApiDataReadsNamespacedTokenKey()
    {
        when(apiCorpMapper.selectCorpByAppId(7L)).thenReturn(corp());
        when(redisCache.getCacheObject(APP_TOKEN_KEY)).thenReturn("TK-CACHED");
        when(esbTableService.getEsbTable(anyString(), any(HashMap.class), any())).thenReturn(List.of());

        service.getApiData(definition());

        verify(redisCache).getCacheObject(APP_TOKEN_KEY);
        verify(redisCache, never()).getCacheObject("7");
        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("令牌按 dataproc:app:token 前缀缓存并沿用平台 expiresIn")
    void getAccessTokenCachesNamespacedKeyWithExpiresIn()
    {
        when(apiCorpMapper.selectById(5L)).thenReturn(corp());
        when(redisCache.getCacheObject(CORP_CODE_KEY)).thenReturn("CODE-1");
        when(credentialCipher.decryptCompat("SECRET")).thenReturn("PLAIN");
        when(authService.getAuthAccessToken(any(), eq(BASE_URL), any())).thenReturn(accessToken("TK-2", 7200));

        String result = service.getAccessToken(appInfo());

        assertEquals("TK-2", result);
        verify(redisCache).setCacheObject(APP_TOKEN_KEY, "TK-2", 7200, TimeUnit.SECONDS);
        verify(redisCache, never()).setCacheObject("7", "TK-2");
        verify(redisCache, never()).getCacheObject("5");
    }

    @Test
    @DisplayName("平台未返回 expire_in 时令牌使用保守 TTL，不再永久驻留")
    void getAccessTokenWithoutExpiryUsesConservativeTtl()
    {
        when(apiCorpMapper.selectById(5L)).thenReturn(corp());
        when(redisCache.getCacheObject(CORP_CODE_KEY)).thenReturn("CODE-1");
        when(credentialCipher.decryptCompat("SECRET")).thenReturn("PLAIN");
        when(authService.getAuthAccessToken(any(), eq(BASE_URL), any())).thenReturn(accessToken("TK-3", -1));

        String result = service.getAccessToken(appInfo());

        assertEquals("TK-3", result);
        verify(redisCache).setCacheObject(APP_TOKEN_KEY, "TK-3", 300, TimeUnit.SECONDS);
        verify(redisCache, never()).setCacheObject(eq(APP_TOKEN_KEY), any());
        verify(redisCache, never()).setCacheObject("7", "TK-3");
    }

    @Test
    @DisplayName("授权码按 dataproc:corp:code 前缀缓存")
    void getApiCodeCachesNamespacedKey()
    {
        when(apiCorpMapper.selectById(5L)).thenReturn(corp());
        when(redisCache.getCacheObject(CORP_CODE_KEY)).thenReturn(null);
        Code code = new Code();
        code.setCode("NEW-CODE");
        when(authService.getAuthCode(any(), eq(BASE_URL), any())).thenReturn(code);
        when(credentialCipher.decryptCompat("SECRET")).thenReturn("PLAIN");
        when(authService.getAuthAccessToken(any(), eq(BASE_URL), any())).thenReturn(accessToken("TK-4", 100));

        service.getAccessToken(appInfo());

        verify(redisCache).setCacheObject(CORP_CODE_KEY, "NEW-CODE", 595, TimeUnit.SECONDS);
        verify(redisCache, never()).setCacheObject("5", "NEW-CODE", 595, TimeUnit.SECONDS);
    }

    private AuthCorp corp()
    {
        AuthCorp corp = new AuthCorp();
        corp.setId(5L);
        corp.setCorpId("corp-1");
        corp.setBaseUrl(BASE_URL);
        return corp;
    }

    private AuthInfo appInfo()
    {
        AuthInfo app = new AuthInfo();
        app.setId(7L);
        app.setCorpId(5L);
        app.setAppName("APP");
        app.setAppKey("KEY");
        app.setAppSecret("SECRET");
        return app;
    }

    private AuthDefinition definition()
    {
        AuthDefinition definition = new AuthDefinition();
        definition.setAppId(7L);
        definition.setApiName("API");
        definition.setApiUrl("/esb/list");
        definition.setApiParamList(new ArrayList<>());
        return definition;
    }

    private AccessToken accessToken(String token, int expiresIn)
    {
        AccessToken accessToken = new AccessToken();
        accessToken.setAccessToken(token);
        accessToken.setExpiresIn(expiresIn);
        return accessToken;
    }
}
