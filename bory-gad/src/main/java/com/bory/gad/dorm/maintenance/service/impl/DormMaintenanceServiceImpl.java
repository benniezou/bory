package com.bory.gad.dorm.maintenance.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormFacility;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormFacilityMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.maintenance.constants.DormMaintenanceConstants;
import com.bory.gad.dorm.maintenance.domain.DormMaintenance;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceActionRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceAssignRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceCompleteRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceQuery;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceStartRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceUpsertRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceVerifyRequest;
import com.bory.gad.dorm.maintenance.mapper.DormMaintenanceMapper;
import com.bory.gad.dorm.maintenance.service.IDormMaintenanceService;
import com.bory.gad.dorm.maintenance.vo.DormMaintenanceVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 宿舍维修单编排。
 *
 * <p>状态机：REPORTED→ASSIGNED(可重新指派)→IN_PROGRESS→COMPLETED→VERIFIED，
 * 验收 FAILED 回退 IN_PROGRESS 返工；REPORTED/ASSIGNED/IN_PROGRESS/COMPLETED 可取消；
 * VERIFIED/CANCELLED 终态。验收人不得为维修责任人(assigned_to)或申请人(created_by)；
 * 仅 REPORTED/ASSIGNED/IN_PROGRESS 允许编辑基础信息。
 */
@Service
public class DormMaintenanceServiceImpl implements IDormMaintenanceService {

    private static final String BIZ = DormMaintenanceConstants.BIZ_MAINTENANCE;

    private final DormMaintenanceTxService txService;

    private final DormMaintenanceMapper maintenanceMapper;

    private final DormBuildingMapper buildingMapper;

    private final DormRoomMapper roomMapper;

    private final DormFacilityMapper facilityMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormMaintenanceServiceImpl(DormMaintenanceTxService txService,
                                      DormMaintenanceMapper maintenanceMapper,
                                      DormBuildingMapper buildingMapper,
                                      DormRoomMapper roomMapper,
                                      DormFacilityMapper facilityMapper,
                                      IdempotencyGuard idempotencyGuard,
                                      CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.maintenanceMapper = maintenanceMapper;
        this.buildingMapper = buildingMapper;
        this.roomMapper = roomMapper;
        this.facilityMapper = facilityMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormMaintenanceVO> page(DormMaintenanceQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormMaintenanceSupport.requireCompany(query.getCompanyId());
        long pageNum = DormMaintenanceSupport.pageNum(query.getPageNum());
        long pageSize = DormMaintenanceSupport.pageSize(query.getPageSize());
        Page<DormMaintenance> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormMaintenance>lambdaQuery()
                .eq(DormMaintenance::getCompanyId, companyId)
                .eq(query.getBuildingId() != null, DormMaintenance::getBuildingId, query.getBuildingId())
                .eq(query.getRoomId() != null, DormMaintenance::getRoomId, query.getRoomId())
                .eq(query.getFacilityId() != null, DormMaintenance::getFacilityId, query.getFacilityId())
                .eq(query.getAssignedTo() != null, DormMaintenance::getAssignedTo, query.getAssignedTo())
                .eq(StringUtils.hasText(query.getMaintenanceType()), DormMaintenance::getMaintenanceType,
                        DormMaintenanceSupport.normalizeOptionalOrNull(query.getMaintenanceType(),
                                DormMaintenanceConstants.MAINTENANCE_TYPES, "维修类型"))
                .eq(StringUtils.hasText(query.getPriority()), DormMaintenance::getPriority,
                        DormMaintenanceSupport.normalizeOptionalOrNull(query.getPriority(),
                                DormMaintenanceConstants.PRIORITIES, "优先级"))
                .eq(StringUtils.hasText(query.getStatus()), DormMaintenance::getStatus,
                        DormMaintenanceSupport.normalizeOptionalOrNull(query.getStatus(),
                                DormMaintenanceConstants.STATUSES, "维修单状态"))
                .ge(query.getReportedFrom() != null, DormMaintenance::getReportedAt, query.getReportedFrom())
                .le(query.getReportedTo() != null, DormMaintenance::getReportedAt, query.getReportedTo());
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(DormMaintenance::getMaintenanceNo, query.getKeyword().trim());
        }
        wrapper.orderByDesc(DormMaintenance::getReportedAt).orderByDesc(DormMaintenance::getId);
        IPage<DormMaintenance> source = maintenanceMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormMaintenanceVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormMaintenance> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormMaintenanceVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormMaintenanceSupport.requireCompany(companyId);
        Long maintenanceId = ValueFormats.requireId(id, "维修单ID");
        return toVO(requireAccessible(resolvedCompanyId, maintenanceId));
    }

    @Override
    public String create(DormMaintenanceUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormMaintenanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        DormMaintenanceSupport.rejectManualNumber(request.getMaintenanceNo(), "维修单号");
        Fields fields = normalizeFields(request);
        if (fields.reportedAt == null) {
            fields.reportedAt = LocalDateTime.now();
        }
        DormMaintenanceSupport.assertCurrencyForCosts(fields.estimatedCost, fields.actualCost,
                fields.currencyCode, "维修费用金额");
        String reason = DormMaintenanceSupport.reasonOrDefault(request.getReason(),
                DormMaintenanceConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormMaintenanceConstants.ACTION_CREATE, companyId, null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        validateLocation(companyId, fields.buildingId, fields.roomId, fields.facilityId);

        DormMaintenance maintenance = new DormMaintenance();
        maintenance.setCompanyId(companyId);
        applyFields(maintenance, fields);
        Long id = txService.create(maintenance, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    @Override
    public void update(Long id, DormMaintenanceUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormMaintenanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long maintenanceId = ValueFormats.requireId(id, "维修单ID");
        DormMaintenanceSupport.rejectManualNumber(request.getMaintenanceNo(), "维修单号");
        Fields fields = normalizeFields(request);
        DormMaintenanceSupport.assertCurrencyForCosts(fields.estimatedCost, fields.actualCost,
                fields.currencyCode, "维修费用金额");
        String reason = DormMaintenanceSupport.reasonOrDefault(request.getReason(),
                DormMaintenanceConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormMaintenanceConstants.ACTION_UPDATE, companyId, maintenanceId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormMaintenance current = requireAccessible(companyId, maintenanceId);
        if (!DormMaintenanceConstants.isEditable(current.getStatus())) {
            throw new ServiceException("仅待受理/已指派/维修中状态的维修单可修改");
        }
        validateLocation(companyId, fields.buildingId, fields.roomId, fields.facilityId);
        if (fields.reportedAt == null) {
            fields.reportedAt = current.getReportedAt();
        }
        DormMaintenance patch = DormMaintenanceSupport.copyMaintenance(current);
        applyFields(patch, fields);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void assign(Long companyId, Long id, DormMaintenanceAssignRequest request, String rawKey) {
        DormMaintenanceAssignRequest req = request == null ? new DormMaintenanceAssignRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormMaintenanceSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long maintenanceId = ValueFormats.requireId(id, "维修单ID");
        Long assignedTo = ValueFormats.requireId(req.getAssignedTo(), "维修责任人");
        DormMaintenanceSupport.checkOptionalId(req.getServiceProviderId(), "服务商ID");
        String reason = DormMaintenanceSupport.reasonOrDefault(req.getReason(),
                DormMaintenanceConstants.DEFAULT_ASSIGN_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormMaintenanceConstants.ACTION_ASSIGN,
                DormMaintenanceSupport.str(resolvedCompanyId), DormMaintenanceSupport.str(maintenanceId),
                DormMaintenanceSupport.str(assignedTo),
                DormMaintenanceSupport.str(req.getServiceProviderId()), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormMaintenance current = requireAccessible(resolvedCompanyId, maintenanceId);
        if (!DormMaintenanceConstants.STATUS_REPORTED.equals(current.getStatus())
                && !DormMaintenanceConstants.STATUS_ASSIGNED.equals(current.getStatus())) {
            throw new ServiceException("仅待受理(REPORTED)或已指派(ASSIGNED)状态的维修单可指派");
        }
        DormMaintenance patch = DormMaintenanceSupport.copyMaintenance(current);
        patch.setAssignedTo(assignedTo);
        patch.setServiceProviderId(req.getServiceProviderId());
        txService.assign(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void start(Long companyId, Long id, DormMaintenanceStartRequest request, String rawKey) {
        DormMaintenanceStartRequest req = request == null ? new DormMaintenanceStartRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormMaintenanceSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long maintenanceId = ValueFormats.requireId(id, "维修单ID");
        String reason = DormMaintenanceSupport.reasonOrDefault(req.getReason(),
                DormMaintenanceConstants.DEFAULT_START_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormMaintenanceConstants.ACTION_START,
                DormMaintenanceSupport.str(resolvedCompanyId), DormMaintenanceSupport.str(maintenanceId),
                DormMaintenanceSupport.dateTime(req.getActualStartAt()), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormMaintenance current = requireAccessible(resolvedCompanyId, maintenanceId);
        if (!DormMaintenanceConstants.STATUS_ASSIGNED.equals(current.getStatus())) {
            throw new ServiceException("仅已指派(ASSIGNED)状态的维修单可开始维修");
        }
        LocalDateTime actualStartAt = req.getActualStartAt() == null
                ? LocalDateTime.now() : req.getActualStartAt();
        DormMaintenance patch = DormMaintenanceSupport.copyMaintenance(current);
        patch.setActualStartAt(actualStartAt);
        txService.start(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void complete(Long companyId, Long id, DormMaintenanceCompleteRequest request, String rawKey) {
        DormMaintenanceCompleteRequest req = request == null ? new DormMaintenanceCompleteRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormMaintenanceSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long maintenanceId = ValueFormats.requireId(id, "维修单ID");
        String maintenanceResult = ValueFormats.requireText(req.getMaintenanceResult(), "维修结果",
                DormMaintenanceConstants.RESULT_MAX_LEN);
        BigDecimal actualCost = DormMaintenanceSupport.optionalNotNegative(req.getActualCost(), "实际费用");
        String currencyCode = DormMaintenanceSupport.normalizeCurrency(req.getCurrencyCode());
        String reason = DormMaintenanceSupport.reasonOrDefault(req.getReason(),
                DormMaintenanceConstants.DEFAULT_COMPLETE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormMaintenanceConstants.ACTION_COMPLETE,
                DormMaintenanceSupport.str(resolvedCompanyId), DormMaintenanceSupport.str(maintenanceId),
                maintenanceResult, DormMaintenanceSupport.decimal(actualCost), currencyCode, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormMaintenance current = requireAccessible(resolvedCompanyId, maintenanceId);
        if (!DormMaintenanceConstants.STATUS_IN_PROGRESS.equals(current.getStatus())) {
            throw new ServiceException("仅维修中(IN_PROGRESS)状态的维修单可完成维修");
        }
        BigDecimal mergedActualCost = actualCost != null ? actualCost : current.getActualCost();
        String mergedCurrency = currencyCode != null ? currencyCode : current.getCurrencyCode();
        DormMaintenanceSupport.assertCurrencyForCosts(current.getEstimatedCost(), mergedActualCost,
                mergedCurrency, "维修费用金额");
        DormMaintenance patch = DormMaintenanceSupport.copyMaintenance(current);
        patch.setMaintenanceResult(maintenanceResult);
        patch.setActualCost(mergedActualCost);
        patch.setCurrencyCode(mergedCurrency);
        patch.setCompletedAt(LocalDateTime.now());
        txService.complete(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void verify(Long companyId, Long id, DormMaintenanceVerifyRequest request, String rawKey) {
        DormMaintenanceVerifyRequest req = request == null ? new DormMaintenanceVerifyRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormMaintenanceSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long maintenanceId = ValueFormats.requireId(id, "维修单ID");
        String verificationResult = DormMaintenanceSupport.normalizeRequired(req.getVerificationResult(),
                DormMaintenanceConstants.VERIFICATION_RESULTS, "验收结果");
        String reason = DormMaintenanceSupport.reasonOrDefault(req.getReason(),
                DormMaintenanceConstants.DEFAULT_VERIFY_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormMaintenanceConstants.ACTION_VERIFY,
                DormMaintenanceSupport.str(resolvedCompanyId), DormMaintenanceSupport.str(maintenanceId),
                verificationResult, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormMaintenance current = requireAccessible(resolvedCompanyId, maintenanceId);
        if (!DormMaintenanceConstants.STATUS_COMPLETED.equals(current.getStatus())) {
            throw new ServiceException("仅已完成(COMPLETED)状态的维修单可验收");
        }
        Long operatorId = operator.getOperatorId();
        if (current.getAssignedTo() != null && current.getAssignedTo().equals(operatorId)) {
            throw new ServiceException("验收人不得为维修责任人");
        }
        if (current.getCreatedBy() != null && current.getCreatedBy().equals(operatorId)) {
            throw new ServiceException("验收人不得为维修申请人");
        }
        DormMaintenance patch = DormMaintenanceSupport.copyMaintenance(current);
        patch.setVerificationResult(verificationResult);
        if (DormMaintenanceConstants.VERIFY_PASSED.equals(verificationResult)) {
            patch.setStatus(DormMaintenanceConstants.STATUS_VERIFIED);
            patch.setVerifiedBy(operatorId);
            patch.setVerifiedAt(LocalDateTime.now());
        } else {
            patch.setStatus(DormMaintenanceConstants.STATUS_IN_PROGRESS);
            patch.setVerifiedBy(null);
            patch.setVerifiedAt(null);
        }
        txService.verify(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, DormMaintenanceActionRequest request, String rawKey) {
        DormMaintenanceActionRequest req = request == null ? new DormMaintenanceActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormMaintenanceSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long maintenanceId = ValueFormats.requireId(id, "维修单ID");
        String reason = DormMaintenanceSupport.reasonOrDefault(req.getReason(),
                DormMaintenanceConstants.DEFAULT_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormMaintenanceConstants.ACTION_CANCEL,
                DormMaintenanceSupport.str(resolvedCompanyId), DormMaintenanceSupport.str(maintenanceId),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormMaintenance current = requireAccessible(resolvedCompanyId, maintenanceId);
        if (DormMaintenanceConstants.STATUS_CANCELLED.equals(current.getStatus())) {
            throw new ServiceException("维修单已取消，不允许重复取消");
        }
        if (DormMaintenanceConstants.STATUS_VERIFIED.equals(current.getStatus())) {
            throw new ServiceException("已验收的维修单不允许取消");
        }
        if (!DormMaintenanceConstants.canTransit(current.getStatus(), DormMaintenanceConstants.STATUS_CANCELLED)) {
            throw new ServiceException("当前状态不允许取消维修单");
        }
        DormMaintenance patch = DormMaintenanceSupport.copyMaintenance(current);
        txService.cancel(current, patch, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormMaintenance requireAccessible(Long companyId, Long maintenanceId) {
        DormMaintenance maintenance = maintenanceMapper.selectById(maintenanceId);
        if (maintenance == null || !companyId.equals(maintenance.getCompanyId())) {
            throw new ServiceException("维修单不存在或无权访问");
        }
        return maintenance;
    }

    private void validateLocation(Long companyId, Long buildingId, Long roomId, Long facilityId) {
        DormBuilding building = buildingMapper.selectById(buildingId);
        if (building == null || !companyId.equals(building.getCompanyId())) {
            throw new ServiceException("楼栋不存在或无权访问");
        }
        if (roomId != null) {
            DormRoom room = roomMapper.selectById(roomId);
            if (room == null || !companyId.equals(room.getCompanyId())) {
                throw new ServiceException("房间不存在或无权访问");
            }
            if (!buildingId.equals(room.getBuildingId())) {
                throw new ServiceException("房间不属于所选楼栋");
            }
        }
        if (facilityId != null) {
            DormFacility facility = facilityMapper.selectById(facilityId);
            if (facility == null || !companyId.equals(facility.getCompanyId())) {
                throw new ServiceException("宿舍设施不存在或无权访问");
            }
        }
    }

    private static Fields normalizeFields(DormMaintenanceUpsertRequest request) {
        Fields fields = new Fields();
        fields.buildingId = ValueFormats.requireId(request.getBuildingId(), "楼栋ID");
        DormMaintenanceSupport.checkOptionalId(request.getRoomId(), "房间ID");
        fields.roomId = request.getRoomId();
        DormMaintenanceSupport.checkOptionalId(request.getFacilityId(), "设施ID");
        fields.facilityId = request.getFacilityId();
        DormMaintenanceSupport.checkOptionalId(request.getApplicantEmployeeId(), "申请人员工ID");
        fields.applicantEmployeeId = request.getApplicantEmployeeId();
        fields.applicantName = ValueFormats.trimToNull(request.getApplicantName(),
                DormMaintenanceConstants.APPLICANT_NAME_MAX_LEN, "申请人姓名");
        fields.maintenanceType = DormMaintenanceSupport.normalizeRequired(request.getMaintenanceType(),
                DormMaintenanceConstants.MAINTENANCE_TYPES, "维修类型");
        String priority = DormMaintenanceSupport.normalizeOptionalOrNull(request.getPriority(),
                DormMaintenanceConstants.PRIORITIES, "优先级");
        fields.priority = priority == null ? DormMaintenanceConstants.PRIORITY_NORMAL : priority;
        fields.problemDescription = ValueFormats.requireText(request.getProblemDescription(), "问题描述",
                DormMaintenanceConstants.PROBLEM_DESC_MAX_LEN);
        fields.reportedAt = request.getReportedAt();
        fields.plannedStartAt = request.getPlannedStartAt();
        fields.estimatedCost = DormMaintenanceSupport.optionalNotNegative(request.getEstimatedCost(), "预估费用");
        fields.actualCost = DormMaintenanceSupport.optionalNotNegative(request.getActualCost(), "实际费用");
        fields.currencyCode = DormMaintenanceSupport.normalizeCurrency(request.getCurrencyCode());
        return fields;
    }

    private static void applyFields(DormMaintenance entity, Fields fields) {
        entity.setBuildingId(fields.buildingId);
        entity.setRoomId(fields.roomId);
        entity.setFacilityId(fields.facilityId);
        entity.setApplicantEmployeeId(fields.applicantEmployeeId);
        entity.setApplicantName(fields.applicantName);
        entity.setMaintenanceType(fields.maintenanceType);
        entity.setPriority(fields.priority);
        entity.setProblemDescription(fields.problemDescription);
        entity.setReportedAt(fields.reportedAt);
        entity.setPlannedStartAt(fields.plannedStartAt);
        entity.setEstimatedCost(fields.estimatedCost);
        entity.setActualCost(fields.actualCost);
        entity.setCurrencyCode(fields.currencyCode);
    }

    private static String fingerprint(String action, Long companyId, Long maintenanceId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action,
                DormMaintenanceSupport.str(companyId), DormMaintenanceSupport.str(maintenanceId),
                DormMaintenanceSupport.str(fields.buildingId), DormMaintenanceSupport.str(fields.roomId),
                DormMaintenanceSupport.str(fields.facilityId),
                DormMaintenanceSupport.str(fields.applicantEmployeeId), fields.applicantName,
                fields.maintenanceType, fields.priority, fields.problemDescription,
                DormMaintenanceSupport.dateTime(fields.reportedAt),
                DormMaintenanceSupport.dateTime(fields.plannedStartAt),
                DormMaintenanceSupport.decimal(fields.estimatedCost),
                DormMaintenanceSupport.decimal(fields.actualCost), fields.currencyCode, reason));
    }

    private DormMaintenanceVO toVO(DormMaintenance maintenance) {
        DormMaintenanceVO vo = new DormMaintenanceVO();
        vo.setId(ValueFormats.id(maintenance.getId()));
        vo.setCompanyId(ValueFormats.id(maintenance.getCompanyId()));
        vo.setMaintenanceNo(maintenance.getMaintenanceNo());
        vo.setBuildingId(ValueFormats.id(maintenance.getBuildingId()));
        vo.setRoomId(ValueFormats.id(maintenance.getRoomId()));
        vo.setFacilityId(ValueFormats.id(maintenance.getFacilityId()));
        vo.setApplicantEmployeeId(ValueFormats.id(maintenance.getApplicantEmployeeId()));
        vo.setApplicantName(maintenance.getApplicantName());
        vo.setMaintenanceType(maintenance.getMaintenanceType());
        vo.setPriority(maintenance.getPriority());
        vo.setProblemDescription(maintenance.getProblemDescription());
        vo.setReportedAt(ValueFormats.dateTime(maintenance.getReportedAt()));
        vo.setAssignedTo(ValueFormats.id(maintenance.getAssignedTo()));
        vo.setServiceProviderId(ValueFormats.id(maintenance.getServiceProviderId()));
        vo.setPlannedStartAt(ValueFormats.dateTime(maintenance.getPlannedStartAt()));
        vo.setActualStartAt(ValueFormats.dateTime(maintenance.getActualStartAt()));
        vo.setCompletedAt(ValueFormats.dateTime(maintenance.getCompletedAt()));
        vo.setMaintenanceResult(maintenance.getMaintenanceResult());
        vo.setEstimatedCost(ValueFormats.decimal(maintenance.getEstimatedCost()));
        vo.setActualCost(ValueFormats.decimal(maintenance.getActualCost()));
        vo.setCurrencyCode(maintenance.getCurrencyCode());
        vo.setStatus(maintenance.getStatus());
        vo.setVerifiedBy(ValueFormats.id(maintenance.getVerifiedBy()));
        vo.setVerifiedAt(ValueFormats.dateTime(maintenance.getVerifiedAt()));
        vo.setVerificationResult(maintenance.getVerificationResult());
        vo.setCreatedBy(ValueFormats.id(maintenance.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(maintenance.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(maintenance.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long buildingId;
        private Long roomId;
        private Long facilityId;
        private Long applicantEmployeeId;
        private String applicantName;
        private String maintenanceType;
        private String priority;
        private String problemDescription;
        private LocalDateTime reportedAt;
        private LocalDateTime plannedStartAt;
        private BigDecimal estimatedCost;
        private BigDecimal actualCost;
        private String currencyCode;
    }
}
