package com.bory.scm.supplier.exception.service.impl;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.exception.constants.ScmExceptionConstants;
import com.bory.scm.supplier.exception.domain.ScmException;
import com.bory.scm.supplier.exception.domain.ScmExceptionAction;
import com.bory.scm.supplier.exception.domain.ScmExceptionAssignment;
import com.bory.scm.supplier.exception.domain.ScmExceptionEscalation;
import com.bory.scm.supplier.exception.domain.ScmExceptionRelation;
import com.bory.scm.supplier.exception.domain.ScmExceptionRule;
import com.bory.scm.supplier.exception.domain.ScmNotification;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.ActionCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.AssignmentCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.AssignmentTarget;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.EscalationCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.ExceptionCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.ExceptionQuery;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.NotificationCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.NotificationQuery;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.RelationCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.RuleCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.RuleQuery;
import com.bory.scm.supplier.exception.mapper.ScmExceptionActionMapper;
import com.bory.scm.supplier.exception.mapper.ScmExceptionAssignmentMapper;
import com.bory.scm.supplier.exception.mapper.ScmExceptionEscalationMapper;
import com.bory.scm.supplier.exception.mapper.ScmExceptionMapper;
import com.bory.scm.supplier.exception.mapper.ScmExceptionRelationMapper;
import com.bory.scm.supplier.exception.mapper.ScmExceptionRuleMapper;
import com.bory.scm.supplier.exception.mapper.ScmNotificationMapper;
import com.bory.scm.supplier.exception.service.IScmExceptionService;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.ActionVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.AssignmentVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.EscalationVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.ExceptionDetailVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.ExceptionVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.NotificationVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.RelationVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.RuleVO;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;

@Service
public class ScmExceptionServiceImpl implements IScmExceptionService
{
    private final ScmExceptionRuleMapper ruleMapper;
    private final ScmExceptionMapper exceptionMapper;
    private final ScmExceptionAssignmentMapper assignmentMapper;
    private final ScmExceptionActionMapper actionMapper;
    private final ScmExceptionEscalationMapper escalationMapper;
    private final ScmExceptionRelationMapper relationMapper;
    private final ScmNotificationMapper notificationMapper;
    private final ScmNumberService numberService;
    private final ScmSupplierMapper supplierMapper;

    public ScmExceptionServiceImpl(ScmExceptionRuleMapper ruleMapper,
            ScmExceptionMapper exceptionMapper, ScmExceptionAssignmentMapper assignmentMapper,
            ScmExceptionActionMapper actionMapper,
            ScmExceptionEscalationMapper escalationMapper,
            ScmExceptionRelationMapper relationMapper, ScmNotificationMapper notificationMapper,
            ScmNumberService numberService, ScmSupplierMapper supplierMapper)
    {
        this.ruleMapper = ruleMapper;
        this.exceptionMapper = exceptionMapper;
        this.assignmentMapper = assignmentMapper;
        this.actionMapper = actionMapper;
        this.escalationMapper = escalationMapper;
        this.relationMapper = relationMapper;
        this.notificationMapper = notificationMapper;
        this.numberService = numberService;
        this.supplierMapper = supplierMapper;
    }

    @Override
    @Transactional
    public RuleVO createRule(RuleCreateRequest request, Long operatorId)
    {
        ScmExceptionConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("异常规则请求不能为空");
        }
        String ruleCode = ScmExceptionConstants.requireText(request.ruleCode(), "规则编码不能为空");
        String ruleName = ScmExceptionConstants.requireText(request.ruleName(), "规则名称不能为空");
        String exceptionType = ScmExceptionConstants.requireText(request.exceptionType(),
                "异常类型不能为空");
        String triggerEventCode = ScmExceptionConstants.requireText(request.triggerEventCode(),
                "触发事件不能为空");
        String severity = ScmExceptionConstants.requireOneOf(request.severity(),
                ScmExceptionConstants.SEVERITIES, "严重程度");
        if (request.responseDeadlineMinutes() != null && request.responseDeadlineMinutes() < 0)
        {
            throw new ServiceException("处理时限不能为负数");
        }
        int escalationEnabled = ScmSupplierConstants.requireFlag(request.escalationEnabled(),
                "是否启用升级", ScmSupplierConstants.FLAG_NO);
        LocalDateTime effectiveAt = request.effectiveAt() == null
                ? LocalDateTime.now() : request.effectiveAt();
        if (request.expireAt() != null && !request.expireAt().isAfter(effectiveAt))
        {
            throw new ServiceException("规则失效时间必须晚于生效时间");
        }
        ScmExceptionRule latest = ruleMapper.selectLatestByCode(ruleCode);
        int versionNo = latest == null || latest.getVersionNo() == null
                ? 1 : latest.getVersionNo() + 1;
        LocalDateTime now = LocalDateTime.now();
        ScmExceptionRule rule = new ScmExceptionRule();
        rule.setId(IdWorker.getId());
        rule.setRuleCode(ruleCode);
        rule.setRuleName(ruleName);
        rule.setVersionNo(versionNo);
        rule.setExceptionType(exceptionType);
        rule.setTriggerEventCode(triggerEventCode);
        rule.setSeverity(severity);
        rule.setResponseDeadlineMinutes(request.responseDeadlineMinutes());
        rule.setEscalationEnabled(escalationEnabled);
        rule.setEscalationRule(ScmSupplierConstants.trimToNull(request.escalationRule()));
        rule.setNotificationTemplateCode(
                ScmSupplierConstants.trimToNull(request.notificationTemplateCode()));
        rule.setRuleStatus("ACTIVE");
        rule.setEffectiveAt(effectiveAt);
        rule.setExpireAt(request.expireAt());
        rule.setCreatedBy(operatorId);
        rule.setCreatedAt(now);
        try
        {
            ruleMapper.insert(rule);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("异常规则版本已存在", HttpStatus.CONFLICT);
        }
        return RuleVO.from(rule);
    }

    @Override
    public IPage<RuleVO> pageRules(Page<ScmExceptionRule> page, RuleQuery query)
    {
        LambdaQueryWrapper<ScmExceptionRule> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String ruleCode = ScmSupplierConstants.trimToNull(query.getRuleCode());
            if (ruleCode != null)
            {
                wrapper.eq(ScmExceptionRule::getRuleCode, ruleCode);
            }
            String type = ScmSupplierConstants.trimToNull(query.getExceptionType());
            if (type != null)
            {
                wrapper.eq(ScmExceptionRule::getExceptionType, type);
            }
            String status = ScmSupplierConstants.upperOrNull(query.getRuleStatus());
            if (status != null)
            {
                wrapper.eq(ScmExceptionRule::getRuleStatus,
                        ScmExceptionConstants.requireOneOf(status,
                                ScmExceptionConstants.RULE_STATUSES, "规则状态"));
            }
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmExceptionRule::getRuleCode, keyword)
                        .or().like(ScmExceptionRule::getRuleName, keyword));
            }
        }
        wrapper.orderByDesc(ScmExceptionRule::getCreatedAt)
                .orderByDesc(ScmExceptionRule::getId);
        return ruleMapper.selectPage(page, wrapper).convert(RuleVO::from);
    }

    @Override
    public RuleVO ruleDetail(Long ruleId)
    {
        ScmExceptionRule rule = ruleMapper.selectById(ruleId);
        if (rule == null)
        {
            throw new ServiceException("异常规则不存在", HttpStatus.NOT_FOUND);
        }
        return RuleVO.from(rule);
    }

    @Override
    @Transactional
    public ExceptionVO createException(ExceptionCreateRequest request)
    {
        if (request == null || request.ruleId() == null)
        {
            throw new ServiceException("异常创建请求不能为空");
        }
        ScmExceptionRule rule = ruleMapper.selectById(request.ruleId());
        if (rule == null)
        {
            throw new ServiceException("异常规则不存在", HttpStatus.NOT_FOUND);
        }
        if (!"ACTIVE".equals(rule.getRuleStatus()))
        {
            throw new ServiceException("异常规则未生效");
        }
        String sourceSystem = ScmExceptionConstants.requireText(request.sourceSystem(),
                "来源系统不能为空").toUpperCase();
        String sourceEventId = ScmExceptionConstants.requireText(request.sourceEventId(),
                "来源事件ID不能为空");
        LocalDateTime occurredAt = request.occurredAt() == null
                ? LocalDateTime.now() : request.occurredAt();
        LocalDateTime detectedAt = request.detectedAt() == null
                ? LocalDateTime.now() : request.detectedAt();
        if (rule.getEffectiveAt() != null && detectedAt.isBefore(rule.getEffectiveAt()))
        {
            throw new ServiceException("异常规则未生效");
        }
        if (rule.getExpireAt() != null && !detectedAt.isBefore(rule.getExpireAt()))
        {
            throw new ServiceException("异常规则已失效");
        }
        if (request.supplierId() != null)
        {
            ScmSupplier supplier = supplierMapper.selectById(request.supplierId());
            if (supplier == null || Integer.valueOf(1).equals(supplier.getDeleted()))
            {
                throw new ServiceException("供应商不存在", HttpStatus.NOT_FOUND);
            }
        }
        ScmException existing = exceptionMapper.selectBySourceEvent(sourceSystem, sourceEventId,
                rule.getId());
        if (existing != null)
        {
            return ExceptionVO.from(existing);
        }
        LocalDateTime now = LocalDateTime.now();
        ScmException exception = new ScmException();
        Long exceptionId = IdWorker.getId();
        exception.setId(exceptionId);
        exception.setExceptionCode(numberService.next(ScmExceptionConstants.NUMBER_RULE_EXCEPTION,
                exceptionId));
        exception.setRuleId(rule.getId());
        exception.setRuleVersionNo(rule.getVersionNo());
        exception.setSourceSystem(sourceSystem);
        exception.setSourceEventId(sourceEventId);
        exception.setSourceEventVersion(
                ScmSupplierConstants.trimToNull(request.sourceEventVersion()));
        exception.setExceptionType(rule.getExceptionType());
        exception.setSeverity(rule.getSeverity());
        exception.setSupplierId(request.supplierId());
        exception.setBusinessType(ScmSupplierConstants.trimToNull(request.businessType()));
        exception.setBusinessId(ScmSupplierConstants.trimToNull(request.businessId()));
        exception.setExceptionTitle(ScmExceptionConstants.requireText(request.exceptionTitle(),
                "异常标题不能为空"));
        exception.setExceptionDescription(
                ScmSupplierConstants.trimToNull(request.exceptionDescription()));
        exception.setExceptionStatus("OPEN");
        exception.setOccurredAt(occurredAt);
        exception.setDetectedAt(detectedAt);
        if (rule.getResponseDeadlineMinutes() != null)
        {
            exception.setResponseDeadlineAt(
                    detectedAt.plusMinutes(rule.getResponseDeadlineMinutes()));
        }
        exception.setCreatedAt(now);
        try
        {
            exceptionMapper.insert(exception);
        }
        catch (DuplicateKeyException ex)
        {
            ScmException replay = exceptionMapper.selectBySourceEvent(sourceSystem, sourceEventId,
                    rule.getId());
            if (replay != null)
            {
                return ExceptionVO.from(replay);
            }
            throw new ServiceException("来源异常已存在", HttpStatus.CONFLICT);
        }
        return ExceptionVO.from(exception);
    }

    @Override
    public IPage<ExceptionVO> pageExceptions(Page<ScmException> page, ExceptionQuery query)
    {
        LambdaQueryWrapper<ScmException> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String type = ScmSupplierConstants.trimToNull(query.getExceptionType());
            if (type != null)
            {
                wrapper.eq(ScmException::getExceptionType, type);
            }
            String severity = ScmSupplierConstants.upperOrNull(query.getSeverity());
            if (severity != null)
            {
                wrapper.eq(ScmException::getSeverity,
                        ScmExceptionConstants.requireOneOf(severity,
                                ScmExceptionConstants.SEVERITIES, "严重程度"));
            }
            String status = ScmSupplierConstants.upperOrNull(query.getExceptionStatus());
            if (status != null)
            {
                wrapper.eq(ScmException::getExceptionStatus,
                        ScmExceptionConstants.requireOneOf(status,
                                ScmExceptionConstants.EXCEPTION_STATUSES, "异常状态"));
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmException::getSupplierId, query.getSupplierId());
            }
            String sourceSystem = ScmSupplierConstants.upperOrNull(query.getSourceSystem());
            if (sourceSystem != null)
            {
                wrapper.eq(ScmException::getSourceSystem, sourceSystem);
            }
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmException::getExceptionCode, keyword)
                        .or().like(ScmException::getExceptionTitle, keyword)
                        .or().like(ScmException::getSourceEventId, keyword));
            }
        }
        wrapper.orderByDesc(ScmException::getCreatedAt).orderByDesc(ScmException::getId);
        return exceptionMapper.selectPage(page, wrapper).convert(ExceptionVO::from);
    }

    @Override
    public ExceptionDetailVO exceptionDetail(Long exceptionId)
    {
        ScmException exception = exceptionMapper.selectById(exceptionId);
        if (exception == null)
        {
            throw new ServiceException("异常不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmExceptionAssignment> assignments = assignmentMapper.selectByExceptionId(exceptionId);
        List<ScmExceptionAction> actions = actionMapper.selectByExceptionId(exceptionId);
        List<ScmExceptionEscalation> escalations = escalationMapper.selectByExceptionId(exceptionId);
        List<ScmExceptionRelation> relations = relationMapper.selectByExceptionId(exceptionId);
        return new ExceptionDetailVO(ExceptionVO.from(exception),
                assignments == null ? List.of()
                        : assignments.stream().map(AssignmentVO::from).toList(),
                actions == null ? List.of() : actions.stream().map(ActionVO::from).toList(),
                escalations == null ? List.of()
                        : escalations.stream().map(EscalationVO::from).toList(),
                relations == null ? List.of()
                        : relations.stream().map(RelationVO::from).toList());
    }

    @Override
    @Transactional
    public List<AssignmentVO> assignException(Long exceptionId, AssignmentCreateRequest request,
            LocalDateTime assignedAt, Long assignedBy)
    {
        ScmExceptionConstants.requireOperator(assignedBy);
        if (request == null || request.assignees() == null || request.assignees().isEmpty())
        {
            throw new ServiceException("责任人不能为空");
        }
        String assignmentRole = ScmExceptionConstants.requireText(request.assignmentRole(),
                "处理角色不能为空");
        ScmException exception = requireProcessableException(exceptionId);
        Set<String> assigneeIds = new HashSet<>();
        for (AssignmentTarget target : request.assignees())
        {
            if (target == null)
            {
                throw new ServiceException("责任人不能为空");
            }
            ScmExceptionConstants.requireOneOf(target.assigneeType(),
                    ScmExceptionConstants.ASSIGNEE_TYPES, "责任人类型");
            String assigneeId = ScmExceptionConstants.requireText(target.assigneeId(),
                    "责任人标识不能为空");
            if (!assigneeIds.add(assigneeId))
            {
                throw new ServiceException("同一轮次责任人不能重复");
            }
        }
        LocalDateTime now = assignedAt == null ? LocalDateTime.now() : assignedAt;
        Integer maxRound = assignmentMapper.selectMaxRound(exceptionId);
        int round = (maxRound == null ? 0 : maxRound) + 1;
        String remark = ScmSupplierConstants.trimToNull(request.remark());
        List<AssignmentVO> result = new ArrayList<>();
        for (AssignmentTarget target : request.assignees())
        {
            ScmExceptionAssignment row = new ScmExceptionAssignment();
            row.setId(IdWorker.getId());
            row.setExceptionId(exception.getId());
            row.setAssignmentRound(round);
            row.setAssigneeType(target.assigneeType().trim().toUpperCase());
            row.setAssigneeId(target.assigneeId().trim());
            row.setAssignmentRole(assignmentRole);
            row.setAssignedBy(assignedBy);
            row.setAssignedAt(now);
            row.setAssignmentStatus("ASSIGNED");
            row.setRemark(remark);
            assignmentMapper.insert(row);
            result.add(AssignmentVO.from(row));
        }
        return result;
    }

    private ScmException requireProcessableException(Long exceptionId)
    {
        ScmException exception = exceptionMapper.selectByIdForUpdate(exceptionId);
        if (exception == null)
        {
            throw new ServiceException("异常不存在", HttpStatus.NOT_FOUND);
        }
        if (ScmExceptionConstants.CLOSED_EXCEPTION_STATUSES.contains(exception.getExceptionStatus()))
        {
            throw new ServiceException("异常已关闭，不能继续处理");
        }
        return exception;
    }

    @Override
    @Transactional
    public ActionVO appendAction(Long exceptionId, ActionCreateRequest request,
            String operatorType, String operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("异常行动请求不能为空");
        }
        String type = ScmExceptionConstants.requireOneOf(operatorType,
                ScmExceptionConstants.OPERATOR_TYPES, "操作人类型");
        String actorId = ScmExceptionConstants.requireText(operatorId, "操作人标识不能为空");
        ScmExceptionConstants.requireText(request.actionType(), "行动类型不能为空");
        String actionTitle = ScmExceptionConstants.requireText(request.actionTitle(),
                "行动标题不能为空");
        ScmException exception = requireProcessableException(exceptionId);
        LocalDateTime occurredAt = request.occurredAt() == null
                ? LocalDateTime.now() : request.occurredAt();
        Integer maxActionNo = actionMapper.selectMaxActionNo(exception.getId());
        int actionNo = (maxActionNo == null ? 0 : maxActionNo) + 1;
        ScmExceptionAction row = new ScmExceptionAction();
        row.setId(IdWorker.getId());
        row.setExceptionId(exception.getId());
        row.setActionNo(actionNo);
        row.setActionType(request.actionType().trim());
        row.setActionTitle(actionTitle);
        row.setActionDescription(
                ScmSupplierConstants.trimToNull(request.actionDescription()));
        row.setOperatorType(type);
        row.setOperatorId(actorId);
        row.setActionResult(ScmSupplierConstants.trimToNull(request.actionResult()));
        row.setEvidenceFileId(request.evidenceFileId());
        row.setOccurredAt(occurredAt);
        row.setCreatedAt(LocalDateTime.now());
        actionMapper.insert(row);
        return ActionVO.from(row);
    }

    @Override
    @Transactional
    public EscalationVO escalateException(Long exceptionId, EscalationCreateRequest request,
            Long operatorId, LocalDateTime escalatedAt)
    {
        ScmExceptionConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("异常升级请求不能为空");
        }
        String newSeverity = ScmExceptionConstants.requireOneOf(request.newSeverity(),
                ScmExceptionConstants.SEVERITIES, "新严重程度");
        String reason = ScmExceptionConstants.requireText(request.escalationReason(),
                "升级原因不能为空");
        String escalationType = ScmExceptionConstants.requireOneOf(request.escalationType(),
                ScmExceptionConstants.ESCALATION_TYPES, "升级方式");
        ScmException exception = requireProcessableException(exceptionId);
        if (newSeverity.equals(exception.getSeverity()))
        {
            throw new ServiceException("升级严重程度未变化");
        }
        LocalDateTime now = escalatedAt == null ? LocalDateTime.now() : escalatedAt;
        Integer maxRound = escalationMapper.selectMaxRound(exception.getId());
        int round = (maxRound == null ? 0 : maxRound) + 1;
        ScmExceptionEscalation row = new ScmExceptionEscalation();
        row.setId(IdWorker.getId());
        row.setExceptionId(exception.getId());
        row.setEscalationRound(round);
        row.setPreviousSeverity(exception.getSeverity());
        row.setNewSeverity(newSeverity);
        row.setEscalationReason(reason);
        row.setEscalationType(escalationType);
        row.setEscalatedBy(operatorId);
        row.setEscalatedAt(now);
        row.setNotificationStatus("PENDING");
        row.setCreatedAt(now);
        escalationMapper.insert(row);
        exception.setSeverity(newSeverity);
        exceptionMapper.updateById(exception);
        return EscalationVO.from(row);
    }

    @Override
    @Transactional
    public RelationVO relateException(Long exceptionId, RelationCreateRequest request,
            Long createdBy, LocalDateTime createdAt)
    {
        ScmExceptionConstants.requireOperator(createdBy);
        if (request == null || request.relatedExceptionId() == null)
        {
            throw new ServiceException("关联异常不能为空");
        }
        String relationType = ScmExceptionConstants.requireOneOf(request.relationType(),
                ScmExceptionConstants.RELATION_TYPES, "异常关系类型");
        if (exceptionId == null)
        {
            throw new ServiceException("异常不存在", HttpStatus.NOT_FOUND);
        }
        if (exceptionId.equals(request.relatedExceptionId()))
        {
            throw new ServiceException("异常不能关联自身");
        }
        ScmException source = exceptionMapper.selectById(exceptionId);
        ScmException related = exceptionMapper.selectById(request.relatedExceptionId());
        if (source == null || related == null)
        {
            throw new ServiceException("异常不存在", HttpStatus.NOT_FOUND);
        }
        ScmExceptionRelation existing = relationMapper.selectByTriple(exceptionId,
                request.relatedExceptionId(), relationType);
        if (existing != null)
        {
            throw new ServiceException("异常关联关系已存在", HttpStatus.CONFLICT);
        }
        if ("CAUSED_BY".equals(relationType))
        {
            ensureNoCausalCycle(exceptionId, request.relatedExceptionId());
        }
        ScmExceptionRelation row = new ScmExceptionRelation();
        row.setId(IdWorker.getId());
        row.setExceptionId(exceptionId);
        row.setRelatedExceptionId(request.relatedExceptionId());
        row.setRelationType(relationType);
        row.setCreatedBy(createdBy);
        row.setCreatedAt(createdAt == null ? LocalDateTime.now() : createdAt);
        row.setRemark(ScmSupplierConstants.trimToNull(request.remark()));
        try
        {
            relationMapper.insert(row);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("异常关联关系已存在", HttpStatus.CONFLICT);
        }
        return RelationVO.from(row);
    }

    private void ensureNoCausalCycle(Long sourceId, Long relatedId)
    {
        Deque<Long> queue = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        queue.add(relatedId);
        visited.add(relatedId);
        while (!queue.isEmpty())
        {
            Long current = queue.poll();
            List<ScmExceptionRelation> edges = relationMapper
                    .selectByExceptionAndType(current, "CAUSED_BY");
            if (edges == null)
            {
                continue;
            }
            for (ScmExceptionRelation edge : edges)
            {
                if (edge == null || edge.getRelatedExceptionId() == null)
                {
                    continue;
                }
                Long next = edge.getRelatedExceptionId();
                if (sourceId.equals(next))
                {
                    throw new ServiceException("异常因果关系不能成环");
                }
                if (visited.add(next))
                {
                    queue.add(next);
                }
            }
        }
    }

    @Override
    @Transactional
    public NotificationVO createNotification(NotificationCreateRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("业务通知请求不能为空");
        }
        String notificationType = ScmExceptionConstants.requireText(request.notificationType(),
                "通知类型不能为空");
        String title = ScmExceptionConstants.requireText(request.title(), "通知标题不能为空");
        String priority = ScmExceptionConstants.requireOneOf(request.priority(),
                ScmExceptionConstants.PRIORITIES, "通知优先级");
        LocalDateTime now = LocalDateTime.now();
        ScmNotification row = new ScmNotification();
        Long id = IdWorker.getId();
        row.setId(id);
        row.setNotificationCode(numberService.next(
                ScmExceptionConstants.NUMBER_RULE_NOTIFICATION, id));
        row.setNotificationType(notificationType);
        row.setBusinessType(ScmSupplierConstants.trimToNull(request.businessType()));
        row.setBusinessId(ScmSupplierConstants.trimToNull(request.businessId()));
        row.setSupplierId(request.supplierId());
        row.setTitle(title);
        row.setContent(ScmSupplierConstants.trimToNull(request.content()));
        row.setTemplateCode(ScmSupplierConstants.trimToNull(request.templateCode()));
        row.setPriority(priority);
        row.setNotificationStatus("PENDING");
        row.setScheduledAt(request.scheduledAt());
        row.setCreatedAt(now);
        notificationMapper.insert(row);
        return NotificationVO.from(row);
    }

    @Override
    public IPage<NotificationVO> pageNotifications(Page<ScmNotification> page,
            NotificationQuery query)
    {
        LambdaQueryWrapper<ScmNotification> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String type = ScmSupplierConstants.trimToNull(query.getNotificationType());
            if (type != null)
            {
                wrapper.eq(ScmNotification::getNotificationType, type);
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmNotification::getSupplierId, query.getSupplierId());
            }
            String status = ScmSupplierConstants.upperOrNull(query.getNotificationStatus());
            if (status != null)
            {
                wrapper.eq(ScmNotification::getNotificationStatus,
                        ScmExceptionConstants.requireOneOf(status,
                                ScmExceptionConstants.NOTIFICATION_STATUSES, "通知状态"));
            }
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmNotification::getNotificationCode, keyword)
                        .or().like(ScmNotification::getTitle, keyword));
            }
        }
        wrapper.orderByDesc(ScmNotification::getCreatedAt)
                .orderByDesc(ScmNotification::getId);
        return notificationMapper.selectPage(page, wrapper).convert(NotificationVO::from);
    }

    @Override
    public NotificationVO notificationDetail(Long notificationId)
    {
        ScmNotification row = notificationMapper.selectById(notificationId);
        if (row == null)
        {
            throw new ServiceException("业务通知不存在", HttpStatus.NOT_FOUND);
        }
        return NotificationVO.from(row);
    }
}
