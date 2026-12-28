package com.bory.framework.idempotency;

import java.util.Objects;

/**
 * 业务幂等状态记录：承载 IN_PROGRESS / COMPLETED / FAILED 三态、请求摘要、处理租约与结果留存。
 *
 * <p>租约 {@code lockedUntilEpochMs} 防止半截报错导致 IN_PROGRESS 永久锁死；留存
 * {@code expiresAtEpochMs} 决定记录何时可被清理。{@code token} 为持有者栅栏令牌，
 * {@code requestHash} 防止同一幂等键被不同参数复用；扩展列保存精确响应快照用于回放。</p>
 *
 * @author bory
 */
public record IdempotencyRecord(String status, String token, String requestHash, String bizType, long bizId,
        Integer httpStatus, String responseCode, String responseSummary, String responseJson,
        long lockedUntilEpochMs, long expiresAtEpochMs, long createdBy, long createdAtEpochMs,
        long updatedAtEpochMs)
{
    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";

    public static final String STATUS_COMPLETED = "COMPLETED";

    public static final String STATUS_FAILED = "FAILED";

    public static final String CODE_RELEASED = "RELEASED";

    public static final String CODE_LEASE_EXPIRED = "LEASE_EXPIRED";

    public static IdempotencyRecord inProgress(String token, String requestHash, String bizType, long bizId,
            long createdBy, long now)
    {
        return new IdempotencyRecord(STATUS_IN_PROGRESS, token,
                Objects.requireNonNullElse(requestHash, ""),
                Objects.requireNonNullElse(bizType, ""), bizId, null, null, null, null,
                now, now, createdBy, now, now);
    }

    public static IdempotencyRecord inProgress(String token, long now)
    {
        return inProgress(token, "", "", 0L, 0L, now);
    }

    public static IdempotencyRecord completed(String token, String requestHash, Integer httpStatus,
            String responseJson, long now)
    {
        String code = httpStatus == null ? null : String.valueOf(httpStatus);
        return new IdempotencyRecord(STATUS_COMPLETED, token,
                Objects.requireNonNullElse(requestHash, ""), "", 0L, httpStatus, code, null, responseJson,
                now, now, 0L, now, now);
    }

    public static IdempotencyRecord completed(String token, Integer httpStatus, String responseJson, long now)
    {
        return completed(token, "", httpStatus, responseJson, now);
    }

    public IdempotencyRecord scheduledAt(long lockedUntilEpochMs, long expiresAtEpochMs, long updatedAtEpochMs)
    {
        return new IdempotencyRecord(status, token, requestHash, bizType, bizId, httpStatus, responseCode,
                responseSummary, responseJson, lockedUntilEpochMs, expiresAtEpochMs, createdBy, createdAtEpochMs,
                updatedAtEpochMs);
    }

    public IdempotencyRecord completedAt(long now, long expiresAtEpochMs, Integer httpStatus,
            String responseCode, String responseSummary, String responseJson)
    {
        return new IdempotencyRecord(STATUS_COMPLETED, token, requestHash, bizType, bizId, httpStatus,
                responseCode, responseSummary, responseJson, now, expiresAtEpochMs, createdBy, createdAtEpochMs,
                now);
    }

    public IdempotencyRecord failedAt(long now, String responseCode)
    {
        return new IdempotencyRecord(STATUS_FAILED, token, requestHash, bizType, bizId, httpStatus,
                responseCode, responseSummary, responseJson, now, expiresAtEpochMs, createdBy, createdAtEpochMs,
                now);
    }

    public boolean isInProgress()
    {
        return STATUS_IN_PROGRESS.equals(status);
    }

    public boolean isCompleted()
    {
        return STATUS_COMPLETED.equals(status);
    }

    public boolean isFailed()
    {
        return STATUS_FAILED.equals(status);
    }
}
