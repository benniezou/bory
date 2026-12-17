package com.bory.gad.vehicle.safety.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.vehicle.constants.VehicleConstants;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.history.constants.VehicleHistoryConstants;
import com.bory.gad.vehicle.history.constants.VehicleHistorySnapshots;
import com.bory.gad.vehicle.history.service.IVehicleHistoryService;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.safety.constants.VehicleExceptionConstants;
import com.bory.gad.vehicle.safety.domain.VehicleException;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionActionRequest;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionProcessRequest;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionQuery;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionResolveRequest;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionUpsertRequest;
import com.bory.gad.vehicle.safety.service.IVehicleExceptionService;
import com.bory.gad.vehicle.safety.vo.VehicleExceptionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 车辆异常及故障登记编排（gad_vehicle_exception）。
 *
 * <p>状态流转：OPEN → PROCESSING → RESOLVED → CLOSED；开始处理可指定责任人（缺省当前操作人），
 * 解决前必须有处理结果，CLOSED 终态不可修改。
 */
@Service
public class VehicleExceptionServiceImpl implements IVehicleExceptionService {

    private static final String BIZ = VehicleExceptionTxService.BIZ;

    private static final int REASON_MAX_LENGTH = 500;

    private final VehicleExceptionTxService txService;

    private final VehicleMapper vehicleMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    private final IVehicleHistoryService historyService;

    public VehicleExceptionServiceImpl(VehicleExceptionTxService txService,
                                       VehicleMapper vehicleMapper,
                                       IdempotencyGuard idempotencyGuard,
                                       CompanyScopeResolver companyScopeResolver,
                                       BusinessNumberGenerator numberGenerator,
                                       IVehicleHistoryService historyService) {
        this.txService = txService;
        this.vehicleMapper = vehicleMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
        this.historyService = historyService;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleExceptionVO> page(VehicleExceptionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleException> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleException>lambdaQuery()
                .eq(VehicleException::getCompanyId, companyId)
                .eq(query.getSiteId() != null, VehicleException::getSiteId, query.getSiteId())
                .eq(query.getVehicleId() != null, VehicleException::getVehicleId, query.getVehicleId())
                .eq(StringUtils.hasText(query.getExceptionType()), VehicleException::getExceptionType,
                        upperOrNull(query.getExceptionType()))
                .eq(StringUtils.hasText(query.getSeverityLevel()), VehicleException::getSeverityLevel,
                        upperOrNull(query.getSeverityLevel()))
                .eq(StringUtils.hasText(query.getHandlingStatus()), VehicleException::getHandlingStatus,
                        upperOrNull(query.getHandlingStatus()))
                .orderByDesc(VehicleException::getExceptionAt)
                .orderByDesc(VehicleException::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(VehicleException::getExceptionNo, kw).or()
                    .like(VehicleException::getExceptionDescription, kw));
        }
        IPage<VehicleException> source = txService.selectPage(page, wrapper);
        Page<VehicleExceptionVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleExceptionVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireException(company, id));
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(VehicleExceptionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(VehicleExceptionConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        VehicleException record = new VehicleException();
        record.setCompanyId(companyId);
        applyFields(companyId, record, request);
        record.setHandlingStatus(VehicleExceptionConstants.STATUS_OPEN);
        record.setReportedBy(operator.getOperatorId());
        record.setExceptionNo(numberGenerator.next(VehicleExceptionConstants.NUMBER_EXCEPTION, null));
        Long id = txService.create(record, operator, key, fingerprint);
        historyService.record(companyId, VehicleExceptionConstants.HISTORY_BUSINESS_TYPE, id,
                VehicleHistoryConstants.CHANGE_CREATE, null,
                VehicleHistorySnapshots.snapshot(id, record.getExceptionNo(),
                        VehicleExceptionConstants.STATUS_OPEN),
                null, operator.getOperatorId());
        return String.valueOf(id);
    }

    @Override
    public void update(VehicleExceptionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少异常记录ID");
        }
        String fingerprint = upsertFingerprint(VehicleExceptionConstants.ACTION_UPDATE, companyId, request.getId(),
                request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleException current = requireException(companyId, request.getId());
        if (VehicleExceptionConstants.STATUS_CLOSED.equals(current.getHandlingStatus())) {
            throw new ServiceException("已关闭的异常记录不可修改");
        }
        VehicleException patch = new VehicleException();
        patch.setId(current.getId());
        applyFields(companyId, patch, request);
        txService.updateEditable(companyId, current, patch, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void process(Long companyIdRaw, Long id, VehicleExceptionProcessRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Long requestResponsible = request == null ? null : request.getResponsibleId();
        String rawReason = request == null ? null : request.getReason();
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleExceptionConstants.ACTION_PROCESS,
                str(companyId), str(exceptionId), str(requestResponsible), trim(rawReason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (requestResponsible != null && requestResponsible <= 0L) {
            throw new ServiceException("处理责任人ID不正确");
        }
        VehicleException current = requireException(companyId, exceptionId);
        if (!VehicleExceptionConstants.STATUS_OPEN.equals(current.getHandlingStatus())) {
            throw new ServiceException("仅待处理的异常记录可开始处理，当前状态：" + current.getHandlingStatus());
        }
        String reason = truncateReason(rawReason);
        VehicleException patch = new VehicleException();
        patch.setHandlingStatus(VehicleExceptionConstants.STATUS_PROCESSING);
        patch.setResponsibleId(requestResponsible != null ? requestResponsible : operator.getOperatorId());
        txService.transition(companyId, exceptionId, VehicleExceptionConstants.STATUS_OPEN, patch,
                VehicleExceptionConstants.ACTION_PROCESS, reason, operator, key, fingerprint);
        recordHistory(companyId, current, VehicleExceptionConstants.STATUS_OPEN,
                VehicleExceptionConstants.STATUS_PROCESSING, reason, operator);
    }

    @Override
    public void resolve(Long companyIdRaw, Long id, VehicleExceptionResolveRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String requestResolution = request == null ? null
                : ValueFormats.trimToNull(request.getResolution(), 2000, "处理结果");
        String rawReason = request == null ? null : request.getReason();
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleExceptionConstants.ACTION_RESOLVE,
                str(companyId), str(exceptionId), trim(requestResolution), trim(rawReason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleException current = requireException(companyId, exceptionId);
        if (!VehicleExceptionConstants.STATUS_PROCESSING.equals(current.getHandlingStatus())) {
            throw new ServiceException("仅处理中的异常记录可解决，当前状态：" + current.getHandlingStatus());
        }
        String existingResolution = current.getResolution() == null ? null : current.getResolution().trim();
        String effective = requestResolution != null ? requestResolution
                : (StringUtils.hasText(existingResolution) ? existingResolution : null);
        if (effective == null) {
            throw new ServiceException("处理结果不能为空，请填写处理结果后再解决异常");
        }
        String reason = truncateReason(rawReason);
        VehicleException patch = new VehicleException();
        patch.setHandlingStatus(VehicleExceptionConstants.STATUS_RESOLVED);
        patch.setResolution(effective);
        patch.setResolvedAt(LocalDateTime.now());
        txService.transition(companyId, exceptionId, VehicleExceptionConstants.STATUS_PROCESSING, patch,
                VehicleExceptionConstants.ACTION_RESOLVE, reason, operator, key, fingerprint);
        recordHistory(companyId, current, VehicleExceptionConstants.STATUS_PROCESSING,
                VehicleExceptionConstants.STATUS_RESOLVED, reason, operator);
    }

    @Override
    public void close(Long companyIdRaw, Long id, VehicleExceptionActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = truncateReason(actionReason(request));
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleExceptionConstants.ACTION_CLOSE,
                str(companyId), str(exceptionId), trim(reason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleException current = requireException(companyId, exceptionId);
        if (!VehicleExceptionConstants.STATUS_RESOLVED.equals(current.getHandlingStatus())) {
            throw new ServiceException("仅已解决的异常记录可关闭，当前状态：" + current.getHandlingStatus());
        }
        VehicleException patch = new VehicleException();
        patch.setHandlingStatus(VehicleExceptionConstants.STATUS_CLOSED);
        txService.transition(companyId, exceptionId, VehicleExceptionConstants.STATUS_RESOLVED, patch,
                VehicleExceptionConstants.ACTION_CLOSE, reason, operator, key, fingerprint);
        recordHistory(companyId, current, VehicleExceptionConstants.STATUS_RESOLVED,
                VehicleExceptionConstants.STATUS_CLOSED, reason, operator);
    }

    // ------------------------------------------------------------ 内部方法

    private void applyFields(Long companyId, VehicleException target, VehicleExceptionUpsertRequest request) {
        target.setSiteId(ValueFormats.requireId(request.getSiteId(), "站点ID"));
        Long vehicleId = ValueFormats.requireId(request.getVehicleId(), "车辆ID");
        requireUsableVehicle(companyId, vehicleId);
        target.setVehicleId(vehicleId);
        target.setTripId(optionalId(request.getTripId(), "行程ID"));
        target.setCheckRecordId(optionalId(request.getCheckRecordId(), "关联检查记录ID"));
        target.setExceptionType(normalizeExceptionType(request.getExceptionType()));
        target.setSeverityLevel(normalizeSeverityLevel(request.getSeverityLevel()));
        if (request.getExceptionAt() == null) {
            throw new ServiceException("异常发生时间不能为空");
        }
        target.setExceptionAt(request.getExceptionAt());
        target.setExceptionDescription(ValueFormats.requireText(request.getExceptionDescription(), "异常描述", 2000));
        Integer stopVehicle = request.getStopVehicle();
        if (stopVehicle == null) {
            stopVehicle = 0;
        } else if (stopVehicle != 0 && stopVehicle != 1) {
            throw new ServiceException("是否要求停用车辆只能为 0 或 1");
        }
        target.setStopVehicle(stopVehicle);
        target.setMaintenanceId(optionalId(request.getMaintenanceId(), "关联维修保养单ID"));
    }

    private VehicleException requireException(Long companyId, Long id) {
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        VehicleException record = txService.selectInCompany(companyId, exceptionId);
        if (record == null) {
            throw new ServiceException("异常记录不存在或无权访问");
        }
        return record;
    }

    private void requireUsableVehicle(Long companyId, Long vehicleId) {
        Vehicle vehicle = vehicleMapper.selectById(vehicleId);
        if (vehicle == null || (vehicle.getDelFlag() != null && !"0".equals(vehicle.getDelFlag()))) {
            throw new ServiceException("车辆不存在或已删除");
        }
        if (!companyId.equals(vehicle.getCompanyId())) {
            throw new ServiceException("车辆不存在或无权访问");
        }
        if (VehicleConstants.STATUS_SCRAPPED.equals(vehicle.getVehicleStatus())) {
            throw new ServiceException("车辆已报废，不能登记异常记录");
        }
    }

    private void recordHistory(Long companyId, VehicleException current, String fromStatus, String toStatus,
                               String reason, OperatorContext operator) {
        historyService.record(companyId, VehicleExceptionConstants.HISTORY_BUSINESS_TYPE, current.getId(),
                VehicleHistoryConstants.CHANGE_STATUS_CHANGE,
                VehicleHistorySnapshots.snapshot(current.getId(), current.getExceptionNo(), fromStatus),
                VehicleHistorySnapshots.snapshot(current.getId(), current.getExceptionNo(), toStatus),
                reason, operator.getOperatorId());
    }

    private static String normalizeExceptionType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("异常类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleExceptionConstants.EXCEPTION_TYPES.contains(normalized)) {
            throw new ServiceException("异常类型不正确，仅支持 FAULT/DAMAGE/SAFETY/OPERATION/OTHER");
        }
        return normalized;
    }

    private static String normalizeSeverityLevel(String value) {
        if (!StringUtils.hasText(value)) {
            return VehicleExceptionConstants.SEVERITY_NORMAL;
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleExceptionConstants.SEVERITY_LEVELS.contains(normalized)) {
            throw new ServiceException("异常严重程度不正确，仅支持 LOW/NORMAL/HIGH/CRITICAL");
        }
        return normalized;
    }

    private static Long optionalId(Long value, String fieldName) {
        if (value == null) {
            return null;
        }
        if (value <= 0L) {
            throw new ServiceException(fieldName + "不正确");
        }
        return value;
    }

    private String upsertFingerprint(String action, Long companyId, Long id, VehicleExceptionUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getSiteId()), str(request.getVehicleId()), str(request.getTripId()),
                str(request.getCheckRecordId()), trim(request.getExceptionType()), trim(request.getSeverityLevel()),
                str(request.getExceptionAt()), trim(request.getExceptionDescription()),
                str(request.getStopVehicle()), str(request.getMaintenanceId())));
    }

    private VehicleExceptionVO toVO(VehicleException record) {
        VehicleExceptionVO vo = new VehicleExceptionVO();
        vo.setId(ValueFormats.id(record.getId()));
        vo.setCompanyId(ValueFormats.id(record.getCompanyId()));
        vo.setSiteId(ValueFormats.id(record.getSiteId()));
        vo.setExceptionNo(record.getExceptionNo());
        vo.setVehicleId(ValueFormats.id(record.getVehicleId()));
        vo.setTripId(ValueFormats.id(record.getTripId()));
        vo.setCheckRecordId(ValueFormats.id(record.getCheckRecordId()));
        vo.setExceptionType(record.getExceptionType());
        vo.setSeverityLevel(record.getSeverityLevel());
        vo.setExceptionAt(ValueFormats.dateTime(record.getExceptionAt()));
        vo.setExceptionDescription(record.getExceptionDescription());
        vo.setStopVehicle(record.getStopVehicle());
        vo.setHandlingStatus(record.getHandlingStatus());
        vo.setMaintenanceId(ValueFormats.id(record.getMaintenanceId()));
        vo.setResponsibleId(ValueFormats.id(record.getResponsibleId()));
        vo.setResolvedAt(ValueFormats.dateTime(record.getResolvedAt()));
        vo.setResolution(record.getResolution());
        vo.setReportedBy(ValueFormats.id(record.getReportedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(record.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(record.getUpdatedAt()));
        return vo;
    }

    private static String actionReason(VehicleExceptionActionRequest request) {
        if (request == null) {
            return null;
        }
        if (StringUtils.hasText(request.getReason())) {
            return request.getReason().trim();
        }
        if (StringUtils.hasText(request.getComment())) {
            return request.getComment().trim();
        }
        if (StringUtils.hasText(request.getRemark())) {
            return request.getRemark().trim();
        }
        return null;
    }

    private static String truncateReason(String value) {
        if (value == null || value.length() <= REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, REASON_MAX_LENGTH);
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String upperOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : null;
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
