package com.bory.scm.supplier.governance.service.impl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
import com.bory.scm.supplier.governance.constants.ScmDataGovernanceConstants;
import com.bory.scm.supplier.governance.domain.ScmDataRetentionPolicy;
import com.bory.scm.supplier.governance.domain.ScmDataScopeAssignment;
import com.bory.scm.supplier.governance.domain.ScmDataScopeRule;
import com.bory.scm.supplier.governance.domain.ScmDataScopeRuleItem;
import com.bory.scm.supplier.governance.domain.ScmReconciliationDetail;
import com.bory.scm.supplier.governance.domain.ScmReconciliationTask;
import com.bory.scm.supplier.governance.domain.ScmStateTransitionLog;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.DataScopeAssignmentCreateRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.DataScopeRuleCreateRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.DataScopeRuleItemInput;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.DataScopeRuleQuery;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.ReconciliationDetailInput;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.ReconciliationDetailQuery;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.ReconciliationExecutionRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.ReconciliationResolutionRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.ReconciliationTaskCreateRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.ReconciliationTaskQuery;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.RetentionPolicyCreateRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.RetentionPolicyQuery;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.StateTransitionLogQuery;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.StateTransitionRequest;
import com.bory.scm.supplier.governance.mapper.ScmDataRetentionPolicyMapper;
import com.bory.scm.supplier.governance.mapper.ScmDataScopeAssignmentMapper;
import com.bory.scm.supplier.governance.mapper.ScmDataScopeRuleItemMapper;
import com.bory.scm.supplier.governance.mapper.ScmDataScopeRuleMapper;
import com.bory.scm.supplier.governance.mapper.ScmReconciliationDetailMapper;
import com.bory.scm.supplier.governance.mapper.ScmReconciliationTaskMapper;
import com.bory.scm.supplier.governance.mapper.ScmStateTransitionLogMapper;
import com.bory.scm.supplier.governance.service.IScmDataGovernanceService;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.DataScopeAssignmentVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.DataScopeRuleItemVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.DataScopeRuleVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.ReconciliationDetailVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.ReconciliationExecutionVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.ReconciliationTaskVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.RetentionPolicyVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.StateTransitionLogVO;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.support.ScmNumberService;

@Service
public class ScmDataGovernanceServiceImpl implements IScmDataGovernanceService
{
    private final ScmDataScopeRuleMapper ruleMapper;
    private final ScmDataScopeRuleItemMapper ruleItemMapper;
    private final ScmDataScopeAssignmentMapper assignmentMapper;
    private final ScmReconciliationTaskMapper taskMapper;
    private final ScmReconciliationDetailMapper detailMapper;
    private final ScmStateTransitionLogMapper logMapper;
    private final ScmDataRetentionPolicyMapper retentionMapper;
    private final ScmNumberService numberService;

    public ScmDataGovernanceServiceImpl(ScmDataScopeRuleMapper ruleMapper,
            ScmDataScopeRuleItemMapper ruleItemMapper,
            ScmDataScopeAssignmentMapper assignmentMapper,
            ScmReconciliationTaskMapper taskMapper,
            ScmReconciliationDetailMapper detailMapper,
            ScmStateTransitionLogMapper logMapper,
            ScmDataRetentionPolicyMapper retentionMapper,
            ScmNumberService numberService)
    {
        this.ruleMapper = ruleMapper;
        this.ruleItemMapper = ruleItemMapper;
        this.assignmentMapper = assignmentMapper;
        this.taskMapper = taskMapper;
        this.detailMapper = detailMapper;
        this.logMapper = logMapper;
        this.retentionMapper = retentionMapper;
        this.numberService = numberService;
    }

    @Override
    @Transactional
    public DataScopeRuleVO createDataScopeRule(DataScopeRuleCreateRequest request,
            Long operatorId)
    {
        ScmDataGovernanceConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("数据范围规则请求不能为空");
        }
        String ruleCode = ScmDataGovernanceConstants.requireText(request.ruleCode(),
                "规则编码不能为空");
        String ruleName = ScmDataGovernanceConstants.requireText(request.ruleName(),
                "规则名称不能为空");
        String businessDomain = ScmDataGovernanceConstants.requireText(request.businessDomain(),
                "业务域不能为空");
        String resourceType = ScmDataGovernanceConstants.requireText(request.resourceType(),
                "数据资源类型不能为空");
        String scopeMode = ScmDataGovernanceConstants.requireOneOf(request.scopeMode(),
                ScmDataGovernanceConstants.SCOPE_MODES, "数据范围模式");
        ScmDataGovernanceConstants.requireEffectiveWindow(request.effectiveAt(),
                request.expireAt(), "数据范围规则");
        List<DataScopeRuleItemInput> inputs = request.items();
        if ((inputs == null || inputs.isEmpty()) && !"ALL".equals(scopeMode))
        {
            throw new ServiceException("非全部范围规则必须配置数据范围明细");
        }
        Set<String> seen = new HashSet<>();
        Map<String, Integer> includePriorities = new HashMap<>();
        Map<String, Integer> excludePriorities = new HashMap<>();
        List<ValidatedItem> validatedItems = new ArrayList<>();
        if (inputs != null)
        {
            for (DataScopeRuleItemInput input : inputs)
            {
                if (input == null)
                {
                    throw new ServiceException("数据范围规则明细不能为空");
                }
                String scopeType = ScmDataGovernanceConstants.requireText(input.scopeType(),
                        "范围类型不能为空");
                String scopeValue = ScmDataGovernanceConstants.requireText(input.scopeValue(),
                        "范围值不能为空");
                String includeExclude = ScmDataGovernanceConstants.requireOneOf(
                        input.includeExclude(), ScmDataGovernanceConstants.INCLUDE_EXCLUDES,
                        "包含排除标识");
                if (input.priority() == null || input.priority() <= 0)
                {
                    throw new ServiceException("范围明细优先级必须为正数");
                }
                String duplicateKey = scopeType + "\u0000" + scopeValue + "\u0000"
                        + includeExclude;
                if (!seen.add(duplicateKey))
                {
                    throw new ServiceException("数据范围规则明细不能重复");
                }
                String targetKey = scopeType + "\u0000" + scopeValue;
                if ("EXCLUDE".equals(includeExclude))
                {
                    excludePriorities.put(targetKey, input.priority());
                }
                else
                {
                    includePriorities.put(targetKey, input.priority());
                }
                validatedItems.add(new ValidatedItem(scopeType, scopeValue, includeExclude,
                        input.priority()));
            }
        }
        for (Map.Entry<String, Integer> exclude : excludePriorities.entrySet())
        {
            Integer includePriority = includePriorities.get(exclude.getKey());
            if (includePriority != null && exclude.getValue() >= includePriority)
            {
                throw new ServiceException("排除范围优先级必须高于包含范围");
            }
        }
        Integer maxVersion = ruleMapper.selectMaxVersionByCode(ruleCode);
        int nextVersion = maxVersion == null ? 1 : maxVersion + 1;
        LocalDateTime now = LocalDateTime.now();
        ScmDataScopeRule rule = new ScmDataScopeRule();
        rule.setId(IdWorker.getId());
        rule.setRuleCode(ruleCode);
        rule.setRuleName(ruleName);
        rule.setBusinessDomain(businessDomain);
        rule.setResourceType(resourceType);
        rule.setScopeMode(scopeMode);
        rule.setRuleStatus("ACTIVE");
        rule.setRuleVersion(nextVersion);
        rule.setEffectiveAt(request.effectiveAt());
        rule.setExpireAt(request.expireAt());
        rule.setDescription(ScmSupplierConstants.trimToNull(request.description()));
        rule.setCreatedBy(operatorId);
        rule.setCreatedAt(now);
        List<ScmDataScopeRuleItem> items = new ArrayList<>();
        for (ValidatedItem validated : validatedItems)
        {
            ScmDataScopeRuleItem item = new ScmDataScopeRuleItem();
            item.setId(IdWorker.getId());
            item.setRuleId(rule.getId());
            item.setScopeType(validated.scopeType());
            item.setScopeValue(validated.scopeValue());
            item.setIncludeExclude(validated.includeExclude());
            item.setPriority(validated.priority());
            item.setCreatedAt(now);
            items.add(item);
        }
        try
        {
            ruleMapper.insert(rule);
            for (ScmDataScopeRuleItem item : items)
            {
                ruleItemMapper.insert(item);
            }
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("数据范围规则版本或明细已存在", HttpStatus.CONFLICT);
        }
        List<DataScopeRuleItemVO> itemVOs = items.stream().map(DataScopeRuleItemVO::from)
                .toList();
        return DataScopeRuleVO.from(rule, itemVOs);
    }

    private record ValidatedItem(String scopeType, String scopeValue, String includeExclude,
            Integer priority)
    {
    }

    @Override
    public IPage<DataScopeRuleVO> pageDataScopeRules(Page<ScmDataScopeRule> page,
            DataScopeRuleQuery query)
    {
        LambdaQueryWrapper<ScmDataScopeRule> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String ruleCode = ScmSupplierConstants.trimToNull(query.getRuleCode());
            if (ruleCode != null)
            {
                wrapper.eq(ScmDataScopeRule::getRuleCode, ruleCode);
            }
            String ruleName = ScmSupplierConstants.trimToNull(query.getRuleName());
            if (ruleName != null)
            {
                wrapper.like(ScmDataScopeRule::getRuleName, ruleName);
            }
            String businessDomain = ScmSupplierConstants.trimToNull(query.getBusinessDomain());
            if (businessDomain != null)
            {
                wrapper.eq(ScmDataScopeRule::getBusinessDomain, businessDomain);
            }
            String resourceType = ScmSupplierConstants.trimToNull(query.getResourceType());
            if (resourceType != null)
            {
                wrapper.eq(ScmDataScopeRule::getResourceType, resourceType);
            }
            String scopeMode = ScmSupplierConstants.upperOrNull(query.getScopeMode());
            if (scopeMode != null)
            {
                wrapper.eq(ScmDataScopeRule::getScopeMode,
                        ScmDataGovernanceConstants.requireOneOf(scopeMode,
                                ScmDataGovernanceConstants.SCOPE_MODES, "数据范围模式"));
            }
            String ruleStatus = ScmSupplierConstants.upperOrNull(query.getRuleStatus());
            if (ruleStatus != null)
            {
                wrapper.eq(ScmDataScopeRule::getRuleStatus,
                        ScmDataGovernanceConstants.requireOneOf(ruleStatus,
                                ScmDataGovernanceConstants.RULE_STATUSES, "规则状态"));
            }
        }
        wrapper.orderByDesc(ScmDataScopeRule::getCreatedAt)
                .orderByDesc(ScmDataScopeRule::getId);
        return ruleMapper.selectPage(page, wrapper)
                .convert(rule -> DataScopeRuleVO.from(rule, null));
    }

    @Override
    public DataScopeRuleVO dataScopeRuleDetail(Long ruleId)
    {
        ScmDataScopeRule rule = ruleMapper.selectById(ruleId);
        if (rule == null)
        {
            throw new ServiceException("数据范围规则不存在", HttpStatus.NOT_FOUND);
        }
        List<DataScopeRuleItemVO> items = ruleItemMapper.selectByRuleId(ruleId).stream()
                .map(DataScopeRuleItemVO::from).toList();
        return DataScopeRuleVO.from(rule, items);
    }

    @Override
    @Transactional
    public DataScopeAssignmentVO assignDataScope(DataScopeAssignmentCreateRequest request,
            Long operatorId, LocalDateTime assignedAt)
    {
        ScmDataGovernanceConstants.requireOperator(operatorId);
        if (request == null || request.ruleId() == null)
        {
            throw new ServiceException("数据范围授权请求不能为空");
        }
        if (assignedAt == null)
        {
            throw new ServiceException("授权时间不能为空");
        }
        ScmDataScopeRule rule = ruleMapper.selectById(request.ruleId());
        if (rule == null)
        {
            throw new ServiceException("数据范围规则不存在", HttpStatus.NOT_FOUND);
        }
        if (!"ACTIVE".equals(rule.getRuleStatus()))
        {
            throw new ServiceException("数据范围规则未启用");
        }
        String principalType = ScmDataGovernanceConstants.requireOneOf(request.principalType(),
                ScmDataGovernanceConstants.PRINCIPAL_TYPES, "授权主体类型");
        String principalId = ScmDataGovernanceConstants.requireText(request.principalId(),
                "授权主体标识不能为空");
        if ("PORTAL_IDENTITY".equals(principalType)
                && !ScmDataGovernanceConstants.PORTAL_BUSINESS_DOMAIN.equals(
                        rule.getBusinessDomain()))
        {
            throw new ServiceException("门户身份数据范围仅适用于供应商门户业务域");
        }
        ScmDataGovernanceConstants.requireEffectiveWindow(request.effectiveAt(),
                request.expireAt(), "数据范围授权");
        if (assignmentMapper.selectActiveByPrincipalAndRule(principalType, principalId,
                rule.getId()) != null)
        {
            throw new ServiceException("该主体已存在生效的数据范围授权", HttpStatus.CONFLICT);
        }
        ScmDataScopeAssignment assignment = new ScmDataScopeAssignment();
        assignment.setId(IdWorker.getId());
        assignment.setRuleId(rule.getId());
        assignment.setPrincipalType(principalType);
        assignment.setPrincipalId(principalId);
        assignment.setAssignmentStatus(ScmDataGovernanceConstants.ASSIGNMENT_ACTIVE);
        assignment.setEffectiveAt(request.effectiveAt());
        assignment.setExpireAt(request.expireAt());
        assignment.setAssignedBy(operatorId);
        assignment.setAssignedAt(assignedAt);
        assignment.setRemark(ScmSupplierConstants.trimToNull(request.remark()));
        try
        {
            assignmentMapper.insert(assignment);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("该主体已存在生效的数据范围授权", HttpStatus.CONFLICT);
        }
        return DataScopeAssignmentVO.from(assignment);
    }

    @Override
    @Transactional
    public DataScopeAssignmentVO revokeDataScopeAssignment(Long assignmentId, Long operatorId,
            LocalDateTime revokedAt)
    {
        ScmDataGovernanceConstants.requireOperator(operatorId);
        if (revokedAt == null)
        {
            throw new ServiceException("撤销时间不能为空");
        }
        ScmDataScopeAssignment assignment = assignmentMapper.selectByIdForUpdate(assignmentId);
        if (assignment == null)
        {
            throw new ServiceException("数据范围授权不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmDataGovernanceConstants.ASSIGNMENT_ACTIVE.equals(
                assignment.getAssignmentStatus()))
        {
            throw new ServiceException("仅生效中的授权可以撤销", HttpStatus.CONFLICT);
        }
        assignment.setAssignmentStatus(ScmDataGovernanceConstants.ASSIGNMENT_REVOKED);
        assignment.setRevokedBy(operatorId);
        assignment.setRevokedAt(revokedAt);
        assignmentMapper.updateById(assignment);
        return DataScopeAssignmentVO.from(assignment);
    }

    @Override
    @Transactional
    public ReconciliationTaskVO createReconciliationTask(
            ReconciliationTaskCreateRequest request, Long operatorId)
    {
        ScmDataGovernanceConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("对账任务请求不能为空");
        }
        String taskName = ScmDataGovernanceConstants.requireText(request.taskName(),
                "对账任务名称不能为空");
        String reconciliationType = ScmDataGovernanceConstants.requireOneOf(
                request.reconciliationType(), ScmDataGovernanceConstants.RECONCILIATION_TYPES,
                "对账类型");
        String sourceSystem = ScmDataGovernanceConstants.requireText(request.sourceSystem(),
                "来源系统不能为空");
        String targetSystem = ScmDataGovernanceConstants.requireText(request.targetSystem(),
                "目标系统不能为空");
        if (sourceSystem.equalsIgnoreCase(targetSystem))
        {
            throw new ServiceException("来源系统与目标系统不能相同");
        }
        String businessDomain = ScmDataGovernanceConstants.requireText(request.businessDomain(),
                "业务域不能为空");
        String executionMode = ScmDataGovernanceConstants.requireOneOf(request.executionMode(),
                ScmDataGovernanceConstants.EXECUTION_MODES, "执行方式");
        String scheduleExpression = ScmSupplierConstants.trimToNull(
                request.scheduleExpression());
        if ("SCHEDULED".equals(executionMode) && scheduleExpression == null)
        {
            throw new ServiceException("定时对账必须配置调度表达式");
        }
        String comparisonRule = ScmDataGovernanceConstants.requireText(
                request.comparisonRule(), "对账规则不能为空");
        if (request.ruleVersion() == null || request.ruleVersion() <= 0)
        {
            throw new ServiceException("对账规则版本必须为正数");
        }
        LocalDateTime now = LocalDateTime.now();
        ScmReconciliationTask task = new ScmReconciliationTask();
        task.setId(IdWorker.getId());
        task.setTaskCode(numberService.next(
                ScmDataGovernanceConstants.NUMBER_RULE_RECONCILIATION, task.getId()));
        task.setTaskName(taskName);
        task.setReconciliationType(reconciliationType);
        task.setSourceSystem(sourceSystem);
        task.setTargetSystem(targetSystem);
        task.setBusinessDomain(businessDomain);
        task.setExecutionMode(executionMode);
        task.setScheduleExpression(scheduleExpression);
        task.setComparisonRule(comparisonRule);
        task.setRuleVersion(request.ruleVersion());
        task.setTaskStatus("ACTIVE");
        task.setNextExecutionAt(request.nextExecutionAt());
        task.setCreatedBy(operatorId);
        task.setCreatedAt(now);
        try
        {
            taskMapper.insert(task);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("对账任务编号已存在", HttpStatus.CONFLICT);
        }
        return ReconciliationTaskVO.from(task);
    }

    @Override
    public ReconciliationTaskVO reconciliationTaskDetail(Long taskId)
    {
        ScmReconciliationTask task = taskMapper.selectById(taskId);
        if (task == null)
        {
            throw new ServiceException("对账任务不存在", HttpStatus.NOT_FOUND);
        }
        return ReconciliationTaskVO.from(task);
    }

    @Override
    public IPage<ReconciliationTaskVO> pageReconciliationTasks(
            Page<ScmReconciliationTask> page, ReconciliationTaskQuery query)
    {
        LambdaQueryWrapper<ScmReconciliationTask> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String taskCode = ScmSupplierConstants.trimToNull(query.getTaskCode());
            if (taskCode != null)
            {
                wrapper.eq(ScmReconciliationTask::getTaskCode, taskCode);
            }
            String taskName = ScmSupplierConstants.trimToNull(query.getTaskName());
            if (taskName != null)
            {
                wrapper.like(ScmReconciliationTask::getTaskName, taskName);
            }
            String type = ScmSupplierConstants.upperOrNull(query.getReconciliationType());
            if (type != null)
            {
                wrapper.eq(ScmReconciliationTask::getReconciliationType,
                        ScmDataGovernanceConstants.requireOneOf(type,
                                ScmDataGovernanceConstants.RECONCILIATION_TYPES, "对账类型"));
            }
            String status = ScmSupplierConstants.upperOrNull(query.getTaskStatus());
            if (status != null)
            {
                wrapper.eq(ScmReconciliationTask::getTaskStatus,
                        ScmDataGovernanceConstants.requireOneOf(status,
                                ScmDataGovernanceConstants.TASK_STATUSES, "任务状态"));
            }
            String sourceSystem = ScmSupplierConstants.trimToNull(query.getSourceSystem());
            if (sourceSystem != null)
            {
                wrapper.eq(ScmReconciliationTask::getSourceSystem, sourceSystem);
            }
            String targetSystem = ScmSupplierConstants.trimToNull(query.getTargetSystem());
            if (targetSystem != null)
            {
                wrapper.eq(ScmReconciliationTask::getTargetSystem, targetSystem);
            }
        }
        wrapper.orderByDesc(ScmReconciliationTask::getCreatedAt)
                .orderByDesc(ScmReconciliationTask::getId);
        return taskMapper.selectPage(page, wrapper).convert(ReconciliationTaskVO::from);
    }

    @Override
    @Transactional
    public ReconciliationExecutionVO submitReconciliationExecution(Long taskId,
            ReconciliationExecutionRequest request, LocalDateTime executedAt)
    {
        if (executedAt == null)
        {
            throw new ServiceException("对账执行时间不能为空");
        }
        if (request == null || request.details() == null || request.details().isEmpty())
        {
            throw new ServiceException("对账明细不能为空");
        }
        ScmReconciliationTask task = taskMapper.selectByIdForUpdate(taskId);
        if (task == null)
        {
            throw new ServiceException("对账任务不存在", HttpStatus.NOT_FOUND);
        }
        if (!"ACTIVE".equals(task.getTaskStatus()))
        {
            throw new ServiceException("仅启用中的对账任务可以执行", HttpStatus.CONFLICT);
        }
        Integer maxExecutionNo = detailMapper.selectMaxExecutionNo(taskId);
        int executionNo = maxExecutionNo == null ? 1 : maxExecutionNo + 1;
        LocalDateTime now = LocalDateTime.now();
        Set<String> detailKeys = new HashSet<>();
        List<ScmReconciliationDetail> entities = new ArrayList<>();
        for (ReconciliationDetailInput input : request.details())
        {
            if (input == null)
            {
                throw new ServiceException("对账明细不能为空");
            }
            String detailKey = ScmDataGovernanceConstants.requireText(input.detailKey(),
                    "对账对象标识不能为空");
            if (!detailKeys.add(detailKey))
            {
                throw new ServiceException("同一执行轮次对账对象标识不能重复");
            }
            String businessType = ScmDataGovernanceConstants.requireText(input.businessType(),
                    "业务类型不能为空");
            String businessId = ScmDataGovernanceConstants.requireText(input.businessId(),
                    "业务对象ID不能为空");
            String sourceReferenceId = ScmDataGovernanceConstants.requireText(
                    input.sourceReferenceId(), "来源记录ID不能为空");
            String targetReferenceId = ScmSupplierConstants.trimToNull(
                    input.targetReferenceId());
            String comparisonStatus = ScmDataGovernanceConstants.requireOneOf(
                    input.comparisonStatus(), ScmDataGovernanceConstants.COMPARISON_STATUSES,
                    "对账结果");
            String sourceDigest = normalizeDigest(input.sourceDigest(), "来源摘要");
            String targetDigest = normalizeDigest(input.targetDigest(), "目标摘要");
            ScmReconciliationDetail detail = new ScmReconciliationDetail();
            detail.setId(IdWorker.getId());
            detail.setTaskId(task.getId());
            detail.setExecutionNo(executionNo);
            detail.setDetailKey(detailKey);
            detail.setBusinessType(businessType);
            detail.setBusinessId(businessId);
            detail.setSourceSystem(task.getSourceSystem());
            detail.setSourceReferenceId(sourceReferenceId);
            detail.setTargetSystem(task.getTargetSystem());
            detail.setTargetReferenceId(targetReferenceId);
            detail.setComparisonStatus(comparisonStatus);
            detail.setSourceDigest(sourceDigest);
            detail.setTargetDigest(targetDigest);
            detail.setDifferenceSummary(ScmSupplierConstants.trimToNull(
                    input.differenceSummary()));
            detail.setProcessingStatus("MATCH".equals(comparisonStatus)
                    ? ScmDataGovernanceConstants.PROCESSING_NONE
                    : ScmDataGovernanceConstants.PROCESSING_OPEN);
            detail.setCreatedAt(now);
            entities.add(detail);
        }
        try
        {
            for (ScmReconciliationDetail detail : entities)
            {
                detailMapper.insert(detail);
            }
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("对账执行轮次明细已存在", HttpStatus.CONFLICT);
        }
        task.setLastExecutionAt(executedAt);
        task.setUpdatedAt(executedAt);
        taskMapper.updateById(task);
        List<ReconciliationDetailVO> detailVOs = entities.stream()
                .map(ReconciliationDetailVO::from).toList();
        int discrepancyCount = (int) entities.stream()
                .filter(detail -> !"MATCH".equals(detail.getComparisonStatus())).count();
        return new ReconciliationExecutionVO(taskId, executionNo, executedAt, entities.size(),
                discrepancyCount, detailVOs);
    }

    private static String normalizeDigest(String value, String label)
    {
        String digest = ScmSupplierConstants.trimToNull(value);
        if (digest != null && digest.length() > 64)
        {
            throw new ServiceException(label + "长度不能超过64");
        }
        return digest;
    }

    @Override
    public IPage<ReconciliationDetailVO> pageReconciliationDetails(
            Page<ScmReconciliationDetail> page, ReconciliationDetailQuery query)
    {
        LambdaQueryWrapper<ScmReconciliationDetail> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            if (query.getTaskId() != null)
            {
                wrapper.eq(ScmReconciliationDetail::getTaskId, query.getTaskId());
            }
            if (query.getExecutionNo() != null)
            {
                wrapper.eq(ScmReconciliationDetail::getExecutionNo, query.getExecutionNo());
            }
            String comparisonStatus = ScmSupplierConstants.upperOrNull(
                    query.getComparisonStatus());
            if (comparisonStatus != null)
            {
                wrapper.eq(ScmReconciliationDetail::getComparisonStatus,
                        ScmDataGovernanceConstants.requireOneOf(comparisonStatus,
                                ScmDataGovernanceConstants.COMPARISON_STATUSES, "对账结果"));
            }
            String processingStatus = ScmSupplierConstants.upperOrNull(
                    query.getProcessingStatus());
            if (processingStatus != null)
            {
                wrapper.eq(ScmReconciliationDetail::getProcessingStatus,
                        ScmDataGovernanceConstants.requireOneOf(processingStatus,
                                ScmDataGovernanceConstants.PROCESSING_STATUSES, "处理状态"));
            }
            String businessType = ScmSupplierConstants.trimToNull(query.getBusinessType());
            if (businessType != null)
            {
                wrapper.eq(ScmReconciliationDetail::getBusinessType, businessType);
            }
            String businessId = ScmSupplierConstants.trimToNull(query.getBusinessId());
            if (businessId != null)
            {
                wrapper.eq(ScmReconciliationDetail::getBusinessId, businessId);
            }
        }
        wrapper.orderByDesc(ScmReconciliationDetail::getCreatedAt)
                .orderByDesc(ScmReconciliationDetail::getId);
        return detailMapper.selectPage(page, wrapper).convert(ReconciliationDetailVO::from);
    }

    @Override
    @Transactional
    public ReconciliationDetailVO resolveReconciliationDetail(Long detailId,
            ReconciliationResolutionRequest request, Long operatorId, LocalDateTime resolvedAt)
    {
        ScmDataGovernanceConstants.requireOperator(operatorId);
        if (resolvedAt == null)
        {
            throw new ServiceException("处理时间不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("对账差异处理请求不能为空");
        }
        ScmReconciliationDetail detail = detailMapper.selectByIdForUpdate(detailId);
        if (detail == null)
        {
            throw new ServiceException("对账明细不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmDataGovernanceConstants.PROCESSING_OPEN.equals(detail.getProcessingStatus()))
        {
            throw new ServiceException("对账明细已处理，不能重复处理", HttpStatus.CONFLICT);
        }
        String resolutionType = ScmDataGovernanceConstants.requireOneOf(request.resolutionType(),
                ScmDataGovernanceConstants.RESOLUTION_TYPES, "处理方式");
        String resolutionRemark = ScmSupplierConstants.trimToNull(request.resolutionRemark());
        if ("IGNORE_WITH_REASON".equals(resolutionType) && resolutionRemark == null)
        {
            throw new ServiceException("忽略差异必须填写处理说明");
        }
        detail.setResolutionType(resolutionType);
        detail.setResolutionRemark(resolutionRemark);
        detail.setResolvedBy(operatorId);
        detail.setResolvedAt(resolvedAt);
        detail.setProcessingStatus("IGNORE_WITH_REASON".equals(resolutionType)
                ? ScmDataGovernanceConstants.PROCESSING_IGNORED
                : ScmDataGovernanceConstants.PROCESSING_RESOLVED);
        detailMapper.updateById(detail);
        return ReconciliationDetailVO.from(detail);
    }

    @Override
    @Transactional
    public StateTransitionLogVO appendStateTransition(StateTransitionRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("状态转换请求不能为空");
        }
        String aggregateType = ScmDataGovernanceConstants.requireText(request.aggregateType(),
                "业务对象类型不能为空");
        if (request.aggregateId() == null || request.aggregateId() <= 0)
        {
            throw new ServiceException("业务对象ID不能为空");
        }
        String newStatus = ScmDataGovernanceConstants.requireText(request.newStatus(),
                "新状态不能为空");
        String transitionEvent = ScmDataGovernanceConstants.requireText(
                request.transitionEvent(), "转换事件不能为空");
        String operatorType = ScmDataGovernanceConstants.requireOneOf(request.operatorType(),
                ScmDataGovernanceConstants.OPERATOR_TYPES, "操作人类型");
        String operatorId = ScmDataGovernanceConstants.requireText(request.operatorId(),
                "操作人ID不能为空");
        if (request.occurredAt() == null)
        {
            throw new ServiceException("业务发生时间不能为空");
        }
        Integer maxNo = logMapper.selectMaxTransitionNo(aggregateType, request.aggregateId());
        int transitionNo = maxNo == null ? 1 : maxNo + 1;
        ScmStateTransitionLog log = new ScmStateTransitionLog();
        log.setId(IdWorker.getId());
        log.setAggregateType(aggregateType);
        log.setAggregateId(request.aggregateId());
        log.setTransitionNo(transitionNo);
        log.setPreviousStatus(ScmSupplierConstants.trimToNull(request.previousStatus()));
        log.setNewStatus(newStatus);
        log.setTransitionEvent(transitionEvent);
        log.setOperatorType(operatorType);
        log.setOperatorId(operatorId);
        log.setTransitionReason(ScmSupplierConstants.trimToNull(request.transitionReason()));
        log.setSourceSystem(ScmSupplierConstants.trimToNull(request.sourceSystem()));
        log.setSourceEventId(ScmSupplierConstants.trimToNull(request.sourceEventId()));
        log.setOccurredAt(request.occurredAt());
        log.setCreatedAt(LocalDateTime.now());
        try
        {
            logMapper.insert(log);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("状态转换序号并发冲突，请重试", HttpStatus.CONFLICT);
        }
        return StateTransitionLogVO.from(log);
    }

    @Override
    public IPage<StateTransitionLogVO> pageStateTransitionLogs(
            Page<ScmStateTransitionLog> page, StateTransitionLogQuery query)
    {
        LambdaQueryWrapper<ScmStateTransitionLog> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String aggregateType = ScmSupplierConstants.trimToNull(query.getAggregateType());
            if (aggregateType != null)
            {
                wrapper.eq(ScmStateTransitionLog::getAggregateType, aggregateType);
            }
            if (query.getAggregateId() != null)
            {
                wrapper.eq(ScmStateTransitionLog::getAggregateId, query.getAggregateId());
            }
            String operatorId = ScmSupplierConstants.trimToNull(query.getOperatorId());
            if (operatorId != null)
            {
                wrapper.eq(ScmStateTransitionLog::getOperatorId, operatorId);
            }
            String newStatus = ScmSupplierConstants.trimToNull(query.getNewStatus());
            if (newStatus != null)
            {
                wrapper.eq(ScmStateTransitionLog::getNewStatus, newStatus);
            }
        }
        wrapper.orderByDesc(ScmStateTransitionLog::getOccurredAt)
                .orderByDesc(ScmStateTransitionLog::getId);
        return logMapper.selectPage(page, wrapper).convert(StateTransitionLogVO::from);
    }

    @Override
    public StateTransitionLogVO stateTransitionLogDetail(Long logId)
    {
        ScmStateTransitionLog log = logMapper.selectById(logId);
        if (log == null)
        {
            throw new ServiceException("状态转换日志不存在", HttpStatus.NOT_FOUND);
        }
        return StateTransitionLogVO.from(log);
    }

    @Override
    @Transactional
    public RetentionPolicyVO createRetentionPolicy(RetentionPolicyCreateRequest request,
            Long operatorId)
    {
        ScmDataGovernanceConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("数据保留策略请求不能为空");
        }
        String policyCode = ScmDataGovernanceConstants.requireText(request.policyCode(),
                "策略编码不能为空");
        String policyName = ScmDataGovernanceConstants.requireText(request.policyName(),
                "策略名称不能为空");
        String businessDomain = ScmDataGovernanceConstants.requireText(request.businessDomain(),
                "业务域不能为空");
        String resourceType = ScmDataGovernanceConstants.requireText(request.resourceType(),
                "数据类型不能为空");
        String retentionType = ScmDataGovernanceConstants.requireOneOf(request.retentionType(),
                ScmDataGovernanceConstants.RETENTION_TYPES, "保留方式");
        Integer retentionDays = request.retentionDays();
        if ("FIXED_DAYS".equals(retentionType))
        {
            if (retentionDays == null)
            {
                throw new ServiceException("固定期限保留策略必须设置保留天数");
            }
            if (retentionDays <= 0)
            {
                throw new ServiceException("保留天数必须为正数");
            }
        }
        else if (retentionDays != null && retentionDays <= 0)
        {
            throw new ServiceException("保留天数必须为正数");
        }
        int archiveEnabled = ScmSupplierConstants.requireFlag(request.archiveEnabled(),
                "是否归档", ScmSupplierConstants.FLAG_NO);
        int deleteEnabled = ScmSupplierConstants.requireFlag(request.deleteEnabled(),
                "是否允许删除", ScmSupplierConstants.FLAG_NO);
        int legalHoldEnabled = ScmSupplierConstants.requireFlag(request.legalHoldEnabled(),
                "是否支持法律保留", ScmSupplierConstants.FLAG_NO);
        ScmDataGovernanceConstants.requireEffectiveWindow(request.effectiveAt(),
                request.expireAt(), "数据保留策略");
        Integer maxVersion = retentionMapper.selectMaxVersionByCode(policyCode);
        int policyVersion = maxVersion == null ? 1 : maxVersion + 1;
        ScmDataRetentionPolicy policy = new ScmDataRetentionPolicy();
        policy.setId(IdWorker.getId());
        policy.setPolicyCode(policyCode);
        policy.setPolicyName(policyName);
        policy.setBusinessDomain(businessDomain);
        policy.setResourceType(resourceType);
        policy.setRetentionType(retentionType);
        policy.setRetentionDays(retentionDays);
        policy.setArchiveEnabled(archiveEnabled);
        policy.setDeleteEnabled(deleteEnabled);
        policy.setLegalHoldEnabled(legalHoldEnabled);
        policy.setPolicyVersion(policyVersion);
        policy.setPolicyStatus("ACTIVE");
        policy.setEffectiveAt(request.effectiveAt());
        policy.setExpireAt(request.expireAt());
        policy.setDescription(ScmSupplierConstants.trimToNull(request.description()));
        policy.setCreatedBy(operatorId);
        policy.setCreatedAt(LocalDateTime.now());
        try
        {
            retentionMapper.insert(policy);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("数据保留策略版本已存在", HttpStatus.CONFLICT);
        }
        return RetentionPolicyVO.from(policy);
    }

    @Override
    public IPage<RetentionPolicyVO> pageRetentionPolicies(
            Page<ScmDataRetentionPolicy> page, RetentionPolicyQuery query)
    {
        LambdaQueryWrapper<ScmDataRetentionPolicy> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String policyCode = ScmSupplierConstants.trimToNull(query.getPolicyCode());
            if (policyCode != null)
            {
                wrapper.eq(ScmDataRetentionPolicy::getPolicyCode, policyCode);
            }
            String businessDomain = ScmSupplierConstants.trimToNull(query.getBusinessDomain());
            if (businessDomain != null)
            {
                wrapper.eq(ScmDataRetentionPolicy::getBusinessDomain, businessDomain);
            }
            String resourceType = ScmSupplierConstants.trimToNull(query.getResourceType());
            if (resourceType != null)
            {
                wrapper.eq(ScmDataRetentionPolicy::getResourceType, resourceType);
            }
            String policyStatus = ScmSupplierConstants.upperOrNull(query.getPolicyStatus());
            if (policyStatus != null)
            {
                wrapper.eq(ScmDataRetentionPolicy::getPolicyStatus,
                        ScmDataGovernanceConstants.requireOneOf(policyStatus,
                                ScmDataGovernanceConstants.POLICY_STATUSES, "策略状态"));
            }
        }
        wrapper.orderByDesc(ScmDataRetentionPolicy::getCreatedAt)
                .orderByDesc(ScmDataRetentionPolicy::getId);
        return retentionMapper.selectPage(page, wrapper).convert(RetentionPolicyVO::from);
    }

    @Override
    public RetentionPolicyVO retentionPolicyDetail(Long policyId)
    {
        ScmDataRetentionPolicy policy = retentionMapper.selectById(policyId);
        if (policy == null)
        {
            throw new ServiceException("数据保留策略不存在", HttpStatus.NOT_FOUND);
        }
        return RetentionPolicyVO.from(policy);
    }
}
