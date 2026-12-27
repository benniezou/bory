package com.bory.dataproc.outbound.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dataproc.outbound.domain.ApiOutboundOutbox;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.Date;
import java.util.List;

/**
 * Outbox Mapper。投递同样是「条件 UPDATE 抢占 + lease/attempt fencing 回写」，与任务表一套口径：
 * <ul>
 *   <li>候选集包含到期 NEW 与租约已过期的 PUBLISHING（含迁移前遗留的 lease_until IS NULL 行），
 *       进程崩溃不会让事件永久卡在 PUBLISHING；</li>
 *   <li>抢占条件 UPDATE 同时写入新租约并递增 publish_attempt，旧 worker 的回写因 attempt 不匹配自动作废；</li>
 *   <li>时间口径只认数据库时钟：成功 publish_time 由调用方在发布完成后重新读取 NOW(3) 传入。</li>
 * </ul>
 *
 * @author bory
 */
public interface ApiOutboundOutboxMapper extends BaseMapper<ApiOutboundOutbox>
{
    /** 与任务表同一口径：时钟只认数据库 */
    @Select("SELECT NOW(3)")
    Date selectDbNow();

    @Select("SELECT id FROM api_outbound_outbox"
            + " WHERE (status = 'NEW' AND next_attempt_time <= #{now,jdbcType=TIMESTAMP})"
            + "    OR (status = 'PUBLISHING'"
            + "        AND (lease_until IS NULL OR lease_until <= #{now,jdbcType=TIMESTAMP}))"
            + " ORDER BY next_attempt_time LIMIT #{limit}")
    List<Long> selectRelayCandidates(@Param("now") Date now, @Param("limit") int limit);

    /**
     * 抢占一条事件：0 行表示别的实例已经拿走或租约尚未过期。
     * 支持到期 NEW 与租约已过期的 PUBLISHING，成功后写入新租约并递增 publish_attempt 作为 fencing 代次。
     */
    @Update("UPDATE api_outbound_outbox"
            + "   SET status = 'PUBLISHING', publish_attempt = publish_attempt + 1,"
            + "       lease_until = #{leaseUntil,jdbcType=TIMESTAMP}, lease_owner = #{leaseOwner},"
            + "       update_time = NOW(3)"
            + " WHERE id = #{id}"
            + "   AND ((status = 'NEW' AND next_attempt_time <= #{now,jdbcType=TIMESTAMP})"
            + "        OR (status = 'PUBLISHING'"
            + "            AND (lease_until IS NULL OR lease_until <= #{now,jdbcType=TIMESTAMP})))")
    int claimOne(@Param("id") Long id, @Param("now") Date now,
                 @Param("leaseUntil") Date leaseUntil, @Param("leaseOwner") String leaseOwner);

    /** 成功回写：publish_time 用发布完成后重读的 DB 时钟；attempt 不匹配说明领取已被接管，不得覆盖 */
    @Update("UPDATE api_outbound_outbox"
            + "   SET status = 'PUBLISHED', publish_time = #{publishTime,jdbcType=TIMESTAMP},"
            + "       last_error = NULL, lease_until = NULL, lease_owner = NULL, update_time = NOW(3)"
            + " WHERE id = #{id} AND status = 'PUBLISHING' AND publish_attempt = #{attempt}")
    int markPublished(@Param("id") Long id, @Param("attempt") int attempt,
                      @Param("publishTime") Date publishTime);

    /** 投递失败退避：超过上限转 FAILED，交给巡检与告警，不死循环；旧 worker 回写被 attempt fencing 拦截 */
    @Update("UPDATE api_outbound_outbox"
            + "   SET status = #{status}, next_attempt_time = #{nextAttemptTime,jdbcType=TIMESTAMP},"
            + "       last_error = #{lastError}, lease_until = NULL, lease_owner = NULL, update_time = NOW(3)"
            + " WHERE id = #{id} AND status = 'PUBLISHING' AND publish_attempt = #{attempt}")
    int markResult(@Param("id") Long id, @Param("attempt") int attempt, @Param("status") String status,
                   @Param("nextAttemptTime") Date nextAttemptTime, @Param("lastError") String lastError);

    /**
     * 租约过期且已达最大尝试次数的 PUBLISHING 收口为 FAILED，避免无限抢占或永久卡在 PUBLISHING。
     * 仅在配置了投递通道的轮次中调用，保持「无 publisher 不推进任何状态」的既有行为。
     */
    @Update("UPDATE api_outbound_outbox"
            + "   SET status = 'FAILED', last_error = 'LEASE_EXPIRED_MAX_ATTEMPTS',"
            + "       lease_until = NULL, lease_owner = NULL, update_time = NOW(3)"
            + " WHERE status = 'PUBLISHING' AND publish_attempt >= #{maxAttempts}"
            + "   AND (lease_until IS NULL OR lease_until <= #{now,jdbcType=TIMESTAMP})")
    int failExhaustedPublishing(@Param("now") Date now, @Param("maxAttempts") int maxAttempts);
}
