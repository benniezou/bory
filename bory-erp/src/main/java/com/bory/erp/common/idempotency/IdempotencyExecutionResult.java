package com.bory.erp.common.idempotency;

public record IdempotencyExecutionResult<T>(
        boolean replayed,
        String status,
        String responseCode,
        String responseSummary,
        T data)
{
}
