package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.json.BoryJsonException;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.security.CredentialCipher;
import com.bory.dataproc.domain.AuthCorp;
import com.bory.dataproc.domain.AuthDefinition;
import com.bory.dataproc.domain.AuthInfo;
import com.bory.dataproc.mapper.AuthCorpMapper;
import com.bory.dataproc.mapper.AuthInfoMapper;
import com.bory.dataproc.mapper.AuthParamMapper;
import com.bory.weaver.http.AuthService;
import com.bory.weaver.http.EsbTableService;
import com.bory.weaver.pojo.auth.params.AccessTokenParam;
import com.bory.weaver.pojo.auth.res.AccessToken;

/**
 * P4-038：dataproc 授权缓存键必须带命名空间前缀，令牌无 expiresIn 时设置保守 TTL；
 * E10 统一认证中心 OAuth2.0 改造后，授权码由回调入口写入缓存，换取令牌须带 redirect_uri。
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceCacheKeyTest
{
    private static final String CORP_CODE_KEY = "dataproc:corp:code:5";
    private static final String APP_TOKEN_KEY = "dataproc:app:token:7";
    private static final String BASE_URL = "https://open.example.com";
    private static final String REDIRECT_URI = "https://bory.example.com/oauth/callback";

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
        when(esbTableService.getEsbTable(anyString(), any(), any())).thenReturn(List.of());

        service.getApiData(definition());

        verify(redisCache).getCacheObject(APP_TOKEN_KEY);
        verify(redisCache, never()).getCacheObject("7");
        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("令牌按 dataproc:app:token 前缀缓存并沿用 E10 返回的 expire")
    void getAccessTokenCachesNamespacedKeyWithExpiresIn()
    {
        when(apiCorpMapper.selectById(5L)).thenReturn(corp());
        when(redisCache.getCacheObject(CORP_CODE_KEY)).thenReturn("ST-CODE-1");
        when(credentialCipher.decryptCompat("SECRET")).thenReturn("PLAIN");
        when(authService.getAuthAccessToken(any(), eq(BASE_URL), any())).thenReturn(accessToken("TK-2", 7200));

        String result = service.getAccessToken(appInfo());

        assertEquals("TK-2", result);
        ArgumentCaptor<AccessTokenParam> captor = ArgumentCaptor.forClass(AccessTokenParam.class);
        verify(authService).getAuthAccessToken(captor.capture(), eq(BASE_URL), any());
        assertEquals("KEY", captor.getValue().getClientId());
        assertEquals("PLAIN", captor.getValue().getClientSecret());
        assertEquals("authorization_code", captor.getValue().getGrantType());
        assertEquals("ST-CODE-1", captor.getValue().getCode());
        assertEquals(REDIRECT_URI, captor.getValue().getRedirectUri());
        verify(redisCache).setCacheObject(APP_TOKEN_KEY, "TK-2", 7200, TimeUnit.SECONDS);
        verify(redisCache, never()).setCacheObject("7", "TK-2");
        verify(redisCache, never()).getCacheObject("5");
    }

    @Test
    @DisplayName("平台未返回 expire 时令牌使用保守 TTL，不再永久驻留")
    void getAccessTokenWithoutExpiryUsesConservativeTtl()
    {
        when(apiCorpMapper.selectById(5L)).thenReturn(corp());
        when(redisCache.getCacheObject(CORP_CODE_KEY)).thenReturn("ST-CODE-1");
        when(credentialCipher.decryptCompat("SECRET")).thenReturn("PLAIN");
        when(authService.getAuthAccessToken(any(), eq(BASE_URL), any())).thenReturn(accessToken("TK-3", -1));

        String result = service.getAccessToken(appInfo());

        assertEquals("TK-3", result);
        verify(redisCache).setCacheObject(APP_TOKEN_KEY, "TK-3", 300, TimeUnit.SECONDS);
        verify(redisCache, never()).setCacheObject(eq(APP_TOKEN_KEY), any());
        verify(redisCache, never()).getCacheObject("5");
    }

    @Test
    @DisplayName("回调入口写入的授权码按 dataproc:corp:code 前缀缓存")
    void saveAuthCodeCachesNamespacedKey()
    {
        service.saveAuthCode(5L, " ST-NEW-CODE ");

        verify(redisCache).setCacheObject(CORP_CODE_KEY, "ST-NEW-CODE", 595, TimeUnit.SECONDS);
        verify(redisCache, never()).setCacheObject("5", "ST-NEW-CODE", 595, TimeUnit.SECONDS);
    }

    @Test
    @DisplayName("缺少授权码时明确报错，不发起换取令牌请求")
    void getAccessTokenWithoutAuthCodeFailsFast()
    {
        when(apiCorpMapper.selectById(5L)).thenReturn(corp());
        when(redisCache.getCacheObject(CORP_CODE_KEY)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.getAccessToken(appInfo()));
        assertTrue(ex.getMessage().contains("授权码"));
        verifyNoInteractions(authService, credentialCipher);
    }

    @Test
    @DisplayName("auth_config 非法 JSON 时报读取 redirect_uri 失败并保留 BoryJsonException cause")
    void getAccessTokenRejectsMalformedAuthConfigWithCause()
    {
        AuthInfo app = appInfo();
        app.setAuthConfig("{bad");
        when(apiCorpMapper.selectById(5L)).thenReturn(corp());
        when(redisCache.getCacheObject(CORP_CODE_KEY)).thenReturn("ST-CODE-1");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.getAccessToken(app));

        assertTrue(ex.getMessage().contains("不是合法 JSON"));
        assertTrue(ex.getMessage().contains("redirect_uri"));
        assertTrue(ex.getCause() instanceof BoryJsonException);
        verifyNoInteractions(credentialCipher, authService);
    }

    @Test
    @DisplayName("E10 返回非 0 错误码时拒绝换取并透出 msg")
    void getAccessTokenRejectsE10ErrorCode()
    {
        when(apiCorpMapper.selectById(5L)).thenReturn(corp());
        when(redisCache.getCacheObject(CORP_CODE_KEY)).thenReturn("ST-CODE-1");
        when(credentialCipher.decryptCompat("SECRET")).thenReturn("PLAIN");
        AccessToken failed = accessToken(null, 0);
        failed.setCode("1010");
        failed.setStatus(400);
        failed.setMsg("参数code值失效");
        when(authService.getAuthAccessToken(any(), eq(BASE_URL), any())).thenReturn(failed);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.getAccessToken(appInfo()));
        assertTrue(ex.getMessage().contains("1010"));
        assertTrue(ex.getMessage().contains("参数code值失效"));
        verify(redisCache, never()).setCacheObject(eq(APP_TOKEN_KEY), anyString(), org.mockito.ArgumentMatchers.anyInt(), eq(TimeUnit.SECONDS));
    }

    @Test
    @DisplayName("换取令牌成功后消费授权码缓存，避免一次性 code 被重复换取")
    void getAccessTokenConsumesAuthCodeAfterSuccess()
    {
        when(apiCorpMapper.selectById(5L)).thenReturn(corp());
        when(redisCache.getCacheObject(CORP_CODE_KEY)).thenReturn("ST-CODE-1");
        when(credentialCipher.decryptCompat("SECRET")).thenReturn("PLAIN");
        when(authService.getAuthAccessToken(any(), eq(BASE_URL), any())).thenReturn(accessToken("TK-4", 7200));

        service.getAccessToken(appInfo());

        verify(redisCache).deleteObject(CORP_CODE_KEY);
    }

    @Test
    @DisplayName("配置 expected_profile_id 时用 profile 校验授权账号，一致才缓存令牌")
    void getAccessTokenVerifiesExpectedProfileId()
    {
        AuthInfo app = appInfo();
        app.setAuthConfig("{\"redirect_uri\":\"" + REDIRECT_URI + "\",\"expected_profile_id\":\"18229708888\"}");
        when(apiCorpMapper.selectById(5L)).thenReturn(corp());
        when(redisCache.getCacheObject(CORP_CODE_KEY)).thenReturn("ST-CODE-1");
        when(credentialCipher.decryptCompat("SECRET")).thenReturn("PLAIN");
        when(authService.getAuthAccessToken(any(), eq(BASE_URL), any())).thenReturn(accessToken("TK-5", 7200));
        when(authService.getProfile(eq("TK-5"), eq(BASE_URL), isNull()))
                .thenReturn(com.bory.common.json.BoryJson.wire().readTree(
                        "{\"msg\":\"SUCCESS\",\"code\":\"0\",\"id\":\"18229708888\",\"status\":200}"));

        String result = service.getAccessToken(app);

        assertEquals("TK-5", result);
        verify(authService).getProfile(eq("TK-5"), eq(BASE_URL), isNull());
        verify(redisCache).setCacheObject(APP_TOKEN_KEY, "TK-5", 7200, TimeUnit.SECONDS);
    }

    @Test
    @DisplayName("授权账号与 expected_profile_id 不一致时拒绝缓存令牌")
    void getAccessTokenRejectsMismatchedProfileId()
    {
        AuthInfo app = appInfo();
        app.setAuthConfig("{\"redirect_uri\":\"" + REDIRECT_URI + "\",\"expected_profile_id\":\"18229708888\"}");
        when(apiCorpMapper.selectById(5L)).thenReturn(corp());
        when(redisCache.getCacheObject(CORP_CODE_KEY)).thenReturn("ST-CODE-1");
        when(credentialCipher.decryptCompat("SECRET")).thenReturn("PLAIN");
        when(authService.getAuthAccessToken(any(), eq(BASE_URL), any())).thenReturn(accessToken("TK-6", 7200));
        when(authService.getProfile(eq("TK-6"), eq(BASE_URL), isNull()))
                .thenReturn(com.bory.common.json.BoryJson.wire().readTree(
                        "{\"msg\":\"SUCCESS\",\"code\":\"0\",\"id\":\"99999999999\",\"status\":200}"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.getAccessToken(app));
        assertTrue(ex.getMessage().contains("expected_profile_id"));
        verify(redisCache, never()).setCacheObject(eq(APP_TOKEN_KEY), anyString(),
                org.mockito.ArgumentMatchers.anyInt(), eq(TimeUnit.SECONDS));
    }

    @Test
    @DisplayName("E10 判定授权码失效(1010)时清除缓存，避免废码被反复重试")
    void getAccessTokenClearsInvalidatedCode()
    {
        when(apiCorpMapper.selectById(5L)).thenReturn(corp());
        when(redisCache.getCacheObject(CORP_CODE_KEY)).thenReturn("ST-EXPIRED");
        when(credentialCipher.decryptCompat("SECRET")).thenReturn("PLAIN");
        AccessToken failed = accessToken(null, 0);
        failed.setCode("1010");
        failed.setStatus(400);
        failed.setMsg("参数code值失效");
        when(authService.getAuthAccessToken(any(), eq(BASE_URL), any())).thenReturn(failed);

        assertThrows(ServiceException.class, () -> service.getAccessToken(appInfo()));
        verify(redisCache).deleteObject(CORP_CODE_KEY);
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
        app.setAuthConfig("{\"redirect_uri\":\"" + REDIRECT_URI + "\"}");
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
        accessToken.setCode("0");
        accessToken.setStatus(200);
        accessToken.setMsg("SUCCESS");
        return accessToken;
    }
}
