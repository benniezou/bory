package com.bory.wecom.config;

import java.util.ArrayList;
import java.util.List;

/**
 * 企业微信 JS-SDK 配置（{@code bory.wecom.jssdk.*}）。
 *
 * <p>默认 {@code enabled=false}：未显式开启时不注册签名服务，也不接受任何页面 URL。
 * {@code allowedUrlPrefixes} 为空即拒绝所有 URL（fail-closed），避免签名服务被
 * 拿去给任意第三方页面签发合法 config。
 *
 * @author bory
 */
public class WecomJssdkProperties
{
    /** 总开关：false 时不注册签名服务与 ticket 管理器的对外入口 */
    private boolean enabled = false;

    /** jsapi_ticket / agent_config ticket 提前刷新窗口（秒），官方有效期 7200s */
    private int ticketRefreshMarginSeconds = 300;

    /** 允许签名的页面 URL 前缀；按 scheme/host/port/path 组件比较，不是字符串 startswith */
    private List<String> allowedUrlPrefixes = new ArrayList<>();

    public boolean isEnabled()
    {
        return enabled;
    }

    public void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
    }

    public int getTicketRefreshMarginSeconds()
    {
        return ticketRefreshMarginSeconds;
    }

    public void setTicketRefreshMarginSeconds(int ticketRefreshMarginSeconds)
    {
        this.ticketRefreshMarginSeconds = ticketRefreshMarginSeconds;
    }

    public List<String> getAllowedUrlPrefixes()
    {
        return allowedUrlPrefixes;
    }

    public void setAllowedUrlPrefixes(List<String> allowedUrlPrefixes)
    {
        this.allowedUrlPrefixes = allowedUrlPrefixes == null ? new ArrayList<>() : new ArrayList<>(allowedUrlPrefixes);
    }
}
