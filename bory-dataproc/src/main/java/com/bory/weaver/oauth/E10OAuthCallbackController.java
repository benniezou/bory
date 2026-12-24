package com.bory.weaver.oauth;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Anonymous;

import jakarta.servlet.http.HttpServletRequest;

/**
 * E10 统一认证中心 OAuth2.0 授权回调 HTTP 入口（仅 {@code bory.e10.oauth.enabled=true} 时注册）。
 *
 * <p>E10 回调不携带本系统 JWT，因此该入口标注 {@link Anonymous} 由
 * {@code PermitAllUrlProperties} 放行匿名访问；<b>安全边界完全依赖
 * {@link E10OAuthService#handleCallback} 的一次性待授权槽位与回调路径一致性校验</b>，
 * 且该入口只写入一次性授权码，换取令牌仍需服务端持有的 client_secret。关闭开关即彻底移除匿名入口。</p>
 *
 * <p>响应为静态中文提示页，不回显任何请求参数，并附带 no-store / nosniff / 严格 CSP 头。</p>
 *
 * @author bory
 */
@RestController
@ConditionalOnProperty(prefix = "bory.e10.oauth", name = "enabled", havingValue = "true")
public class E10OAuthCallbackController
{
    private static final String CSP = "default-src 'none'; style-src 'unsafe-inline'";

    private final E10OAuthService oauthService;

    public E10OAuthCallbackController(E10OAuthService oauthService)
    {
        this.oauthService = oauthService;
    }

    @Anonymous
    @GetMapping("${bory.e10.oauth.callback-path:/e10/oauth/callback}")
    public ResponseEntity<String> callback(@RequestParam(value = "code", required = false) String code,
                                           @RequestParam(value = "error", required = false) String error,
                                           HttpServletRequest request)
    {
        E10OAuthService.CallbackOutcome outcome =
                oauthService.handleCallback(code, error, request.getRequestURI());
        return html(outcome.success() ? 200 : 400, outcome.message());
    }

    private static ResponseEntity<String> html(int status, String message)
    {
        String body = "<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"UTF-8\">"
                + "<title>E10 授权结果</title></head><body>"
                + "<p>" + escapeHtml(message) + "</p></body></html>";
        return ResponseEntity.status(status)
                .contentType(new MediaType(MediaType.TEXT_HTML, java.nio.charset.StandardCharsets.UTF_8))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", CSP)
                .body(body);
    }

    private static String escapeHtml(String text)
    {
        if (text == null)
        {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
