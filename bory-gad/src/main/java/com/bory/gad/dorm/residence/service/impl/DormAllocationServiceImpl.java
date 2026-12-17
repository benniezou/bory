package com.bory.gad.dorm.residence.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.domain.DormBed;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormBedMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.dto.DormAllocationActionRequest;
import com.bory.gad.dorm.residence.dto.DormAllocationQuery;
import com.bory.gad.dorm.residence.dto.DormAllocationUpsertRequest;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import com.bory.gad.dorm.residence.service.IDormAllocationService;
import com.bory.gad.dorm.residence.vo.DormAllocationVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 入住分配编排：创建预占床位（锁定房间/床位并在事务内复核状态与容量）、取消预占、办理入住、终止入住。
 * 租金/服务费未传时按床位→房间月费兜底；只要存在任一金额则必须提供币种。
 */
@Service
public class DormAllocationServiceImpl implements IDormAllocationService {

    private static final String BIZ = DormResidenceConstants.BIZ_ALLOCATION;

    private final DormAllocationTxService txService;

    private final DormAllocationMapper allocationMapper;

    private final DormRoomMapper roomMapper;

    private final DormBedMapper bedMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormAllocationServiceImpl(DormAllocationTxService txService,
                                     DormAllocationMapper allocationMapper,
                                     DormRoomMapper roomMapper,
                                     DormBedMapper bedMapper,
                                     IdempotencyGuard idempotencyGuard,
                                     CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.allocationMapper = allocationMapper;
        this.roomMapper = roomMapper;
        this.bedMapper = bedMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormAllocationVO> page(DormAllocationQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormResidenceSupport.requireCompany(query.getCompanyId());
        long pageNum = DormResidenceSupport.pageNum(query.getPageNum());
        long pageSize = DormResidenceSupport.pageSize(query.getPageSize());
        Page<DormAllocation> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormAllocation>lambdaQuery()
                .eq(DormAllocation::getCompanyId, companyId)
                .eq(query.getApplicationId() != null, DormAllocation::getApplicationId,
                        query.getApplicationId())
                .eq(query.getEmployeeId() != null, DormAllocation::getEmployeeId, query.getEmployeeId())
                .eq(query.getBuildingId() != null, DormAllocation::getBuildingId, query.getBuildingId())
                .eq(query.getRoomId() != null, DormAllocation::getRoomId, query.getRoomId())
                .eq(query.getBedId() != null, DormAllocation::getBedId, query.getBedId())
                .eq(StringUtils.hasText(query.getStatus()), DormAllocation::getStatus,
                        DormResidenceSupport.normalizeOptionalOrNull(query.getStatus(),
                                DormResidenceConstants.ALLOCATION_STATUSES, "分配状态"))
                .eq(StringUtils.hasText(query.getAllocationType()), DormAllocation::getAllocationType,
                        DormResidenceSupport.normalizeOptionalOrNull(query.getAllocationType(),
                                DormResidenceConstants.ALLOCATION_TYPES, "分配类型"))
                .orderByDesc(DormAllocation::getCreatedAt)
                .orderByDesc(DormAllocation::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormAllocation::getAllocationNo, keyword)
                    .or().like(DormAllocation::getEmployeeName, keyword));
        }
        IPage<DormAllocation> source = allocationMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormAllocationVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormAllocation> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormAllocationVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormResidenceSupport.requireCompany(companyId);
        Long allocationId = ValueFormats.requireId(id, "入住分配ID");
        return toVO(requireAccessible(resolvedCompanyId, allocationId));
    }

    @Override
    public String create(DormAllocationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormResidenceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        DormResidenceSupport.rejectManualNumber(request.getAllocationNo(), "入住分配编号");
        Fields fields = normalizeFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(companyId, fields);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DormRoom room = requireRoom(companyId, fields.roomId);
        DormBed bed = requireBed(companyId, fields.bedId);
        if (!fields.roomId.equals(bed.getRoomId()) || !fields.buildingId.equals(bed.getBuildingId())
                || !fields.buildingId.equals(room.getBuildingId())) {
            throw new ServiceException("床位与房间/楼栋归属不一致");
        }
        BigDecimal rentAmount = fields.rentAmount != null ? fields.rentAmount
                : (bed.getMonthlyRent() != null ? bed.getMonthlyRent() : room.getMonthlyRent());
        BigDecimal serviceFeeAmount = fields.serviceFeeAmount != null ? fields.serviceFeeAmount
                : (bed.getMonthlyServiceFee() != null ? bed.getMonthlyServiceFee()
                : room.getMonthlyServiceFee());
        String currencyCode = fields.currencyCode;
        if (rentAmount != null || serviceFeeAmount != null) {
            if (!StringUtils.hasText(currencyCode)) {
                throw new ServiceException("币种不能为空");
            }
        }
        DormAllocation allocation = new DormAllocation();
        allocation.setCompanyId(companyId);
        allocation.setApplicationId(fields.applicationId);
        allocation.setEmployeeId(fields.employeeId);
        allocation.setEmployeeName(fields.employeeName);
        allocation.setDepartmentId(fields.departmentId);
        allocation.setBuildingId(fields.buildingId);
        allocation.setRoomId(fields.roomId);
        allocation.setBedId(fields.bedId);
        allocation.setPlannedCheckinDate(fields.plannedCheckinDate);
        allocation.setPlannedCheckoutDate(fields.plannedCheckoutDate);
        allocation.setAllocationType(fields.allocationType);
        allocation.setRentAmount(rentAmount);
        allocation.setServiceFeeAmount(serviceFeeAmount);
        allocation.setCurrencyCode(currencyCode);
        allocation.setRemark(fields.remark);
        String reason = DormResidenceConstants.DEFAULT_ALLOCATION_CREATE_REASON;
        Long id = txService.create(allocation, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    @Override
    public void cancel(Long companyId, Long id, DormAllocationActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormResidenceSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long allocationId = ValueFormats.requireId(id, "入住分配ID");
        String reason = DormResidenceSupport.reasonOrDefault(request.getReason(),
                DormResidenceConstants.DEFAULT_ALLOCATION_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_CANCEL,
                DormResidenceSupport.str(resolvedCompanyId), DormResidenceSupport.str(allocationId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormAllocation current = requireAccessible(resolvedCompanyId, allocationId);
        if (!DormResidenceConstants.ALLOCATION_STATUS_RESERVED.equals(current.getStatus())) {
            throw new ServiceException("仅预占(RESERVED)的入住分配可取消");
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    @Override
    public void checkin(Long companyId, Long id, DormAllocationActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormResidenceSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long allocationId = ValueFormats.requireId(id, "入住分配ID");
        String reason = DormResidenceSupport.reasonOrDefault(request.getReason(),
                DormResidenceConstants.DEFAULT_ALLOCATION_CHECKIN_REASON);
        LocalDateTime actualTime = request.getActualTime();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_CHECKIN,
                DormResidenceSupport.str(resolvedCompanyId), DormResidenceSupport.str(allocationId),
                DormResidenceSupport.dateTime(actualTime), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormAllocation current = requireAccessible(resolvedCompanyId, allocationId);
        if (!DormResidenceConstants.ALLOCATION_STATUS_RESERVED.equals(current.getStatus())) {
            throw new ServiceException("仅预占(RESERVED)的入住分配可办理入住");
        }
        txService.checkin(current, actualTime, reason, operator, key, fingerprint);
    }

    @Override
    public void terminate(Long companyId, Long id, DormAllocationActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormResidenceSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long allocationId = ValueFormats.requireId(id, "入住分配ID");
        String reason = DormResidenceSupport.reasonOrDefault(request.getReason(),
                DormResidenceConstants.DEFAULT_ALLOCATION_TERMINATE_REASON);
        LocalDateTime actualTime = request.getActualTime();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_TERMINATE,
                DormResidenceSupport.str(resolvedCompanyId), DormResidenceSupport.str(allocationId),
                DormResidenceSupport.dateTime(actualTime), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormAllocation current = requireAccessible(resolvedCompanyId, allocationId);
        if (!DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN.equals(current.getStatus())) {
            throw new ServiceException("仅已入住(CHECKED_IN)的入住分配可终止");
        }
        txService.terminate(current, actualTime, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormAllocation requireAccessible(Long companyId, Long allocationId) {
        DormAllocation allocation = allocationMapper.selectById(allocationId);
        if (allocation == null || !companyId.equals(allocation.getCompanyId())) {
            throw new ServiceException("入住分配不存在或无权访问");
        }
        return allocation;
    }

    private DormRoom requireRoom(Long companyId, Long roomId) {
        DormRoom room = roomMapper.selectById(roomId);
        if (room == null || !companyId.equals(room.getCompanyId())) {
            throw new ServiceException("房间不存在或无权访问");
        }
        return room;
    }

    private DormBed requireBed(Long companyId, Long bedId) {
        DormBed bed = bedMapper.selectById(bedId);
        if (bed == null || !companyId.equals(bed.getCompanyId())) {
            throw new ServiceException("床位不存在或无权访问");
        }
        return bed;
    }

    private static Fields normalizeFields(DormAllocationUpsertRequest request) {
        Fields fields = new Fields();
        DormResidenceSupport.checkOptionalId(request.getApplicationId(), "住宿申请ID");
        fields.applicationId = request.getApplicationId();
        fields.employeeId = ValueFormats.requireId(request.getEmployeeId(), "员工ID");
        fields.employeeName = ValueFormats.requireText(request.getEmployeeName(), "员工姓名",
                DormResidenceConstants.EMPLOYEE_NAME_MAX_LEN);
        DormResidenceSupport.checkOptionalId(request.getDepartmentId(), "部门ID");
        fields.departmentId = request.getDepartmentId();
        fields.buildingId = ValueFormats.requireId(request.getBuildingId(), "楼栋ID");
        fields.roomId = ValueFormats.requireId(request.getRoomId(), "房间ID");
        fields.bedId = ValueFormats.requireId(request.getBedId(), "床位ID");
        fields.plannedCheckinDate = request.getPlannedCheckinDate();
        fields.plannedCheckoutDate = request.getPlannedCheckoutDate();
        if (fields.plannedCheckinDate != null && fields.plannedCheckoutDate != null
                && fields.plannedCheckoutDate.isBefore(fields.plannedCheckinDate)) {
            throw new ServiceException("预计退宿日期不能早于预计入住日期");
        }
        String allocationType = DormResidenceSupport.normalizeOptionalOrNull(request.getAllocationType(),
                DormResidenceConstants.ALLOCATION_TYPES, "分配类型");
        fields.allocationType = allocationType == null
                ? DormResidenceConstants.ALLOCATION_TYPE_NORMAL : allocationType;
        fields.rentAmount = DormResidenceSupport.optionalNotNegative(request.getRentAmount(), "租金");
        fields.serviceFeeAmount = DormResidenceSupport.optionalNotNegative(request.getServiceFeeAmount(),
                "服务费");
        String currency = DormResidenceSupport.trimToNull(request.getCurrencyCode());
        if (currency != null) {
            currency = currency.toUpperCase();
            if (currency.length() > DormResidenceConstants.CURRENCY_MAX_LEN) {
                throw new ServiceException("币种长度不能超过 " + DormResidenceConstants.CURRENCY_MAX_LEN);
            }
        }
        fields.currencyCode = currency;
        fields.remark = ValueFormats.trimToNull(request.getRemark(), DormResidenceConstants.REMARK_MAX_LEN,
                "备注");
        return fields;
    }

    private static String fingerprint(Long companyId, Fields fields) {
        return RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_CREATE,
                DormResidenceSupport.str(companyId), DormResidenceSupport.str(fields.applicationId),
                DormResidenceSupport.str(fields.employeeId), fields.employeeName,
                DormResidenceSupport.str(fields.departmentId), DormResidenceSupport.str(fields.buildingId),
                DormResidenceSupport.str(fields.roomId), DormResidenceSupport.str(fields.bedId),
                dateStr(fields.plannedCheckinDate), dateStr(fields.plannedCheckoutDate),
                fields.allocationType, DormResidenceSupport.decimal(fields.rentAmount),
                DormResidenceSupport.decimal(fields.serviceFeeAmount), fields.currencyCode, fields.remark));
    }

    private static String dateStr(LocalDate value) {
        return DormResidenceSupport.date(value);
    }

    private DormAllocationVO toVO(DormAllocation allocation) {
        DormAllocationVO vo = new DormAllocationVO();
        vo.setId(ValueFormats.id(allocation.getId()));
        vo.setCompanyId(ValueFormats.id(allocation.getCompanyId()));
        vo.setAllocationNo(allocation.getAllocationNo());
        vo.setApplicationId(ValueFormats.id(allocation.getApplicationId()));
        vo.setEmployeeId(ValueFormats.id(allocation.getEmployeeId()));
        vo.setEmployeeName(allocation.getEmployeeName());
        vo.setDepartmentId(ValueFormats.id(allocation.getDepartmentId()));
        vo.setBuildingId(ValueFormats.id(allocation.getBuildingId()));
        vo.setRoomId(ValueFormats.id(allocation.getRoomId()));
        vo.setBedId(ValueFormats.id(allocation.getBedId()));
        vo.setPlannedCheckinDate(DormResidenceSupport.date(allocation.getPlannedCheckinDate()));
        vo.setPlannedCheckoutDate(DormResidenceSupport.date(allocation.getPlannedCheckoutDate()));
        vo.setActualCheckinAt(ValueFormats.dateTime(allocation.getActualCheckinAt()));
        vo.setActualCheckoutAt(ValueFormats.dateTime(allocation.getActualCheckoutAt()));
        vo.setAllocationType(allocation.getAllocationType());
        vo.setRentAmount(DormResidenceSupport.decimal(allocation.getRentAmount()));
        vo.setServiceFeeAmount(DormResidenceSupport.decimal(allocation.getServiceFeeAmount()));
        vo.setCurrencyCode(allocation.getCurrencyCode());
        vo.setStatus(allocation.getStatus());
        vo.setAllocatedBy(ValueFormats.id(allocation.getAllocatedBy()));
        vo.setAllocatedAt(ValueFormats.dateTime(allocation.getAllocatedAt()));
        vo.setConfirmedBy(ValueFormats.id(allocation.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(allocation.getConfirmedAt()));
        vo.setRemark(allocation.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(allocation.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(allocation.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long applicationId;
        private Long employeeId;
        private String employeeName;
        private Long departmentId;
        private Long buildingId;
        private Long roomId;
        private Long bedId;
        private LocalDate plannedCheckinDate;
        private LocalDate plannedCheckoutDate;
        private String allocationType;
        private BigDecimal rentAmount;
        private BigDecimal serviceFeeAmount;
        private String currencyCode;
        private String remark;
    }
}
