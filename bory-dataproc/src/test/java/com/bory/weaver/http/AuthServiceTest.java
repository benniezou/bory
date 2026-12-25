package com.bory.weaver.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.common.json.BoryJson;
import com.bory.weaver.pojo.auth.params.AccessTokenParam;
import com.bory.weaver.pojo.auth.params.CodeParam;
import com.bory.weaver.pojo.auth.res.AccessToken;
import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.JsonNode;

/**
 * E10 统一认证中心 OAuth2.0 协议契约测试：路径、参数名与返回字段严格对齐官方文档。
 */
class AuthServiceTest
{
    private final AuthService authService = new AuthService();

    @Test
    @DisplayName("授权跳转地址使用 E10 /papi/sso/oauth2.0/authorize 与官方参数名")
    void buildAuthorizeUrlMatchesE10Contract()
    {
        CodeParam param = new CodeParam("CLIENT-1", "code", "https://bory.example.com/oauth/callback");

        String url = authService.buildAuthorizeUrl(param, "https://weapp.example.com/");

        assertTrue(url.startsWith("https://weapp.example.com/papi/sso/oauth2.0/authorize?"));
        assertTrue(url.contains("response_type=code"));
        assertTrue(url.contains("client_id=CLIENT-1"));
        assertTrue(url.contains("redirect_uri=https%3A%2F%2Fbory.example.com%2Foauth%2Fcallback"));
    }

    @Test
    @DisplayName("从授权回调地址提取一次性 code，支持 URL 编码与其他查询参数")
    void parseAuthCodeFromCallback()
    {
        assertEquals("ST-2-3waB7JCdPdAweaCW1ciBxwm5WJ8beta11",
                authService.parseAuthCode("https://bory.example.com/oauth/callback?state=abc&code=ST-2-3waB7JCdPdAweaCW1ciBxwm5WJ8beta11"));
        assertEquals("ST+A/B", authService.parseAuthCode("https://bory.example.com/oauth/callback?code=ST%2BA%2FB"));
        assertNull(authService.parseAuthCode("https://bory.example.com/oauth/callback?error=access_denied"));
        assertNull(authService.parseAuthCode(null));
    }

    @Test
    @DisplayName("wire mapper 按 E10 官方返回解析 access_token 与 expire")
    void accessTokenDeserializesE10SuccessAndError()
    {
        AccessToken ok = BoryJson.wire().fromJson(
                "{\"msg\":\"SUCCESS\",\"access_token\":\"TGT-17-xxx\",\"code\":\"0\",\"expire\":7200,\"status\":200}",
                AccessToken.class);
        assertEquals("TGT-17-xxx", ok.getAccessToken());
        assertEquals(7200, ok.getExpiresIn());
        assertEquals("0", ok.getCode());
        assertEquals("SUCCESS", ok.getMsg());
        assertEquals(200, ok.getStatus());

        AccessToken fail = BoryJson.wire().fromJson(
                "{\"msg\":\"参数client_id不能为空\",\"code\":\"1002\",\"status\":400}",
                AccessToken.class);
        assertEquals("1002", fail.getCode());
        assertEquals("参数client_id不能为空", fail.getMsg());
        assertEquals(400, fail.getStatus());
        assertNull(fail.getAccessToken());
    }

    @Test
    @DisplayName("换取令牌与获取用户信息按 E10 官方路径和参数发起 POST")
    void accessTokenAndProfileUseE10Endpoints() throws IOException
    {
        AtomicReference<String> tokenRequest = new AtomicReference<>();
        AtomicReference<String> profileRequest = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(AuthService.ACCESS_TOKEN_PATH, exchange -> {
            tokenRequest.set(exchange.getRequestMethod() + " " + exchange.getRequestURI().toString());
            respond(exchange, "{\"msg\":\"SUCCESS\",\"access_token\":\"TGT-17-xxx\",\"code\":\"0\",\"expire\":7200,\"status\":200}");
        });
        server.createContext(AuthService.PROFILE_PATH, exchange -> {
            profileRequest.set(exchange.getRequestMethod() + " " + exchange.getRequestURI().toString());
            respond(exchange, "{\"msg\":\"SUCCESS\",\"code\":\"0\",\"attributes\":{},\"id\":\"18229708888\",\"status\":200}");
        });
        server.start();
        try {
            String host = "http://127.0.0.1:" + server.getAddress().getPort();
            AccessTokenParam param = new AccessTokenParam("CLIENT-1", "SECRET-1",
                    "authorization_code", "ST-57-xxx", "https://bory.example.com/oauth/callback");

            AccessToken token = authService.getAuthAccessToken(param, host, null);
            assertEquals("TGT-17-xxx", token.getAccessToken());
            assertEquals(7200, token.getExpiresIn());
            assertTrue(tokenRequest.get().startsWith("POST /papi/sso/oauth2.0/accessToken?"));
            assertTrue(tokenRequest.get().contains("grant_type=authorization_code"));
            assertTrue(tokenRequest.get().contains("client_id=CLIENT-1"));
            assertTrue(tokenRequest.get().contains("client_secret=SECRET-1"));
            assertTrue(tokenRequest.get().contains("code=ST-57-xxx"));
            assertTrue(tokenRequest.get().contains("redirect_uri=https%3A%2F%2Fbory.example.com%2Foauth%2Fcallback"));

            JsonNode profile = authService.getProfile("TGT-17-xxx", host, null);
            assertEquals("18229708888", profile.path("id").asString());
            assertTrue(profileRequest.get().startsWith("POST /papi/sso/oauth2.0/profile?access_token=TGT-17-xxx"));
        } finally {
            server.stop(0);
        }
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, String body) throws IOException
    {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
