package com.bory.erp.common.idempotency;

import java.time.Instant;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 幂等记录读写的事务边界：独立 Bean 以通过 Spring 代理生效，
 * 避免同类自调用导致 REQUIRES_NEW 静默失效。
 */
@Component
public class IdempotencyTxOperations
{
    private final IdempotencyRecordMapper mapper;

    public IdempotencyTxOperations(IdempotencyRecordMapper mapper)
    {
        this.mapper = mapper;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public boolean acquireLease(IdempotencyCommand cmd, Instant now, Instant lockedUntil, Instant expiresAt)
    {
        Long bizId = cmd.bizId() == null ? 0L : cmd.bizId();
        Long operatorId = cmd.operatorId() == null ? 0L : cmd.operatorId();
        try
        {
            if (mapper.insertInProgress(cmd.idemKey(), cmd.bizType(), bizId, cmd.requestHash(), lockedUntil,
                    expiresAt, operatorId, now) > 0)
            {
                return true;
            }
        }
        catch (DuplicateKeyException ignored)
        {
            // 主键冲突表示已有记录，转读现有状态判断回放、等待或接管
        }
        IdempotencyRecord existing = mapper.findByKey(cmd.idemKey());
        if (existing == null)
        {
            return false;
        }
        verifyRequestHash(cmd.requestHash(), existing);
        if ("COMPLETED".equals(existing.status()))
        {
            return false;
        }
        if ("FAILED".equals(existing.status()))
        {
            return mapper.takeoverRecord(cmd.idemKey(), cmd.requestHash(), "FAILED", now, lockedUntil, expiresAt,
                    operatorId, now) > 0;
        }
        if ("IN_PROGRESS".equals(existing.status()) && existing.lockedUntil() != null
                && !existing.lockedUntil().isAfter(now))
        {
            return mapper.takeoverRecord(cmd.idemKey(), cmd.requestHash(), "IN_PROGRESS", now, lockedUntil,
                    expiresAt, operatorId, now) > 0;
        }
        return false;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void markCompleted(String idemKey, String responseCode, String responseSummary, Instant now)
    {
        mapper.markCompleted(idemKey, responseCode, responseSummary, now);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void markFailed(String idemKey, String responseCode, String responseSummary, Instant now)
    {
        mapper.markFailed(idemKey, responseCode, responseSummary, now);
    }

    private static void verifyRequestHash(String requestHash, IdempotencyRecord existing)
    {
        if (existing.requestHash() == null || !existing.requestHash().equals(requestHash))
        {
            throw new IdempotencyConflictException("IDEM_HASH_MISMATCH", "幂等键已被不同请求参数占用");
        }
    }
}
