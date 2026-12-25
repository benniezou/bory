package com.bory.dataproc.outbound.domain;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 内部执行模型：只在 facade / scheduler / executor 之间传递，绝不直接当 {@code @RequestBody}。
 *
 * <p>方法用字符串而不是 Spring 的 {@code HttpMethod}：dataproc 不引 web 层依赖，
 * 且落库列本来就是 VARCHAR(8)。
 *
 * @param url           完整目标地址
 * @param method        HTTP 方法（大写）
 * @param headers       请求头，凭据类头由服务端注入，这里不收
 * @param queryParams   结构化查询参数（数组值逐个展开）
 * @param body          请求体；null 表示无体
 * @param timeout       单次超时预算，执行前会被夹到 [200ms, http.read-ceiling]
 * @param authType      鉴权策略类型（如 HMAC_SHA256）；null 表示无鉴权
 * @param credentialKey 凭据引用键（不是凭据本身）
 * @param tenantId      租户标识；由任务行回填，用于凭据解析与多租户隔离
 * @author bory
 */
public record OutboundRequest(String url, String method, Map<String, String> headers,
                              Map<String, Object> queryParams, Object body, Duration timeout,
                              String authType, String credentialKey, String tenantId)
{
    /** 允许的方法集合（与 policy.allowed-methods 默认值一致） */
    public static final Set<String> SUPPORTED_METHODS = Set.of("GET", "POST", "PUT", "PATCH", "DELETE");

    /** 兼容旧构造入口：未携带租户（仅用于无鉴权/测试场景） */
    public OutboundRequest(String url, String method, Map<String, String> headers,
                           Map<String, Object> queryParams, Object body, Duration timeout,
                           String authType, String credentialKey)
    {
        this(url, method, headers, queryParams, body, timeout, authType, credentialKey, null);
    }

    public OutboundRequest
    {
        if (url == null || url.isBlank())
        {
            throw new IllegalArgumentException("url 不能为空");
        }
        if (method == null || !SUPPORTED_METHODS.contains(method.trim().toUpperCase()))
        {
            throw new IllegalArgumentException("method 非法: " + method);
        }
        if (timeout == null || timeout.isZero() || timeout.isNegative())
        {
            // 只挡「零/负预算」这种必然立即超时的输入；上限由执行器夹
            throw new IllegalArgumentException("timeout 必须为正");
        }
        method = method.trim().toUpperCase();
        headers = headers == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(headers));
        queryParams = queryParams == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(queryParams));
        tenantId = tenantId == null || tenantId.isBlank() ? null : tenantId.trim();
    }

    public boolean hasBody()
    {
        return body != null;
    }

    /** 换预算但不丢鉴权/租户：401 恰是重试最常见的原因，只换超时把策略丢掉是坑 */
    public OutboundRequest withTimeout(Duration newTimeout)
    {
        return new OutboundRequest(url, method, headers, queryParams, body, newTimeout, authType, credentialKey, tenantId);
    }

    /** 只覆盖幂等/链路字段用的构造入口（落库时补齐） */
    public OutboundRequest withAuth(String newAuthType, String newCredentialKey)
    {
        return new OutboundRequest(url, method, headers, queryParams, body, timeout, newAuthType, newCredentialKey, tenantId);
    }
}
