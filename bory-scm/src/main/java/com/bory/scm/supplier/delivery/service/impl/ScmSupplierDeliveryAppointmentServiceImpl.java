package com.bory.scm.supplier.delivery.service.impl;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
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
import com.bory.common.utils.StringUtils;
import com.bory.scm.supplier.delivery.constants.ScmSupplierDeliveryConstants;
import com.bory.scm.supplier.delivery.domain.ScmDeliveryResource;
import com.bory.scm.supplier.delivery.domain.ScmDeliveryResourceCapacity;
import com.bory.scm.supplier.delivery.domain.ScmDeliveryResourceReservation;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsnAppointmentRel;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryAppointment;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryAppointmentLine;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AppointmentCreateRequest;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AppointmentLineRequest;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AppointmentQuery;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.CapacityCreateRequest;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.ResourceCreateRequest;
import com.bory.scm.supplier.delivery.mapper.ScmDeliveryResourceCapacityMapper;
import com.bory.scm.supplier.delivery.mapper.ScmDeliveryResourceMapper;
import com.bory.scm.supplier.delivery.mapper.ScmDeliveryResourceReservationMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierAsnAppointmentRelMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierDeliveryAppointmentLineMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierDeliveryAppointmentMapper;
import com.bory.scm.supplier.delivery.service.IScmSupplierDeliveryAppointmentService;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.AppointmentDetailVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.AppointmentLineVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.AppointmentVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.CapacityRuleVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.DeliveryResourceVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.ReservationVO;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.order.domain.ScmSupplierOrder;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderLine;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderLineMapper;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderMapper;

@Service
public class ScmSupplierDeliveryAppointmentServiceImpl
        implements IScmSupplierDeliveryAppointmentService
{
    private final ScmSupplierDeliveryAppointmentMapper appointmentMapper;
    private final ScmSupplierDeliveryAppointmentLineMapper lineMapper;
    private final ScmDeliveryResourceMapper resourceMapper;
    private final ScmDeliveryResourceCapacityMapper capacityMapper;
    private final ScmDeliveryResourceReservationMapper reservationMapper;
    private final ScmSupplierAsnAppointmentRelMapper relMapper;
    private final ScmSupplierOrderMapper orderMapper;
    private final ScmSupplierOrderLineMapper orderLineMapper;
    private final ScmNumberService numberService;

    public ScmSupplierDeliveryAppointmentServiceImpl(
            ScmSupplierDeliveryAppointmentMapper appointmentMapper,
            ScmSupplierDeliveryAppointmentLineMapper lineMapper,
            ScmDeliveryResourceMapper resourceMapper,
            ScmDeliveryResourceCapacityMapper capacityMapper,
            ScmDeliveryResourceReservationMapper reservationMapper,
            ScmSupplierAsnAppointmentRelMapper relMapper, ScmSupplierOrderMapper orderMapper,
            ScmSupplierOrderLineMapper orderLineMapper, ScmNumberService numberService)
    {
        this.appointmentMapper = appointmentMapper;
        this.lineMapper = lineMapper;
        this.resourceMapper = resourceMapper;
        this.capacityMapper = capacityMapper;
        this.reservationMapper = reservationMapper;
        this.relMapper = relMapper;
        this.orderMapper = orderMapper;
        this.orderLineMapper = orderLineMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<AppointmentVO> pageAppointments(Page<ScmSupplierDeliveryAppointment> page,
            AppointmentQuery query)
    {
        LambdaQueryWrapper<ScmSupplierDeliveryAppointment> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierDeliveryAppointment::getAppointmentCode, keyword)
                        .or().like(ScmSupplierDeliveryAppointment::getVehicleNo, keyword));
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierDeliveryAppointment::getSupplierId, query.getSupplierId());
            }
            String status = ScmSupplierConstants.upperOrNull(query.getAppointmentStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierDeliveryAppointment::getAppointmentStatus,
                        ScmSupplierDeliveryConstants.requireOneOf(status,
                                ScmSupplierDeliveryConstants.APPOINTMENT_STATUSES, "预约状态"));
            }
        }
        wrapper.orderByDesc(ScmSupplierDeliveryAppointment::getCreatedAt)
                .orderByDesc(ScmSupplierDeliveryAppointment::getId);
        return appointmentMapper.selectPage(page, wrapper).convert(AppointmentVO::from);
    }

    @Override
    public AppointmentDetailVO appointmentDetail(Long appointmentId)
    {
        ScmSupplierDeliveryAppointment appointment = appointmentMapper.selectById(appointmentId);
        if (appointment == null)
        {
            throw new ServiceException("送货预约不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierDeliveryAppointmentLine> lines = lineMapper.selectByAppointmentId(appointmentId);
        List<ScmDeliveryResourceReservation> reservations =
                reservationMapper.selectByAppointmentId(appointmentId);
        return new AppointmentDetailVO(AppointmentVO.from(appointment),
                lines == null ? List.of()
                        : lines.stream().map(AppointmentLineVO::from).toList(),
                reservations == null ? List.of()
                        : reservations.stream().map(ReservationVO::from).toList());
    }

    @Override
    @Transactional
    public DeliveryResourceVO createResource(ResourceCreateRequest request)
    {
        if (request == null || StringUtils.isBlank(request.resourceName()))
        {
            throw new ServiceException("收货资源名称不能为空");
        }
        if (request.receiveLocationId() == null)
        {
            throw new ServiceException("所属接收地点不能为空");
        }
        String type = ScmSupplierDeliveryConstants.requireOneOf(request.resourceType(),
                ScmSupplierDeliveryConstants.RESOURCE_TYPES, "资源类型");
        LocalDateTime now = LocalDateTime.now();
        Long id = IdWorker.getId();
        ScmDeliveryResource resource = new ScmDeliveryResource();
        resource.setId(id);
        resource.setResourceCode(numberService.next(
                ScmSupplierDeliveryConstants.NUMBER_RULE_RESOURCE, id));
        resource.setResourceName(request.resourceName().trim());
        resource.setReceiveLocationId(request.receiveLocationId());
        resource.setResourceType(type);
        resource.setCapacityUnit(ScmSupplierConstants.trimToNull(request.capacityUnit()));
        resource.setDefaultCapacity(request.defaultCapacity());
        resource.setMaxVehicleCount(request.maxVehicleCount());
        resource.setBookingIntervalMinutes(request.bookingIntervalMinutes());
        resource.setResourceStatus("ACTIVE");
        resource.setDescription(ScmSupplierConstants.trimToNull(request.description()));
        resource.setCreatedAt(now);
        resource.setUpdatedAt(now);
        try
        {
            resourceMapper.insert(resource);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("收货资源编号冲突", HttpStatus.CONFLICT);
        }
        return DeliveryResourceVO.from(resource);
    }

    @Override
    @Transactional
    public CapacityRuleVO createCapacityRule(CapacityCreateRequest request)
    {
        if (request == null || request.resourceId() == null)
        {
            throw new ServiceException("收货资源不能为空");
        }
        if (request.startTime() == null || request.endTime() == null
                || !request.startTime().isBefore(request.endTime()))
        {
            throw new ServiceException("容量规则开始时间必须早于结束时间");
        }
        if (request.weekday() == null || request.weekday() < 1 || request.weekday() > 7)
        {
            throw new ServiceException("星期必须在1到7之间");
        }
        if (request.capacityValue() == null
                || request.capacityValue().compareTo(BigDecimal.ZERO) <= 0)
        {
            throw new ServiceException("可预约容量必须大于0");
        }
        if (resourceMapper.selectById(request.resourceId()) == null)
        {
            throw new ServiceException("收货资源不存在", HttpStatus.NOT_FOUND);
        }
        LocalDateTime now = LocalDateTime.now();
        Long id = IdWorker.getId();
        ScmDeliveryResourceCapacity capacity = new ScmDeliveryResourceCapacity();
        capacity.setId(id);
        capacity.setResourceId(request.resourceId());
        capacity.setCapacityRuleCode(numberService.next(
                ScmSupplierDeliveryConstants.NUMBER_RULE_CAPACITY, id));
        capacity.setWeekday(request.weekday());
        capacity.setStartTime(request.startTime());
        capacity.setEndTime(request.endTime());
        capacity.setCapacityValue(request.capacityValue());
        capacity.setCapacityUnit(request.capacityUnit().trim());
        capacity.setMaxAppointmentCount(request.maxAppointmentCount());
        capacity.setEffectiveAt(request.effectiveAt());
        capacity.setExpireAt(request.expireAt());
        capacity.setRuleStatus("ACTIVE");
        capacity.setCreatedAt(now);
        try
        {
            capacityMapper.insert(capacity);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("容量规则编号冲突", HttpStatus.CONFLICT);
        }
        return CapacityRuleVO.from(capacity);
    }

    @Override
    @Transactional
    public AppointmentVO createAppointment(AppointmentCreateRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("送货预约请求不能为空");
        }
        if (request.supplierId() == null || request.receiveLocationId() == null)
        {
            throw new ServiceException("供应商和接收地点不能为空");
        }
        if (request.appointmentDate() == null || request.startAt() == null
                || request.endAt() == null)
        {
            throw new ServiceException("预约日期和时间不能为空");
        }
        if (!request.startAt().isBefore(request.endAt()))
        {
            throw new ServiceException("预约开始时间必须早于结束时间");
        }
        if (!request.appointmentDate().equals(request.startAt().toLocalDate())
                || !request.appointmentDate().equals(request.endAt().toLocalDate()))
        {
            throw new ServiceException("预约时间必须落在预约日期当天");
        }
        if (request.lines() == null || request.lines().isEmpty())
        {
            throw new ServiceException("预约明细不能为空");
        }
        String requestId = ScmSupplierConstants.trimToNull(request.requestId());
        if (requestId != null)
        {
            ScmSupplierDeliveryAppointment existing = appointmentMapper.selectByRequestId(requestId);
            if (existing != null)
            {
                return AppointmentVO.from(existing);
            }
        }
        Set<Long> lineIds = new HashSet<>();
        LocalDateTime now = LocalDateTime.now();
        Long appointmentId = IdWorker.getId();
        List<ScmSupplierDeliveryAppointmentLine> lines = new java.util.ArrayList<>();
        for (AppointmentLineRequest lineReq : request.lines())
        {
            if (lineReq == null || lineReq.orderLineId() == null
                    || !lineIds.add(lineReq.orderLineId()))
            {
                throw new ServiceException("预约明细订单行不能为空或重复");
            }
            ScmSupplierOrderLine orderLine = orderLineMapper.selectById(lineReq.orderLineId());
            if (orderLine == null)
            {
                throw new ServiceException("预约明细订单行不存在");
            }
            ScmSupplierOrder order = orderMapper.selectById(orderLine.getSupplierOrderId());
            if (order == null || !request.supplierId().equals(order.getSupplierId()))
            {
                throw new ServiceException("预约明细订单行不属于当前供应商");
            }
            if (lineReq.materialId() == null || !lineReq.materialId().equals(orderLine.getMaterialId()))
            {
                throw new ServiceException("预约明细物料与订单行不匹配");
            }
            if (lineReq.plannedQuantity() == null
                    || lineReq.plannedQuantity().compareTo(BigDecimal.ZERO) <= 0)
            {
                throw new ServiceException("预约数量必须大于0");
            }
            if (StringUtils.isBlank(lineReq.unitCode()))
            {
                throw new ServiceException("预约单位不能为空");
            }
            ScmSupplierDeliveryAppointmentLine line = new ScmSupplierDeliveryAppointmentLine();
            line.setId(IdWorker.getId());
            line.setAppointmentId(appointmentId);
            line.setOrderLineId(lineReq.orderLineId());
            line.setDeliveryPlanId(lineReq.deliveryPlanId());
            line.setMaterialId(lineReq.materialId());
            line.setPlannedQuantity(lineReq.plannedQuantity());
            line.setUnitCode(lineReq.unitCode().trim());
            line.setPackageCount(lineReq.packageCount());
            line.setRemark(ScmSupplierConstants.trimToNull(lineReq.remark()));
            line.setCreatedAt(now);
            lines.add(line);
        }
        ScmSupplierDeliveryAppointment appointment = new ScmSupplierDeliveryAppointment();
        appointment.setId(appointmentId);
        appointment.setAppointmentCode(numberService.next(
                ScmSupplierDeliveryConstants.NUMBER_RULE_APPOINTMENT, appointmentId));
        appointment.setSupplierId(request.supplierId());
        appointment.setSupplierSiteId(request.supplierSiteId());
        appointment.setReceiveLocationId(request.receiveLocationId());
        appointment.setAppointmentDate(request.appointmentDate());
        appointment.setAppointmentStartAt(request.startAt());
        appointment.setAppointmentEndAt(request.endAt());
        appointment.setAppointmentStatus("DRAFT");
        appointment.setResourceId(request.resourceId());
        appointment.setVehicleNo(ScmSupplierConstants.trimToNull(request.vehicleNo()));
        appointment.setDriverName(ScmSupplierConstants.trimToNull(request.driverName()));
        appointment.setDriverPhone(ScmSupplierConstants.trimToNull(request.driverPhone()));
        appointment.setEstimatedPackageCount(request.estimatedPackageCount());
        appointment.setEstimatedQuantity(request.estimatedQuantity());
        appointment.setRequestId(requestId);
        appointment.setSupplierRemark(ScmSupplierConstants.trimToNull(request.supplierRemark()));
        appointment.setCreatedAt(now);
        try
        {
            appointmentMapper.insert(appointment);
        }
        catch (DuplicateKeyException ex)
        {
            if (requestId != null)
            {
                ScmSupplierDeliveryAppointment existing =
                        appointmentMapper.selectByRequestId(requestId);
                if (existing != null)
                {
                    return AppointmentVO.from(existing);
                }
            }
            throw new ServiceException("送货预约编号冲突", HttpStatus.CONFLICT);
        }
        for (ScmSupplierDeliveryAppointmentLine line : lines)
        {
            lineMapper.insert(line);
        }
        return AppointmentVO.from(appointment);
    }

    @Override
    @Transactional
    public AppointmentVO submitAppointment(Long appointmentId)
    {
        ScmSupplierDeliveryAppointment appointment = appointmentMapper.selectByIdForUpdate(
                appointmentId);
        if (appointment == null)
        {
            throw new ServiceException("送货预约不存在", HttpStatus.NOT_FOUND);
        }
        if (!"DRAFT".equals(appointment.getAppointmentStatus()))
        {
            throw new ServiceException("仅草稿预约可以提交");
        }
        appointment.setAppointmentStatus("SUBMITTED");
        appointmentMapper.updateById(appointment);
        return AppointmentVO.from(appointment);
    }

    @Override
    @Transactional
    public AppointmentVO confirmAppointment(Long appointmentId, Long reviewerId)
    {
        ScmSupplierDeliveryConstants.requireOperator(reviewerId);
        ScmSupplierDeliveryAppointment appointment = appointmentMapper.selectByIdForUpdate(
                appointmentId);
        if (appointment == null)
        {
            throw new ServiceException("送货预约不存在", HttpStatus.NOT_FOUND);
        }
        if (!"SUBMITTED".equals(appointment.getAppointmentStatus())
                && !"DRAFT".equals(appointment.getAppointmentStatus()))
        {
            throw new ServiceException("当前预约状态不允许确认");
        }
        if (appointment.getResourceId() == null)
        {
            throw new ServiceException("送货预约未指定收货资源");
        }
        ScmDeliveryResource resource = resourceMapper.selectByIdForUpdate(
                appointment.getResourceId());
        if (resource == null)
        {
            throw new ServiceException("收货资源不存在", HttpStatus.NOT_FOUND);
        }
        if (!"ACTIVE".equals(resource.getResourceStatus()))
        {
            throw new ServiceException("收货资源未启用");
        }
        if (!appointment.getReceiveLocationId().equals(resource.getReceiveLocationId()))
        {
            throw new ServiceException("收货资源与接收地点不匹配");
        }
        BigDecimal needed = resolveReservedCapacity(appointment);
        List<ScmDeliveryResourceReservation> overlapping = reservationMapper
                .selectActiveOverlapping(resource.getId(), appointment.getAppointmentStartAt(),
                        appointment.getAppointmentEndAt());
        if (overlapping == null)
        {
            overlapping = List.of();
        }
        BigDecimal used = overlapping.stream()
                .map(r -> r.getReservedCapacity() == null ? BigDecimal.ZERO
                        : r.getReservedCapacity())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal limit = resource.getDefaultCapacity();
        Integer maxVehicles = resource.getMaxVehicleCount();
        CapacityRule rule = matchCapacityRule(resource.getId(), appointment);
        if (rule != null)
        {
            limit = limit == null ? rule.capacityValue()
                    : limit.min(rule.capacityValue());
            if (rule.maxAppointmentCount() != null
                    && overlapping.size() + 1 > rule.maxAppointmentCount())
            {
                throw new ServiceException("收货资源容量不足");
            }
        }
        if (maxVehicles != null && overlapping.size() + 1 > maxVehicles)
        {
            throw new ServiceException("收货资源容量不足");
        }
        if (limit != null && used.add(needed).compareTo(limit) > 0)
        {
            throw new ServiceException("收货资源容量不足");
        }
        LocalDateTime now = LocalDateTime.now();
        ScmDeliveryResourceReservation reservation = new ScmDeliveryResourceReservation();
        Long reservationId = IdWorker.getId();
        reservation.setId(reservationId);
        reservation.setResourceId(resource.getId());
        reservation.setAppointmentId(appointment.getId());
        reservation.setReservationCode(numberService.next(
                ScmSupplierDeliveryConstants.NUMBER_RULE_RESERVATION, reservationId));
        reservation.setStartAt(appointment.getAppointmentStartAt());
        reservation.setEndAt(appointment.getAppointmentEndAt());
        reservation.setReservedCapacity(needed);
        reservation.setCapacityUnit(StringUtils.isBlank(resource.getCapacityUnit()) ? "COUNT"
                : resource.getCapacityUnit());
        reservation.setReservationStatus("ACTIVE");
        reservation.setCreatedAt(now);
        try
        {
            reservationMapper.insert(reservation);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("收货资源占用冲突", HttpStatus.CONFLICT);
        }
        appointment.setAppointmentStatus("CONFIRMED");
        appointment.setReviewedBy(reviewerId);
        appointment.setReviewedAt(now);
        appointmentMapper.updateById(appointment);
        return AppointmentVO.from(appointment);
    }

    @Override
    @Transactional
    public AppointmentVO rejectAppointment(Long appointmentId, Long reviewerId, String reason)
    {
        ScmSupplierDeliveryConstants.requireOperator(reviewerId);
        ScmSupplierDeliveryAppointment appointment = appointmentMapper.selectByIdForUpdate(
                appointmentId);
        if (appointment == null)
        {
            throw new ServiceException("送货预约不存在", HttpStatus.NOT_FOUND);
        }
        if ("CONFIRMED".equals(appointment.getAppointmentStatus())
                || "CANCELLED".equals(appointment.getAppointmentStatus())
                || "COMPLETED".equals(appointment.getAppointmentStatus()))
        {
            throw new ServiceException("当前预约状态不允许驳回");
        }
        LocalDateTime now = LocalDateTime.now();
        appointment.setAppointmentStatus("REJECTED");
        appointment.setReviewedBy(reviewerId);
        appointment.setReviewedAt(now);
        String remark = ScmSupplierConstants.trimToNull(reason);
        if (remark != null)
        {
            appointment.setSupplierRemark(remark);
        }
        appointmentMapper.updateById(appointment);
        return AppointmentVO.from(appointment);
    }

    @Override
    @Transactional
    public AppointmentVO cancelAppointment(Long appointmentId, Long operatorId)
    {
        ScmSupplierDeliveryConstants.requireOperator(operatorId);
        ScmSupplierDeliveryAppointment appointment = appointmentMapper.selectByIdForUpdate(
                appointmentId);
        if (appointment == null)
        {
            throw new ServiceException("送货预约不存在", HttpStatus.NOT_FOUND);
        }
        if ("CANCELLED".equals(appointment.getAppointmentStatus())
                || "COMPLETED".equals(appointment.getAppointmentStatus())
                || "NO_SHOW".equals(appointment.getAppointmentStatus()))
        {
            throw new ServiceException("当前预约状态不允许取消");
        }
        LocalDateTime now = LocalDateTime.now();
        List<ScmDeliveryResourceReservation> reservations = reservationMapper
                .selectByAppointmentId(appointmentId);
        if (reservations != null)
        {
            for (ScmDeliveryResourceReservation reservation : reservations)
            {
                if ("ACTIVE".equals(reservation.getReservationStatus()))
                {
                    reservation.setReservationStatus("RELEASED");
                    reservation.setReleasedAt(now);
                    reservationMapper.updateById(reservation);
                }
            }
        }
        appointment.setAppointmentStatus("CANCELLED");
        appointmentMapper.updateById(appointment);
        return AppointmentVO.from(appointment);
    }

    @Override
    @Transactional
    public void relateAsnToAppointment(Long asnId, Long appointmentId, String relationType)
    {
        if (asnId == null || appointmentId == null)
        {
            throw new ServiceException("ASN和预约不能为空");
        }
        String type = ScmSupplierDeliveryConstants.requireOneOf(relationType,
                ScmSupplierDeliveryConstants.RELATION_TYPES, "关联类型");
        if (relMapper.selectByAsnAndAppointment(asnId, appointmentId) != null)
        {
            throw new ServiceException("ASN与预约关联关系已存在", HttpStatus.CONFLICT);
        }
        ScmSupplierAsnAppointmentRel rel = new ScmSupplierAsnAppointmentRel();
        rel.setId(IdWorker.getId());
        rel.setAsnId(asnId);
        rel.setAppointmentId(appointmentId);
        rel.setRelationType(type);
        rel.setCreatedAt(LocalDateTime.now());
        try
        {
            relMapper.insert(rel);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("ASN与预约关联关系已存在", HttpStatus.CONFLICT);
        }
    }

    private CapacityRule matchCapacityRule(Long resourceId,
            ScmSupplierDeliveryAppointment appointment)
    {
        List<ScmDeliveryResourceCapacity> rules = capacityMapper
                .selectActiveByResourceId(resourceId);
        if (rules == null || rules.isEmpty())
        {
            return null;
        }
        int weekday = appointment.getAppointmentDate().getDayOfWeek().getValue();
        LocalTime startTime = appointment.getAppointmentStartAt().toLocalTime();
        LocalTime endTime = appointment.getAppointmentEndAt().toLocalTime();
        for (ScmDeliveryResourceCapacity rule : rules)
        {
            if (rule.getWeekday() == null || rule.getWeekday() != weekday)
            {
                continue;
            }
            if (rule.getStartTime() != null && startTime.isBefore(rule.getStartTime()))
            {
                continue;
            }
            if (rule.getEndTime() != null && endTime.isAfter(rule.getEndTime()))
            {
                continue;
            }
            if (rule.getEffectiveAt() != null
                    && appointment.getAppointmentStartAt().isBefore(rule.getEffectiveAt()))
            {
                continue;
            }
            if (rule.getExpireAt() != null
                    && appointment.getAppointmentEndAt().isAfter(rule.getExpireAt()))
            {
                continue;
            }
            return new CapacityRule(rule.getCapacityValue(), rule.getMaxAppointmentCount());
        }
        return null;
    }

    private static BigDecimal resolveReservedCapacity(
            ScmSupplierDeliveryAppointment appointment)
    {
        if (appointment.getEstimatedQuantity() != null)
        {
            if (appointment.getEstimatedQuantity().compareTo(BigDecimal.ZERO) <= 0)
            {
                throw new ServiceException("预约预计数量必须大于0");
            }
            return appointment.getEstimatedQuantity();
        }
        if (appointment.getEstimatedPackageCount() != null
                && appointment.getEstimatedPackageCount() > 0)
        {
            return BigDecimal.valueOf(appointment.getEstimatedPackageCount());
        }
        return BigDecimal.ONE;
    }

    private record CapacityRule(BigDecimal capacityValue, Integer maxAppointmentCount)
    {
    }
}
