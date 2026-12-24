package com.bory.weaver.oauth;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 泛微 E10 统一认证中心 OAuth2.0 授权回调入口配置（{@code bory.e10.oauth.*}）。
 *
 * <p>E10 官方 authorize 接口只接受 response_type/client_id/redirect_uri 三个参数，
 * 不会回传 state；因此回调与待授权应用的绑定依赖「发起授权时写入的待定槽位 + 回调地址路径匹配」，
 * 详见 {@link E10OAuthService}。</p>
 *
 * <p>回调地址必须与 E10「统一认证中心-认证应用管理」中登记的业务系统 URL 完全一致
 * （否则 E10 提示 80013），且不能带 # 路由。</p>
 */
@Component
@ConfigurationProperties(prefix = "bory.e10.oauth")
public class E10OAuthProperties
{
    /** 总开关：false 时不注册回调与发起授权入口（默认关闭，显式开启后生效） */
    private boolean enabled = false;

    /** 匿名回调入口路径，需与 auth_info.auth_config 中的 redirect_uri 路径一致 */
    private String callbackPath = "/e10/oauth/callback";

    /** 发起授权入口路径（需登录态与 auth:info:list 权限），返回 E10 授权跳转地址 */
    private String authorizeUrlPath = "/e10/oauth/authorize-url";

    /** 待授权应用槽位有效期（秒）：管理员发起授权到 E10 回调的最大等待时间 */
    private int pendingTtlSeconds = 600;

    public boolean isEnabled()
    {
        return enabled;
    }

    public void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
    }

    public String getCallbackPath()
    {
        return callbackPath;
    }

    public void setCallbackPath(String callbackPath)
    {
        this.callbackPath = callbackPath;
    }

    public String getAuthorizeUrlPath()
    {
        return authorizeUrlPath;
    }

    public void setAuthorizeUrlPath(String authorizeUrlPath)
    {
        this.authorizeUrlPath = authorizeUrlPath;
    }

    public int getPendingTtlSeconds()
    {
        return pendingTtlSeconds;
    }

    public void setPendingTtlSeconds(int pendingTtlSeconds)
    {
        this.pendingTtlSeconds = pendingTtlSeconds;
    }
}
