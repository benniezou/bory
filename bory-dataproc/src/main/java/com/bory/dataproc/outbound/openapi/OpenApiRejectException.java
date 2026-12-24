package com.bory.dataproc.outbound.openapi;

/**
 * 对外机器接入层（{@code /api/v1/outbound/**}）的拒绝原因。
 *
 * <p>为什么不用 {@code ServiceException}：本层的输出物是给机器读的 RFC 9457 problem+json，
 * 需要「HTTP 状态码 + 稳定错误码」两个字段；而后台运维端点走 {@code AjaxResult}，
 * 状态码恒为 200、错误码是 Integer。把两套口径混进同一个异常，最终总有一边在骗调用方
 * （对端按 429 做退避，收到 200 就会停止重试）。
 *
 * <p>错误码取值与交付契约 {@code api/docs/openapi.yaml} 的 {@code Problem.code} 枚举一致，
 * 新增码要同步改契约，不要让对端碰上没见过的值。
 *
 * @author bory
 */
public class OpenApiRejectException extends RuntimeException
{
    private static final long serialVersionUID = 1L;

    /** 鉴权类：租户或 key 缺失、不匹配、通道未开 */
    public static final String UNAUTHORIZED = "UNAUTHORIZED";

    /** 目标不在租户白名单，或命中保留网段 */
    public static final String TARGET_NOT_ALLOWED = "TARGET_NOT_ALLOWED";

    /** 待执行配额或本机限流窗口已满（对端应按 Retry-After 退避） */
    public static final String QUOTA_EXCEEDED = "QUOTA_EXCEEDED";

    /** 请求体超过落库上限 */
    public static final String PAYLOAD_TOO_LARGE = "PAYLOAD_TOO_LARGE";

    /** 参数形态非法（含缺 Idempotency-Key） */
    public static final String INVALID_REQUEST = "INVALID_REQUEST";

    /** 请求头本身不合法（值超长、含换行）；凭据类头由服务侧静默丢弃，不在此列 */
    public static final String HEADER_NOT_ALLOWED = "HEADER_NOT_ALLOWED";

    /** 任务不存在，或存在但不属于该租户（两者同码，避免探测他租户任务号） */
    public static final String TASK_NOT_FOUND = "TASK_NOT_FOUND";

    private final String code;

    private final int httpStatus;

    public OpenApiRejectException(String code, int httpStatus, String detail)
    {
        super(detail);
        this.code = code;
        this.httpStatus = httpStatus;
    }

    public String getCode()
    {
        return code;
    }

    public int getHttpStatus()
    {
        return httpStatus;
    }
}
