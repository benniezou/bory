package com.bory.qms.service.impl;

import java.util.Date;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.utils.StringUtils;
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmIntegrationOutbox;
import com.bory.qms.mapper.QmIntegrationOutboxMapper;
import com.bory.qms.service.IQualityOutboxService;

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
    private QmIntegrationOutboxMapper outboxMapper;

    @Override
    public void enqueue(String eventKey, String eventType, String aggregateType, Long aggregateId, String payloadJson)
    {
        Long exists = outboxMapper.selectCount(new LambdaQueryWrapper<QmIntegrationOutbox>()
                .eq(QmIntegrationOutbox::getEventKey, eventKey));
        if (exists != null && exists > 0)
        {
            return;
        }
        QmIntegrationOutbox event = new QmIntegrationOutbox();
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
    public IPage<QmIntegrationOutbox> selectPage(Page<QmIntegrationOutbox> page, QmIntegrationOutbox query)
    {
        QmIntegrationOutbox q = query == null ? new QmIntegrationOutbox() : query;
        return outboxMapper.selectPage(page, new LambdaQueryWrapper<QmIntegrationOutbox>()
                .like(StringUtils.hasText(q.getEventKey()), QmIntegrationOutbox::getEventKey, q.getEventKey())
                .eq(StringUtils.hasText(q.getEventType()), QmIntegrationOutbox::getEventType, q.getEventType())
                .eq(StringUtils.hasText(q.getPublishStatus()), QmIntegrationOutbox::getPublishStatus, q.getPublishStatus())
                .orderByDesc(QmIntegrationOutbox::getCreatedAt)
                .orderByDesc(QmIntegrationOutbox::getId));
    }

    @Override
    public void markSuccess(Long id)
    {
        QmIntegrationOutbox event = new QmIntegrationOutbox();
        event.setId(id);
        event.setPublishStatus("SUCCESS");
        event.setPublishedAt(new Date());
        outboxMapper.updateById(event);
    }

    @Override
    public void markFailed(Long id, String error)
    {
        QmIntegrationOutbox exists = outboxMapper.selectById(id);
        if (exists == null)
        {
            return;
        }
        QmIntegrationOutbox event = new QmIntegrationOutbox();
        event.setId(id);
        event.setPublishStatus("FAILED");
        event.setRetryCount((exists.getRetryCount() == null ? 0 : exists.getRetryCount()) + 1);
        event.setLastError(StringUtils.substring(error, 0, 2000));
        outboxMapper.updateById(event);
    }
}
