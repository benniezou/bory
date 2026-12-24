package com.bory.dataproc.outbound.domain;

/**
 * 一次外呼的结局。异常分类、重试策略、监控标签三处的公共契约。
 *
 * <p>不用 success/failure 两值：排障时要区分「上游超时」「被自己舱壁拒」「目标地址非法」
 * 「熔断打开」，这四类的处置完全不同，压成失败率就永远分不清。
 * HTTP_408 / HTTP_429 / HTTP_5XX 单列，是因为重试语义不同：408 立即可重试、
 * 429 要读 Retry-After、5xx 走指数退避。
 *
 * @author bory
 */
public enum OutboundOutcome
{
    /** 2xx 且响应体完整 */
    OK,
    /** 其它 4xx（400/401/403/404/405/409/422…），通常是配置或参数问题 */
    HTTP_ERROR,
    /** 408，对端自己说超时，可立即重试 */
    HTTP_408,
    /** 429，限流，优先按 Retry-After 调度 */
    HTTP_429,
    /** 5xx，对端抖动 */
    HTTP_5XX,
    /** 3xx。动态目标禁止自动跟随（302 可绕过 SSRF 校验跳到内网） */
    REDIRECT_NOT_FOLLOWED,
    /** 单次超时预算耗尽 */
    TIMEOUT,
    /** 建连失败（拒绝连接、TLS 握手失败等） */
    CONNECT_FAILED,
    /** 域名解析失败 */
    DNS_BLOCKED,
    /** 目标被策略拒绝：内网地址、非白名单协议/端口、租户白名单未命中 */
    FORBIDDEN_TARGET,
    /** 2xx 但响应体被截断，不能当成功 */
    RESPONSE_TRUNCATED,
    /** 响应体或请求体超过上限 */
    TOO_LARGE,
    /** 被本地舱壁/全局闸门拒绝，不是目标的错 */
    REJECTED_BULKHEAD,
    /** 熔断打开，快速失败 */
    CIRCUIT_OPEN,
    /** 线程被中断（优雅停机） */
    INTERRUPTED,
    /** 企业微信 40014/42001：access_token 非法或过期，需失效缓存并重取 */
    WECOM_TOKEN_INVALID,
    /** 企业微信 45009：接口调用频率超限，走退避队列 */
    WECOM_RATE_LIMITED,
    /** 企业微信 -1：系统繁忙，有限重试 */
    WECOM_BUSY,
    /** 未归类异常 */
    UNKNOWN;

    /** 网络层类失败：值得重试，且与对端状态无关 */
    public boolean isTransientTransportFailure()
    {
        return this == TIMEOUT || this == CONNECT_FAILED;
    }

    /** 安全类拒绝：重试一万次也还是被拒，必须永久失败 */
    public boolean isPolicyRejection()
    {
        return this == FORBIDDEN_TARGET || this == DNS_BLOCKED || this == REDIRECT_NOT_FOLLOWED;
    }
}
