package com.bory.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import com.bory.common.utils.http.HttpUtils;

/**
 * HttpUtils TLS 策略开关（BORY-12-0330 / 工单 Q115）。
 * <p>
 * 把 application.yml 的 {@code bory.http.insecure-tls.enabled} 推入
 * {@link HttpUtils#setInsecureTlsEnabled(boolean)}。默认 false = 严格校验
 * （JVM 默认信任库 + 主机名校验）；致远等外部集成若使用自签证书，
 * 首选把证书导入信任库（javax.net.ssl.trustStore），确需放行时才显式打开
 * 本开关，HttpUtils 会在开关打开时与每次宽松请求落 WARN 审计日志（含调用方标识）。
 * <p>
 * 非 Spring 场景（如脚本直连）兜底读系统属性 {@code -Dbory.http.insecure-tls.enabled}。
 *
 * @author bory
 */
@Component
@ConfigurationProperties(prefix = "bory.http.insecure-tls")
public class HttpTlsProperties
{
    /** true = 放行自签/任意证书（最后手段，带审计）；默认 false = 严格校验 */
    private boolean enabled = false;

    public boolean isEnabled()
    {
        return enabled;
    }

    public void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
        HttpUtils.setInsecureTlsEnabled(enabled);
    }
}
