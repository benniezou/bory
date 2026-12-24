package com.bory.dataproc.outbound.domain;

import java.util.List;
import java.util.Map;

/**
 * 单次外呼的标准化回执。
 *
 * <p>三处刻意的收紧：{@code success} 等价于「2xx 且未截断」（半截 JSON 不能当完整报文）；
 * {@code errorCode} 机器可读、{@code errorMessage} 是脱敏文案，回执里绝不出现内网 IP、
 * DNS 细节或异常堆栈。
 *
 * @author bory
 */
public record OutboundResult(boolean success, OutboundOutcome outcome, int statusCode,
                             Map<String, String> headers, String body, int responseBytes,
                             boolean truncated, long costMillis, String errorCode, String errorMessage)
{
    public OutboundResult
    {
        headers = headers == null ? Map.of() : Map.copyOf(headers);
    }

    public static OutboundResult ok(int statusCode, Map<String, String> headers, String body,
                                   int responseBytes, boolean truncated, long costMillis)
    {
        return new OutboundResult(!truncated, truncated ? OutboundOutcome.RESPONSE_TRUNCATED : OutboundOutcome.OK,
                statusCode, headers, body, responseBytes, truncated, costMillis, null, null);
    }

    /** 未拿到有效上游响应（超时 / 连接失败 / 策略拒绝 / 本地拒绝） */
    public static OutboundResult fail(OutboundOutcome outcome, int syntheticStatusCode,
                                     String errorCode, String sanitizedMessage, long costMillis)
    {
        return new OutboundResult(false, outcome, syntheticStatusCode, Map.of(), null, 0, false, costMillis,
                errorCode == null ? outcome.name() : errorCode, sanitizedMessage);
    }

    public static OutboundResult of(OutboundOutcome outcome, int statusCode, String sanitizedMessage)
    {
        return fail(outcome, statusCode, outcome.name(), sanitizedMessage, 0L);
    }

    /** 是否值得重试：只有「对端抖动」和「网络层抖动」两类，4xx 是配置问题 */
    public boolean retryable()
    {
        return switch (outcome)
        {
            case TIMEOUT, CONNECT_FAILED, HTTP_408, HTTP_429, HTTP_5XX, RESPONSE_TRUNCATED,
                 WECOM_TOKEN_INVALID, WECOM_RATE_LIMITED, WECOM_BUSY -> true;
            default -> false;
        };
    }

    /** 便于日志/审计的单行摘要（不含 body） */
    public String summarize()
    {
        return "%s status=%d outcome=%s cost=%dms bytes=%d truncated=%s"
                .formatted(success ? "OK" : "FAIL", statusCode, outcome, costMillis, responseBytes, truncated);
    }

    public List<String> headerValues(String name)
    {
        String v = headers.get(name);
        return v == null ? List.of() : List.of(v.split(","));
    }
}
