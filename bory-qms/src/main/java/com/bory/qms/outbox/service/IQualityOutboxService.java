package com.bory.qms.outbox.service;

import java.util.List;

import com.bory.qms.outbox.domain.OutboxDeadLetterVo;

/**
 * QMS 跨模块集成发件箱服务（qm_integration_outbox）
 * <p>
 * 事务内落事件（与业务数据同事务），外部模块（库存/生产/销售）轮询 or 订阅
 * PENDING 事件并回写 publish_status。V1.0 不内置消费者。
 * </p>
 * <p>
 * 表约定：一个集成方向一张 outbox 表。当前仅 QMS→ERP 的 {@code qm_integration_outbox}；
 * ERP 侧 {@code OutboxEvent} 是同一张表的只读视图，不另建自有 outbox 表。
 * </p>
 * <p>
 * 状态回写只有 ERP 侧的 {@code com.bory.inventory.mapper.OutboxMapper} 一处：本服务不提供
 * markSuccess/markFailed，避免出现第二条改写同批行的路径（无租约前提、用 Java 时钟、不转 DEAD）。
 * 本服务只提供入队与只读/运维出口。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IQualityOutboxService
{
    /** ERP 消费者只取 target_system='ERP' 的行，指标与运维出口同口径收窄 */
    String TARGET_SYSTEM = "ERP";

    /** 死信列表单次返回上限：排障窗口而非导出通道，更大的量级由指标出口的 dead 计数提示 */
    int MAX_DEAD_LETTER_LIMIT = 200;

    /**
     * 事务内投递一条事件（eventKey 全局幂等，重复投递静默忽略）。
     * 必须在调用方已开启的事务内执行，事务外调用直接拒绝。
     */
    void enqueue(String eventKey, String eventType, String aggregateType, Long aggregateId, String payloadJson);

    /**
     * 死信列表（触顶进入 DEAD 的事件，按转入时间倒序），不含事件报文体。
     *
     * @param limit 期望条数，空或非正数按 {@link #MAX_DEAD_LETTER_LIMIT}
     */
    List<OutboxDeadLetterVo> selectDeadLetters(Integer limit);

    /**
     * 人工重投：把一条 DEAD 事件放回 PENDING 队列，由 ERP 消费者按既有幂等守卫重新搬运。
     *
     * @return 影响行数，0 表示该行不是可重投的死信
     */
    int requeueForReplay(Long id);

    /**
     * 入队幂等冲突累计（N-183 的第七个指标）。
     *
     * <p>进程内计数：重启归零、多实例各算各的，只用于「重复投递是否真的在发生」的趋势判断，
     * 不是可回溯的业务台账——台账需要落表，属 DDL 变更需另行授权。
     */
    long getIdempotentConflictCount();
}
