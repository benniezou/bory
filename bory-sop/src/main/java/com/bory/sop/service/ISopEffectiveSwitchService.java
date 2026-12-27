package com.bory.sop.service;

/**
 * T2 到期切换 + T3 签收过期消费（§6.2/§6.3）：定时任务幂等可重复执行。
 */
public interface ISopEffectiveSwitchService
{
    /** SCHEDULED→EFFECTIVE（区间覆盖 now；顶替原 EFFECTIVE，同 T1 步骤 8 语义）。返回处理行数。 */
    int switchDueScheduled();

    /** EFFECTIVE 自然到期→SUPERSEDED（指针置空；签收过期异步）。返回处理行数。 */
    int expireNaturalVersions();

    /** T3：按版本分批置 EXPIRED（LIMIT 500 循环）。返回过期行数。 */
    int consumeAckExpire(Long versionId, String reason);

    /** T3 兜底扫描：版本已失效但仍有未过期签收 → 分批过期。返回处理版本数。 */
    int sweepStaleAcks();
}
