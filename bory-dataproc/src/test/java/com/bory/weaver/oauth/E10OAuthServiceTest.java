package com.bory.weaver.oauth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.net.URISyntaxException;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.json.BoryJsonException;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.ServiceException;
import com.bory.dataproc.domain.AuthCorp;
import com.bory.dataproc.domain.AuthInfo;
import com.bory.dataproc.mapper.AuthCorpMapper;
import com.bory.dataproc.mapper.AuthInfoMapper;
import com.bory.dataproc.service.IAuthService;
import com.bory.weaver.http.AuthService;

/**
 * E10 授权编排单测：授权地址生成、待授权槽位一次性消费、回调路径匹配与授权码白名单校验。
 */
@ExtendWith(MockitoExtension.class)
class E10OAuthServiceTest
{
    private static final String CALLBACK_PATH = "/e10/oauth/callback";
    private static final String REDIRECT_URI = "https://bory.example.com" + CALLBACK_PATH;
    private static final String BASE_URL = "https://open.example.com";

    @Mock
    private AuthInfoMapper authInfoMapper;
    @Mock
    private AuthCorpMapper authCorpMapper;
    @Mock
    private RedisCache redisCache;
    @Mock
    private IAuthService authDataService;

    private E10OAuthProperties props;
    private E10OAuthService service;

    @BeforeEach
    void setUp()
    {
        props = new E10OAuthProperties();
        service = new E10OAuthService(authInfoMapper, authCorpMapper, redisCache, new AuthService(),
                authDataService, props);
    }

    @Test
    @DisplayName("发起授权：生成 E10 authorize 地址并登记待授权应用槽位")
    void createAuthorizeUrlRegistersPendingSlot()
    {
        when(authInfoMapper.selectById(7L)).thenReturn(app(7L, REDIRECT_URI));
        when(authCorpMapper.selectById(5L)).thenReturn(corp());

        String url = service.createAuthorizeUrl(7L);

        assertTrue(url.startsWith(BASE_URL + "/papi/sso/oauth2.0/authorize?"));
        assertTrue(url.contains("response_type=code"));
        assertTrue(url.contains("client_id=CLIENT-7"));
        assertTrue(url.contains("redirect_uri=https%3A%2F%2Fbory.example.com%2Fe10%2Foauth%2Fcallback"));
        verify(redisCache).setCacheObject(E10OAuthService.PENDING_APP_KEY, "7", 600, TimeUnit.SECONDS);
    }

    @Test
    @DisplayName("发起授权：缺少 redirect_uri 或含 # 路由时拒绝，不登记槽位")
    void createAuthorizeUrlRejectsBadRedirectUri()
    {
        when(authInfoMapper.selectById(7L)).thenReturn(app(7L, null));
        assertThrows(ServiceException.class, () -> service.createAuthorizeUrl(7L));

        AuthInfo routed = app(7L, REDIRECT_URI + "#/home");
        when(authInfoMapper.selectById(7L)).thenReturn(routed);
        assertThrows(ServiceException.class, () -> service.createAuthorizeUrl(7L));
        verify(redisCache, never()).setCacheObject(anyString(), any(), anyInt(), any(TimeUnit.class));
    }

    @Test
    @DisplayName("发起授权：auth_config 非法 JSON 与缺 redirect_uri 可区分，并保留 BoryJsonException cause")
    void createAuthorizeUrlRejectsMalformedAuthConfigWithCause()
    {
        AuthInfo broken = app(7L, REDIRECT_URI);
        broken.setAuthConfig("{bad");
        when(authInfoMapper.selectById(7L)).thenReturn(broken);
        when(authCorpMapper.selectById(5L)).thenReturn(corp());

        ServiceException ex = assertThrows(ServiceException.class, () -> service.createAuthorizeUrl(7L));

        assertTrue(ex.getMessage().contains("不是合法 JSON"));
        assertTrue(ex.getMessage().contains("redirect_uri"));
        assertTrue(ex.getCause() instanceof BoryJsonException);
        verify(redisCache, never()).setCacheObject(anyString(), any(), anyInt(), any(TimeUnit.class));
    }

    @Test
    @DisplayName("发起授权：redirect_uri 语法非法时抛出带 URISyntaxException cause 的异常")
    void createAuthorizeUrlRejectsMalformedRedirectUriWithSyntaxCause()
    {
        when(authInfoMapper.selectById(7L)).thenReturn(app(7L, "http://bad host/callback"));
        when(authCorpMapper.selectById(5L)).thenReturn(corp());

        ServiceException ex = assertThrows(ServiceException.class, () -> service.createAuthorizeUrl(7L));

        assertTrue(ex.getMessage().contains("不是合法 URL"));
        assertTrue(ex.getCause() instanceof URISyntaxException);
        verify(redisCache, never()).setCacheObject(anyString(), any(), anyInt(), any(TimeUnit.class));
    }

    @Test
    @DisplayName("回调：待授权应用 auth_config 非法 JSON 时返回可区分失败文案")
    void callbackReportsMalformedAuthConfigAsReadableFailure()
    {
        AuthInfo broken = app(7L, REDIRECT_URI);
        broken.setAuthConfig("{bad");
        when(redisCache.getAndDeleteCacheObject(E10OAuthService.PENDING_APP_KEY)).thenReturn("7");
        when(authInfoMapper.selectById(7L)).thenReturn(broken);

        E10OAuthService.CallbackOutcome outcome = service.handleCallback("ST-57-abc", null, CALLBACK_PATH);

        assertFalse(outcome.success());
        assertTrue(outcome.message().contains("不是合法 JSON"));
        verifyNoInteractions(authDataService);
    }

    @Test
    @DisplayName("回调成功：消费一次性槽位并按应用所属公司写入授权码")
    void callbackWritesCodeForPendingApp()
    {
        when(redisCache.getAndDeleteCacheObject(E10OAuthService.PENDING_APP_KEY)).thenReturn("7");
        when(authInfoMapper.selectById(7L)).thenReturn(app(7L, REDIRECT_URI));

        E10OAuthService.CallbackOutcome outcome = service.handleCallback("ST-57-abc", null, CALLBACK_PATH);

        assertTrue(outcome.success());
        verify(authDataService).saveAuthCode(5L, "ST-57-abc");
        verify(redisCache, never()).setCacheObject(anyString(), any(), anyInt(), any(TimeUnit.class));
    }

    @Test
    @DisplayName("回调：授权码缺失或含非法字符时拒绝，不触发任何缓存写入")
    void callbackRejectsIllegalCode()
    {
        assertFalse(service.handleCallback(null, null, CALLBACK_PATH).success());
        assertFalse(service.handleCallback("   ", null, CALLBACK_PATH).success());
        assertFalse(service.handleCallback("ST-1\nXSS", null, CALLBACK_PATH).success());
        assertFalse(service.handleCallback("a".repeat(513), null, CALLBACK_PATH).success());
        verifyNoInteractions(authDataService, redisCache);
    }

    @Test
    @DisplayName("回调：E10 携带 error 参数时直接拒绝且不消费待授权槽位")
    void callbackRejectsErrorParam()
    {
        E10OAuthService.CallbackOutcome outcome = service.handleCallback(null, "access_denied", CALLBACK_PATH);

        assertFalse(outcome.success());
        verifyNoInteractions(redisCache, authDataService);
    }

    @Test
    @DisplayName("回调：槽位应用的回调路径不匹配时拒绝写入")
    void callbackRejectsPathMismatchWithPending()
    {
        when(redisCache.getAndDeleteCacheObject(E10OAuthService.PENDING_APP_KEY)).thenReturn("7");
        when(authInfoMapper.selectById(7L)).thenReturn(app(7L, "https://bory.example.com/other/callback"));

        E10OAuthService.CallbackOutcome outcome = service.handleCallback("ST-57-abc", null, CALLBACK_PATH);

        assertFalse(outcome.success());
        assertTrue(outcome.message().contains("redirect_uri"));
        verifyNoInteractions(authDataService);
    }

    @Test
    @DisplayName("回调：无槽位时按回调路径唯一匹配认证应用")
    void callbackFallsBackToUniquePathMatch()
    {
        when(redisCache.getAndDeleteCacheObject(E10OAuthService.PENDING_APP_KEY)).thenReturn(null);
        when(authInfoMapper.selectList(null)).thenReturn(List.of(
                app(7L, REDIRECT_URI),
                app(8L, "https://bory.example.com/other/callback")));

        E10OAuthService.CallbackOutcome outcome = service.handleCallback("ST-57-abc", null, CALLBACK_PATH);

        assertTrue(outcome.success());
        verify(authDataService).saveAuthCode(5L, "ST-57-abc");
    }

    @Test
    @DisplayName("回调：多个应用共用同一回调地址时拒绝，要求先走授权入口指定应用")
    void callbackRejectsAmbiguousPathMatch()
    {
        when(redisCache.getAndDeleteCacheObject(E10OAuthService.PENDING_APP_KEY)).thenReturn(null);
        when(authInfoMapper.selectList(null)).thenReturn(List.of(app(7L, REDIRECT_URI), app(8L, REDIRECT_URI)));

        E10OAuthService.CallbackOutcome outcome = service.handleCallback("ST-57-abc", null, CALLBACK_PATH);

        assertFalse(outcome.success());
        assertTrue(outcome.message().contains("多个应用"));
        verifyNoInteractions(authDataService);
    }

    @Test
    @DisplayName("回调：槽位应用不存在时失败并给出重试提示")
    void callbackRejectsMissingPendingApp()
    {
        when(redisCache.getAndDeleteCacheObject(E10OAuthService.PENDING_APP_KEY)).thenReturn("7");
        when(authInfoMapper.selectById(7L)).thenReturn(null);

        E10OAuthService.CallbackOutcome outcome = service.handleCallback("ST-57-abc", null, CALLBACK_PATH);

        assertFalse(outcome.success());
        assertEquals("待授权应用不存在或已删除，请重新发起授权", outcome.message());
        verify(authDataService, never()).saveAuthCode(anyLong(), anyString());
    }

    private static AuthCorp corp()
    {
        AuthCorp corp = new AuthCorp();
        corp.setId(5L);
        corp.setBaseUrl(BASE_URL);
        return corp;
    }

    private static AuthInfo app(Long id, String redirectUri)
    {
        AuthInfo app = new AuthInfo();
        app.setId(id);
        app.setCorpId(5L);
        app.setAppName("APP-" + id);
        app.setAppKey("CLIENT-" + id);
        app.setAuthConfig(redirectUri == null ? "{}" : "{\"redirect_uri\":\"" + redirectUri + "\"}");
        return app;
    }
}
