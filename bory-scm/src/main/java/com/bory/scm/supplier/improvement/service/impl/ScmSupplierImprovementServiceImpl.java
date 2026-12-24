package com.bory.scm.supplier.improvement.service.impl;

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
import com.bory.common.utils.StringUtils;
import com.bory.scm.supplier.improvement.constants.ScmSupplierImprovementConstants;
import com.bory.scm.supplier.improvement.domain.ScmSupplierImprovementAction;
import com.bory.scm.supplier.improvement.domain.ScmSupplierImprovementPlan;
import com.bory.scm.supplier.improvement.domain.ScmSupplierImprovementVerification;
import com.bory.scm.supplier.improvement.dto.ScmSupplierImprovementDtos.ActionCreateRequest;
import com.bory.scm.supplier.improvement.dto.ScmSupplierImprovementDtos.ActionSubmitRequest;
import com.bory.scm.supplier.improvement.dto.ScmSupplierImprovementDtos.PlanCreateRequest;
import com.bory.scm.supplier.improvement.dto.ScmSupplierImprovementDtos.PlanQuery;
import com.bory.scm.supplier.improvement.dto.ScmSupplierImprovementDtos.VerificationCreateRequest;
import com.bory.scm.supplier.improvement.mapper.ScmSupplierImprovementActionMapper;
import com.bory.scm.supplier.improvement.mapper.ScmSupplierImprovementPlanMapper;
import com.bory.scm.supplier.improvement.mapper.ScmSupplierImprovementVerificationMapper;
import com.bory.scm.supplier.improvement.service.IScmSupplierImprovementService;
import com.bory.scm.supplier.improvement.vo.ScmSupplierImprovementVOs.ActionVO;
import com.bory.scm.supplier.improvement.vo.ScmSupplierImprovementVOs.PlanDetailVO;
import com.bory.scm.supplier.improvement.vo.ScmSupplierImprovementVOs.PlanVO;
import com.bory.scm.supplier.improvement.vo.ScmSupplierImprovementVOs.VerificationVO;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.domain.ScmSupplierContact;
import com.bory.scm.supplier.master.mapper.ScmSupplierContactMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceAssessment;
import com.bory.scm.supplier.performance.mapper.ScmSupplierPerformanceAssessmentMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEvent;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskEventMapper;

@Service
public class ScmSupplierImprovementServiceImpl implements IScmSupplierImprovementService
{
    private final ScmSupplierImprovementPlanMapper planMapper;
    private final ScmSupplierImprovementActionMapper actionMapper;
    private final ScmSupplierImprovementVerificationMapper verificationMapper;
    private final ScmSupplierMapper supplierMapper;
    private final ScmSupplierContactMapper contactMapper;
    private final ScmSupplierPerformanceAssessmentMapper assessmentMapper;
    private final ScmSupplierRiskEventMapper riskEventMapper;
    private final ScmNumberService numberService;

    public ScmSupplierImprovementServiceImpl(ScmSupplierImprovementPlanMapper planMapper,
            ScmSupplierImprovementActionMapper actionMapper,
            ScmSupplierImprovementVerificationMapper verificationMapper, ScmSupplierMapper supplierMapper,
            ScmSupplierContactMapper contactMapper,
            ScmSupplierPerformanceAssessmentMapper assessmentMapper,
            ScmSupplierRiskEventMapper riskEventMapper, ScmNumberService numberService)
    {
        this.planMapper = planMapper;
        this.actionMapper = actionMapper;
        this.verificationMapper = verificationMapper;
        this.supplierMapper = supplierMapper;
        this.contactMapper = contactMapper;
        this.assessmentMapper = assessmentMapper;
        this.riskEventMapper = riskEventMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<PlanVO> pagePlans(Page<ScmSupplierImprovementPlan> page, PlanQuery query)
    {
        LambdaQueryWrapper<ScmSupplierImprovementPlan> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierImprovementPlan::getPlanCode, keyword)
                        .or().like(ScmSupplierImprovementPlan::getPlanName, keyword));
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierImprovementPlan::getSupplierId, query.getSupplierId());
            }
            String improvementType = ScmSupplierConstants.upperOrNull(query.getImprovementType());
            if (improvementType != null)
            {
                wrapper.eq(ScmSupplierImprovementPlan::getImprovementType,
                        ScmSupplierImprovementConstants.requireOneOf(improvementType,
                                ScmSupplierImprovementConstants.IMPROVEMENT_TYPES, "改善类型"));
            }
            String sourceType = ScmSupplierConstants.upperOrNull(query.getSourceType());
            if (sourceType != null)
            {
                wrapper.eq(ScmSupplierImprovementPlan::getSourceType,
                        ScmSupplierImprovementConstants.requireOneOf(sourceType,
                                ScmSupplierImprovementConstants.SOURCE_TYPES, "改善计划来源类型"));
            }
            String priority = ScmSupplierConstants.upperOrNull(query.getPriority());
            if (priority != null)
            {
                wrapper.eq(ScmSupplierImprovementPlan::getPriority,
                        ScmSupplierImprovementConstants.requireOneOf(priority,
                                ScmSupplierImprovementConstants.PRIORITIES, "改善计划优先级"));
            }
            String status = ScmSupplierConstants.upperOrNull(query.getPlanStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierImprovementPlan::getPlanStatus,
                        ScmSupplierImprovementConstants.requireOneOf(status,
                                ScmSupplierImprovementConstants.PLAN_STATUSES, "改善计划状态"));
            }
        }
        wrapper.orderByDesc(ScmSupplierImprovementPlan::getCreatedAt)
                .orderByDesc(ScmSupplierImprovementPlan::getId);
        return planMapper.selectPage(page, wrapper).convert(PlanVO::from);
    }

    @Override
    public PlanDetailVO planDetail(Long planId)
    {
        ScmSupplierImprovementPlan plan = planMapper.selectById(planId);
        if (plan == null)
        {
            throw new ServiceException("改善计划不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierImprovementAction> actions = actionMapper.selectByPlanId(planId);
        List<ScmSupplierImprovementVerification> verifications = verificationMapper
                .selectByPlanId(planId);
        return new PlanDetailVO(PlanVO.from(plan),
                actions == null ? List.of() : actions.stream().map(ActionVO::from).toList(),
                verifications == null ? List.of()
                        : verifications.stream().map(VerificationVO::from).toList());
    }

    @Override
    @Transactional
    public PlanDetailVO createPlan(PlanCreateRequest request, Long operatorId)
    {
        ScmSupplierImprovementConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("改善计划请求不能为空");
        }
        if (request.supplierId() == null)
        {
            throw new ServiceException("供应商不能为空");
        }
        ScmSupplier supplier = supplierMapper.selectById(request.supplierId());
        if (supplier == null || Integer.valueOf(1).equals(supplier.getDeleted()))
        {
            throw new ServiceException("供应商不存在", HttpStatus.NOT_FOUND);
        }
        String planName = requireText(request.planName(), "改善计划名称不能为空");
        String improvementType = ScmSupplierImprovementConstants.requireOneOf(
                request.improvementType(), ScmSupplierImprovementConstants.IMPROVEMENT_TYPES, "改善类型");
        String sourceType = ScmSupplierImprovementConstants.requireOneOf(request.sourceType(),
                ScmSupplierImprovementConstants.SOURCE_TYPES, "改善计划来源类型");
        String priority = StringUtils.isBlank(request.priority()) ? "MEDIUM"
                : ScmSupplierImprovementConstants.requireOneOf(request.priority(),
                        ScmSupplierImprovementConstants.PRIORITIES, "改善计划优先级");
        String description = requireText(request.planDescription(), "改善计划内容不能为空");
        if (request.internalOwnerId() == null)
        {
            throw new ServiceException("内部责任人不能为空");
        }
        if (request.plannedFinishAt() == null)
        {
            throw new ServiceException("计划完成时间不能为空");
        }
        validateSource(request, sourceType);
        if (request.sourceId() != null && planMapper.countActiveBySource(request.supplierId(),
                sourceType, request.sourceId(), improvementType) > 0)
        {
            throw new ServiceException("同一来源同一改善类型已存在未关闭的改善计划");
        }
        if (request.responsibleSupplierContactId() != null)
        {
            ScmSupplierContact contact = contactMapper.selectById(request.responsibleSupplierContactId());
            if (contact == null || !Integer.valueOf(1).equals(contact.getIsActive())
                    || contact.getSupplierId() == null
                    || !contact.getSupplierId().equals(request.supplierId()))
            {
                throw new ServiceException("供应商责任联系人必须是该供应商有效联系人");
            }
        }
        LocalDateTime now = LocalDateTime.now();
        Long planId = IdWorker.getId();
        ScmSupplierImprovementPlan plan = new ScmSupplierImprovementPlan();
        plan.setId(planId);
        plan.setPlanCode(numberService.next(ScmSupplierImprovementConstants.NUMBER_RULE_PLAN, planId));
        plan.setSupplierId(request.supplierId());
        plan.setPlanName(planName);
        plan.setImprovementType(improvementType);
        plan.setSourceType(sourceType);
        plan.setSourceId(request.sourceId());
        plan.setSourceReferenceNo(ScmSupplierConstants.trimToNull(request.sourceReferenceNo()));
        plan.setPriority(priority);
        plan.setPlanStatus(ScmSupplierImprovementConstants.PLAN_IN_PROGRESS);
        plan.setPlanDescription(description);
        plan.setExpectedResult(ScmSupplierConstants.trimToNull(request.expectedResult()));
        plan.setResponsibleSupplierContactId(request.responsibleSupplierContactId());
        plan.setInternalOwnerId(request.internalOwnerId());
        plan.setPlannedStartAt(request.plannedStartAt());
        plan.setPlannedFinishAt(request.plannedFinishAt());
        plan.setCreatedBy(operatorId);
        plan.setCreatedAt(now);
        try
        {
            planMapper.insert(plan);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("改善计划编码重复", HttpStatus.CONFLICT);
        }
        return new PlanDetailVO(PlanVO.from(plan), List.of(), List.of());
    }

    private void validateSource(PlanCreateRequest request, String sourceType)
    {
        if ("PERFORMANCE_ASSESSMENT".equals(sourceType))
        {
            if (request.sourceId() == null)
            {
                throw new ServiceException("改善计划来源记录不存在");
            }
            ScmSupplierPerformanceAssessment assessment = assessmentMapper
                    .selectById(request.sourceId());
            if (assessment == null || assessment.getSupplierId() == null
                    || !assessment.getSupplierId().equals(request.supplierId()))
            {
                throw new ServiceException("改善计划来源记录不存在");
            }
        }
        else if ("RISK_EVENT".equals(sourceType))
        {
            if (request.sourceId() == null)
            {
                throw new ServiceException("改善计划来源记录不存在");
            }
            ScmSupplierRiskEvent event = riskEventMapper.selectById(request.sourceId());
            if (event == null || event.getSupplierId() == null
                    || !event.getSupplierId().equals(request.supplierId()))
            {
                throw new ServiceException("改善计划来源记录不存在");
            }
        }
    }

    @Override
    @Transactional
    public ActionVO addAction(Long planId, ActionCreateRequest request, Long operatorId)
    {
        ScmSupplierImprovementConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("改善行动请求不能为空");
        }
        ScmSupplierImprovementPlan plan = planMapper.selectByIdForUpdate(planId);
        if (plan == null)
        {
            throw new ServiceException("改善计划不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierImprovementConstants.PLAN_IN_PROGRESS.equals(plan.getPlanStatus())
                && !ScmSupplierImprovementConstants.PLAN_PENDING_VERIFICATION
                        .equals(plan.getPlanStatus()))
        {
            throw new ServiceException("当前改善计划状态不允许添加改善行动");
        }
        String title = requireText(request.actionTitle(), "行动标题不能为空");
        String description = requireText(request.actionDescription(), "行动内容不能为空");
        String responsibleType = ScmSupplierImprovementConstants.requireOneOf(
                request.responsibleType(), ScmSupplierImprovementConstants.RESPONSIBLE_TYPES,
                "责任主体类型");
        String responsibleId = requireText(request.responsibleId(), "责任人不能为空");
        validateResponsible(plan, responsibleType, responsibleId);
        if (request.plannedFinishAt() == null)
        {
            throw new ServiceException("行动计划完成时间不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        int actionNo = actionMapper.selectMaxActionNo(planId) + 1;
        ScmSupplierImprovementAction action = new ScmSupplierImprovementAction();
        action.setId(IdWorker.getId());
        action.setPlanId(planId);
        action.setActionNo(actionNo);
        action.setActionTitle(title);
        action.setActionDescription(description);
        action.setResponsibleType(responsibleType);
        action.setResponsibleId(responsibleId);
        action.setActionStatus(ScmSupplierImprovementConstants.ACTION_PENDING);
        action.setPlannedStartAt(request.plannedStartAt());
        action.setPlannedFinishAt(request.plannedFinishAt());
        action.setCreatedAt(now);
        try
        {
            actionMapper.insert(action);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("改善行动序号重复", HttpStatus.CONFLICT);
        }
        return ActionVO.from(action);
    }

    private void validateResponsible(ScmSupplierImprovementPlan plan, String responsibleType,
            String responsibleId)
    {
        if ("INTERNAL".equals(responsibleType))
        {
            Long employeeId = parseLong(responsibleId);
            if (employeeId == null || employeeId <= 0)
            {
                throw new ServiceException("内部责任人必须是内部员工ID");
            }
        }
        else if ("SUPPLIER".equals(responsibleType))
        {
            Long contactId = parseLong(responsibleId);
            if (contactId == null || contactId <= 0)
            {
                throw new ServiceException("供应商责任人必须是该供应商有效联系人");
            }
            ScmSupplierContact contact = contactMapper.selectById(contactId);
            if (contact == null || !Integer.valueOf(1).equals(contact.getIsActive())
                    || contact.getSupplierId() == null
                    || !contact.getSupplierId().equals(plan.getSupplierId()))
            {
                throw new ServiceException("供应商责任人必须是该供应商有效联系人");
            }
        }
    }

    private static Long parseLong(String value)
    {
        try
        {
            return Long.valueOf(value.trim());
        }
        catch (NumberFormatException ex)
        {
            return null;
        }
    }

    @Override
    @Transactional
    public ActionVO submitAction(Long planId, Long actionId, ActionSubmitRequest request,
            Long operatorId)
    {
        ScmSupplierImprovementConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("改善行动提交请求不能为空");
        }
        ScmSupplierImprovementPlan plan = planMapper.selectByIdForUpdate(planId);
        if (plan == null)
        {
            throw new ServiceException("改善计划不存在", HttpStatus.NOT_FOUND);
        }
        ScmSupplierImprovementAction action = actionMapper.selectByIdForUpdate(actionId);
        if (action == null || !planId.equals(action.getPlanId()))
        {
            throw new ServiceException("改善行动不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierImprovementConstants.PLAN_IN_PROGRESS.equals(plan.getPlanStatus())
                && !ScmSupplierImprovementConstants.PLAN_PENDING_VERIFICATION
                        .equals(plan.getPlanStatus()))
        {
            throw new ServiceException("当前改善计划状态不允许提交改善行动");
        }
        if (!ScmSupplierImprovementConstants.ACTION_PENDING.equals(action.getActionStatus())
                && !ScmSupplierImprovementConstants.ACTION_REWORK_REQUIRED
                        .equals(action.getActionStatus()))
        {
            throw new ServiceException("仅待执行或需返工的改善行动允许提交");
        }
        String completionResult = requireText(request.completionResult(), "完成结果不能为空");
        LocalDateTime now = LocalDateTime.now();
        action.setActionStatus(ScmSupplierImprovementConstants.ACTION_SUBMITTED);
        action.setCompletionResult(completionResult);
        action.setEvidenceFileId(request.evidenceFileId());
        action.setSubmittedAt(now);
        action.setUpdatedAt(now);
        actionMapper.updateById(action);
        plan.setPlanStatus(ScmSupplierImprovementConstants.PLAN_PENDING_VERIFICATION);
        plan.setUpdatedAt(now);
        planMapper.updateById(plan);
        return ActionVO.from(action);
    }

    @Override
    @Transactional
    public VerificationVO addVerification(Long planId, VerificationCreateRequest request,
            Long operatorId)
    {
        ScmSupplierImprovementConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("改善验证请求不能为空");
        }
        ScmSupplierImprovementPlan plan = planMapper.selectByIdForUpdate(planId);
        if (plan == null)
        {
            throw new ServiceException("改善计划不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierImprovementConstants.PLAN_PENDING_VERIFICATION
                .equals(plan.getPlanStatus()))
        {
            throw new ServiceException("仅待验证状态的改善计划允许添加验证");
        }
        ScmSupplierImprovementAction action = null;
        if (request.actionId() != null)
        {
            action = actionMapper.selectByIdForUpdate(request.actionId());
            if (action == null)
            {
                action = actionMapper.selectById(request.actionId());
            }
            if (action == null || !planId.equals(action.getPlanId()))
            {
                throw new ServiceException("改善行动不存在", HttpStatus.NOT_FOUND);
            }
            if (!ScmSupplierImprovementConstants.ACTION_SUBMITTED.equals(action.getActionStatus()))
            {
                throw new ServiceException("仅已提交的改善行动允许验证");
            }
        }
        String verificationType = ScmSupplierImprovementConstants.requireOneOf(
                request.verificationType(), ScmSupplierImprovementConstants.VERIFICATION_TYPES,
                "验证方式");
        String verificationResult = ScmSupplierImprovementConstants.requireOneOf(
                request.verificationResult(), ScmSupplierImprovementConstants.VERIFICATION_RESULTS,
                "验证结果");
        Integer maxRound = request.actionId() == null ? null
                : verificationMapper.selectMaxRoundByAction(planId, request.actionId());
        int round = (maxRound == null ? 0 : maxRound) + 1;
        LocalDateTime now = LocalDateTime.now();
        Long verificationId = IdWorker.getId();
        ScmSupplierImprovementVerification verification = new ScmSupplierImprovementVerification();
        verification.setId(verificationId);
        verification.setVerificationCode(numberService.next(
                ScmSupplierImprovementConstants.NUMBER_RULE_VERIFICATION, verificationId));
        verification.setPlanId(planId);
        verification.setActionId(request.actionId());
        verification.setVerificationRound(round);
        verification.setVerificationType(verificationType);
        verification.setVerificationResult(verificationResult);
        verification.setVerificationDescription(
                ScmSupplierConstants.trimToNull(request.verificationDescription()));
        verification.setEvidenceFileId(request.evidenceFileId());
        verification.setVerifierId(operatorId);
        verification.setVerifiedAt(now);
        verification.setNextVerificationAt(request.nextVerificationAt());
        verification.setCreatedAt(now);
        try
        {
            verificationMapper.insert(verification);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("改善验证轮次重复", HttpStatus.CONFLICT);
        }
        if (ScmSupplierImprovementConstants.RESULT_FAIL.equals(verificationResult)
                || ScmSupplierImprovementConstants.RESULT_PARTIAL.equals(verificationResult))
        {
            if (action != null)
            {
                action.setActionStatus(ScmSupplierImprovementConstants.ACTION_REWORK_REQUIRED);
                action.setUpdatedAt(now);
                actionMapper.updateById(action);
            }
            plan.setPlanStatus(ScmSupplierImprovementConstants.PLAN_IN_PROGRESS);
            plan.setUpdatedAt(now);
            planMapper.updateById(plan);
        }
        else if (ScmSupplierImprovementConstants.RESULT_PASS.equals(verificationResult))
        {
            if (action != null)
            {
                action.setActionStatus(ScmSupplierImprovementConstants.ACTION_COMPLETED);
                action.setActualFinishAt(now);
                action.setUpdatedAt(now);
                actionMapper.updateById(action);
            }
            List<ScmSupplierImprovementAction> actions = actionMapper.selectByPlanId(planId);
            boolean allCompleted = actions != null && !actions.isEmpty()
                    && actions.stream()
                            .filter(item -> item != null
                                    && !ScmSupplierImprovementConstants.ACTION_CANCELLED
                                            .equals(item.getActionStatus()))
                            .allMatch(item -> ScmSupplierImprovementConstants.ACTION_COMPLETED
                                    .equals(item.getActionStatus()));
            if (allCompleted)
            {
                plan.setPlanStatus(ScmSupplierImprovementConstants.PLAN_COMPLETED);
                plan.setActualFinishAt(now);
                plan.setUpdatedAt(now);
                planMapper.updateById(plan);
            }
        }
        return VerificationVO.from(verification);
    }

    @Override
    @Transactional
    public PlanVO closePlan(Long planId, Long operatorId)
    {
        ScmSupplierImprovementConstants.requireOperator(operatorId);
        ScmSupplierImprovementPlan plan = planMapper.selectByIdForUpdate(planId);
        if (plan == null)
        {
            throw new ServiceException("改善计划不存在", HttpStatus.NOT_FOUND);
        }
        if (ScmSupplierImprovementConstants.PLAN_CANCELLED.equals(plan.getPlanStatus()))
        {
            throw new ServiceException("改善计划已关闭或取消，不能重复关闭");
        }
        List<ScmSupplierImprovementAction> actions = actionMapper.selectByPlanId(planId);
        if (actions != null && actions.stream()
                .filter(item -> item != null
                        && !ScmSupplierImprovementConstants.ACTION_CANCELLED
                                .equals(item.getActionStatus()))
                .anyMatch(item -> !ScmSupplierImprovementConstants.ACTION_COMPLETED
                        .equals(item.getActionStatus())))
        {
            throw new ServiceException("仍有未完成的改善行动，不能关闭改善计划");
        }
        List<ScmSupplierImprovementVerification> verifications = verificationMapper
                .selectByPlanId(planId);
        boolean passed = verifications != null && verifications.stream()
                .anyMatch(item -> item != null && ScmSupplierImprovementConstants.RESULT_PASS
                        .equals(item.getVerificationResult()));
        if (!passed)
        {
            throw new ServiceException("缺少通过的改善验证记录，不能关闭改善计划");
        }
        if (ScmSupplierImprovementConstants.PLAN_CLOSED.equals(plan.getPlanStatus()))
        {
            throw new ServiceException("改善计划已关闭或取消，不能重复关闭");
        }
        plan.setPlanStatus(ScmSupplierImprovementConstants.PLAN_CLOSED);
        plan.setUpdatedAt(LocalDateTime.now());
        planMapper.updateById(plan);
        return PlanVO.from(plan);
    }

    @Override
    @Transactional
    public PlanVO cancelPlan(Long planId, Long operatorId)
    {
        ScmSupplierImprovementConstants.requireOperator(operatorId);
        ScmSupplierImprovementPlan plan = planMapper.selectByIdForUpdate(planId);
        if (plan == null)
        {
            throw new ServiceException("改善计划不存在", HttpStatus.NOT_FOUND);
        }
        if (ScmSupplierImprovementConstants.PLAN_CLOSED.equals(plan.getPlanStatus())
                || ScmSupplierImprovementConstants.PLAN_CANCELLED.equals(plan.getPlanStatus())
                || ScmSupplierImprovementConstants.PLAN_COMPLETED.equals(plan.getPlanStatus()))
        {
            throw new ServiceException("当前改善计划状态不允许取消");
        }
        plan.setPlanStatus(ScmSupplierImprovementConstants.PLAN_CANCELLED);
        plan.setUpdatedAt(LocalDateTime.now());
        planMapper.updateById(plan);
        return PlanVO.from(plan);
    }

    private static String requireText(String value, String message)
    {
        String text = ScmSupplierConstants.trimToNull(value);
        if (text == null)
        {
            throw new ServiceException(message);
        }
        return text;
    }
}
