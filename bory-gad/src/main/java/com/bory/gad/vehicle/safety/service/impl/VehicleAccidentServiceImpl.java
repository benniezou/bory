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
import com.bory.gad.vehicle.archive.domain.VehicleDriver;
import com.bory.gad.vehicle.archive.mapper.VehicleDriverMapper;
import com.bory.gad.vehicle.constants.VehicleConstants;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.history.constants.VehicleHistoryConstants;
import com.bory.gad.vehicle.history.constants.VehicleHistorySnapshots;
import com.bory.gad.vehicle.history.service.IVehicleHistoryService;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.safety.constants.VehicleAccidentConstants;
import com.bory.gad.vehicle.safety.domain.VehicleAccident;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentActionRequest;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentQuery;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentResolveRequest;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentUpsertRequest;
import com.bory.gad.vehicle.safety.service.IVehicleAccidentService;
import com.bory.gad.vehicle.safety.vo.VehicleAccidentVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 车辆事故记录编排（gad_vehicle_accident）。
 *
 * <p>状态流转：REPORTED → INVESTIGATING → PROCESSING → RESOLVED → CLOSED；
 * 解决前必须有调查结论，CLOSED 终态不可修改。
 */
@Service
public class VehicleAccidentServiceImpl implements IVehicleAccidentService {

    private static final String BIZ = VehicleAccidentTxService.BIZ;

    private static final int REASON_MAX_LENGTH = 500;

    private final VehicleAccidentTxService txService;

    private final VehicleMapper vehicleMapper;

    private final VehicleDriverMapper vehicleDriverMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    private final IVehicleHistoryService historyService;

    public VehicleAccidentServiceImpl(VehicleAccidentTxService txService,
                                      VehicleMapper vehicleMapper,
                                      VehicleDriverMapper vehicleDriverMapper,
                                      IdempotencyGuard idempotencyGuard,
                                      CompanyScopeResolver companyScopeResolver,
                                      BusinessNumberGenerator numberGenerator,
                                      IVehicleHistoryService historyService) {
        this.txService = txService;
        this.vehicleMapper = vehicleMapper;
        this.vehicleDriverMapper = vehicleDriverMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
        this.historyService = historyService;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleAccidentVO> page(VehicleAccidentQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleAccident> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleAccident>lambdaQuery()
                .eq(VehicleAccident::getCompanyId, companyId)
                .eq(query.getSiteId() != null, VehicleAccident::getSiteId, query.getSiteId())
                .eq(query.getVehicleId() != null, VehicleAccident::getVehicleId, query.getVehicleId())
                .eq(query.getDriverId() != null, VehicleAccident::getDriverId, query.getDriverId())
                .eq(StringUtils.hasText(query.getHandlingStatus()), VehicleAccident::getHandlingStatus,
                        upperOrNull(query.getHandlingStatus()))
                .eq(StringUtils.hasText(query.getAccidentType()), VehicleAccident::getAccidentType,
                        upperOrNull(query.getAccidentType()))
                .eq(StringUtils.hasText(query.getSeverityLevel()), VehicleAccident::getSeverityLevel,
                        upperOrNull(query.getSeverityLevel()))
                .orderByDesc(VehicleAccident::getAccidentAt)
                .orderByDesc(VehicleAccident::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(VehicleAccident::getAccidentNo, kw).or()
                    .like(VehicleAccident::getAccidentDescription, kw).or()
                    .like(VehicleAccident::getAccidentLocation, kw));
        }
        IPage<VehicleAccident> source = txService.selectPage(page, wrapper);
        Page<VehicleAccidentVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleAccidentVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireAccident(company, id));
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(VehicleAccidentUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(VehicleAccidentConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        LocalDateTime now = LocalDateTime.now();
        VehicleAccident record = new VehicleAccident();
        record.setCompanyId(companyId);
        applyFields(companyId, record, request);
        record.setHandlingStatus(VehicleAccidentConstants.STATUS_REPORTED);
        record.setReportedBy(operator.getOperatorId());
        record.setReportedAt(now);
        record.setAccidentNo(numberGenerator.next(VehicleAccidentConstants.NUMBER_ACCIDENT, null));
        Long id = txService.create(record, operator, key, fingerprint);
        historyService.record(companyId, VehicleAccidentConstants.HISTORY_BUSINESS_TYPE, id,
                VehicleHistoryConstants.CHANGE_CREATE, null,
                VehicleHistorySnapshots.snapshot(id, record.getAccidentNo(),
                        VehicleAccidentConstants.STATUS_REPORTED),
                null, operator.getOperatorId());
        return String.valueOf(id);
    }

    @Override
    public void update(VehicleAccidentUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少事故记录ID");
        }
        String fingerprint = upsertFingerprint(VehicleAccidentConstants.ACTION_UPDATE, companyId, request.getId(),
                request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleAccident current = requireAccident(companyId, request.getId());
        if (VehicleAccidentConstants.STATUS_CLOSED.equals(current.getHandlingStatus())) {
            throw new ServiceException("已结案的事故记录不可修改");
        }
        VehicleAccident patch = new VehicleAccident();
        patch.setId(current.getId());
        applyFields(companyId, patch, request);
        txService.updateEditable(companyId, current, patch, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void investigate(Long companyIdRaw, Long id, VehicleAccidentActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long accidentId = ValueFormats.requireId(id, "事故记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = truncateReason(actionReason(request));
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleAccidentConstants.ACTION_INVESTIGATE,
                str(companyId), str(accidentId), trim(reason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleAccident current = requireAccident(companyId, accidentId);
        if (!VehicleAccidentConstants.STATUS_REPORTED.equals(current.getHandlingStatus())) {
            throw new ServiceException("仅已报告的事故记录可调查，当前状态：" + current.getHandlingStatus());
        }
        VehicleAccident patch = new VehicleAccident();
        patch.setHandlingStatus(VehicleAccidentConstants.STATUS_INVESTIGATING);
        txService.transition(companyId, accidentId, VehicleAccidentConstants.STATUS_REPORTED, patch,
                VehicleAccidentConstants.ACTION_INVESTIGATE, reason, operator, key, fingerprint);
        recordHistory(companyId, current, VehicleAccidentConstants.STATUS_REPORTED,
                VehicleAccidentConstants.STATUS_INVESTIGATING, reason, operator);
    }

    @Override
    public void process(Long companyIdRaw, Long id, VehicleAccidentActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long accidentId = ValueFormats.requireId(id, "事故记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = truncateReason(actionReason(request));
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleAccidentConstants.ACTION_PROCESS,
                str(companyId), str(accidentId), trim(reason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleAccident current = requireAccident(companyId, accidentId);
        if (!VehicleAccidentConstants.STATUS_INVESTIGATING.equals(current.getHandlingStatus())) {
            throw new ServiceException("仅调查中的事故记录可处理，当前状态：" + current.getHandlingStatus());
        }
        VehicleAccident patch = new VehicleAccident();
        patch.setHandlingStatus(VehicleAccidentConstants.STATUS_PROCESSING);
        if (current.getHandledBy() == null) {
            patch.setHandledBy(operator.getOperatorId());
        }
        txService.transition(companyId, accidentId, VehicleAccidentConstants.STATUS_INVESTIGATING, patch,
                VehicleAccidentConstants.ACTION_PROCESS, reason, operator, key, fingerprint);
        recordHistory(companyId, current, VehicleAccidentConstants.STATUS_INVESTIGATING,
                VehicleAccidentConstants.STATUS_PROCESSING, reason, operator);
    }

    @Override
    public void resolve(Long companyIdRaw, Long id, VehicleAccidentResolveRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long accidentId = ValueFormats.requireId(id, "事故记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String requestResult = request == null ? null
                : ValueFormats.trimToNull(request.getInvestigationResult(), 3000, "调查结论");
        String requestAction = request == null ? null
                : ValueFormats.trimToNull(request.getCorrectiveAction(), 2000, "整改措施");
        String rawReason = request == null ? null : request.getReason();
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleAccidentConstants.ACTION_RESOLVE,
                str(companyId), str(accidentId), trim(requestResult), trim(requestAction), trim(rawReason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleAccident current = requireAccident(companyId, accidentId);
        if (!VehicleAccidentConstants.STATUS_PROCESSING.equals(current.getHandlingStatus())) {
            throw new ServiceException("仅处理中的事故记录可解决，当前状态：" + current.getHandlingStatus());
        }
        String existingResult = current.getInvestigationResult() == null ? null
                : current.getInvestigationResult().trim();
        String effectiveResult = requestResult != null ? requestResult
                : (StringUtils.hasText(existingResult) ? existingResult : null);
        if (effectiveResult == null) {
            throw new ServiceException("调查结论不能为空，请先填写调查结论再解决事故");
        }
        String reason = truncateReason(rawReason);
        VehicleAccident patch = new VehicleAccident();
        patch.setHandlingStatus(VehicleAccidentConstants.STATUS_RESOLVED);
        patch.setInvestigationResult(effectiveResult);
        patch.setCorrectiveAction(requestAction);
        if (current.getHandledBy() == null) {
            patch.setHandledBy(operator.getOperatorId());
        }
        txService.transition(companyId, accidentId, VehicleAccidentConstants.STATUS_PROCESSING, patch,
                VehicleAccidentConstants.ACTION_RESOLVE, reason, operator, key, fingerprint);
        recordHistory(companyId, current, VehicleAccidentConstants.STATUS_PROCESSING,
                VehicleAccidentConstants.STATUS_RESOLVED, reason, operator);
    }

    @Override
    public void close(Long companyIdRaw, Long id, VehicleAccidentActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long accidentId = ValueFormats.requireId(id, "事故记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = truncateReason(actionReason(request));
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleAccidentConstants.ACTION_CLOSE,
                str(companyId), str(accidentId), trim(reason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleAccident current = requireAccident(companyId, accidentId);
        if (!VehicleAccidentConstants.STATUS_RESOLVED.equals(current.getHandlingStatus())) {
            throw new ServiceException("仅已解决的事故记录可结案，当前状态：" + current.getHandlingStatus());
        }
        VehicleAccident patch = new VehicleAccident();
        patch.setHandlingStatus(VehicleAccidentConstants.STATUS_CLOSED);
        patch.setClosedAt(LocalDateTime.now());
        txService.transition(companyId, accidentId, VehicleAccidentConstants.STATUS_RESOLVED, patch,
                VehicleAccidentConstants.ACTION_CLOSE, reason, operator, key, fingerprint);
        recordHistory(companyId, current, VehicleAccidentConstants.STATUS_RESOLVED,
                VehicleAccidentConstants.STATUS_CLOSED, reason, operator);
    }

    // ------------------------------------------------------------ 内部方法

    private void applyFields(Long companyId, VehicleAccident target, VehicleAccidentUpsertRequest request) {
        target.setSiteId(ValueFormats.requireId(request.getSiteId(), "站点ID"));
        Long vehicleId = ValueFormats.requireId(request.getVehicleId(), "车辆ID");
        requireUsableVehicle(companyId, vehicleId);
        target.setVehicleId(vehicleId);
        Long driverId = request.getDriverId();
        if (driverId != null) {
            if (driverId <= 0L) {
                throw new ServiceException("驾驶员档案ID不正确");
            }
            VehicleDriver driver = vehicleDriverMapper.selectById(driverId);
            if (driver == null || !companyId.equals(driver.getCompanyId())) {
                throw new ServiceException("驾驶员档案不存在或无权访问");
            }
        }
        target.setDriverId(driverId);
        target.setTripId(optionalId(request.getTripId(), "行程ID"));
        if (request.getAccidentAt() == null) {
            throw new ServiceException("事故发生时间不能为空");
        }
        target.setAccidentAt(request.getAccidentAt());
        target.setAccidentLocation(ValueFormats.trimToNull(request.getAccidentLocation(), 500, "事故地点"));
        target.setAccidentType(normalizeAccidentType(request.getAccidentType()));
        target.setSeverityLevel(normalizeSeverityLevel(request.getSeverityLevel()));
        target.setAccidentDescription(ValueFormats.requireText(request.getAccidentDescription(), "事故经过及说明", 3000));
        target.setInjuryDescription(ValueFormats.trimToNull(request.getInjuryDescription(), 2000, "人员伤害情况"));
        if (request.getPropertyLossAmount() != null
                && request.getPropertyLossAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("财产损失金额不能为负数");
        }
        target.setPropertyLossAmount(request.getPropertyLossAmount());
        target.setCurrencyCode(ValueFormats.trimToNull(request.getCurrencyCode(), 8, "币种"));
        target.setResponsibilityType(normalizeResponsibilityType(request.getResponsibilityType()));
        target.setFileRelationId(optionalId(request.getFileRelationId(), "事故资料附件ID"));
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    private VehicleAccident requireAccident(Long companyId, Long id) {
        Long accidentId = ValueFormats.requireId(id, "事故记录ID");
        VehicleAccident record = txService.selectInCompany(companyId, accidentId);
        if (record == null) {
            throw new ServiceException("事故记录不存在或无权访问");
        }
        return record;
    }

    private Vehicle requireUsableVehicle(Long companyId, Long vehicleId) {
        Vehicle vehicle = vehicleMapper.selectById(vehicleId);
        if (vehicle == null || (vehicle.getDelFlag() != null && !"0".equals(vehicle.getDelFlag()))) {
            throw new ServiceException("车辆不存在或已删除");
        }
        if (!companyId.equals(vehicle.getCompanyId())) {
            throw new ServiceException("车辆不存在或无权访问");
        }
        if (VehicleConstants.STATUS_SCRAPPED.equals(vehicle.getVehicleStatus())) {
            throw new ServiceException("车辆已报废，不能登记事故记录");
        }
        return vehicle;
    }

    private void recordHistory(Long companyId, VehicleAccident current, String fromStatus, String toStatus,
                               String reason, OperatorContext operator) {
        historyService.record(companyId, VehicleAccidentConstants.HISTORY_BUSINESS_TYPE, current.getId(),
                VehicleHistoryConstants.CHANGE_STATUS_CHANGE,
                VehicleHistorySnapshots.snapshot(current.getId(), current.getAccidentNo(), fromStatus),
                VehicleHistorySnapshots.snapshot(current.getId(), current.getAccidentNo(), toStatus),
                reason, operator.getOperatorId());
    }

    private static String normalizeAccidentType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("事故类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleAccidentConstants.ACCIDENT_TYPES.contains(normalized)) {
            throw new ServiceException("事故类型不正确，仅支持 COLLISION/PROPERTY_DAMAGE/INJURY/OTHER");
        }
        return normalized;
    }

    private static String normalizeSeverityLevel(String value) {
        if (!StringUtils.hasText(value)) {
            return VehicleAccidentConstants.SEVERITY_MINOR;
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleAccidentConstants.SEVERITY_LEVELS.contains(normalized)) {
            throw new ServiceException("事故严重程度不正确，仅支持 MINOR/MODERATE/MAJOR/CRITICAL");
        }
        return normalized;
    }

    private static String normalizeResponsibilityType(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleAccidentConstants.RESPONSIBILITY_TYPES.contains(normalized)) {
            throw new ServiceException("责任类型不正确，仅支持 DRIVER/COMPANY/SHARED/THIRD_PARTY/UNKNOWN");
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

    private String upsertFingerprint(String action, Long companyId, Long id, VehicleAccidentUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getSiteId()), str(request.getVehicleId()), str(request.getDriverId()),
                str(request.getTripId()), str(request.getAccidentAt()), trim(request.getAccidentLocation()),
                trim(request.getAccidentType()), trim(request.getSeverityLevel()),
                trim(request.getAccidentDescription()), trim(request.getInjuryDescription()),
                str(request.getPropertyLossAmount()), trim(request.getCurrencyCode()),
                trim(request.getResponsibilityType()), str(request.getFileRelationId()),
                trim(request.getRemark())));
    }

    private VehicleAccidentVO toVO(VehicleAccident record) {
        VehicleAccidentVO vo = new VehicleAccidentVO();
        vo.setId(ValueFormats.id(record.getId()));
        vo.setCompanyId(ValueFormats.id(record.getCompanyId()));
        vo.setSiteId(ValueFormats.id(record.getSiteId()));
        vo.setAccidentNo(record.getAccidentNo());
        vo.setVehicleId(ValueFormats.id(record.getVehicleId()));
        vo.setDriverId(ValueFormats.id(record.getDriverId()));
        vo.setTripId(ValueFormats.id(record.getTripId()));
        vo.setAccidentAt(ValueFormats.dateTime(record.getAccidentAt()));
        vo.setAccidentLocation(record.getAccidentLocation());
        vo.setAccidentType(record.getAccidentType());
        vo.setSeverityLevel(record.getSeverityLevel());
        vo.setAccidentDescription(record.getAccidentDescription());
        vo.setInjuryDescription(record.getInjuryDescription());
        vo.setPropertyLossAmount(ValueFormats.decimal(record.getPropertyLossAmount()));
        vo.setCurrencyCode(record.getCurrencyCode());
        vo.setResponsibilityType(record.getResponsibilityType());
        vo.setHandlingStatus(record.getHandlingStatus());
        vo.setInvestigationResult(record.getInvestigationResult());
        vo.setCorrectiveAction(record.getCorrectiveAction());
        vo.setHandledBy(ValueFormats.id(record.getHandledBy()));
        vo.setClosedAt(ValueFormats.dateTime(record.getClosedAt()));
        vo.setFileRelationId(ValueFormats.id(record.getFileRelationId()));
        vo.setRemark(record.getRemark());
        vo.setReportedBy(ValueFormats.id(record.getReportedBy()));
        vo.setReportedAt(ValueFormats.dateTime(record.getReportedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(record.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(record.getUpdatedAt()));
        return vo;
    }

    private static String actionReason(VehicleAccidentActionRequest request) {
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
