package com.bory.erp.common.idempotency;

public record IdempotencyCommand(
        String idemKey,
        String bizType,
        Long bizId,
        String requestHash,
        Long operatorId,
        long leaseSeconds,
        long ttlSeconds)
{
}
