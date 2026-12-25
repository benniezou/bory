package com.bory.dataproc.outbound.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dataproc.outbound.domain.ApiOutboundTask;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.Date;
import java.util.List;

/**
 * 外呼任务 Mapper：状态机的全部转移都在这里，是「MySQL 9.7 可执行」的唯一口径。
 *
 * <p>P-06 修正（原实现是 PostgreSQL 专属 SQL，MySQL 直接跑不起来）：
 * <ol>
 *   <li>去掉 {@code make_interval} / {@code INSERT ... RETURNING} / {@code UPDATE ... FROM}；
 *       时间一律由 DB 时钟 {@code NOW(3)} 取得后在 Java 侧做 Duration 加减再参数绑定 ——
 *       MySQL 的 {@code DATE_ADD} 与 H2 的 {@code DATEADD} 不兼容，而
 *       「同一次领取共用一个 DB 时刻」本来就是我们要的语义；</li>
 *   <li>领取改成三段：<b>①候选 SELECT</b> → <b>②条件 UPDATE 抢租约（带状态与到期时间双条件）</b>
 *       → 提交后才发 HTTP。行锁只在这条 UPDATE 上持几十毫秒，不跨网络；
 *       抢不到（影响行数 0）就是别人拿走了，直接跳过；</li>
 *   <li>结果写入一律带 fencing：{@code WHERE task_id=? AND status='RUNNING' AND lease_token=?}，
 *       影响行数 0 表示租约已被接管，本次结果作废。</li>
 * </ol>
 *
 * @author bory
 */
public interface ApiOutboundTaskMapper extends BaseMapper<ApiOutboundTask>
{
    /** 集群统一时钟：所有退避、租约、清理边界都以它为准，不用应用时钟（多节点会漂 8 小时） */
    @Select("SELECT NOW(3)")
    Date selectDbNow();

    /** 领取第 ① 段：到期候选（不加 FOR UPDATE —— 抢占靠第 ② 段的条件 UPDATE） */
    @Select("SELECT task_id FROM api_outbound_task"
            + " WHERE status IN ('PENDING', 'RETRY_WAIT')"
            + "   AND next_retry_time <= #{now,jdbcType=TIMESTAMP}"
            + " ORDER BY next_retry_time"
            + " LIMIT #{limit}")
    List<Long> selectDueCandidates(@Param("now") Date now, @Param("limit") int limit);

    /**
     * 领取第 ② 段：抢租约并 attempt_no 自增。
     *
     * <p>条件里带上 {@code status IN (...) AND next_retry_time <= now}，是为了让
     * 「候选查出来之后被人抢先」这件事体现在影响行数上，而不是靠锁。
     *
     * @return 1 表示本机拿到这条任务；0 表示别人已经拿走，调用方必须跳过
     */
    @Update("UPDATE api_outbound_task"
            + "   SET status = 'RUNNING', attempt_no = attempt_no + 1,"
            + "       lock_owner = #{workerId}, lease_token = #{leaseToken}, lock_until = #{leaseUntil,jdbcType=TIMESTAMP},"
            + "       update_by = 'SYSTEM', update_time = NOW(3)"
            + " WHERE task_id = #{taskId}"
            + "   AND status IN ('PENDING', 'RETRY_WAIT')"
            + "   AND next_retry_time <= #{now,jdbcType=TIMESTAMP}")
    int claimOne(@Param("taskId") Long taskId, @Param("workerId") String workerId,
                 @Param("leaseToken") String leaseToken, @Param("leaseUntil") Date leaseUntil,
                 @Param("now") Date now);

    /** 回读领取后的完整行（MySQL 无 RETURNING，第 ③ 段）。attempt_no 读的是刚自增的值 */
    @Select("SELECT * FROM api_outbound_task WHERE task_id = #{taskId}")
    ApiOutboundTask selectClaimed(@Param("taskId") Long taskId);

    /** 成功落点 */
    @Update("UPDATE api_outbound_task"
            + "   SET status = 'SUCCESS', lock_owner = NULL, lease_token = NULL, lock_until = NULL,"
            + "       last_status_code = #{statusCode}, last_outcome = #{outcome},"
            + "       last_error_code = NULL, last_error_msg = NULL,"
            + "       response_bytes = #{responseBytes}, response_truncated = #{truncated},"
            + "       duration_ms = #{durationMs}, update_by = 'SYSTEM', update_time = NOW(3)"
            + " WHERE task_id = #{taskId} AND status = 'RUNNING' AND lease_token = #{leaseToken}")
    int finishSuccess(@Param("taskId") Long taskId, @Param("leaseToken") String leaseToken,
                      @Param("statusCode") Integer statusCode, @Param("outcome") String outcome,
                      @Param("responseBytes") Integer responseBytes, @Param("truncated") Integer truncated,
                      @Param("durationMs") Integer durationMs);

    /** 永久失败（安全类拒绝、4xx、报文损坏）：不再重试，等人工处置 */
    @Update("UPDATE api_outbound_task"
            + "   SET status = 'FAILED_PERMANENT', lock_owner = NULL, lease_token = NULL, lock_until = NULL,"
            + "       last_status_code = #{statusCode}, last_outcome = #{outcome},"
            + "       last_error_code = #{errorCode}, last_error_msg = #{errorMsg},"
            + "       duration_ms = #{durationMs}, update_by = 'SYSTEM', update_time = NOW(3)"
            + " WHERE task_id = #{taskId} AND status = 'RUNNING' AND lease_token = #{leaseToken}")
    int finishPermanent(@Param("taskId") Long taskId, @Param("leaseToken") String leaseToken,
                        @Param("statusCode") Integer statusCode, @Param("outcome") String outcome,
                        @Param("errorCode") String errorCode, @Param("errorMsg") String errorMsg,
                        @Param("durationMs") Integer durationMs);

    /** 死信：有明确落点，不笼统写 FAILED（告警聚合与人工重推都以它为入口） */
    @Update("UPDATE api_outbound_task"
            + "   SET status = 'DEAD_LETTER', lock_owner = NULL, lease_token = NULL, lock_until = NULL,"
            + "       last_status_code = #{statusCode}, last_outcome = #{outcome},"
            + "       last_error_code = #{errorCode}, last_error_msg = #{errorMsg},"
            + "       duration_ms = #{durationMs}, update_by = 'SYSTEM', update_time = NOW(3)"
            + " WHERE task_id = #{taskId} AND status = 'RUNNING' AND lease_token = #{leaseToken}")
    int moveDeadLetter(@Param("taskId") Long taskId, @Param("leaseToken") String leaseToken,
                       @Param("statusCode") Integer statusCode, @Param("outcome") String outcome,
                       @Param("errorCode") String errorCode, @Param("errorMsg") String errorMsg,
                       @Param("durationMs") Integer durationMs);

    /** 可重试失败：回到 RETRY_WAIT，按退避推迟 next_retry_time */
    @Update("UPDATE api_outbound_task"
            + "   SET status = 'RETRY_WAIT', next_retry_time = #{nextRetryTime,jdbcType=TIMESTAMP},"
            + "       lock_owner = NULL, lease_token = NULL, lock_until = NULL,"
            + "       last_status_code = #{statusCode}, last_outcome = #{outcome},"
            + "       last_error_code = #{errorCode}, last_error_msg = #{errorMsg},"
            + "       last_retry_after_ms = #{retryAfterMs}, duration_ms = #{durationMs},"
            + "       update_by = 'SYSTEM', update_time = NOW(3)"
            + " WHERE task_id = #{taskId} AND status = 'RUNNING' AND lease_token = #{leaseToken}")
    int requeue(@Param("taskId") Long taskId, @Param("leaseToken") String leaseToken,
                @Param("nextRetryTime") Date nextRetryTime, @Param("statusCode") Integer statusCode,
                @Param("outcome") String outcome, @Param("errorCode") String errorCode,
                @Param("errorMsg") String errorMsg, @Param("retryAfterMs") Integer retryAfterMs,
                @Param("durationMs") Integer durationMs);

    /**
     * 本地限流退还：不是目标的错，把领取时自增的那次 attempt 退回去，
     * 否则一次高峰就能把正常任务打成 5 次失败送进 DLQ。
     */
    @Update("UPDATE api_outbound_task"
            + "   SET status = 'RETRY_WAIT', next_retry_time = #{nextRetryTime,jdbcType=TIMESTAMP},"
            + "       attempt_no = GREATEST(attempt_no - 1, 0),"
            + "       lock_owner = NULL, lease_token = NULL, lock_until = NULL,"
            + "       last_outcome = #{outcome}, last_error_code = #{errorCode}, last_error_msg = #{errorMsg},"
            + "       update_by = 'SYSTEM', update_time = NOW(3)"
            + " WHERE task_id = #{taskId} AND status = 'RUNNING' AND lease_token = #{leaseToken}")
    int requeueLocalThrottle(@Param("taskId") Long taskId, @Param("leaseToken") String leaseToken,
                            @Param("nextRetryTime") Date nextRetryTime, @Param("outcome") String outcome,
                            @Param("errorCode") String errorCode, @Param("errorMsg") String errorMsg);

    /** 租约回收：消费者崩溃或卡死后的自救。不加 fencing（清扫者本来就不是租约持有者） */
    @Update("UPDATE api_outbound_task"
            + "   SET status = 'RETRY_WAIT', next_retry_time = #{nextRetryTime,jdbcType=TIMESTAMP},"
            + "       attempt_no = GREATEST(attempt_no - 1, 0),"
            + "       lock_owner = NULL, lease_token = NULL, lock_until = NULL,"
            + "       last_outcome = 'INTERRUPTED', last_error_code = 'LEASE_EXPIRED',"
            + "       update_by = 'SYSTEM', update_time = NOW(3)"
            + " WHERE status = 'RUNNING' AND lock_until < #{now,jdbcType=TIMESTAMP}")
    int reclaimExpiredLeases(@Param("now") Date now, @Param("nextRetryTime") Date nextRetryTime);

    /** 人工重推：只允许从终态回到 PENDING，正在跑的行不许动 */
    @Update("UPDATE api_outbound_task"
            + "   SET status = 'PENDING', next_retry_time = #{now,jdbcType=TIMESTAMP},"
            + "       attempt_no = 0, lock_owner = NULL, lease_token = NULL, lock_until = NULL,"
            + "       last_status_code = NULL, last_outcome = NULL, last_error_code = NULL, last_error_msg = NULL,"
            + "       update_by = #{updateBy}, update_time = NOW(3)"
            + " WHERE task_id = #{taskId} AND status IN ('FAILED_PERMANENT', 'DEAD_LETTER', 'CANCELLED')")
    int requeueForReplay(@Param("taskId") Long taskId, @Param("now") Date now, @Param("updateBy") String updateBy);

    /** 运维取消：在途（RUNNING）不许直接取消，只能等租约结束，避免「已发出但被标记取消」 */
    @Update("UPDATE api_outbound_task"
            + "   SET status = 'CANCELLED', next_retry_time = #{now,jdbcType=TIMESTAMP},"
            + "       lock_owner = NULL, lease_token = NULL, lock_until = NULL,"
            + "       update_by = #{updateBy}, update_time = NOW(3)"
            + " WHERE task_id = #{taskId} AND status IN ('PENDING', 'RETRY_WAIT')")
    int cancelTask(@Param("taskId") Long taskId, @Param("now") Date now, @Param("updateBy") String updateBy);

    /**
     * 幂等回读：仅在幂等窗口内命中（create_time >= cutoff），命中即返回原任务，绝不新建一条然后重复打对端。
     * cutoff 由调用方用 DB 时钟与 idempotencyWindow 计算，避免多节点应用时钟漂移。
     */
    @Select("SELECT * FROM api_outbound_task"
            + " WHERE tenant_id = #{tenantId} AND idempotency_key = #{idempotencyKey}"
            + "   AND create_time >= #{cutoff,jdbcType=TIMESTAMP}"
            + " ORDER BY task_id LIMIT 1")
    ApiOutboundTask selectByIdempotencyKey(@Param("tenantId") String tenantId,
                                           @Param("idempotencyKey") String idempotencyKey,
                                           @Param("cutoff") Date cutoff);

    /**
     * 唯一键冲突后的当前读回读：事务快照可能看不到并发事务刚提交的幂等行，
     * 必须用锁定读绕过快照，否则会把自己的重复提交误判成异常。
     */
    @Select("SELECT * FROM api_outbound_task"
            + " WHERE tenant_id = #{tenantId} AND idempotency_key = #{idempotencyKey}"
            + "   AND create_time >= #{cutoff,jdbcType=TIMESTAMP} FOR UPDATE")
    ApiOutboundTask selectByIdempotencyKeyForUpdate(@Param("tenantId") String tenantId,
                                                    @Param("idempotencyKey") String idempotencyKey,
                                                    @Param("cutoff") Date cutoff);

    /**
     * 幂等窗口外释放旧键：把 create_time 早于 cutoff 的旧行 idempotency_key 置 NULL，
     * 允许同一业务键在窗口过期后重新投递（唯一索引仍由数据库兜底）。
     */
    @Update("UPDATE api_outbound_task"
            + "   SET idempotency_key = NULL, update_by = 'SYSTEM', update_time = NOW(3)"
            + " WHERE tenant_id = #{tenantId} AND idempotency_key = #{idempotencyKey}"
            + "   AND create_time < #{cutoff,jdbcType=TIMESTAMP}")
    int releaseExpiredIdempotencyKey(@Param("tenantId") String tenantId,
                                     @Param("idempotencyKey") String idempotencyKey,
                                     @Param("cutoff") Date cutoff);

    /** 配额观测：该租户当前未完成任务数 */
    @Select("SELECT COUNT(1) FROM api_outbound_task"
            + " WHERE tenant_id = #{tenantId} AND status IN ('PENDING', 'RUNNING', 'RETRY_WAIT')")
    int countUnfinished(@Param("tenantId") String tenantId);

    /** 归档清理第 ① 步：按 DB 时钟挑出可清的 SUCCESS（DEAD_LETTER/FAILED_PERMANENT 留给人工） */
    @Select("SELECT task_id FROM api_outbound_task"
            + " WHERE status = 'SUCCESS' AND create_time < #{cutoff,jdbcType=TIMESTAMP}"
            + " ORDER BY create_time LIMIT #{limit}")
    List<Long> selectArchivableTaskIds(@Param("cutoff") Date cutoff, @Param("limit") int limit);
}
