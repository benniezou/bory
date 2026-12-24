package com.bory.web.controller.dataproc.auth;

import java.util.HashMap;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.core.domain.AjaxResult;
import com.bory.weaver.oauth.E10OAuthService;

/**
 * 泛微 E10 统一认证中心 OAuth2.0 授权发起入口。
 *
 * <p>管理员在业务系统内选择认证应用后调用，返回 E10 authorize 跳转地址（浏览器打开完成 E10 登录授权），
 * 同时登记待授权应用槽位供匿名回调匹配。本接口需要登录态与 {@code auth:info:list} 权限，
 * 回调入口 {@link com.bory.weaver.oauth.E10OAuthCallbackController} 才是匿名的。</p>
 *
 * @author bory
 */
@RestController
@ConditionalOnProperty(prefix = "bory.e10.oauth", name = "enabled", havingValue = "true")
public class E10OAuthController
{
    private final E10OAuthService oauthService;

    public E10OAuthController(E10OAuthService oauthService)
    {
        this.oauthService = oauthService;
    }

    @PreAuthorize("@ss.hasPermi('auth:info:list')")
    @GetMapping("${bory.e10.oauth.authorize-url-path:/e10/oauth/authorize-url}")
    public AjaxResult authorizeUrl(@RequestParam("appId") Long appId)
    {
        Map<String, Object> data = new HashMap<>();
        data.put("authorizeUrl", oauthService.createAuthorizeUrl(appId));
        return AjaxResult.success(data);
    }
}
