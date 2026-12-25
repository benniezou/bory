package com.bory.dataproc.outbound.openapi;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.bory.common.exception.ServiceException;

/**
 * 把投递阶段的内部异常翻译成对外错误码。
 *
 * <p>服务层的拒绝文案里带着机器可读的策略码（{@code 目标地址被策略拒绝[HOST_NOT_ALLOWED]…}），
 * 这是 P-06 就定下的形态。翻译集中在这里，是为了让「新增一种策略码」只需要改一处，
 * 而不是每个调用方各自 contains 一遍 —— 各自解析的结果一定是几套互相矛盾的 HTTP 状态码。
 *
 * <p>翻译不到的一律落 {@code INVALID_REQUEST}（400）而不是 500：调用方拿到 500 会以为是
 * 网关故障并无限重试，拿到 400 才知道是自己这条请求的问题。
 *
 * @author bory
 */
public final class OutboundOpenApiErrors
{
    /** 通道未启用（区别于鉴权失败：这是部署状态，不是调用方凭证问题） */
    public static final String GATEWAY_DISABLED = "GATEWAY_DISABLED";

    /** 网关自身不可用（库时钟取不到等），对端应退避后重试 */
    public static final String GATEWAY_UNAVAILABLE = "GATEWAY_UNAVAILABLE";

    /**
     * 调用方自己就能改掉的形态问题（400）。
     *
     * <p>剩下的策略码都属于「这个目标不让去」：{@code HOST_NOT_ALLOWED}、{@code TENANT_NOT_CONFIGURED}
     * 与地址层的 {@code TARGET_*}（由 {@code UrlSecurityValidator} 加前缀而来）——对端改报文没用，
     * 要么换地址要么让运维登记白名单，所以是 403 而不是 400。
     */
    private static final Set<String> CALLER_CODES = Set.of("TENANT_MISSING", "METHOD_MISSING",
            "METHOD_NOT_ALLOWED", "URL_MALFORMED", "URL_BLANK", "URL_TOO_LONG");

    private static final Pattern BRACKET_CODE = Pattern.compile("\\[([A-Za-z0-9_]+)]");

    private OutboundOpenApiErrors()
    {
    }

    /**
     * 投递/执行阶段抛出的异常 -> 对外拒绝。
     *
     * @param fallback 无法归类时使用的码（同步端点用 502，异步投递用 400）
     */
    public static OpenApiRejectException from(Throwable t, String fallback, int fallbackStatus)
    {
        if (t instanceof OpenApiRejectException direct)
        {
            return direct;
        }
        String message = t instanceof ServiceException || t instanceof IllegalArgumentException
                ? String.valueOf(t.getMessage()) : "";
        if (message.isBlank())
        {
            return new OpenApiRejectException(fallback, fallbackStatus, "请求未能受理");
        }
        String lower = message.toLowerCase(Locale.ROOT);
        Matcher m = BRACKET_CODE.matcher(message);
        while (m.find())
        {
            // 地址层校验会把原始码加 TARGET_ 前缀，剥掉再分类，否则同一条「URL 过长」在两处给出不同状态码
            String code = m.group(1).toUpperCase(Locale.ROOT).replaceFirst("^TARGET_", "");
            if (CALLER_CODES.contains(code))
            {
                return new OpenApiRejectException(OpenApiRejectException.INVALID_REQUEST, 400,
                        "请求参数不被允许[" + m.group(1) + "]");
            }
            if ("HOST_NOT_ALLOWED".equals(code) || "TENANT_NOT_CONFIGURED".equals(code))
            {
                return new OpenApiRejectException(OpenApiRejectException.TARGET_NOT_ALLOWED, 403,
                        "目标地址不在租户白名单[" + m.group(1) + "]");
            }
            if (m.group(1).toUpperCase(Locale.ROOT).startsWith("TARGET_"))
            {
                return new OpenApiRejectException(OpenApiRejectException.TARGET_NOT_ALLOWED, 403,
                        "目标地址被安全校验拒绝[" + m.group(1) + "]");
            }
        }
        if (lower.contains("上限") && lower.contains("字节"))
        {
            return new OpenApiRejectException(OpenApiRejectException.PAYLOAD_TOO_LARGE, 413,
                    "请求体超过落库上限");
        }
        if (lower.contains("未完成外呼任务"))
        {
            return new OpenApiRejectException(OpenApiRejectException.QUOTA_EXCEEDED, 429,
                    "该租户未完成的外呼任务已达上限");
        }
        if (lower.contains("并发已达上限"))
        {
            return new OpenApiRejectException(OpenApiRejectException.QUOTA_EXCEEDED, 429,
                    "该租户同步外呼并发已达上限");
        }
        if (lower.contains("数据库时钟"))
        {
            return new OpenApiRejectException(GATEWAY_UNAVAILABLE, 503, "网关暂时不可用，请稍后重试");
        }
        if (lower.contains("请求头含换行") || lower.contains("请求头值过长"))
        {
            return new OpenApiRejectException(OpenApiRejectException.HEADER_NOT_ALLOWED, 400,
                    "请求头不合法（凭据只能由服务端注入）");
        }
        return new OpenApiRejectException(fallback, fallbackStatus, "请求参数不合法");
    }
}
