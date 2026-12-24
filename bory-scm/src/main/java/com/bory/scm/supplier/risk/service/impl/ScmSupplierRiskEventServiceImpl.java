package com.bory.scm.supplier.risk.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.risk.constants.ScmSupplierRiskConstants;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEvent;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEventAction;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskHardTriggerRule;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.EventActionRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.EventCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.EventQuery;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.EventStatusRequest;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskEventActionMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskEventMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskHardTriggerRuleMapper;
import com.bory.scm.supplier.risk.service.IScmSupplierRiskEventService;
import com.bory.scm.supplier.risk.support.ScmSupplierRiskSnapshots;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.EventActionVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.EventDetailVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.EventVO;

@Service
public class ScmSupplierRiskEventServiceImpl implements IScmSupplierRiskEventService
{
    private final ScmSupplierRiskEventMapper eventMapper;
    private final ScmSupplierRiskEventActionMapper actionMapper;
    private final ScmSupplierRiskHardTriggerRuleMapper triggerMapper;
    private final ScmNumberService numberService;

    public ScmSupplierRiskEventServiceImpl(ScmSupplierRiskEventMapper eventMapper,
            ScmSupplierRiskEventActionMapper actionMapper,
            ScmSupplierRiskHardTriggerRuleMapper triggerMapper, ScmNumberService numberService)
    {
        this.eventMapper = eventMapper;
        this.actionMapper = actionMapper;
        this.triggerMapper = triggerMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<EventVO> pageEvents(Page<ScmSupplierRiskEvent> page, EventQuery query)
    {
        LambdaQueryWrapper<ScmSupplierRiskEvent> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierRiskEvent::getEventCode, keyword)
                        .or().like(ScmSupplierRiskEvent::getEventTitle, keyword));
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierRiskEvent::getSupplierId, query.getSupplierId());
            }
            String eventType = ScmSupplierConstants.upperOrNull(query.getEventType());
            if (eventType != null)
            {
                wrapper.eq(ScmSupplierRiskEvent::getEventType, eventType);
            }
            String status = ScmSupplierConstants.upperOrNull(query.getEventStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierRiskEvent::getEventStatus,
                        ScmSupplierRiskConstants.requireEventStatus(status));
            }
            String level = ScmSupplierConstants.upperOrNull(query.getEventLevel());
            if (level != null)
            {
                wrapper.eq(ScmSupplierRiskEvent::getEventLevel,
                        ScmSupplierRiskConstants.requireRiskLevel(level, "事件等级"));
            }
            String targetType = ScmSupplierConstants.upperOrNull(query.getTargetType());
            if (targetType != null)
            {
                wrapper.eq(ScmSupplierRiskEvent::getTargetType,
                        ScmSupplierRiskConstants.requireEventTargetType(targetType));
            }
            if (query.getTargetId() != null)
            {
                wrapper.eq(ScmSupplierRiskEvent::getTargetId, query.getTargetId());
            }
        }
        wrapper.orderByDesc(ScmSupplierRiskEvent::getOccurredAt)
                .orderByDesc(ScmSupplierRiskEvent::getId);
        return eventMapper.selectPage(page, wrapper).convert(EventVO::from);
    }

    @Override
    public EventDetailVO eventDetail(Long eventId)
    {
        ScmSupplierRiskEvent event = eventMapper.selectById(eventId);
        if (event == null)
        {
            throw new ServiceException("风险事件不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierRiskEventAction> actions = actionMapper.selectByEventId(eventId);
        List<EventActionVO> actionVOs = actions == null ? List.of()
                : actions.stream().map(EventActionVO::from).toList();
        return new EventDetailVO(EventVO.from(event), actionVOs, List.of());
    }

    @Override
    @Transactional
    public EventVO createEvent(EventCreateRequest request, Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("风险事件请求不能为空");
        }
        String eventType = ScmSupplierConstants.upperOrNull(request.eventType());
        if (eventType == null)
        {
            throw new ServiceException("风险事件类型不能为空");
        }
        String targetType = ScmSupplierRiskConstants.requireEventTargetType(request.targetType());
        if (request.targetId() == null)
        {
            throw new ServiceException("风险事件目标ID不能为空");
        }
        String eventLevel = ScmSupplierRiskConstants.requireRiskLevel(request.eventLevel(), "风险事件等级");
        String eventTitle = ScmSupplierConstants.trimToNull(request.eventTitle());
        if (eventTitle == null)
        {
            throw new ServiceException("风险事件标题不能为空");
        }
        String sourceSystem = ScmSupplierConstants.upperOrNull(request.sourceSystem());
        String sourceEventId = ScmSupplierConstants.trimToNull(request.sourceEventId());
        boolean manual = sourceSystem == null || "MANUAL".equals(sourceSystem);
        if (!manual)
        {
            if (sourceEventId == null)
            {
                throw new ServiceException("外部来源风险事件缺少来源事件ID");
            }
            ScmSupplierRiskEvent existing = eventMapper.selectBySource(sourceSystem, sourceEventId);
            if (existing != null)
            {
                return EventVO.from(existing);
            }
        }
        Long eventId = IdWorker.getId();
        if (sourceSystem == null)
        {
            sourceSystem = "MANUAL";
        }
        if (manual && sourceEventId == null)
        {
            sourceEventId = "MANUAL-" + eventId;
        }
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierRiskEvent event = new ScmSupplierRiskEvent();
        event.setId(eventId);
        event.setEventCode(numberService.next(ScmSupplierRiskConstants.NUMBER_RULE_EVENT, eventId));
        event.setEventType(eventType);
        event.setTargetType(targetType);
        event.setTargetId(request.targetId());
        event.setSupplierId(request.supplierId());
        event.setSourceSystem(sourceSystem);
        event.setSourceEventId(sourceEventId);
        event.setSourceEventVersion(ScmSupplierConstants.trimToNull(request.sourceEventVersion()));
        event.setEventLevel(eventLevel);
        event.setEventTitle(eventTitle);
        event.setEventDescription(ScmSupplierConstants.trimToNull(request.eventDescription()));
        event.setOccurredAt(request.occurredAt() == null ? now : request.occurredAt());
        event.setDetectedAt(request.detectedAt() == null ? now : request.detectedAt());
        event.setEventStatus(ScmSupplierRiskConstants.EVENT_STATUS_OPEN);
        event.setHardTriggerFlag(matchesHardTrigger(event) ? ScmSupplierRiskConstants.FLAG_YES
                : ScmSupplierRiskConstants.FLAG_NO);
        event.setEvidenceFileId(request.evidenceFileId());
        event.setClosedAt(null);
        event.setCreatedAt(now);
        try
        {
            eventMapper.insert(event);
        }
        catch (DuplicateKeyException e)
        {
            if (!manual && sourceEventId != null)
            {
                ScmSupplierRiskEvent existing = eventMapper.selectBySource(sourceSystem, sourceEventId);
                if (existing != null)
                {
                    return EventVO.from(existing);
                }
            }
            throw new ServiceException("风险事件已存在", HttpStatus.CONFLICT);
        }
        return EventVO.from(event);
    }

    @Override
    @Transactional
    public EventActionVO addEventAction(Long eventId, EventActionRequest request, Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("风险事件处理请求不能为空");
        }
        ScmSupplierRiskEvent event = eventMapper.selectByIdForUpdate(eventId);
        if (event == null)
        {
            throw new ServiceException("风险事件不存在", HttpStatus.NOT_FOUND);
        }
        if (ScmSupplierRiskConstants.EVENT_STATUS_CLOSED.equals(event.getEventStatus())
                || ScmSupplierRiskConstants.EVENT_STATUS_CANCELLED.equals(event.getEventStatus()))
        {
            throw new ServiceException("已关闭或取消的风险事件不允许新增处理记录");
        }
        String actionType = ScmSupplierConstants.upperOrNull(request.actionType());
        if (actionType == null)
        {
            throw new ServiceException("处理动作类型不能为空");
        }
        ScmSupplierConstants.requireOneOf(actionType, ScmSupplierRiskConstants.EVENT_ACTION_TYPES, "处理动作类型");
        String actionResult = ScmSupplierConstants.upperOrNull(request.actionResult());
        if (actionResult == null)
        {
            throw new ServiceException("处理结果不能为空");
        }
        ScmSupplierConstants.requireOneOf(actionResult, ScmSupplierRiskConstants.EVENT_ACTION_RESULTS,
                "处理结果");
        String operatorType = ScmSupplierConstants.upperOrNull(request.operatorType());
        if (operatorType == null)
        {
            operatorType = "INTERNAL";
        }
        ScmSupplierConstants.requireOneOf(operatorType, ScmSupplierRiskConstants.OPERATOR_TYPES, "操作人类型");
        String operatorIdValue = resolveActionOperatorId(operatorType, request.operatorId(), operatorId);
        Integer maxNo = actionMapper.selectMaxActionNo(eventId);
        int actionNo = (maxNo == null ? 0 : maxNo) + 1;
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierRiskEventAction action = new ScmSupplierRiskEventAction();
        action.setId(IdWorker.getId());
        action.setRiskEventId(eventId);
        action.setActionNo(actionNo);
        action.setActionType(actionType);
        action.setActionResult(actionResult);
        action.setActionDescription(ScmSupplierConstants.trimToNull(request.actionDescription()));
        action.setOperatorType(operatorType);
        action.setOperatorId(operatorIdValue);
        action.setOperatedAt(now);
        action.setEvidenceFileId(request.evidenceFileId());
        action.setCreatedAt(now);
        actionMapper.insert(action);
        return EventActionVO.from(action);
    }

    @Override
    @Transactional
    public EventVO changeEventStatus(Long eventId, EventStatusRequest request, Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("风险事件状态请求不能为空");
        }
        ScmSupplierRiskEvent event = eventMapper.selectByIdForUpdate(eventId);
        if (event == null)
        {
            throw new ServiceException("风险事件不存在", HttpStatus.NOT_FOUND);
        }
        String targetStatus = ScmSupplierRiskConstants.requireEventStatus(request.eventStatus());
        ScmSupplierRiskConstants.validateEventTransition(event.getEventStatus(), targetStatus);
        event.setEventStatus(targetStatus);
        if (ScmSupplierRiskConstants.EVENT_STATUS_CLOSED.equals(targetStatus))
        {
            event.setClosedAt(LocalDateTime.now());
        }
        eventMapper.updateById(event);
        return EventVO.from(event);
    }

    private boolean matchesHardTrigger(ScmSupplierRiskEvent event)
    {
        List<ScmSupplierRiskHardTriggerRule> triggers = triggerMapper.selectActiveRules();
        if (triggers == null)
        {
            return false;
        }
        String eventType = ScmSupplierConstants.upperOrNull(event.getEventType());
        String targetType = ScmSupplierConstants.upperOrNull(event.getTargetType());
        String eventLevel = ScmSupplierConstants.upperOrNull(event.getEventLevel());
        for (ScmSupplierRiskHardTriggerRule trigger : triggers)
        {
            if (trigger == null)
            {
                continue;
            }
            String triggerEventType = ScmSupplierConstants.upperOrNull(trigger.getEventType());
            if (triggerEventType != null && !"ANY".equals(triggerEventType)
                    && !triggerEventType.equals(eventType))
            {
                continue;
            }
            String triggerTargetType = ScmSupplierConstants.upperOrNull(trigger.getTargetType());
            if (triggerTargetType != null && !"ANY".equals(triggerTargetType)
                    && !triggerTargetType.equals(targetType))
            {
                continue;
            }
            if (ScmSupplierRiskSnapshots.matchesTriggerCondition(trigger.getTriggerCondition(),
                    eventLevel, eventType, targetType))
            {
                return true;
            }
        }
        return false;
    }

    private static String resolveActionOperatorId(String operatorType, String requestOperatorId,
            Long currentOperatorId)
    {
        String value = ScmSupplierConstants.trimToNull(requestOperatorId);
        if ("INTERNAL".equals(operatorType))
        {
            if (value == null)
            {
                return String.valueOf(currentOperatorId);
            }
            try
            {
                return String.valueOf(Long.parseLong(value));
            }
            catch (NumberFormatException e)
            {
                throw new ServiceException("内部操作人标识必须为数字用户ID");
            }
        }
        if ("SYSTEM".equals(operatorType))
        {
            return value == null ? "SYSTEM" : value;
        }
        if (value == null)
        {
            throw new ServiceException("外部操作人标识不能为空");
        }
        return value;
    }
}
