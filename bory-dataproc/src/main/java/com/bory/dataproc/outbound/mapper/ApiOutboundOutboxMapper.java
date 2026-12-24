package com.bory.dataproc.outbound.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dataproc.outbound.domain.ApiOutboundOutbox;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.Date;
import java.util.List;

/**
 * Outbox Mapper。投递同样是「条件 UPDATE 抢占 + fencing 回写」，与任务表一套口径。
 *
 * @author bory
 */
public interface ApiOutboundOutboxMapper extends BaseMapper<ApiOutboundOutbox>
{
    /** 与任务表同一口径：时钟只认数据库 */
    @Select("SELECT NOW(3)")
    Date selectDbNow();

    @Select("SELECT id FROM api_outbound_outbox"
            + " WHERE status = 'NEW' AND next_attempt_time <= #{now,jdbcType=TIMESTAMP}"
            + " ORDER BY next_attempt_time LIMIT #{limit}")
    List<Long> selectRelayCandidates(@Param("now") Date now, @Param("limit") int limit);

    /** 抢占一条事件：0 行表示别的实例已经拿走 */
    @Update("UPDATE api_outbound_outbox"
            + "   SET status = 'PUBLISHING', publish_attempt = publish_attempt + 1, update_time = NOW(3)"
            + " WHERE id = #{id} AND status = 'NEW' AND next_attempt_time <= #{now,jdbcType=TIMESTAMP}")
    int claimOne(@Param("id") Long id, @Param("now") Date now);

    @Update("UPDATE api_outbound_outbox"
            + "   SET status = 'PUBLISHED', publish_time = #{now,jdbcType=TIMESTAMP}, last_error = NULL, update_time = NOW(3)"
            + " WHERE id = #{id} AND status = 'PUBLISHING'")
    int markPublished(@Param("id") Long id, @Param("now") Date now);

    /** 投递失败退避：超过上限转 FAILED，交给巡检与告警，不死循环 */
    @Update("UPDATE api_outbound_outbox"
            + "   SET status = #{status}, next_attempt_time = #{nextAttemptTime,jdbcType=TIMESTAMP},"
            + "       last_error = #{lastError}, update_time = NOW(3)"
            + " WHERE id = #{id} AND status = 'PUBLISHING'")
    int markResult(@Param("id") Long id, @Param("status") String status,
                   @Param("nextAttemptTime") Date nextAttemptTime, @Param("lastError") String lastError);
}
