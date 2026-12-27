package com.bory.dataproc.outbound.auth;

import java.util.Objects;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;

/**
 * 基于 Spring {@link Environment} 的默认凭据解析实现。
 *
 * <p>密钥只从部署侧属性/环境变量读取，代码不内置任何明文，也不把解析结果写日志。
 * 查找顺序（从左到右，命中非空白即返回）：
 * <ol>
 *   <li>{@code bory.outbound.credentials.<tenantId>.<credentialKey>}</li>
 *   <li>{@code bory.outbound.credentials.<credentialKey>}</li>
 *   <li>直接把 {@code credentialKey} 当作环境变量名查找（仅限大写环境变量命名，如
 *       {@code WECOM_CORP_SECRET}，避免读取任意 Spring 配置属性）</li>
 * </ol>
 *
 * <p>{@code credentialKey} 只允许字母、数字、下划线、点和横线；缺失、空白或非法键一律返回
 * {@code null}，由上层 {@code HmacSha256AuthStrategy} 与 WeCom 鉴权按既有口径 fail-closed
 * （抛 {@link IllegalStateException}），不会裸发请求。
 * 需要 Vault/KMS 等其它来源时，部署侧注册自己的 {@code CredentialResolver} bean 即可覆盖默认实现。
 *
 * @author bory
 */
public class EnvironmentCredentialResolver implements CredentialResolver
{
    private static final Logger log = LoggerFactory.getLogger(EnvironmentCredentialResolver.class);

    /** 凭据配置命名空间：独立于 OutboundProperties 绑定键，避免新增绑定字段破坏 P-07 契约 */
    private static final String CREDENTIAL_PREFIX = "bory.outbound.credentials.";

    /** 安全字符白名单：只允许字母数字下划线点横线 */
    private static final Pattern SAFE_KEY = Pattern.compile("[A-Za-z0-9_.-]+");

    /** 直接 env 兜底仅允许大写环境变量命名，禁止按任意 Spring 属性名读取配置 */
    private static final Pattern DIRECT_ENV_KEY = Pattern.compile("[A-Z][A-Z0-9_]*");

    private final Environment environment;

    public EnvironmentCredentialResolver(Environment environment)
    {
        this.environment = Objects.requireNonNull(environment, "environment");
    }

    @Override
    public String resolve(String tenantId, String credentialKey)
    {
        if (credentialKey == null)
        {
            return null;
        }
        String key = credentialKey.trim();
        if (key.isEmpty())
        {
            return null;
        }
        if (!SAFE_KEY.matcher(key).matches())
        {
            // 只提示非法，不打印凭据值与原始键内容，避免把调用方传入内容带进日志
            log.warn("拒绝解析非法凭据引用键：仅允许字母、数字、下划线、点和横线");
            return null;
        }

        String value = null;
        String tenant = tenantId == null ? null : tenantId.trim();
        if (tenant != null && !tenant.isEmpty())
        {
            value = environment.getProperty(CREDENTIAL_PREFIX + tenant + "." + key);
        }
        if (isBlank(value))
        {
            value = environment.getProperty(CREDENTIAL_PREFIX + key);
        }
        if (isBlank(value) && DIRECT_ENV_KEY.matcher(key).matches())
        {
            // 直接作为环境变量名查找（如 WECOM_CORP_SECRET）；带点/小写的配置键只能走命名空间
            value = environment.getProperty(key);
        }
        return isBlank(value) ? null : value;
    }

    private static boolean isBlank(String value)
    {
        return value == null || value.isBlank();
    }
}
