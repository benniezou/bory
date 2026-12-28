package com.bory.erp.common.idempotency;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 单机幂等执行模板：基于 erp_idempotency_record 实现首次抢占、冲突判断、
 * 租约接管、同 Key 错参校验、完成回放与异常释放。
 *
 * <p>幂等状态写操作在独立 REQUIRES_NEW 事务内提交，与业务动作的事务分离；
 * 调用方应在业务事务之外调用 {@link #execute}，由业务动作自行负责其事务边界。</p>
 */
@Component
public class IdempotencyExecutor
{
    private static final Logger log = LoggerFactory.getLogger(IdempotencyExecutor.class);

    private static final int MAX_SUMMARY_LENGTH = 500;

    private final IdempotencyRecordMapper mapper;

    private final IdempotencyTxOperations txOperations;

    private final Clock clock;

    public IdempotencyExecutor(IdempotencyRecordMapper mapper)
    {
        this(mapper, new IdempotencyTxOperations(mapper), Clock.systemUTC());
    }

    public IdempotencyExecutor(IdempotencyRecordMapper mapper, Clock clock)
    {
        this(mapper, new IdempotencyTxOperations(mapper), clock);
    }

    @Autowired
    public IdempotencyExecutor(IdempotencyRecordMapper mapper, IdempotencyTxOperations txOperations)
    {
        this(mapper, txOperations, Clock.systemUTC());
    }

    public IdempotencyExecutor(IdempotencyRecordMapper mapper, IdempotencyTxOperations txOperations, Clock clock)
    {
        this.mapper = Objects.requireNonNull(mapper, "IdempotencyRecordMapper 不能为空");
        this.txOperations = Objects.requireNonNull(txOperations, "IdempotencyTxOperations 不能为空");
        this.clock = Objects.requireNonNull(clock, "Clock 不能为空");
    }

    public <T> IdempotencyExecutionResult<T> execute(IdempotencyCommand cmd, Supplier<T> businessAction,
            Function<T, String> summaryExtractor)
    {
        validateCommand(cmd);
        Instant now = clock.instant();
        Instant lockedUntil = now.plusSeconds(cmd.leaseSeconds());
        Instant expiresAt = now.plusSeconds(cmd.ttlSeconds());
        boolean acquired = acquireLease(cmd, now, lockedUntil, expiresAt);
        if (!acquired)
        {
            IdempotencyRecord existing = mapper.findByKey(cmd.idemKey());
            if (existing == null)
            {
                throw new IdempotencyConflictException("IDEM_RETRY", "幂等状态瞬时变更，请稍后重试");
            }
            verifyRequestHash(cmd.requestHash(), existing);
            if ("COMPLETED".equals(existing.status()))
            {
                return new IdempotencyExecutionResult<>(true, existing.status(), existing.responseCode(),
                        existing.responseSummary(), null);
            }
            if ("IN_PROGRESS".equals(existing.status()) && existing.lockedUntil() != null
                    && existing.lockedUntil().isAfter(now))
            {
                throw new IdempotencyConflictException("BIZ_PROCESSING", "相同单据正在处理中，请勿重复提交");
            }
            throw new IdempotencyConflictException("IDEM_TAKEOVER_FAILED", "未能接管幂等租约，请稍后重试");
        }
        try
        {
            T data = businessAction.get();
            String summary = truncateSummary(summaryExtractor != null ? summaryExtractor.apply(data) : "OK");
            markCompletedSafely(cmd.idemKey(), "SUCCESS", summary);
            return new IdempotencyExecutionResult<>(false, "COMPLETED", "SUCCESS", summary, data);
        }
        catch (RuntimeException ex)
        {
            String message = truncateSummary(ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName());
            markFailedSafely(cmd.idemKey(), "BIZ_ERROR", message);
            throw ex;
        }
    }

    boolean acquireLease(IdempotencyCommand cmd, Instant now, Instant lockedUntil, Instant expiresAt)
    {
        return txOperations.acquireLease(cmd, now, lockedUntil, expiresAt);
    }

    private void markCompletedSafely(String idemKey, String responseCode, String responseSummary)
    {
        txOperations.markCompleted(idemKey, responseCode, responseSummary, clock.instant());
    }

    private void markFailedSafely(String idemKey, String responseCode, String responseSummary)
    {
        try
        {
            txOperations.markFailed(idemKey, responseCode, responseSummary, clock.instant());
        }
        catch (RuntimeException ex)
        {
            log.error("释放幂等记录失败 idemKey={}", idemKey, ex);
        }
    }

    private static void validateCommand(IdempotencyCommand cmd)
    {
        Objects.requireNonNull(cmd, "IdempotencyCommand 不能为空");
        if (cmd.idemKey() == null || cmd.idemKey().isBlank())
        {
            throw new IllegalArgumentException("idemKey 不能为空");
        }
        if (cmd.bizType() == null || cmd.bizType().isBlank())
        {
            throw new IllegalArgumentException("bizType 不能为空");
        }
        if (cmd.requestHash() == null || cmd.requestHash().isBlank())
        {
            throw new IllegalArgumentException("requestHash 不能为空");
        }
        if (cmd.leaseSeconds() <= 0 || cmd.ttlSeconds() <= 0)
        {
            throw new IllegalArgumentException("leaseSeconds 与 ttlSeconds 必须大于 0");
        }
    }

    private static void verifyRequestHash(String requestHash, IdempotencyRecord existing)
    {
        if (existing.requestHash() == null || !existing.requestHash().equals(requestHash))
        {
            throw new IdempotencyConflictException("IDEM_HASH_MISMATCH", "幂等键已被不同请求参数占用");
        }
    }

    private static String truncateSummary(String summary)
    {
        if (summary == null)
        {
            return null;
        }
        return summary.length() > MAX_SUMMARY_LENGTH ? summary.substring(0, MAX_SUMMARY_LENGTH) : summary;
    }
}
