package com.bory.scm.supplier.risk.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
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
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.risk.constants.ScmSupplierRiskConstants;
import com.bory.scm.supplier.risk.domain.ScmSupplierPurchaseImpact;
import com.bory.scm.supplier.risk.domain.ScmSupplierPurchaseImpactItem;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.ImpactDecisionRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.ImpactItemDecisionRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.ImpactItemInput;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.ImpactQuery;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.PurchaseImpactCreateRequest;
import com.bory.scm.supplier.risk.mapper.ScmSupplierBusinessRestrictionMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierPurchaseImpactItemMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierPurchaseImpactMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskAssessmentMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskEventMapper;
import com.bory.scm.supplier.risk.service.IScmSupplierPurchaseImpactService;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.ImpactDetailVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.ImpactItemVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.ImpactVO;

@Service
public class ScmSupplierPurchaseImpactServiceImpl implements IScmSupplierPurchaseImpactService
{
    private static final Set<String> DIRECT_BLOCK_STATUSES = Set.of(
            ScmSupplierRiskConstants.IMPACT_STATUS_SUSPENDED,
            ScmSupplierRiskConstants.IMPACT_STATUS_CANCEL_REQUIRED);

    private final ScmSupplierPurchaseImpactMapper impactMapper;
    private final ScmSupplierPurchaseImpactItemMapper itemMapper;
    private final ScmSupplierMapper supplierMapper;
    private final ScmSupplierRiskEventMapper eventMapper;
    private final ScmSupplierRiskAssessmentMapper assessmentMapper;
    private final ScmSupplierBusinessRestrictionMapper restrictionMapper;
    private final ScmNumberService numberService;

    public ScmSupplierPurchaseImpactServiceImpl(ScmSupplierPurchaseImpactMapper impactMapper,
            ScmSupplierPurchaseImpactItemMapper itemMapper, ScmSupplierMapper supplierMapper,
            ScmSupplierRiskEventMapper eventMapper, ScmSupplierRiskAssessmentMapper assessmentMapper,
            ScmSupplierBusinessRestrictionMapper restrictionMapper, ScmNumberService numberService)
    {
        this.impactMapper = impactMapper;
        this.itemMapper = itemMapper;
        this.supplierMapper = supplierMapper;
        this.eventMapper = eventMapper;
        this.assessmentMapper = assessmentMapper;
        this.restrictionMapper = restrictionMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<ImpactVO> pageImpacts(Page<ScmSupplierPurchaseImpact> page, ImpactQuery query)
    {
        LambdaQueryWrapper<ScmSupplierPurchaseImpact> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierPurchaseImpact::getImpactCode, keyword)
                        .or().like(ScmSupplierPurchaseImpact::getSourceOrderId, keyword));
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierPurchaseImpact::getSupplierId, query.getSupplierId());
            }
            String sourceSystem = ScmSupplierConstants.upperOrNull(query.getSourceSystem());
            if (sourceSystem != null)
            {
                wrapper.eq(ScmSupplierPurchaseImpact::getSourceSystem, sourceSystem);
            }
            String sourceOrderId = ScmSupplierConstants.trimToNull(query.getSourceOrderId());
            if (sourceOrderId != null)
            {
                wrapper.eq(ScmSupplierPurchaseImpact::getSourceOrderId, sourceOrderId);
            }
            String impactStatus = ScmSupplierConstants.upperOrNull(query.getImpactStatus());
            if (impactStatus != null)
            {
                wrapper.eq(ScmSupplierPurchaseImpact::getImpactStatus,
                        ScmSupplierRiskConstants.requireImpactStatus(impactStatus));
            }
        }
        wrapper.orderByDesc(ScmSupplierPurchaseImpact::getEvaluatedAt)
                .orderByDesc(ScmSupplierPurchaseImpact::getId);
        return impactMapper.selectPage(page, wrapper).convert(ImpactVO::from);
    }

    @Override
    public ImpactDetailVO impactDetail(Long impactId)
    {
        ScmSupplierPurchaseImpact impact = impactMapper.selectById(impactId);
        if (impact == null)
        {
            throw new ServiceException("采购影响记录不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierPurchaseImpactItem> items = itemMapper.selectByImpactId(impactId);
        List<ImpactItemVO> itemVOs = items == null ? List.of()
                : items.stream().map(ImpactItemVO::from).toList();
        return new ImpactDetailVO(ImpactVO.from(impact), itemVOs);
    }

    @Override
    @Transactional
    public ImpactDetailVO createImpact(PurchaseImpactCreateRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("采购影响请求不能为空");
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
        String sourceSystem = ScmSupplierConstants.upperOrNull(request.sourceSystem());
        if (sourceSystem == null)
        {
            throw new ServiceException("来源系统不能为空");
        }
        String sourceOrderId = ScmSupplierConstants.trimToNull(request.sourceOrderId());
        if (sourceOrderId == null)
        {
            throw new ServiceException("来源订单ID不能为空");
        }
        String impactStatus = ScmSupplierRiskConstants.requireImpactStatus(request.impactStatus());
        if (request.riskEventId() != null && eventMapper.selectById(request.riskEventId()) == null)
        {
            throw new ServiceException("关联风险事件不存在", HttpStatus.NOT_FOUND);
        }
        if (request.riskAssessmentId() != null
                && assessmentMapper.selectById(request.riskAssessmentId()) == null)
        {
            throw new ServiceException("关联风险评估不存在", HttpStatus.NOT_FOUND);
        }
        if (request.restrictionId() != null
                && restrictionMapper.selectById(request.restrictionId()) == null)
        {
            throw new ServiceException("关联业务限制不存在", HttpStatus.NOT_FOUND);
        }
        List<ImpactItemInput> itemInputs = request.items();
        if (itemInputs != null)
        {
            Set<String> lineIds = new HashSet<>();
            for (ImpactItemInput item : itemInputs)
            {
                validateItemInput(item, lineIds);
            }
        }
        LocalDateTime now = LocalDateTime.now();
        Long impactId = IdWorker.getId();
        String impactCode = numberService.next(
                ScmSupplierRiskConstants.NUMBER_RULE_PURCHASE_IMPACT, impactId);
        ScmSupplierPurchaseImpact impact = new ScmSupplierPurchaseImpact();
        impact.setId(impactId);
        impact.setImpactCode(impactCode);
        impact.setSupplierId(request.supplierId());
        impact.setSourceSystem(sourceSystem);
        impact.setSourceOrderId(sourceOrderId);
        impact.setSourceOrderVersion(ScmSupplierConstants.trimToNull(request.sourceOrderVersion()));
        impact.setRiskEventId(request.riskEventId());
        impact.setRiskAssessmentId(request.riskAssessmentId());
        impact.setRestrictionId(request.restrictionId());
        impact.setImpactStatus(impactStatus);
        impact.setImpactSummary(ScmSupplierConstants.trimToNull(request.impactSummary()));
        impact.setEvaluatedAt(now);
        impact.setResolvedAt(null);
        impact.setCreatedAt(now);
        impact.setUpdatedAt(null);
        try
        {
            impactMapper.insert(impact);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("采购影响编码已存在，请重试", HttpStatus.CONFLICT);
        }
        List<ImpactItemVO> itemVOs = new ArrayList<>();
        if (itemInputs != null)
        {
            for (ImpactItemInput itemInput : itemInputs)
            {
                ScmSupplierPurchaseImpactItem item = new ScmSupplierPurchaseImpactItem();
                item.setId(IdWorker.getId());
                item.setPurchaseImpactId(impactId);
                item.setSourceOrderLineId(ScmSupplierConstants.trimToNull(itemInput.sourceOrderLineId()));
                item.setSourceOrderLineNo(ScmSupplierConstants.trimToNull(itemInput.sourceOrderLineNo()));
                item.setMaterialId(itemInput.materialId());
                item.setSupplyQualificationId(itemInput.supplyQualificationId());
                item.setQualificationVersionId(itemInput.qualificationVersionId());
                item.setSourceId(itemInput.sourceId());
                item.setSourceSiteId(itemInput.sourceSiteId());
                item.setReceiveLocationId(itemInput.receiveLocationId());
                item.setOrderedQuantity(itemInput.orderedQuantity());
                item.setDeliveredQuantity(itemInput.deliveredQuantity());
                item.setReceivedQuantity(itemInput.receivedQuantity());
                item.setUnfulfilledQuantity(itemInput.unfulfilledQuantity());
                item.setImpactStatus(ScmSupplierRiskConstants.requireImpactStatus(itemInput.impactStatus()));
                item.setDecisionReason(ScmSupplierConstants.trimToNull(itemInput.decisionReason()));
                item.setEvaluatedAt(now);
                item.setCreatedAt(now);
                itemMapper.insert(item);
                itemVOs.add(ImpactItemVO.from(item));
            }
        }
        return new ImpactDetailVO(ImpactVO.from(impact), itemVOs);
    }

    @Override
    @Transactional
    public ImpactVO updateImpactDecision(Long impactId, ImpactDecisionRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("采购影响处置请求不能为空");
        }
        ScmSupplierPurchaseImpact impact = impactMapper.selectByIdForUpdate(impactId);
        if (impact == null)
        {
            throw new ServiceException("采购影响记录不存在", HttpStatus.NOT_FOUND);
        }
        String targetStatus = ScmSupplierRiskConstants.requireImpactStatus(request.impactStatus());
        LocalDateTime now = LocalDateTime.now();
        impact.setImpactStatus(targetStatus);
        impact.setImpactSummary(ScmSupplierConstants.trimToNull(request.impactSummary()));
        impact.setUpdatedAt(now);
        if (Boolean.TRUE.equals(request.resolved()))
        {
            impact.setResolvedAt(now);
        }
        impactMapper.updateById(impact);
        return ImpactVO.from(impact);
    }

    @Override
    @Transactional
    public ImpactItemVO updateImpactItemDecision(Long impactId, Long itemId,
            ImpactItemDecisionRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("采购影响明细处置请求不能为空");
        }
        ScmSupplierPurchaseImpactItem existing = itemMapper.selectById(itemId);
        if (existing == null || !existing.getPurchaseImpactId().equals(impactId))
        {
            throw new ServiceException("采购影响明细不存在", HttpStatus.NOT_FOUND);
        }
        if (!Boolean.TRUE.equals(request.authoritativeQuantityConfirmed()))
        {
            throw new ServiceException("更新采购影响处置前必须重新确认PUR/WMS权威数量");
        }
        String targetStatus = ScmSupplierRiskConstants.requireImpactStatus(request.impactStatus());
        BigDecimal ordered = request.orderedQuantity() == null ? existing.getOrderedQuantity()
                : request.orderedQuantity();
        BigDecimal delivered = request.deliveredQuantity() == null ? existing.getDeliveredQuantity()
                : request.deliveredQuantity();
        BigDecimal received = request.receivedQuantity() == null ? existing.getReceivedQuantity()
                : request.receivedQuantity();
        BigDecimal unfulfilled = request.unfulfilledQuantity() == null ? existing.getUnfulfilledQuantity()
                : request.unfulfilledQuantity();
        validateQuantity(ordered, "订单数量");
        validateQuantity(delivered, "已发货数量");
        validateQuantity(received, "已收货数量");
        validateQuantity(unfulfilled, "未履约数量");
        validateInTransitGuard(targetStatus, delivered, received);
        existing.setOrderedQuantity(ordered);
        existing.setDeliveredQuantity(delivered);
        existing.setReceivedQuantity(received);
        existing.setUnfulfilledQuantity(unfulfilled);
        existing.setImpactStatus(targetStatus);
        existing.setDecisionReason(ScmSupplierConstants.trimToNull(request.decisionReason()));
        existing.setEvaluatedAt(LocalDateTime.now());
        itemMapper.updateById(existing);
        return ImpactItemVO.from(existing);
    }

    private static void validateItemInput(ImpactItemInput item, Set<String> lineIds)
    {
        if (item == null)
        {
            throw new ServiceException("采购影响明细不能为空");
        }
        String lineId = ScmSupplierConstants.trimToNull(item.sourceOrderLineId());
        if (lineId == null)
        {
            throw new ServiceException("订单行ID不能为空");
        }
        if (!lineIds.add(lineId))
        {
            throw new ServiceException("采购影响明细订单行重复：" + lineId);
        }
        if (item.materialId() == null)
        {
            throw new ServiceException("物料ID不能为空");
        }
        validateQuantity(item.orderedQuantity(), "订单数量");
        validateQuantity(item.deliveredQuantity(), "已发货数量");
        validateQuantity(item.receivedQuantity(), "已收货数量");
        validateQuantity(item.unfulfilledQuantity(), "未履约数量");
        String status = ScmSupplierRiskConstants.requireImpactStatus(item.impactStatus());
        validateInTransitGuard(status, item.deliveredQuantity(), item.receivedQuantity());
    }

    private static void validateQuantity(BigDecimal value, String label)
    {
        if (value == null)
        {
            throw new ServiceException(label + "不能为空");
        }
        if (value.compareTo(BigDecimal.ZERO) < 0)
        {
            throw new ServiceException(label + "不能为负数");
        }
    }

    private static void validateInTransitGuard(String status, BigDecimal delivered, BigDecimal received)
    {
        if (delivered == null || received == null)
        {
            return;
        }
        if (delivered.compareTo(received) > 0 && DIRECT_BLOCK_STATUSES.contains(status))
        {
            throw new ServiceException("已发货未收货的采购行不能直接禁止收货或取消");
        }
    }

    private static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }
}
