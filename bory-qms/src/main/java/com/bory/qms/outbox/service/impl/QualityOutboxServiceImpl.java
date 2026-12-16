package com.bory.qms.outbox.service.impl;

import java.util.Date;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.utils.StringUtils;
import com.bory.qms.constant.QualityStatus;
import com.bory.qms.outbox.domain.IntegrationOutbox;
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

    @Override
    public void enqueue(String eventKey, String eventType, String aggregateType, Long aggregateId, String payloadJson)
    {
        Long exists = outboxMapper.selectCount(new LambdaQueryWrapper<IntegrationOutbox>()
                .eq(IntegrationOutbox::getEventKey, eventKey));
        if (exists != null && exists > 0)
        {
            return;
        }
        IntegrationOutbox event = new IntegrationOutbox();
        event.setEventKey(eventKey);
        event.setEventType(eventType);
        event.setAggregateType(aggregateType);
        event.setAggregateId(aggregateId);
        event.setTargetSystem("ERP");
        event.setPayloadJson(payloadJson);
        event.setPublishStatus("PENDING");
        event.setRetryCount(0);
        outboxMapper.insert(event);
    }

    @Override
    public IPage<IntegrationOutbox> selectPage(Page<IntegrationOutbox> page, IntegrationOutbox query)
    {
        IntegrationOutbox q = query == null ? new IntegrationOutbox() : query;
        return outboxMapper.selectPage(page, new LambdaQueryWrapper<IntegrationOutbox>()
                .like(StringUtils.hasText(q.getEventKey()), IntegrationOutbox::getEventKey, q.getEventKey())
                .eq(StringUtils.hasText(q.getEventType()), IntegrationOutbox::getEventType, q.getEventType())
                .eq(StringUtils.hasText(q.getPublishStatus()), IntegrationOutbox::getPublishStatus, q.getPublishStatus())
                .orderByDesc(IntegrationOutbox::getCreatedAt)
                .orderByDesc(IntegrationOutbox::getId));
    }

    @Override
    public void markSuccess(Long id)
    {
        IntegrationOutbox event = new IntegrationOutbox();
        event.setId(id);
        event.setPublishStatus("SUCCESS");
        event.setPublishedAt(new Date());
        outboxMapper.updateById(event);
    }

    @Override
    public void markFailed(Long id, String error)
    {
        IntegrationOutbox exists = outboxMapper.selectById(id);
        if (exists == null)
        {
            return;
        }
        IntegrationOutbox event = new IntegrationOutbox();
        event.setId(id);
        event.setPublishStatus("FAILED");
        event.setRetryCount((exists.getRetryCount() == null ? 0 : exists.getRetryCount()) + 1);
        event.setLastError(StringUtils.substring(error, 0, 2000));
        outboxMapper.updateById(event);
    }
}
