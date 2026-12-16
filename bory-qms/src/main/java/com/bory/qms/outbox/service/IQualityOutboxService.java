package com.bory.qms.outbox.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qms.outbox.domain.IntegrationOutbox;

/**
 * QMS 跨模块集成发件箱服务（qm_integration_outbox）
 * <p>
 * 事务内落事件（与业务数据同事务），外部模块（库存/生产/销售）轮询 or 订阅
 * PENDING 事件并回写 publish_status。V1.0 不内置消费者。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IQualityOutboxService
{
    /**
     * 事务内投递一条事件（eventKey 全局幂等，重复投递静默忽略）
     */
    void enqueue(String eventKey, String eventType, String aggregateType, Long aggregateId, String payloadJson);

    IPage<IntegrationOutbox> selectPage(Page<IntegrationOutbox> page, IntegrationOutbox query);

    void markSuccess(Long id);

    void markFailed(Long id, String error);
}
