package com.bory.scm.supplier.delivery.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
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
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsn;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsnAppointmentRel;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsnLine;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsnVersion;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AsnCreateRequest;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AsnLineRequest;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AsnQuery;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AsnReviseRequest;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierAsnAppointmentRelMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierAsnLineMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierAsnMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierAsnVersionMapper;
import com.bory.scm.supplier.delivery.service.IScmSupplierAsnService;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.AsnDetailVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.AsnLineVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.AsnVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.AsnVersionVO;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;
import com.bory.scm.supplier.order.domain.ScmSupplierOrder;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderLine;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderLineMapper;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderMapper;

@Service
public class ScmSupplierAsnServiceImpl implements IScmSupplierAsnService
{
    private final ScmSupplierAsnMapper asnMapper;
    private final ScmSupplierAsnLineMapper lineMapper;
    private final ScmSupplierAsnVersionMapper versionMapper;
    private final ScmSupplierAsnAppointmentRelMapper relMapper;
    private final ScmSupplierOrderMapper orderMapper;
    private final ScmSupplierOrderLineMapper orderLineMapper;
    private final ScmNumberService numberService;

    public ScmSupplierAsnServiceImpl(ScmSupplierAsnMapper asnMapper,
            ScmSupplierAsnLineMapper lineMapper, ScmSupplierAsnVersionMapper versionMapper,
            ScmSupplierAsnAppointmentRelMapper relMapper, ScmSupplierOrderMapper orderMapper,
            ScmSupplierOrderLineMapper orderLineMapper, ScmNumberService numberService)
    {
        this.asnMapper = asnMapper;
        this.lineMapper = lineMapper;
        this.versionMapper = versionMapper;
        this.relMapper = relMapper;
        this.orderMapper = orderMapper;
        this.orderLineMapper = orderLineMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<AsnVO> pageAsns(Page<ScmSupplierAsn> page, AsnQuery query)
    {
        LambdaQueryWrapper<ScmSupplierAsn> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierAsn::getAsnCode, keyword)
                        .or().like(ScmSupplierAsn::getTrackingNo, keyword));
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierAsn::getSupplierId, query.getSupplierId());
            }
            String status = ScmSupplierConstants.upperOrNull(query.getAsnStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierAsn::getAsnStatus,
                        ScmSupplierDeliveryConstants.requireOneOf(status,
                                ScmSupplierDeliveryConstants.ASN_STATUSES, "ASN状态"));
            }
        }
        wrapper.orderByDesc(ScmSupplierAsn::getCreatedAt).orderByDesc(ScmSupplierAsn::getId);
        return asnMapper.selectPage(page, wrapper).convert(AsnVO::from);
    }

    @Override
    public AsnDetailVO asnDetail(Long asnId)
    {
        ScmSupplierAsn asn = asnMapper.selectById(asnId);
        if (asn == null)
        {
            throw new ServiceException("ASN不存在", HttpStatus.NOT_FOUND);
        }
        return buildDetail(asn, lineMapper.selectByAsnId(asnId),
                versionMapper.selectByAsnId(asnId));
    }

    @Override
    @Transactional
    public AsnDetailVO createAsn(AsnCreateRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("ASN请求不能为空");
        }
        if (request.supplierOrderId() == null || request.supplierId() == null
                || request.receiveLocationId() == null)
        {
            throw new ServiceException("协同订单、供应商和接收地点不能为空");
        }
        if (request.appointmentRequired() == null
                || (request.appointmentRequired() != 0 && request.appointmentRequired() != 1))
        {
            throw new ServiceException("是否要求预约只能是0或1");
        }
        if (request.shipmentDate() == null)
        {
            throw new ServiceException("发货时间不能为空");
        }
        String submitterType = ScmSupplierDeliveryConstants.requireOneOf(request.submittedByType(),
                ScmSupplierDeliveryConstants.SUBMITTER_TYPES, "提交人类型");
        if (StringUtils.isBlank(request.submittedById()))
        {
            throw new ServiceException("提交人标识不能为空");
        }
        if (request.lines() == null || request.lines().isEmpty())
        {
            throw new ServiceException("ASN明细不能为空");
        }
        String sourceSystem = ScmSupplierConstants.upperOrNull(request.sourceSystem());
        String sourceRequestId = ScmSupplierConstants.trimToNull(request.sourceRequestId());
        String sourceAsnId = ScmSupplierConstants.trimToNull(request.sourceAsnId());
        if (sourceSystem != null && sourceRequestId != null)
        {
            ScmSupplierAsn replay = asnMapper.selectBySourceRequest(sourceSystem, sourceRequestId);
            if (replay != null)
            {
                return buildDetail(replay, lineMapper.selectByAsnId(replay.getId()), null);
            }
        }
        if (sourceSystem != null && sourceAsnId != null
                && asnMapper.selectBySourceAsn(sourceSystem, sourceAsnId) != null)
        {
            throw new ServiceException("来源ASN已存在", HttpStatus.CONFLICT);
        }
        ScmSupplierOrder order = orderMapper.selectById(request.supplierOrderId());
        if (order == null)
        {
            throw new ServiceException("供应商协同订单不存在", HttpStatus.NOT_FOUND);
        }
        if (!order.getSupplierId().equals(request.supplierId()))
        {
            throw new ServiceException("供应商与协同订单不匹配");
        }
        LocalDateTime now = LocalDateTime.now();
        Long asnId = IdWorker.getId();
        List<ScmSupplierAsnLine> lines = new ArrayList<>();
        java.util.Map<Long, BigDecimal> requestedByOrderLine = new java.util.LinkedHashMap<>();
        java.util.Map<Long, ScmSupplierOrderLine> orderLineById = new java.util.LinkedHashMap<>();
        int lineNo = 1;
        for (AsnLineRequest lineReq : request.lines())
        {
            if (lineReq == null || lineReq.orderLineId() == null)
            {
                throw new ServiceException("ASN明细订单行不能为空");
            }
            ScmSupplierOrderLine orderLine = orderLineMapper.selectById(lineReq.orderLineId());
            if (orderLine == null || !order.getId().equals(orderLine.getSupplierOrderId()))
            {
                throw new ServiceException("ASN明细订单行不属于当前协同订单");
            }
            if (lineReq.materialId() == null
                    || !lineReq.materialId().equals(orderLine.getMaterialId()))
            {
                throw new ServiceException("ASN明细物料与订单行不匹配");
            }
            if (StringUtils.isBlank(lineReq.materialCodeSnapshot())
                    || StringUtils.isBlank(lineReq.unitCode()))
            {
                throw new ServiceException("ASN明细物料编码和单位不能为空");
            }
            if (lineReq.shipmentQuantity() == null
                    || lineReq.shipmentQuantity().compareTo(BigDecimal.ZERO) <= 0)
            {
                throw new ServiceException("发货数量必须大于0");
            }
            if (lineReq.receiveLocationId() == null)
            {
                throw new ServiceException("ASN明细接收地点不能为空");
            }
            requestedByOrderLine.merge(lineReq.orderLineId(), lineReq.shipmentQuantity(),
                    BigDecimal::add);
            orderLineById.putIfAbsent(orderLine.getId(), orderLine);
            ScmSupplierAsnLine line = new ScmSupplierAsnLine();
            line.setId(IdWorker.getId());
            line.setAsnId(asnId);
            line.setLineNo(lineNo++);
            line.setOrderLineId(lineReq.orderLineId());
            line.setMaterialId(lineReq.materialId());
            line.setMaterialCodeSnapshot(lineReq.materialCodeSnapshot().trim());
            line.setSupplyQualificationId(firstNonNull(lineReq.supplyQualificationId(),
                    orderLine.getSupplyQualificationId()));
            line.setQualificationVersionId(firstNonNull(lineReq.qualificationVersionId(),
                    orderLine.getQualificationVersionId()));
            line.setSourceId(firstNonNull(lineReq.sourceId(), request.sourceId(),
                    orderLine.getSourceId()));
            line.setSourceSiteId(firstNonNull(lineReq.sourceSiteId(), request.sourceSiteId(),
                    orderLine.getSourceSiteId()));
            line.setSupplierSiteId(firstNonNull(lineReq.supplierSiteId(),
                    request.supplierSiteId()));
            line.setReceiveLocationId(lineReq.receiveLocationId());
            line.setSupplierBatchNo(ScmSupplierConstants.trimToNull(lineReq.supplierBatchNo()));
            line.setManufacturerBatchNo(
                    ScmSupplierConstants.trimToNull(lineReq.manufacturerBatchNo()));
            line.setShipmentQuantity(lineReq.shipmentQuantity());
            line.setUnitCode(lineReq.unitCode().trim());
            line.setPackageCount(lineReq.packageCount());
            line.setProductionDate(lineReq.productionDate());
            line.setExpiryDate(lineReq.expiryDate());
            line.setRemark(ScmSupplierConstants.trimToNull(lineReq.remark()));
            lines.add(line);
        }
        for (java.util.Map.Entry<Long, BigDecimal> entry : requestedByOrderLine.entrySet())
        {
            ScmSupplierOrderLine orderLine = orderLineById.get(entry.getKey());
            BigDecimal orderQuantity = orderLine.getOrderQuantity();
            if (orderQuantity == null)
            {
                continue;
            }
            BigDecimal shipped = lineMapper.sumActiveShippedQty(entry.getKey());
            BigDecimal alreadyShipped = shipped == null ? BigDecimal.ZERO : shipped;
            BigDecimal requested = entry.getValue();
            if (alreadyShipped.add(requested).compareTo(orderQuantity) > 0)
            {
                throw new ServiceException("累计发货数量超过订单行数量：订单行" + entry.getKey()
                        + "，订单数量" + orderQuantity.stripTrailingZeros().toPlainString()
                        + "，已发货" + alreadyShipped.stripTrailingZeros().toPlainString()
                        + "，本次发货" + requested.stripTrailingZeros().toPlainString(),
                        HttpStatus.BAD_REQUEST);
            }
        }
        ScmSupplierAsn asn = new ScmSupplierAsn();
        asn.setId(asnId);
        asn.setAsnCode(numberService.next(ScmSupplierDeliveryConstants.NUMBER_RULE_ASN, asnId));
        asn.setSupplierId(request.supplierId());
        asn.setSupplierOrderId(request.supplierOrderId());
        asn.setSupplierSiteId(request.supplierSiteId());
        asn.setSourceId(request.sourceId());
        asn.setSourceSiteId(request.sourceSiteId());
        asn.setReceiveLocationId(request.receiveLocationId());
        asn.setAppointmentRequired(request.appointmentRequired());
        asn.setShipmentDate(request.shipmentDate());
        asn.setEstimatedArrivalAt(request.estimatedArrivalAt());
        asn.setLogisticsCompany(ScmSupplierConstants.trimToNull(request.logisticsCompany()));
        asn.setVehicleNo(ScmSupplierConstants.trimToNull(request.vehicleNo()));
        asn.setTrackingNo(ScmSupplierConstants.trimToNull(request.trackingNo()));
        asn.setAsnStatus("DRAFT");
        asn.setSourceSystem(sourceSystem);
        asn.setSourceAsnId(sourceAsnId);
        asn.setSourceRequestId(sourceRequestId);
        asn.setSubmittedByType(submitterType);
        asn.setSubmittedById(request.submittedById().trim());
        asn.setCreatedAt(now);
        try
        {
            asnMapper.insert(asn);
        }
        catch (DuplicateKeyException ex)
        {
            if (sourceSystem != null && sourceRequestId != null)
            {
                ScmSupplierAsn replay = asnMapper.selectBySourceRequest(sourceSystem,
                        sourceRequestId);
                if (replay != null)
                {
                    return buildDetail(replay, lineMapper.selectByAsnId(replay.getId()), null);
                }
            }
            throw new ServiceException("来源ASN已存在", HttpStatus.CONFLICT);
        }
        for (ScmSupplierAsnLine line : lines)
        {
            lineMapper.insert(line);
        }
        return new AsnDetailVO(AsnVO.from(asn),
                lines.stream().map(AsnLineVO::from).toList(), List.of(), List.of());
    }

    @Override
    @Transactional
    public AsnDetailVO submitAsn(Long asnId)
    {
        ScmSupplierAsn asn = asnMapper.selectByIdForUpdate(asnId);
        if (asn == null)
        {
            throw new ServiceException("ASN不存在", HttpStatus.NOT_FOUND);
        }
        if (!"DRAFT".equals(asn.getAsnStatus()))
        {
            throw new ServiceException("ASN已提交或状态不允许提交");
        }
        List<ScmSupplierAsnLine> lines = lineMapper.selectByAsnId(asnId);
        if (lines == null || lines.isEmpty())
        {
            throw new ServiceException("ASN明细不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        int versionNo = versionMapper.selectMaxVersionNo(asnId) + 1;
        ScmSupplierAsnVersion version = buildVersion(asn, lines, versionNo, null,
                asn.getSubmittedByType(), asn.getSubmittedById(), now);
        versionMapper.insert(version);
        asn.setAsnStatus("SUBMITTED");
        asn.setSubmittedAt(now);
        asn.setCurrentVersionId(version.getId());
        asnMapper.updateById(asn);
        return new AsnDetailVO(AsnVO.from(asn),
                lines.stream().map(AsnLineVO::from).toList(), appointmentIds(asnId),
                List.of(toVersionVO(version)));
    }

    @Override
    @Transactional
    public AsnDetailVO reviseAsn(Long asnId, AsnReviseRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("ASN变更请求不能为空");
        }
        if (StringUtils.isBlank(request.changeReason()))
        {
            throw new ServiceException("变更原因不能为空");
        }
        if (request.shipmentDate() == null)
        {
            throw new ServiceException("发货时间不能为空");
        }
        String submitterType = ScmSupplierDeliveryConstants.requireOneOf(request.submittedByType(),
                ScmSupplierDeliveryConstants.SUBMITTER_TYPES, "提交人类型");
        if (StringUtils.isBlank(request.submittedById()))
        {
            throw new ServiceException("提交人标识不能为空");
        }
        ScmSupplierAsn asn = asnMapper.selectByIdForUpdate(asnId);
        if (asn == null)
        {
            throw new ServiceException("ASN不存在", HttpStatus.NOT_FOUND);
        }
        if (!"SUBMITTED".equals(asn.getAsnStatus()))
        {
            throw new ServiceException("仅已提交ASN可以变更");
        }
        List<ScmSupplierAsnLine> lines = lineMapper.selectByAsnId(asnId);
        if (lines == null || lines.isEmpty())
        {
            throw new ServiceException("ASN明细不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        asn.setShipmentDate(request.shipmentDate());
        asn.setEstimatedArrivalAt(request.estimatedArrivalAt());
        asn.setLogisticsCompany(ScmSupplierConstants.trimToNull(request.logisticsCompany()));
        asn.setVehicleNo(ScmSupplierConstants.trimToNull(request.vehicleNo()));
        asn.setTrackingNo(ScmSupplierConstants.trimToNull(request.trackingNo()));
        asn.setSubmittedByType(submitterType);
        asn.setSubmittedById(request.submittedById().trim());
        asn.setSubmittedAt(now);
        int versionNo = versionMapper.selectMaxVersionNo(asnId) + 1;
        ScmSupplierAsnVersion version = buildVersion(asn, lines, versionNo,
                request.changeReason().trim(), submitterType, request.submittedById().trim(), now);
        versionMapper.insert(version);
        asn.setCurrentVersionId(version.getId());
        asnMapper.updateById(asn);
        List<ScmSupplierAsnVersion> versions = versionMapper.selectByAsnId(asnId);
        if (versions == null || versions.isEmpty())
        {
            versions = List.of(version);
        }
        return buildDetail(asn, lines, versions);
    }

    private static ScmSupplierAsnVersion buildVersion(ScmSupplierAsn asn,
            List<ScmSupplierAsnLine> lines, int versionNo, String changeReason,
            String submittedByType, String submittedById, LocalDateTime now)
    {
        ScmSnapshotSupport.Snapshot snapshot = ScmSnapshotSupport.build(
                new AsnSnapshot(asn, lines, changeReason));
        ScmSupplierAsnVersion version = new ScmSupplierAsnVersion();
        version.setId(IdWorker.getId());
        version.setAsnId(asn.getId());
        version.setVersionNo(versionNo);
        version.setAsnSnapshot(snapshot.json());
        version.setSnapshotSchemaVersion(1);
        version.setSnapshotDigest(snapshot.digest());
        version.setChangeReason(ScmSupplierConstants.trimToNull(changeReason));
        version.setVersionStatus("PUBLISHED");
        version.setSubmittedByType(submittedByType);
        version.setSubmittedById(submittedById);
        version.setSubmittedAt(now);
        version.setCreatedAt(now);
        return version;
    }

    private AsnDetailVO buildDetail(ScmSupplierAsn asn, List<ScmSupplierAsnLine> lines,
            List<ScmSupplierAsnVersion> versions)
    {
        return new AsnDetailVO(AsnVO.from(asn),
                lines == null ? List.of() : lines.stream().map(AsnLineVO::from).toList(),
                appointmentIds(asn.getId()),
                versions == null ? List.of()
                        : versions.stream().map(ScmSupplierAsnServiceImpl::toVersionVO).toList());
    }

    private static AsnVersionVO toVersionVO(ScmSupplierAsnVersion v)
    {
        return new AsnVersionVO(v.getId(), v.getAsnId(), v.getVersionNo(),
                v.getSnapshotSchemaVersion(), v.getSnapshotDigest(), v.getChangeReason(),
                v.getVersionStatus(), v.getSubmittedAt());
    }

    private List<Long> appointmentIds(Long asnId)
    {
        List<ScmSupplierAsnAppointmentRel> rels = relMapper.selectByAsnId(asnId);
        return rels == null ? List.of()
                : rels.stream().map(ScmSupplierAsnAppointmentRel::getAppointmentId).toList();
    }

    private static Long firstNonNull(Long... values)
    {
        for (Long value : values)
        {
            if (value != null)
            {
                return value;
            }
        }
        return null;
    }

    private record AsnSnapshot(ScmSupplierAsn asn, List<ScmSupplierAsnLine> lines,
            String changeReason)
    {
    }
}
