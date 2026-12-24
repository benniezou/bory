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
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.risk.constants.ScmSupplierRiskConstants;
import com.bory.scm.supplier.risk.domain.ScmSupplierSuspension;
import com.bory.scm.supplier.risk.domain.ScmSupplierSuspensionHistory;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.OperationReasonRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.SuspensionCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.SuspensionQuery;
import com.bory.scm.supplier.risk.mapper.ScmSupplierSuspensionHistoryMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierSuspensionMapper;
import com.bory.scm.supplier.risk.service.IScmSupplierSuspensionService;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.SuspensionDetailVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.SuspensionHistoryVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.SuspensionVO;

@Service
public class ScmSupplierSuspensionServiceImpl implements IScmSupplierSuspensionService
{
    private final ScmSupplierSuspensionMapper suspensionMapper;
    private final ScmSupplierSuspensionHistoryMapper historyMapper;
    private final ScmSupplierMapper supplierMapper;
    private final ScmNumberService numberService;

    public ScmSupplierSuspensionServiceImpl(ScmSupplierSuspensionMapper suspensionMapper,
            ScmSupplierSuspensionHistoryMapper historyMapper, ScmSupplierMapper supplierMapper,
            ScmNumberService numberService)
    {
        this.suspensionMapper = suspensionMapper;
        this.historyMapper = historyMapper;
        this.supplierMapper = supplierMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<SuspensionVO> pageSuspensions(Page<ScmSupplierSuspension> page, SuspensionQuery query)
    {
        LambdaQueryWrapper<ScmSupplierSuspension> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.like(ScmSupplierSuspension::getSuspensionCode, keyword);
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierSuspension::getSupplierId, query.getSupplierId());
            }
            String scope = ScmSupplierConstants.upperOrNull(query.getSuspensionScope());
            if (scope != null)
            {
                wrapper.eq(ScmSupplierSuspension::getSuspensionScope,
                        ScmSupplierRiskConstants.requireSuspensionScope(scope));
            }
            String status = ScmSupplierConstants.upperOrNull(query.getSuspensionStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierSuspension::getSuspensionStatus,
                        ScmSupplierRiskConstants.requireSuspensionStatus(status));
            }
        }
        wrapper.orderByDesc(ScmSupplierSuspension::getCreatedAt)
                .orderByDesc(ScmSupplierSuspension::getId);
        return suspensionMapper.selectPage(page, wrapper).convert(SuspensionVO::from);
    }

    @Override
    public SuspensionDetailVO suspensionDetail(Long suspensionId)
    {
        ScmSupplierSuspension suspension = suspensionMapper.selectById(suspensionId);
        if (suspension == null)
        {
            throw new ServiceException("供应商暂停记录不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierSuspensionHistory> histories = historyMapper.selectBySuspensionId(suspensionId);
        List<SuspensionHistoryVO> historyVOs = histories == null ? List.of()
                : histories.stream().map(SuspensionHistoryVO::from).toList();
        return new SuspensionDetailVO(SuspensionVO.from(suspension), historyVOs);
    }

    @Override
    @Transactional
    public SuspensionDetailVO createSuspension(SuspensionCreateRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("供应商暂停请求不能为空");
        }
        if (request.supplierId() == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
        ScmSupplier supplier = supplierMapper.selectById(request.supplierId());
        if (supplier == null || (supplier.getDeleted() != null && supplier.getDeleted() != 0))
        {
            throw new ServiceException("供应商不存在", HttpStatus.NOT_FOUND);
        }
        String scope = ScmSupplierRiskConstants.requireSuspensionScope(request.suspensionScope());
        String targetType = ScmSupplierConstants.upperOrNull(request.targetType());
        if (targetType == null)
        {
            targetType = scope;
        }
        else
        {
            targetType = ScmSupplierRiskConstants.requireSuspensionScope(targetType);
        }
        Long targetId = request.targetId();
        if (targetId == null && "SUPPLIER".equals(scope))
        {
            targetId = request.supplierId();
        }
        if (targetId == null)
        {
            throw new ServiceException("暂停目标ID不能为空");
        }
        String reasonType = ScmSupplierConstants.upperOrNull(request.suspensionReasonType());
        if (reasonType == null)
        {
            throw new ServiceException("暂停原因类型不能为空");
        }
        String reason = ScmSupplierConstants.trimToNull(request.suspensionReason());
        if (reason == null)
        {
            throw new ServiceException("暂停原因不能为空");
        }
        int approvalRequired = ScmSupplierConstants.requireFlag(request.approvalRequired(), "审批标记",
                ScmSupplierRiskConstants.FLAG_YES);
        boolean emergency = Boolean.TRUE.equals(request.emergencyImmediate());
        int openCount = suspensionMapper.countOpenByScope(request.supplierId(), scope, targetId);
        if (openCount > 0)
        {
            throw new ServiceException("该供应商目标范围已存在未结束的暂停记录", HttpStatus.CONFLICT);
        }
        LocalDateTime now = LocalDateTime.now();
        Long suspensionId = IdWorker.getId();
        String suspensionCode = numberService.next(ScmSupplierRiskConstants.NUMBER_RULE_SUSPENSION,
                suspensionId);
        String status = emergency ? ScmSupplierRiskConstants.SUSPENSION_STATUS_ACTIVE
                : ScmSupplierRiskConstants.SUSPENSION_STATUS_PENDING_APPROVAL;
        ScmSupplierSuspension suspension = new ScmSupplierSuspension();
        suspension.setId(suspensionId);
        suspension.setSuspensionCode(suspensionCode);
        suspension.setSupplierId(request.supplierId());
        suspension.setSuspensionScope(scope);
        suspension.setTargetType(targetType);
        suspension.setTargetId(targetId);
        suspension.setSuspensionReasonType(reasonType);
        suspension.setRiskEventId(request.riskEventId());
        suspension.setRiskAssessmentId(request.riskAssessmentId());
        suspension.setSuspensionStatus(status);
        suspension.setApprovalRequired(approvalRequired);
        suspension.setApprovedBy(null);
        suspension.setApprovedAt(null);
        suspension.setSuspendedAt(emergency ? now : null);
        suspension.setPlannedRestoreAt(request.plannedRestoreAt());
        suspension.setReinstatedAt(null);
        suspension.setSuspensionReason(reason);
        suspension.setCreatedBy(operatorId);
        suspension.setCreatedAt(now);
        try
        {
            suspensionMapper.insert(suspension);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("供应商暂停编码已存在，请重试", HttpStatus.CONFLICT);
        }
        ScmSupplierSuspensionHistory history = appendHistory(suspensionId, 1, null, status,
                emergency ? "EMERGENCY_CREATE" : "CREATE", operatorId, reason, now);
        return new SuspensionDetailVO(SuspensionVO.from(suspension),
                List.of(SuspensionHistoryVO.from(history)));
    }

    @Override
    @Transactional
    public SuspensionDetailVO approveSuspension(Long suspensionId, OperationReasonRequest request,
            Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierSuspension suspension = lockSuspension(suspensionId);
        String oldStatus = suspension.getSuspensionStatus();
        String target = ScmSupplierRiskConstants.SUSPENSION_STATUS_ACTIVE;
        ScmSupplierRiskConstants.validateSuspensionTransition(oldStatus, target);
        LocalDateTime now = LocalDateTime.now();
        suspension.setSuspensionStatus(target);
        suspension.setApprovedBy(operatorId);
        suspension.setApprovedAt(now);
        suspension.setSuspendedAt(now);
        suspensionMapper.updateById(suspension);
        ScmSupplierSuspensionHistory history = appendHistory(suspensionId,
                nextHistoryNo(suspensionId), oldStatus, target,
                "APPROVE", operatorId, reasonOf(request), now);
        return new SuspensionDetailVO(SuspensionVO.from(suspension),
                List.of(SuspensionHistoryVO.from(history)));
    }

    @Override
    @Transactional
    public SuspensionDetailVO rejectSuspension(Long suspensionId, OperationReasonRequest request,
            Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierSuspension suspension = lockSuspension(suspensionId);
        String oldStatus = suspension.getSuspensionStatus();
        String target = ScmSupplierRiskConstants.SUSPENSION_STATUS_REJECTED;
        ScmSupplierRiskConstants.validateSuspensionTransition(oldStatus, target);
        LocalDateTime now = LocalDateTime.now();
        suspension.setSuspensionStatus(target);
        suspension.setApprovedBy(operatorId);
        suspension.setApprovedAt(now);
        suspensionMapper.updateById(suspension);
        ScmSupplierSuspensionHistory history = appendHistory(suspensionId,
                nextHistoryNo(suspensionId), oldStatus, target, "REJECT", operatorId,
                reasonOf(request), now);
        return new SuspensionDetailVO(SuspensionVO.from(suspension),
                List.of(SuspensionHistoryVO.from(history)));
    }

    @Override
    @Transactional
    public SuspensionDetailVO cancelSuspension(Long suspensionId, OperationReasonRequest request,
            Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierSuspension suspension = lockSuspension(suspensionId);
        String oldStatus = suspension.getSuspensionStatus();
        String target = ScmSupplierRiskConstants.SUSPENSION_STATUS_CANCELLED;
        ScmSupplierRiskConstants.validateSuspensionTransition(oldStatus, target);
        suspension.setSuspensionStatus(target);
        suspensionMapper.updateById(suspension);
        ScmSupplierSuspensionHistory history = appendHistory(suspensionId,
                nextHistoryNo(suspensionId), oldStatus, target, "CANCEL", operatorId,
                reasonOf(request), LocalDateTime.now());
        return new SuspensionDetailVO(SuspensionVO.from(suspension),
                List.of(SuspensionHistoryVO.from(history)));
    }

    @Override
    @Transactional
    public SuspensionDetailVO requestRestore(Long suspensionId, OperationReasonRequest request,
            Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierSuspension suspension = lockSuspension(suspensionId);
        String oldStatus = suspension.getSuspensionStatus();
        String target = ScmSupplierRiskConstants.SUSPENSION_STATUS_RELEASE_PENDING;
        ScmSupplierRiskConstants.validateSuspensionTransition(oldStatus, target);
        suspension.setSuspensionStatus(target);
        suspensionMapper.updateById(suspension);
        ScmSupplierSuspensionHistory history = appendHistory(suspensionId,
                nextHistoryNo(suspensionId), oldStatus, target, "REQUEST_RESTORE", operatorId,
                reasonOf(request), LocalDateTime.now());
        return new SuspensionDetailVO(SuspensionVO.from(suspension),
                List.of(SuspensionHistoryVO.from(history)));
    }

    @Override
    @Transactional
    public SuspensionDetailVO approveRestore(Long suspensionId, OperationReasonRequest request,
            Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierSuspension suspension = lockSuspension(suspensionId);
        String oldStatus = suspension.getSuspensionStatus();
        String target = ScmSupplierRiskConstants.SUSPENSION_STATUS_RELEASED;
        ScmSupplierRiskConstants.validateSuspensionTransition(oldStatus, target);
        LocalDateTime now = LocalDateTime.now();
        suspension.setSuspensionStatus(target);
        suspension.setReinstatedAt(now);
        suspensionMapper.updateById(suspension);
        ScmSupplierSuspensionHistory history = appendHistory(suspensionId,
                nextHistoryNo(suspensionId), oldStatus, target, "APPROVE_RESTORE", operatorId,
                reasonOf(request), now);
        return new SuspensionDetailVO(SuspensionVO.from(suspension),
                List.of(SuspensionHistoryVO.from(history)));
    }

    private ScmSupplierSuspension lockSuspension(Long suspensionId)
    {
        ScmSupplierSuspension suspension = suspensionMapper.selectByIdForUpdate(suspensionId);
        if (suspension == null)
        {
            throw new ServiceException("供应商暂停记录不存在", HttpStatus.NOT_FOUND);
        }
        return suspension;
    }

    private int nextHistoryNo(Long suspensionId)
    {
        Integer max = historyMapper.selectMaxTransitionNo(suspensionId);
        return (max == null ? 0 : max) + 1;
    }

    private ScmSupplierSuspensionHistory appendHistory(Long suspensionId, int transitionNo,
            String oldStatus, String newStatus, String operationType, Long operatorId, String reason,
            LocalDateTime operatedAt)
    {
        ScmSupplierSuspensionHistory history = new ScmSupplierSuspensionHistory();
        history.setId(IdWorker.getId());
        history.setSuspensionId(suspensionId);
        history.setTransitionNo(transitionNo);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setOperationType(operationType);
        history.setOperatorId(operatorId);
        history.setOperationReason(reason);
        history.setOperatedAt(operatedAt);
        historyMapper.insert(history);
        return history;
    }

    private static String reasonOf(OperationReasonRequest request)
    {
        return request == null ? null : ScmSupplierConstants.trimToNull(request.reason());
    }

    private static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }
}
