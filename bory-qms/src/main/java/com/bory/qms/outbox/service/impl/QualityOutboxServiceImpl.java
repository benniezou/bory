package com.bory.qms.outbox.service.impl;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.bory.qms.constant.QualityStatus;
import com.bory.qms.outbox.domain.IntegrationOutbox;
import com.bory.qms.outbox.domain.OutboxDeadLetterVo;
import com.bory.qms.outbox.mapper.IntegrationOutboxMapper;
import com.bory.qms.outbox.service.IQualityOutboxService;

/**
 * QMS 集成发件箱服务实现
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class QualityOutboxServiceImpl implements IQualityOutboxService
{
    @Autowired
    private IntegrationOutboxMapper outboxMapper;

    /** 唯一索引兜底的重复入队次数（N-183 幂等冲突数），进程内累计 */
    private final AtomicLong idempotentConflictCount = new AtomicLong();

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(String eventKey, String eventType, String aggregateType, Long aggregateId, String payloadJson)
    {
        IntegrationOutbox event = new IntegrationOutbox();
        event.setEventKey(eventKey);
        event.setEventType(eventType);
        event.setAggregateType(aggregateType);
        event.setAggregateId(aggregateId);
        event.setTargetSystem(TARGET_SYSTEM);
        event.setPayloadJson(payloadJson);
        event.setPublishStatus("PENDING");
        event.setRetryCount(0);
        try
        {
            outboxMapper.insert(event);
        }
        catch (org.springframework.dao.DuplicateKeyException ex)
        {
            // 同一 eventKey 并发入队由唯一索引兜底，重复事件幂等忽略；冲突量必须可数，
            // 否则「一条都没冲突」与「冲突全被吞掉」在指标上完全一样（N-183）
            idempotentConflictCount.incrementAndGet();
        }
    }

    @Override
    public long getIdempotentConflictCount()
    {
        return idempotentConflictCount.get();
    }

    @Override
    public List<OutboxDeadLetterVo> selectDeadLetters(Integer limit)
    {
        int window = limit == null || limit <= 0 ? MAX_DEAD_LETTER_LIMIT : Math.min(limit, MAX_DEAD_LETTER_LIMIT);
        return outboxMapper.selectDeadLetters(TARGET_SYSTEM, window);
    }

    @Override
    public int requeueForReplay(Long id)
    {
        return outboxMapper.requeueForReplay(id, TARGET_SYSTEM);
    }
}
