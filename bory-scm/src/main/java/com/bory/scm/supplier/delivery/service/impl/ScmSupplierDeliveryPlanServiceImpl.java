package com.bory.scm.supplier.delivery.service.impl;

import java.math.BigDecimal;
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
import com.bory.scm.supplier.delivery.constants.ScmSupplierDeliveryConstants;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryPlan;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryPlanVersion;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.PlanCreateRequest;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.PlanQuery;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.PlanVersionRequest;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierDeliveryPlanMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierDeliveryPlanVersionMapper;
import com.bory.scm.supplier.delivery.service.IScmSupplierDeliveryPlanService;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.DeliveryPlanDetailVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.DeliveryPlanVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.DeliveryPlanVersionVO;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;
import com.bory.scm.supplier.order.domain.ScmSupplierOrder;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderLine;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderLineMapper;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderMapper;

@Service
public class ScmSupplierDeliveryPlanServiceImpl implements IScmSupplierDeliveryPlanService
{
    private final ScmSupplierDeliveryPlanMapper planMapper;
    private final ScmSupplierDeliveryPlanVersionMapper versionMapper;
    private final ScmSupplierOrderMapper orderMapper;
    private final ScmSupplierOrderLineMapper orderLineMapper;
    private final ScmNumberService numberService;

    public ScmSupplierDeliveryPlanServiceImpl(ScmSupplierDeliveryPlanMapper planMapper,
            ScmSupplierDeliveryPlanVersionMapper versionMapper, ScmSupplierOrderMapper orderMapper,
            ScmSupplierOrderLineMapper orderLineMapper, ScmNumberService numberService)
    {
        this.planMapper = planMapper;
        this.versionMapper = versionMapper;
        this.orderMapper = orderMapper;
        this.orderLineMapper = orderLineMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<DeliveryPlanVO> pagePlans(Page<ScmSupplierDeliveryPlan> page, PlanQuery query)
    {
        LambdaQueryWrapper<ScmSupplierDeliveryPlan> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierDeliveryPlan::getPlanCode, keyword));
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierDeliveryPlan::getSupplierId, query.getSupplierId());
            }
            String status = ScmSupplierConstants.upperOrNull(query.getPlanStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierDeliveryPlan::getPlanStatus,
                        ScmSupplierDeliveryConstants.requireOneOf(status,
                                ScmSupplierDeliveryConstants.PLAN_STATUSES, "计划状态"));
            }
        }
        wrapper.orderByDesc(ScmSupplierDeliveryPlan::getCreatedAt)
                .orderByDesc(ScmSupplierDeliveryPlan::getId);
        return planMapper.selectPage(page, wrapper).convert(DeliveryPlanVO::from);
    }

    @Override
    public DeliveryPlanDetailVO planDetail(Long planId)
    {
        ScmSupplierDeliveryPlan plan = planMapper.selectById(planId);
        if (plan == null)
        {
            throw new ServiceException("交付计划不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierDeliveryPlanVersion> versions = versionMapper.selectByPlanId(planId);
        return new DeliveryPlanDetailVO(DeliveryPlanVO.from(plan),
                versions == null ? List.of()
                        : versions.stream().map(DeliveryPlanVersionVO::from).toList());
    }

    @Override
    @Transactional
    public DeliveryPlanVO createPlan(PlanCreateRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("交付计划请求不能为空");
        }
        if (request.orderId() == null || request.orderLineId() == null)
        {
            throw new ServiceException("订单和订单行不能为空");
        }
        if (request.plannedQuantity() == null
                || request.plannedQuantity().compareTo(BigDecimal.ZERO) <= 0)
        {
            throw new ServiceException("计划数量必须大于0");
        }
        if (request.plannedDeliveryDate() == null)
        {
            throw new ServiceException("计划交付日期不能为空");
        }
        String sourceType = ScmSupplierDeliveryConstants.requireOneOf(request.sourceType(),
                ScmSupplierDeliveryConstants.VERSION_SOURCES, "版本来源");
        String submitterType = ScmSupplierDeliveryConstants.requireOneOf(request.submittedByType(),
                ScmSupplierDeliveryConstants.SUBMITTER_TYPES, "提交人类型");
        if (StringUtils.isBlank(request.submittedById()) || request.submittedAt() == null)
        {
            throw new ServiceException("提交人和提交时间不能为空");
        }
        ScmSupplierOrder order = orderMapper.selectById(request.orderId());
        if (order == null)
        {
            throw new ServiceException("供应商协同订单不存在", HttpStatus.NOT_FOUND);
        }
        ScmSupplierOrderLine orderLine = orderLineMapper.selectById(request.orderLineId());
        if (orderLine == null || !request.orderId().equals(orderLine.getSupplierOrderId()))
        {
            throw new ServiceException("订单行不属于当前协同订单");
        }
        if (orderLine.getOrderQuantity() != null && request.plannedQuantity()
                .compareTo(orderLine.getOrderQuantity()) > 0)
        {
            throw new ServiceException("计划数量不能超过订单数量");
        }
        LocalDateTime now = LocalDateTime.now();
        Long planId = IdWorker.getId();
        Long versionId = IdWorker.getId();
        ScmSupplierDeliveryPlan plan = new ScmSupplierDeliveryPlan();
        plan.setId(planId);
        plan.setPlanCode(numberService.next(ScmSupplierDeliveryConstants.NUMBER_RULE_PLAN, planId));
        plan.setSupplierOrderId(order.getId());
        plan.setOrderLineId(orderLine.getId());
        plan.setSupplierId(order.getSupplierId());
        plan.setPlanStatus("ACTIVE");
        plan.setCurrentVersionId(versionId);
        plan.setPlannedQuantity(request.plannedQuantity());
        plan.setConfirmedQuantity(BigDecimal.ZERO);
        plan.setCompletedQuantity(BigDecimal.ZERO);
        plan.setPlannedStartDate(request.plannedDeliveryDate());
        plan.setPlannedFinishDate(request.plannedDeliveryDate());
        plan.setLastVersionNo(1);
        plan.setCreatedAt(now);
        plan.setUpdatedAt(now);
        try
        {
            planMapper.insert(plan);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("交付计划编号冲突", HttpStatus.CONFLICT);
        }
        ScmSupplierDeliveryPlanVersion version = buildVersion(planId, 1, request.plannedQuantity(),
                request.plannedDeliveryDate(), request.plannedDeliveryTime(), sourceType,
                request.changeReason(), submitterType, request.submittedById().trim(),
                request.submittedAt(), now);
        version.setId(versionId);
        try
        {
            versionMapper.insert(version);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("交付计划版本冲突", HttpStatus.CONFLICT);
        }
        return DeliveryPlanVO.from(plan);
    }

    @Override
    @Transactional
    public DeliveryPlanVO publishPlanVersion(Long planId, PlanVersionRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("交付计划版本请求不能为空");
        }
        if (request.plannedQuantity() == null
                || request.plannedQuantity().compareTo(BigDecimal.ZERO) <= 0)
        {
            throw new ServiceException("计划数量必须大于0");
        }
        if (request.plannedDeliveryDate() == null)
        {
            throw new ServiceException("计划交付日期不能为空");
        }
        String sourceType = ScmSupplierDeliveryConstants.requireOneOf(request.sourceType(),
                ScmSupplierDeliveryConstants.VERSION_SOURCES, "版本来源");
        String submitterType = ScmSupplierDeliveryConstants.requireOneOf(request.submittedByType(),
                ScmSupplierDeliveryConstants.SUBMITTER_TYPES, "提交人类型");
        if (StringUtils.isBlank(request.submittedById()) || request.submittedAt() == null)
        {
            throw new ServiceException("提交人和提交时间不能为空");
        }
        ScmSupplierDeliveryPlan plan = planMapper.selectByIdForUpdate(planId);
        if (plan == null)
        {
            throw new ServiceException("交付计划不存在", HttpStatus.NOT_FOUND);
        }
        if (!"ACTIVE".equals(plan.getPlanStatus()))
        {
            throw new ServiceException("非生效交付计划不能发布新版本");
        }
        LocalDateTime now = LocalDateTime.now();
        Long versionId = IdWorker.getId();
        int versionNo = (plan.getLastVersionNo() == null ? 0 : plan.getLastVersionNo()) + 1;
        ScmSupplierDeliveryPlanVersion version = buildVersion(planId, versionNo,
                request.plannedQuantity(), request.plannedDeliveryDate(),
                request.plannedDeliveryTime(), sourceType, request.changeReason(), submitterType,
                request.submittedById().trim(), request.submittedAt(), now);
        version.setId(versionId);
        try
        {
            versionMapper.insert(version);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("交付计划版本冲突", HttpStatus.CONFLICT);
        }
        plan.setCurrentVersionId(versionId);
        plan.setPlannedQuantity(request.plannedQuantity());
        plan.setPlannedFinishDate(request.plannedDeliveryDate());
        if (plan.getPlannedStartDate() == null)
        {
            plan.setPlannedStartDate(request.plannedDeliveryDate());
        }
        plan.setLastVersionNo(versionNo);
        plan.setUpdatedAt(now);
        planMapper.updateById(plan);
        return DeliveryPlanVO.from(plan);
    }

    private static ScmSupplierDeliveryPlanVersion buildVersion(Long planId, int versionNo,
            BigDecimal plannedQuantity, java.time.LocalDate plannedDeliveryDate,
            LocalDateTime plannedDeliveryTime, String sourceType, String changeReason,
            String submittedByType, String submittedById, LocalDateTime submittedAt,
            LocalDateTime now)
    {
        ScmSnapshotSupport.Snapshot snapshot = ScmSnapshotSupport.build(
                new PlanVersionSnapshot(planId, versionNo, plannedQuantity, plannedDeliveryDate,
                        plannedDeliveryTime, sourceType, changeReason, submittedByType,
                        submittedById, submittedAt));
        ScmSupplierDeliveryPlanVersion version = new ScmSupplierDeliveryPlanVersion();
        version.setPlanId(planId);
        version.setVersionNo(versionNo);
        version.setPlannedQuantity(plannedQuantity);
        version.setPlannedDeliveryDate(plannedDeliveryDate);
        version.setPlannedDeliveryTime(plannedDeliveryTime);
        version.setSourceType(sourceType);
        version.setChangeReason(ScmSupplierConstants.trimToNull(changeReason));
        version.setVersionSnapshot(snapshot.json());
        version.setSnapshotSchemaVersion(1);
        version.setSnapshotDigest(snapshot.digest());
        version.setVersionStatus("PUBLISHED");
        version.setSubmittedByType(submittedByType);
        version.setSubmittedById(submittedById);
        version.setSubmittedAt(submittedAt);
        version.setCreatedAt(now);
        return version;
    }

    private record PlanVersionSnapshot(Long planId, int versionNo, BigDecimal plannedQuantity,
            java.time.LocalDate plannedDeliveryDate, LocalDateTime plannedDeliveryTime,
            String sourceType, String changeReason, String submittedByType, String submittedById,
            LocalDateTime submittedAt)
    {
    }
}
