package com.bory.erp.common.idempotency;

import java.time.Instant;

public record IdempotencyRecord(
        String idemKey,
        String bizType,
        Long bizId,
        String requestHash,
        String status,
        String responseCode,
        String responseSummary,
        Instant lockedUntil,
        Instant expiresAt)
{
}
