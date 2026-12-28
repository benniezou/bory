package com.bory.erp.common.idempotency;

import java.time.Instant;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface IdempotencyRecordMapper
{
    IdempotencyRecord findByKey(@Param("idemKey") String idemKey);

    int insertInProgress(
            @Param("idemKey") String idemKey,
            @Param("bizType") String bizType,
            @Param("bizId") Long bizId,
            @Param("requestHash") String requestHash,
            @Param("lockedUntil") Instant lockedUntil,
            @Param("expiresAt") Instant expiresAt,
            @Param("operatorId") Long operatorId,
            @Param("now") Instant now);

    int takeoverRecord(
            @Param("idemKey") String idemKey,
            @Param("requestHash") String requestHash,
            @Param("expectedStatus") String expectedStatus,
            @Param("lockedBefore") Instant lockedBefore,
            @Param("newLockedUntil") Instant newLockedUntil,
            @Param("newExpiresAt") Instant newExpiresAt,
            @Param("operatorId") Long operatorId,
            @Param("now") Instant now);

    int markCompleted(
            @Param("idemKey") String idemKey,
            @Param("responseCode") String responseCode,
            @Param("responseSummary") String responseSummary,
            @Param("now") Instant now);

    int markFailed(
            @Param("idemKey") String idemKey,
            @Param("responseCode") String responseCode,
            @Param("responseSummary") String responseSummary,
            @Param("now") Instant now);
}
