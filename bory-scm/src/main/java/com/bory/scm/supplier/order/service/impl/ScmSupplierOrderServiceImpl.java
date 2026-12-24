package com.bory.scm.supplier.order.service.impl;

import java.math.BigDecimal;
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
import com.bory.common.utils.StringUtils;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;
import com.bory.scm.supplier.order.constants.ScmSupplierOrderConstants;
import com.bory.scm.supplier.order.domain.ScmSupplierOrder;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderConfirmation;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderConfirmationLine;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderLine;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos.ConfirmationCreateRequest;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos.ConfirmationLineRequest;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos.ConfirmationReviewRequest;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos.OrderLineSyncRequest;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos.OrderQuery;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos.OrderSyncRequest;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderConfirmationLineMapper;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderConfirmationMapper;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderLineMapper;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderMapper;
import com.bory.scm.supplier.order.service.IScmSupplierOrderService;
import com.bory.scm.supplier.order.vo.ScmSupplierOrderVOs.ConfirmationVO;
import com.bory.scm.supplier.order.vo.ScmSupplierOrderVOs.OrderDetailVO;
import com.bory.scm.supplier.order.vo.ScmSupplierOrderVOs.OrderLineVO;
import com.bory.scm.supplier.order.vo.ScmSupplierOrderVOs.OrderVO;

@Service
public class ScmSupplierOrderServiceImpl implements IScmSupplierOrderService
{
    private static final Set<String> SOURCE_SYSTEMS = Set.of("PUR");

    private final ScmSupplierOrderMapper orderMapper;
    private final ScmSupplierOrderLineMapper lineMapper;
    private final ScmSupplierOrderConfirmationMapper confirmationMapper;
    private final ScmSupplierOrderConfirmationLineMapper confirmationLineMapper;
    private final ScmSupplierMapper supplierMapper;
    private final ScmNumberService numberService;

    public ScmSupplierOrderServiceImpl(ScmSupplierOrderMapper orderMapper,
            ScmSupplierOrderLineMapper lineMapper,
            ScmSupplierOrderConfirmationMapper confirmationMapper,
            ScmSupplierOrderConfirmationLineMapper confirmationLineMapper,
            ScmSupplierMapper supplierMapper, ScmNumberService numberService)
    {
        this.orderMapper = orderMapper;
        this.lineMapper = lineMapper;
        this.confirmationMapper = confirmationMapper;
        this.confirmationLineMapper = confirmationLineMapper;
        this.supplierMapper = supplierMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<OrderVO> pageOrders(Page<ScmSupplierOrder> page, OrderQuery query)
    {
        LambdaQueryWrapper<ScmSupplierOrder> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierOrder::getScmOrderCode, keyword)
                        .or().like(ScmSupplierOrder::getSourceOrderCode, keyword)
                        .or().like(ScmSupplierOrder::getSupplierNameSnapshot, keyword));
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierOrder::getSupplierId, query.getSupplierId());
            }
            String status = ScmSupplierConstants.upperOrNull(query.getCollaborationStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierOrder::getCollaborationStatus,
                        ScmSupplierOrderConstants.requireOneOf(status,
                                ScmSupplierOrderConstants.COLLABORATION_STATUSES, "协同状态"));
            }
        }
        wrapper.orderByDesc(ScmSupplierOrder::getCreatedAt)
                .orderByDesc(ScmSupplierOrder::getId);
        return orderMapper.selectPage(page, wrapper).convert(OrderVO::from);
    }

    @Override
    public OrderDetailVO orderDetail(Long orderId)
    {
        ScmSupplierOrder order = orderMapper.selectById(orderId);
        if (order == null)
        {
            throw new ServiceException("供应商协同订单不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierOrderLine> lines = lineMapper.selectByOrderId(orderId);
        List<ScmSupplierOrderConfirmation> confirmations = confirmationMapper.selectByOrderId(orderId);
        return new OrderDetailVO(OrderVO.from(order),
                lines == null ? List.of() : lines.stream().map(OrderLineVO::from).toList(),
                confirmations == null ? List.of()
                        : confirmations.stream().map(ConfirmationVO::from).toList());
    }

    @Override
    @Transactional
    public OrderDetailVO syncOrder(OrderSyncRequest request, Long operatorId)
    {
        ScmSupplierOrderConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("订单协同同步请求不能为空");
        }
        String sourceSystem = ScmSupplierOrderConstants.requireOneOf(request.sourceSystem(),
                SOURCE_SYSTEMS, "来源系统");
        String sourceOrderId = requireText(request.sourceOrderId(), "来源订单ID不能为空");
        String sourceOrderCode = requireText(request.sourceOrderCode(), "来源订单编号不能为空");
        String sourceVersion = requireText(request.sourceVersion(), "来源版本不能为空");
        if (request.supplierId() == null)
        {
            throw new ServiceException("供应商不能为空");
        }
        ScmSupplier supplier = supplierMapper.selectById(request.supplierId());
        if (supplier == null || Integer.valueOf(1).equals(supplier.getDeleted()))
        {
            throw new ServiceException("供应商不存在", HttpStatus.NOT_FOUND);
        }
        if (request.lines() == null || request.lines().isEmpty())
        {
            throw new ServiceException("订单行不能为空");
        }
        Set<String> lineIds = new HashSet<>();
        for (OrderLineSyncRequest line : request.lines())
        {
            validateLine(line);
            if (!lineIds.add(line.sourceOrderLineId().trim()))
            {
                throw new ServiceException("来源订单行ID不能重复:" + line.sourceOrderLineId());
            }
        }
        LocalDateTime now = LocalDateTime.now();
        String digest = ScmSnapshotSupport.build(request).digest();
        ScmSupplierOrder existing = orderMapper.selectBySourceForUpdate(sourceSystem, sourceOrderId);
        if (existing == null)
        {
            Long orderId = IdWorker.getId();
            ScmSupplierOrder order = new ScmSupplierOrder();
            order.setId(orderId);
            order.setScmOrderCode(numberService.next(
                    ScmSupplierOrderConstants.NUMBER_RULE_ORDER, orderId));
            order.setSourceSystem(sourceSystem);
            order.setSourceOrderId(sourceOrderId);
            order.setSupplierId(supplier.getId());
            order.setSupplierCodeSnapshot(supplier.getSupplierCode() == null ? ""
                    : supplier.getSupplierCode());
            order.setSupplierNameSnapshot(supplier.getSupplierName() == null ? ""
                    : supplier.getSupplierName());
            applyOrderSnapshot(order, request, sourceOrderCode, sourceVersion, digest, now);
            order.setCollaborationStatus(ScmSupplierOrderConstants.COLLAB_PENDING);
            order.setCreatedAt(now);
            try
            {
                orderMapper.insert(order);
            }
            catch (DuplicateKeyException ex)
            {
                throw new ServiceException("来源订单已存在协同记录", HttpStatus.CONFLICT);
            }
            List<ScmSupplierOrderLine> lines = new ArrayList<>();
            for (OrderLineSyncRequest lineReq : request.lines())
            {
                ScmSupplierOrderLine line = newLine(orderId, lineReq, sourceVersion, now);
                insertLine(line);
                lines.add(line);
            }
            return new OrderDetailVO(OrderVO.from(order),
                    lines.stream().map(OrderLineVO::from).toList(), List.of());
        }
        if (!isVersionNewer(sourceVersion, existing.getSourceVersion()))
        {
            throw new ServiceException("来源订单版本不是最新版本，拒绝旧版本覆盖");
        }
        applyOrderSnapshot(existing, request, sourceOrderCode, sourceVersion, digest, now);
        existing.setUpdatedAt(now);
        orderMapper.updateById(existing);
        List<ScmSupplierOrderLine> existingLines = lineMapper.selectByOrderId(existing.getId());
        Map<String, ScmSupplierOrderLine> lineMap = new HashMap<>();
        if (existingLines != null)
        {
            for (ScmSupplierOrderLine line : existingLines)
            {
                lineMap.put(line.getSourceOrderLineId(), line);
            }
        }
        List<ScmSupplierOrderLine> resultLines = new ArrayList<>();
        for (OrderLineSyncRequest lineReq : request.lines())
        {
            ScmSupplierOrderLine line = lineMap.get(lineReq.sourceOrderLineId().trim());
            if (line == null)
            {
                ScmSupplierOrderLine inserted = newLine(existing.getId(), lineReq, sourceVersion, now);
                insertLine(inserted);
                resultLines.add(inserted);
            }
            else
            {
                applyLineSnapshot(line, lineReq, sourceVersion, now);
                lineMapper.updateById(line);
                resultLines.add(line);
            }
        }
        return new OrderDetailVO(OrderVO.from(existing),
                resultLines.stream().map(OrderLineVO::from).toList(), List.of());
    }

    @Override
    @Transactional
    public ConfirmationVO createConfirmation(Long orderId, ConfirmationCreateRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("订单确认请求不能为空");
        }
        String type = ScmSupplierOrderConstants.requireOneOf(request.confirmationType(),
                ScmSupplierOrderConstants.CONFIRMATION_TYPES, "确认类型");
        String sourceSystem = ScmSupplierConstants.upperOrNull(request.sourceSystem());
        if (sourceSystem == null)
        {
            throw new ServiceException("确认请求来源系统不能为空");
        }
        String sourceRequestId = requireText(request.sourceRequestId(), "来源请求ID不能为空");
        String submitterType = ScmSupplierOrderConstants.requireOneOf(request.submittedByType(),
                ScmSupplierOrderConstants.SUBMITTER_TYPES, "提交人类型");
        String submitterId = requireText(request.submittedById(), "提交人标识不能为空");
        if (request.submittedAt() == null)
        {
            throw new ServiceException("提交时间不能为空");
        }
        if (request.lines() == null || request.lines().isEmpty())
        {
            throw new ServiceException("确认明细不能为空");
        }
        if (confirmationMapper.selectBySourceRequest(sourceSystem, sourceRequestId) != null)
        {
            throw new ServiceException("重复的订单确认请求", HttpStatus.CONFLICT);
        }
        ScmSupplierOrder order = orderMapper.selectById(orderId);
        if (order == null)
        {
            throw new ServiceException("供应商协同订单不存在", HttpStatus.NOT_FOUND);
        }
        if (ScmSupplierOrderConstants.COLLAB_CANCELLED.equals(order.getCollaborationStatus())
                || ScmSupplierOrderConstants.COLLAB_CLOSED.equals(order.getCollaborationStatus()))
        {
            throw new ServiceException("已取消或关闭的订单不能提交确认");
        }
        List<ScmSupplierOrderLine> orderLines = lineMapper.selectByOrderId(orderId);
        Map<Long, ScmSupplierOrderLine> lineMap = new HashMap<>();
        if (orderLines != null)
        {
            for (ScmSupplierOrderLine line : orderLines)
            {
                lineMap.put(line.getId(), line);
            }
        }
        Set<Long> seenLines = new HashSet<>();
        for (ConfirmationLineRequest lineReq : request.lines())
        {
            if (lineReq.orderLineId() == null || !seenLines.add(lineReq.orderLineId()))
            {
                throw new ServiceException("确认明细订单行不能为空或重复");
            }
            ScmSupplierOrderLine orderLine = lineMap.get(lineReq.orderLineId());
            if (orderLine == null)
            {
                throw new ServiceException("确认明细订单行不属于当前订单");
            }
            if (lineReq.confirmedQuantity() == null
                    || lineReq.confirmedQuantity().compareTo(BigDecimal.ZERO) < 0)
            {
                throw new ServiceException("确认数量不能小于0");
            }
            if (lineReq.confirmedQuantity().compareTo(orderLine.getOrderQuantity()) > 0)
            {
                throw new ServiceException("确认数量不能超过订单数量");
            }
            ScmSupplierOrderConstants.requireOneOf(lineReq.lineConfirmationStatus(),
                    ScmSupplierOrderConstants.LINE_CONFIRMATION_STATUSES, "明细确认状态");
        }
        LocalDateTime now = LocalDateTime.now();
        Long confirmationId = IdWorker.getId();
        int round = confirmationMapper.selectMaxRound(orderId) + 1;
        ScmSupplierOrderConfirmation confirmation = new ScmSupplierOrderConfirmation();
        confirmation.setId(confirmationId);
        confirmation.setConfirmationCode(numberService.next(
                ScmSupplierOrderConstants.NUMBER_RULE_CONFIRMATION, confirmationId));
        confirmation.setSupplierOrderId(orderId);
        confirmation.setSupplierId(order.getSupplierId());
        confirmation.setConfirmationRound(round);
        confirmation.setConfirmationType(type);
        confirmation.setConfirmationStatus(ScmSupplierOrderConstants.CONFIRMATION_SUBMITTED);
        confirmation.setSourceSystem(sourceSystem);
        confirmation.setSourceRequestId(sourceRequestId);
        confirmation.setSupplierMessage(ScmSupplierConstants.trimToNull(request.supplierMessage()));
        confirmation.setSubmittedByType(submitterType);
        confirmation.setSubmittedById(submitterId);
        confirmation.setSubmittedAt(request.submittedAt());
        confirmation.setCreatedAt(now);
        try
        {
            confirmationMapper.insert(confirmation);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("重复的订单确认请求", HttpStatus.CONFLICT);
        }
        for (ConfirmationLineRequest lineReq : request.lines())
        {
            ScmSupplierOrderLine orderLine = lineMap.get(lineReq.orderLineId());
            ScmSupplierOrderConfirmationLine line = new ScmSupplierOrderConfirmationLine();
            line.setId(IdWorker.getId());
            line.setConfirmationId(confirmationId);
            line.setOrderLineId(lineReq.orderLineId());
            line.setConfirmedQuantity(lineReq.confirmedQuantity());
            line.setConfirmedDeliveryDate(lineReq.confirmedDeliveryDate());
            line.setPreviousDeliveryDate(orderLine.getConfirmedDeliveryDate() != null
                    ? orderLine.getConfirmedDeliveryDate() : orderLine.getRequestedDeliveryDate());
            line.setChangeReason(null);
            line.setLineConfirmationStatus(ScmSupplierConstants.upperOrNull(
                    lineReq.lineConfirmationStatus()));
            line.setSourceRequestLineId(ScmSupplierConstants.trimToNull(
                    lineReq.sourceRequestLineId()));
            line.setCreatedAt(now);
            confirmationLineMapper.insert(line);
        }
        return ConfirmationVO.from(confirmation);
    }

    @Override
    @Transactional
    public ConfirmationVO reviewConfirmation(Long confirmationId,
            ConfirmationReviewRequest request, Long reviewerId)
    {
        ScmSupplierOrderConstants.requireOperator(reviewerId);
        if (request == null)
        {
            throw new ServiceException("确认审核请求不能为空");
        }
        String decision = ScmSupplierConstants.upperOrNull(request.reviewDecision());
        if (!"ACCEPTED".equals(decision) && !"REJECTED".equals(decision))
        {
            throw new ServiceException("审核决定只能是ACCEPTED或REJECTED");
        }
        ScmSupplierOrderConfirmation confirmation = confirmationMapper.selectByIdForUpdate(confirmationId);
        if (confirmation == null)
        {
            throw new ServiceException("订单确认单不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierOrderConstants.CONFIRMATION_SUBMITTED.equals(
                confirmation.getConfirmationStatus()))
        {
            throw new ServiceException("确认单已处理，不能重复审核");
        }
        ScmSupplierOrder order = orderMapper.selectByIdForUpdate(confirmation.getSupplierOrderId());
        if (order == null)
        {
            throw new ServiceException("供应商协同订单不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierOrderConfirmationLine> lines = confirmationLineMapper
                .selectByConfirmationId(confirmationId);
        if (lines == null || lines.isEmpty())
        {
            throw new ServiceException("订单确认明细不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        if ("ACCEPTED".equals(decision))
        {
            List<ScmSupplierOrderLine> updatedLines = new ArrayList<>();
            for (ScmSupplierOrderConfirmationLine line : lines)
            {
                ScmSupplierOrderLine orderLine = lineMapper.selectByIdForUpdate(line.getOrderLineId());
                if (orderLine == null || !order.getId().equals(orderLine.getSupplierOrderId()))
                {
                    throw new ServiceException("确认明细订单行与订单不匹配");
                }
                BigDecimal delta = line.getConfirmedQuantity() == null
                        ? BigDecimal.ZERO : line.getConfirmedQuantity();
                BigDecimal current = orderLine.getConfirmedQuantity() == null
                        ? BigDecimal.ZERO : orderLine.getConfirmedQuantity();
                BigDecimal next = current.add(delta);
                if (next.compareTo(orderLine.getOrderQuantity()) > 0)
                {
                    throw new ServiceException("累计确认数量不能超过订单数量");
                }
                orderLine.setConfirmedQuantity(next);
                if (line.getConfirmedDeliveryDate() != null)
                {
                    orderLine.setConfirmedDeliveryDate(line.getConfirmedDeliveryDate());
                }
                orderLine.setUpdatedAt(now);
                lineMapper.updateById(orderLine);
                updatedLines.add(orderLine);
            }
            String orderStatus;
            if ("CHANGE_REQUEST".equals(confirmation.getConfirmationType()))
            {
                orderStatus = ScmSupplierOrderConstants.COLLAB_CHANGE_REQUESTED;
            }
            else if ("REJECT".equals(confirmation.getConfirmationType()))
            {
                orderStatus = ScmSupplierOrderConstants.COLLAB_REJECTED;
            }
            else
            {
                List<ScmSupplierOrderLine> allLines = lineMapper.selectByOrderId(order.getId());
                if (allLines == null || allLines.isEmpty())
                {
                    allLines = updatedLines;
                }
                boolean allConfirmed = allLines.stream().allMatch(l ->
                        l.getConfirmedQuantity() != null
                                && l.getConfirmedQuantity().compareTo(l.getOrderQuantity()) >= 0);
                orderStatus = allConfirmed ? ScmSupplierOrderConstants.COLLAB_CONFIRMED
                        : ScmSupplierOrderConstants.COLLAB_PARTIAL;
            }
            order.setCollaborationStatus(orderStatus);
            order.setUpdatedAt(now);
        }
        confirmation.setConfirmationStatus(decision);
        confirmation.setReviewedBy(reviewerId);
        confirmation.setReviewedAt(now);
        confirmationMapper.updateById(confirmation);
        return ConfirmationVO.from(confirmation);
    }

    private static void applyOrderSnapshot(ScmSupplierOrder order, OrderSyncRequest request,
            String sourceOrderCode, String sourceVersion, String digest, LocalDateTime now)
    {
        order.setSourceOrderCode(sourceOrderCode);
        order.setSourceVersion(sourceVersion);
        order.setOrderType(request.orderType().trim());
        order.setCurrencyCode(request.currencyCode().trim().toUpperCase());
        order.setOrderAmountSnapshot(request.orderAmountSnapshot());
        order.setOrderDate(request.orderDate());
        order.setRequestedDeliveryDate(request.requestedDeliveryDate());
        order.setOrderStatusSnapshot(request.orderStatusSnapshot().trim());
        order.setLastSyncedAt(now);
        order.setSourceDigest(digest);
    }

    private static void validateLine(OrderLineSyncRequest line)
    {
        if (line == null)
        {
            throw new ServiceException("订单行不能为空");
        }
        requireText(line.sourceOrderLineId(), "来源订单行ID不能为空");
        requireText(line.sourceOrderLineNo(), "来源订单行号不能为空");
        if (line.materialId() == null)
        {
            throw new ServiceException("物料不能为空");
        }
        requireText(line.materialCodeSnapshot(), "物料编码快照不能为空");
        requireText(line.materialNameSnapshot(), "物料名称快照不能为空");
        requireText(line.unitCode(), "单位不能为空");
        if (line.orderQuantity() == null || line.orderQuantity().compareTo(BigDecimal.ZERO) <= 0)
        {
            throw new ServiceException("订单数量必须大于0");
        }
        if (line.receiveLocationId() == null)
        {
            throw new ServiceException("接收地点不能为空");
        }
        requireText(line.lineStatusSnapshot(), "订单行状态快照不能为空");
    }

    private static ScmSupplierOrderLine newLine(Long orderId, OrderLineSyncRequest lineReq,
            String sourceVersion, LocalDateTime now)
    {
        ScmSupplierOrderLine line = new ScmSupplierOrderLine();
        line.setId(IdWorker.getId());
        line.setSupplierOrderId(orderId);
        line.setConfirmedQuantity(BigDecimal.ZERO);
        line.setDeliveredQuantity(BigDecimal.ZERO);
        line.setReceivedQuantitySnapshot(BigDecimal.ZERO);
        applyLineSnapshot(line, lineReq, sourceVersion, now);
        return line;
    }

    private static void applyLineSnapshot(ScmSupplierOrderLine line, OrderLineSyncRequest lineReq,
            String sourceVersion, LocalDateTime now)
    {
        line.setSourceOrderLineId(lineReq.sourceOrderLineId().trim());
        line.setSourceOrderLineNo(lineReq.sourceOrderLineNo().trim());
        line.setMaterialId(lineReq.materialId());
        line.setMaterialCodeSnapshot(lineReq.materialCodeSnapshot().trim());
        line.setMaterialNameSnapshot(lineReq.materialNameSnapshot().trim());
        line.setSpecificationSnapshot(ScmSupplierConstants.trimToNull(lineReq.specificationSnapshot()));
        line.setUnitCode(lineReq.unitCode().trim());
        line.setOrderQuantity(lineReq.orderQuantity());
        line.setRequestedDeliveryDate(lineReq.requestedDeliveryDate());
        line.setSourceId(lineReq.sourceId());
        line.setSourceSiteId(lineReq.sourceSiteId());
        line.setSupplyQualificationId(lineReq.supplyQualificationId());
        line.setQualificationVersionId(lineReq.qualificationVersionId());
        line.setReceiveLocationId(lineReq.receiveLocationId());
        line.setLineStatusSnapshot(lineReq.lineStatusSnapshot().trim());
        line.setSourceVersion(sourceVersion);
        line.setUpdatedAt(now);
    }

    private void insertLine(ScmSupplierOrderLine line)
    {
        try
        {
            lineMapper.insert(line);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("来源订单行已存在协同记录", HttpStatus.CONFLICT);
        }
    }

    private static boolean isVersionNewer(String incoming, String existing)
    {
        if (StringUtils.isBlank(existing))
        {
            return true;
        }
        if (StringUtils.isNumeric(incoming) && StringUtils.isNumeric(existing))
        {
            return new BigDecimal(incoming).compareTo(new BigDecimal(existing)) > 0;
        }
        return incoming.compareTo(existing) > 0;
    }

    private static String requireText(String value, String message)
    {
        if (StringUtils.isBlank(value))
        {
            throw new ServiceException(message);
        }
        return value.trim();
    }
}
