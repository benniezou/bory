package com.bory.wecom.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 企业微信服务端 API 配置（唯一口径 {@code bory.wecom.*}）。
 *
 * <p>刻意不嵌进 {@code OutboundProperties}：外呼网关的 {@code OutboundPropertiesBindingTest}
 * 会反射遍历 {@code bory.outbound.*} 的每一个叶子键并要求样例 YAML 逐项覆盖，嵌入会破坏那份契约。
 * 默认 {@code enabled=false}，只有显式开启后死信告警通道才会切到企业微信。
 *
 * @author bory
 */
@Component
@ConfigurationProperties(prefix = "bory.wecom")
public class WecomProperties
{
    /** 总开关：false 时告警通道保持默认日志输出，避免未配置凭据就外发 */
    private boolean enabled = false;

    /** 企业微信服务端 API 基址 */
    private String baseUrl = "https://qyapi.weixin.qq.com";

    /** 企业 ID（corpid） */
    private String corpId = "";

    /** 自建应用 AgentId */
    private int agentId;

    /** 传给 CredentialResolver 的 corpsecret 引用键，绝不填明文 secret */
    private String credentialKey = "WECOM_CORP_SECRET";

    /** 外呼网关租户 ID；需同时在 bory.outbound.policy.tenant-allowlist 放行 qyapi.weixin.qq.com */
    private String tenantId = "T_WECOM";

    /** access_token 提前刷新窗口（秒），官方有效期 7200s */
    private int refreshMarginSeconds = 300;

    /** 单次调用预算，执行器会夹到 [200ms, bory.outbound.http.read-ceiling] */
    private Duration timeout = Duration.ofSeconds(10);

    /** 死信告警接收人（企业微信 userid，多个用 | 分隔） */
    private String alertUserId = "";

    /** 入站回调配置（bory.wecom.callback.*），默认关闭 */
    private WecomCallbackProperties callback = new WecomCallbackProperties();

    /** JS-SDK 签名配置（bory.wecom.jssdk.*），默认关闭 */
    private WecomJssdkProperties jssdk = new WecomJssdkProperties();

    /** 扫一扫结果回传配置（bory.wecom.scan.*），默认关闭 */
    private WecomScanProperties scan = new WecomScanProperties();

    public String url(String path)
    {
        return baseUrl + path;
    }

    public boolean isEnabled()
    {
        return enabled;
    }

    public void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
    }

    public String getBaseUrl()
    {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl)
    {
        this.baseUrl = baseUrl;
    }

    public String getCorpId()
    {
        return corpId;
    }

    public void setCorpId(String corpId)
    {
        this.corpId = corpId;
    }

    public int getAgentId()
    {
        return agentId;
    }

    public void setAgentId(int agentId)
    {
        this.agentId = agentId;
    }

    public String getCredentialKey()
    {
        return credentialKey;
    }

    public void setCredentialKey(String credentialKey)
    {
        this.credentialKey = credentialKey;
    }

    public String getTenantId()
    {
        return tenantId;
    }

    public void setTenantId(String tenantId)
    {
        this.tenantId = tenantId;
    }

    public int getRefreshMarginSeconds()
    {
        return refreshMarginSeconds;
    }

    public void setRefreshMarginSeconds(int refreshMarginSeconds)
    {
        this.refreshMarginSeconds = refreshMarginSeconds;
    }

    public Duration getTimeout()
    {
        return timeout;
    }

    public void setTimeout(Duration timeout)
    {
        this.timeout = timeout;
    }

    public String getAlertUserId()
    {
        return alertUserId;
    }

    public void setAlertUserId(String alertUserId)
    {
        this.alertUserId = alertUserId;
    }

    public WecomCallbackProperties getCallback()
    {
        return callback;
    }

    public void setCallback(WecomCallbackProperties callback)
    {
        this.callback = callback == null ? new WecomCallbackProperties() : callback;
    }

    public WecomJssdkProperties getJssdk()
    {
        return jssdk;
    }

    public void setJssdk(WecomJssdkProperties jssdk)
    {
        this.jssdk = jssdk == null ? new WecomJssdkProperties() : jssdk;
    }

    public WecomScanProperties getScan()
    {
        return scan;
    }

    public void setScan(WecomScanProperties scan)
    {
        this.scan = scan == null ? new WecomScanProperties() : scan;
    }
}
