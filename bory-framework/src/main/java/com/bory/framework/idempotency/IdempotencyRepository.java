package com.bory.framework.idempotency;

/**
 * 业务幂等状态持久化端口：为单机重启后的完成态回放、请求摘要校验、在途租约接管与分批清理提供原子条件操作。
 *
 * @author bory
 */
public interface IdempotencyRepository
{
    /** 查询未过期记录；无记录或已过期返回 null */
    IdempotencyRecord findActive(String stateKey, long nowMillis);

    /**
     * 原子抢占状态键：不存在或留存过期则写入；FAILED 或租约过期的 IN_PROGRESS 且请求摘要一致时可接管；
     * 其余未过期已存在返回 false。
     */
    boolean tryStart(String stateKey, IdempotencyRecord record, long nowMillis);

    /**
     * 仅当记录仍为未过期 IN_PROGRESS、租约有效且令牌匹配时更新为 COMPLETED。
     */
    boolean markCompleted(String stateKey, String token, IdempotencyRecord completed, long nowMillis);

    /**
     * 仅当记录仍为 IN_PROGRESS 且令牌匹配时标记 FAILED / RELEASED，允许同摘要重试。
     */
    boolean releaseIfInProgress(String stateKey, String token, long nowMillis);

    /** 回收租约已过期的 IN_PROGRESS 僵尸记录为 FAILED / LEASE_EXPIRED，返回更新行数 */
    int reclaimExpiredLeases(long nowMillis);

    /** 分批删除已过期的终态（COMPLETED / FAILED）记录，返回本批删除行数 */
    int deleteExpiredTerminal(long nowMillis, int limit);
}
