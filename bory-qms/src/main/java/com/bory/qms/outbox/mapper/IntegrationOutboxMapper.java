package com.bory.qms.outbox.mapper;

import java.util.Date;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.outbox.domain.IntegrationOutbox;
import com.bory.qms.outbox.domain.OutboxDeadLetterVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * QMS与ERP跨模块事务事件发件箱 Mapper，对应数据库表 qm_integration_outbox
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface IntegrationOutboxMapper extends BaseMapper<IntegrationOutbox>
{
    /**
     * 积压指标汇总（N-183）。一次分组查询给出 §8 所需的四类量：
     * 当前水位（eventCount，gauge 不随窗口变）、窗口内终态量（windowEvents，成功率分母）、
     * 累计重试量（retryTotal）与最早未发送时间（oldestUnconsumedAt，只认 PENDING/FAILED——
     * PROCESSING 由消费侧按 staleBefore 自行回收，不计入滞留）。
     *
     * @param targetSystem 目标系统，ERP 消费者只认 'ERP'
     * @param since        成功率统计窗口起点
     */
    @Select("""
            SELECT publish_status AS publishStatus,
                   COUNT(*) AS eventCount,
                   COALESCE(SUM(created_at >= #{since}), 0) AS windowEvents,
                   COALESCE(SUM(retry_count), 0) AS retryTotal,
                   MIN(CASE WHEN publish_status IN ('PENDING', 'FAILED') THEN created_at END) AS oldestUnconsumedAt
              FROM qm_integration_outbox
             WHERE target_system = #{targetSystem}
             GROUP BY publish_status
            """)
    List<Map<String, Object>> selectStatusSummary(@Param("targetSystem") String targetSystem,
            @Param("since") Date since);

    /** 采样时刻取数据库时钟，与写入口径（sysdate()）同源，避免滞留时长混用两套时钟 */
    @Select("SELECT sysdate()")
    Date selectDatabaseTime();

    /**
     * 死信列表（N-182 剩余项）：显式列清单，不含 {@code payload_json}。
     *
     * <p>DEAD 由 ERP 消费者的失败回写在触顶时写入并清空 {@code next_retry_at}，此后该行既不在
     * 可消费集合也不在重试队列，只有这一个出口能看见具体是哪条事件。按 {@code updated_at} 倒序
     * 是因为运维关心「最近死掉的」，而 LIMIT 由服务侧收窄，死信批量积压时不能一次拉出整表。</p>
     */
    @Select("""
            SELECT id, event_key AS eventKey, event_type AS eventType, aggregate_type AS aggregateType,
                   aggregate_id AS aggregateId, publish_status AS publishStatus, retry_count AS retryCount,
                   last_error AS lastError, created_at AS createdAt, updated_at AS updatedAt
              FROM qm_integration_outbox
             WHERE target_system = #{targetSystem}
               AND publish_status = 'DEAD'
             ORDER BY updated_at DESC, id DESC
             LIMIT #{limit}
            """)
    List<OutboxDeadLetterVo> selectDeadLetters(@Param("targetSystem") String targetSystem,
            @Param("limit") int limit);

    /**
     * 人工重投：只允许从 DEAD 终态回到 PENDING，行内容（payload）一个字节都不改。
     *
     * <p>{@code retry_count} 必须清零——消费者按 {@code retry_count < maxRetry} 取单，不清零的行
     * 回到 PENDING 仍被同一条前提排除，重投会「成功」但积压不动。{@code next_retry_at} 同理，
     * 残留的退避时间会把行挡在队列外。{@code target_system} 参与条件：只有存在消费者的目标系统
     * 才放得回去，否则等于把事件丢进无人认领的状态。0 行即该行不是可重投的死信。</p>
     */
    @Update("""
            UPDATE qm_integration_outbox
               SET publish_status = 'PENDING', retry_count = 0, next_retry_at = NULL, last_error = NULL,
                   updated_at = sysdate()
             WHERE id = #{id}
               AND publish_status = 'DEAD'
               AND target_system = #{targetSystem}
            """)
    int requeueForReplay(@Param("id") Long id, @Param("targetSystem") String targetSystem);
}
