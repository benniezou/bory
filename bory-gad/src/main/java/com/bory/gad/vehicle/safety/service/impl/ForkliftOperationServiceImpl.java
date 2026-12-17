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
import com.bory.gad.vehicle.archive.constants.VehicleDriverConstants;
import com.bory.gad.vehicle.archive.domain.DriverQualification;
import com.bory.gad.vehicle.archive.domain.VehicleDriver;
import com.bory.gad.vehicle.archive.mapper.DriverQualificationMapper;
import com.bory.gad.vehicle.archive.mapper.VehicleDriverMapper;
import com.bory.gad.vehicle.constants.VehicleConstants;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.history.constants.VehicleHistoryConstants;
import com.bory.gad.vehicle.history.constants.VehicleHistorySnapshots;
import com.bory.gad.vehicle.history.service.IVehicleHistoryService;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.safety.constants.ForkliftOperationConstants;
import com.bory.gad.vehicle.safety.domain.ForkliftOperationRecord;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationAbnormalRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationActionRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationCompleteRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationCreateRequest;
import com.bory.gad.vehicle.safety.dto.ForkliftOperationQuery;
import com.bory.gad.vehicle.safety.service.IForkliftOperationService;
import com.bory.gad.vehicle.safety.vo.ForkliftOperationVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 叉车操作运行记录编排（gad_forklift_operation_record）。
 *
 * <p>每次登记运行前必须校验操作人员档案：类型为 FORKLIFT_OPERATOR/BOTH、状态 ACTIVE、资格状态 QUALIFIED、
 * 操作日期在档案有效期内，且存在 VALID 且未过期的 FORKLIFT_CERT 资格证。
 * 状态流转：IN_PROGRESS → COMPLETED / ABNORMAL / CANCELLED（均为终态）。
 */
@Service
public class ForkliftOperationServiceImpl implements IForkliftOperationService {

    private static final String BIZ = ForkliftOperationTxService.BIZ;

    private static final int REASON_MAX_LENGTH = 500;

    private final ForkliftOperationTxService txService;

    private final VehicleMapper vehicleMapper;

    private final VehicleDriverMapper vehicleDriverMapper;

    private final DriverQualificationMapper driverQualificationMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    private final IVehicleHistoryService historyService;

    public ForkliftOperationServiceImpl(ForkliftOperationTxService txService,
                                        VehicleMapper vehicleMapper,
                                        VehicleDriverMapper vehicleDriverMapper,
                                        DriverQualificationMapper driverQualificationMapper,
                                        IdempotencyGuard idempotencyGuard,
                                        CompanyScopeResolver companyScopeResolver,
                                        BusinessNumberGenerator numberGenerator,
                                        IVehicleHistoryService historyService) {
        this.txService = txService;
        this.vehicleMapper = vehicleMapper;
        this.vehicleDriverMapper = vehicleDriverMapper;
        this.driverQualificationMapper = driverQualificationMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
        this.historyService = historyService;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ForkliftOperationVO> page(ForkliftOperationQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ForkliftOperationRecord> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ForkliftOperationRecord>lambdaQuery()
                .eq(ForkliftOperationRecord::getCompanyId, companyId)
                .eq(query.getSiteId() != null, ForkliftOperationRecord::getSiteId, query.getSiteId())
                .eq(query.getVehicleId() != null, ForkliftOperationRecord::getVehicleId, query.getVehicleId())
                .eq(query.getOperatorDriverId() != null, ForkliftOperationRecord::getOperatorDriverId,
                        query.getOperatorDriverId())
                .eq(StringUtils.hasText(query.getOperationStatus()), ForkliftOperationRecord::getOperationStatus,
                        upperOrNull(query.getOperationStatus()))
                .eq(query.getAbnormalFlag() != null, ForkliftOperationRecord::getAbnormalFlag,
                        query.getAbnormalFlag())
                .ge(query.getDateFrom() != null, ForkliftOperationRecord::getOperationDate, query.getDateFrom())
                .le(query.getDateTo() != null, ForkliftOperationRecord::getOperationDate, query.getDateTo())
                .orderByDesc(ForkliftOperationRecord::getOperationDate)
                .orderByDesc(ForkliftOperationRecord::getStartAt)
                .orderByDesc(ForkliftOperationRecord::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(ForkliftOperationRecord::getOperationNo, kw).or()
                    .like(ForkliftOperationRecord::getWorkDescription, kw));
        }
        IPage<ForkliftOperationRecord> source = txService.selectPage(page, wrapper);
        Page<ForkliftOperationVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ForkliftOperationVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireRecord(company, id));
    }

    // ------------------------------------------------------------ 登记

    @Override
    public String create(ForkliftOperationCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ForkliftOperationConstants.ACTION_CREATE,
                str(companyId), str(request.getSiteId()), str(request.getVehicleId()),
                str(request.getOperatorDriverId()), str(request.getTaskId()), str(request.getOperationDate()),
                str(request.getStartAt()), str(request.getStartOperatingHours()), str(request.getWorkLocationId()),
                trim(request.getWorkDescription())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        Long siteId = ValueFormats.requireId(request.getSiteId(), "站点ID");
        Long vehicleId = ValueFormats.requireId(request.getVehicleId(), "车辆ID");
        requireUsableVehicle(companyId, vehicleId);
        Long operatorDriverId = ValueFormats.requireId(request.getOperatorDriverId(), "操作人员档案ID");
        LocalDate operationDate = request.getOperationDate();
        if (operationDate == null) {
            throw new ServiceException("运行日期不能为空");
        }
        if (request.getStartAt() == null) {
            throw new ServiceException("开始时间不能为空");
        }
        BigDecimal startHours = request.getStartOperatingHours();
        if (startHours == null) {
            throw new ServiceException("开始累计运行小时不能为空");
        }
        if (startHours.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("开始累计运行小时不能为负数");
        }
        requireQualifiedForkliftOperator(companyId, operatorDriverId, operationDate);
        ForkliftOperationRecord record = new ForkliftOperationRecord();
        record.setCompanyId(companyId);
        record.setSiteId(siteId);
        record.setVehicleId(vehicleId);
        record.setOperatorDriverId(operatorDriverId);
        record.setTaskId(optionalId(request.getTaskId(), "关联任务ID"));
        record.setOperationDate(operationDate);
        record.setStartAt(request.getStartAt());
        record.setStartOperatingHours(startHours);
        record.setWorkLocationId(optionalId(request.getWorkLocationId(), "作业地点ID"));
        record.setWorkDescription(ValueFormats.trimToNull(request.getWorkDescription(), 1000, "作业内容"));
        record.setOperationStatus(ForkliftOperationConstants.STATUS_IN_PROGRESS);
        record.setAbnormalFlag(0);
        record.setRecordedBy(operator.getOperatorId());
        record.setOperationNo(numberGenerator.next(ForkliftOperationConstants.NUMBER_FORKLIFT, null));
        Long id = txService.create(record, operator, key, fingerprint);
        historyService.record(companyId, ForkliftOperationConstants.HISTORY_BUSINESS_TYPE, id,
                VehicleHistoryConstants.CHANGE_CREATE, null,
                VehicleHistorySnapshots.snapshot(id, record.getOperationNo(),
                        ForkliftOperationConstants.STATUS_IN_PROGRESS),
                null, operator.getOperatorId());
        return String.valueOf(id);
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void complete(Long companyIdRaw, Long id, ForkliftOperationCompleteRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long recordId = ValueFormats.requireId(id, "叉车运行记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ForkliftOperationConstants.ACTION_COMPLETE,
                str(companyId), str(recordId), str(request.getEndAt()), str(request.getEndOperatingHours()),
                str(request.getWorkLocationId()), trim(request.getWorkDescription()),
                str(request.getAbnormalFlag()), trim(request.getAbnormalDescription())));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ForkliftOperationRecord current = requireRecord(companyId, recordId);
        if (!ForkliftOperationConstants.STATUS_IN_PROGRESS.equals(current.getOperationStatus())) {
            throw new ServiceException("仅进行中的叉车运行记录可完成，当前状态：" + current.getOperationStatus());
        }
        LocalDateTime endAt = request.getEndAt() != null ? request.getEndAt() : LocalDateTime.now();
        if (endAt.isBefore(current.getStartAt())) {
            throw new ServiceException("结束时间不能早于开始时间");
        }
        BigDecimal endHours = request.getEndOperatingHours();
        if (endHours == null) {
            throw new ServiceException("结束累计运行小时不能为空");
        }
        if (endHours.compareTo(current.getStartOperatingHours()) < 0) {
            throw new ServiceException("结束累计运行小时不能小于开始累计运行小时");
        }
        BigDecimal hoursUsed = endHours.subtract(current.getStartOperatingHours());
        Integer abnormalFlag = request.getAbnormalFlag();
        if (abnormalFlag == null) {
            abnormalFlag = 0;
        } else if (abnormalFlag != 0 && abnormalFlag != 1) {
            throw new ServiceException("是否异常只能为 0 或 1");
        }
        ForkliftOperationRecord patch = new ForkliftOperationRecord();
        patch.setOperationStatus(ForkliftOperationConstants.STATUS_COMPLETED);
        patch.setEndAt(endAt);
        patch.setEndOperatingHours(endHours);
        patch.setOperatingHoursUsed(hoursUsed);
        patch.setWorkLocationId(optionalId(request.getWorkLocationId(), "作业地点ID"));
        patch.setWorkDescription(ValueFormats.trimToNull(request.getWorkDescription(), 1000, "作业内容"));
        patch.setAbnormalFlag(abnormalFlag);
        patch.setAbnormalDescription(ValueFormats.trimToNull(request.getAbnormalDescription(), 1000, "异常说明"));
        txService.transition(companyId, recordId, ForkliftOperationConstants.STATUS_IN_PROGRESS, patch,
                ForkliftOperationConstants.ACTION_COMPLETE, null, operator, key, fingerprint);
        recordHistory(companyId, current, ForkliftOperationConstants.STATUS_IN_PROGRESS,
                ForkliftOperationConstants.STATUS_COMPLETED, null, operator);
    }

    @Override
    public void abnormal(Long companyIdRaw, Long id, ForkliftOperationAbnormalRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long recordId = ValueFormats.requireId(id, "叉车运行记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String description = ValueFormats.requireText(request.getAbnormalDescription(), "异常说明", 1000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ForkliftOperationConstants.ACTION_ABNORMAL,
                str(companyId), str(recordId), trim(description)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ForkliftOperationRecord current = requireRecord(companyId, recordId);
        if (!ForkliftOperationConstants.STATUS_IN_PROGRESS.equals(current.getOperationStatus())) {
            throw new ServiceException("仅进行中的叉车运行记录可登记异常，当前状态：" + current.getOperationStatus());
        }
        ForkliftOperationRecord patch = new ForkliftOperationRecord();
        patch.setOperationStatus(ForkliftOperationConstants.STATUS_ABNORMAL);
        patch.setAbnormalFlag(1);
        patch.setAbnormalDescription(description);
        txService.transition(companyId, recordId, ForkliftOperationConstants.STATUS_IN_PROGRESS, patch,
                ForkliftOperationConstants.ACTION_ABNORMAL, description, operator, key, fingerprint);
        recordHistory(companyId, current, ForkliftOperationConstants.STATUS_IN_PROGRESS,
                ForkliftOperationConstants.STATUS_ABNORMAL, description, operator);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, ForkliftOperationActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long recordId = ValueFormats.requireId(id, "叉车运行记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = truncateReason(actionReason(request));
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ForkliftOperationConstants.ACTION_CANCEL,
                str(companyId), str(recordId), trim(reason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ForkliftOperationRecord current = requireRecord(companyId, recordId);
        if (!ForkliftOperationConstants.STATUS_IN_PROGRESS.equals(current.getOperationStatus())) {
            throw new ServiceException("仅进行中的叉车运行记录可取消，当前状态：" + current.getOperationStatus());
        }
        ForkliftOperationRecord patch = new ForkliftOperationRecord();
        patch.setOperationStatus(ForkliftOperationConstants.STATUS_CANCELLED);
        txService.transition(companyId, recordId, ForkliftOperationConstants.STATUS_IN_PROGRESS, patch,
                ForkliftOperationConstants.ACTION_CANCEL, reason, operator, key, fingerprint);
        recordHistory(companyId, current, ForkliftOperationConstants.STATUS_IN_PROGRESS,
                ForkliftOperationConstants.STATUS_CANCELLED, reason, operator);
    }

    // ------------------------------------------------------------ 内部方法

    private void requireQualifiedForkliftOperator(Long companyId, Long operatorDriverId, LocalDate operationDate) {
        VehicleDriver driver = vehicleDriverMapper.selectById(operatorDriverId);
        if (driver == null || !companyId.equals(driver.getCompanyId())) {
            throw new ServiceException("操作人员档案不存在或无权访问");
        }
        String driverType = driver.getDriverType();
        if (!VehicleDriverConstants.TYPE_FORKLIFT_OPERATOR.equals(driverType)
                && !VehicleDriverConstants.TYPE_BOTH.equals(driverType)) {
            throw new ServiceException("操作人员不具备叉车操作资格类型");
        }
        if (!VehicleDriverConstants.STATUS_ACTIVE.equals(driver.getDriverStatus())) {
            throw new ServiceException("操作人员档案非启用状态");
        }
        if (!VehicleDriverConstants.QUALIFICATION_QUALIFIED.equals(driver.getQualificationStatus())) {
            throw new ServiceException("操作人员资格状态未达标");
        }
        if (driver.getEffectiveFrom() != null && operationDate.isBefore(driver.getEffectiveFrom())) {
            throw new ServiceException("操作日期不在操作人员档案有效期内");
        }
        if (driver.getEffectiveTo() != null && operationDate.isAfter(driver.getEffectiveTo())) {
            throw new ServiceException("操作日期不在操作人员档案有效期内");
        }
        Long validCertCount = driverQualificationMapper.selectCount(Wrappers.<DriverQualification>lambdaQuery()
                .eq(DriverQualification::getCompanyId, companyId)
                .eq(DriverQualification::getDriverId, operatorDriverId)
                .eq(DriverQualification::getQualificationType,
                        ForkliftOperationConstants.QUALIFICATION_FORKLIFT_CERT)
                .eq(DriverQualification::getQualificationStatus,
                        ForkliftOperationConstants.QUALIFICATION_STATUS_VALID)
                .and(w -> w.isNull(DriverQualification::getExpiryDate)
                        .or().ge(DriverQualification::getExpiryDate, operationDate)));
        if (validCertCount == null || validCertCount <= 0L) {
            throw new ServiceException("操作人员无有效叉车证");
        }
    }

    private ForkliftOperationRecord requireRecord(Long companyId, Long id) {
        Long recordId = ValueFormats.requireId(id, "叉车运行记录ID");
        ForkliftOperationRecord record = txService.selectInCompany(companyId, recordId);
        if (record == null) {
            throw new ServiceException("叉车运行记录不存在或无权访问");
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
            throw new ServiceException("车辆已报废，不能登记叉车运行记录");
        }
    }

    private void recordHistory(Long companyId, ForkliftOperationRecord current, String fromStatus, String toStatus,
                               String reason, OperatorContext operator) {
        historyService.record(companyId, ForkliftOperationConstants.HISTORY_BUSINESS_TYPE, current.getId(),
                VehicleHistoryConstants.CHANGE_STATUS_CHANGE,
                VehicleHistorySnapshots.snapshot(current.getId(), current.getOperationNo(), fromStatus),
                VehicleHistorySnapshots.snapshot(current.getId(), current.getOperationNo(), toStatus),
                reason, operator.getOperatorId());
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

    private ForkliftOperationVO toVO(ForkliftOperationRecord record) {
        ForkliftOperationVO vo = new ForkliftOperationVO();
        vo.setId(ValueFormats.id(record.getId()));
        vo.setCompanyId(ValueFormats.id(record.getCompanyId()));
        vo.setSiteId(ValueFormats.id(record.getSiteId()));
        vo.setOperationNo(record.getOperationNo());
        vo.setVehicleId(ValueFormats.id(record.getVehicleId()));
        vo.setOperatorDriverId(ValueFormats.id(record.getOperatorDriverId()));
        vo.setTaskId(ValueFormats.id(record.getTaskId()));
        vo.setOperationDate(record.getOperationDate() == null ? null : record.getOperationDate().toString());
        vo.setStartAt(ValueFormats.dateTime(record.getStartAt()));
        vo.setEndAt(ValueFormats.dateTime(record.getEndAt()));
        vo.setStartOperatingHours(ValueFormats.decimal(record.getStartOperatingHours()));
        vo.setEndOperatingHours(ValueFormats.decimal(record.getEndOperatingHours()));
        vo.setOperatingHoursUsed(ValueFormats.decimal(record.getOperatingHoursUsed()));
        vo.setWorkLocationId(ValueFormats.id(record.getWorkLocationId()));
        vo.setWorkDescription(record.getWorkDescription());
        vo.setOperationStatus(record.getOperationStatus());
        vo.setAbnormalFlag(record.getAbnormalFlag());
        vo.setAbnormalDescription(record.getAbnormalDescription());
        vo.setRecordedBy(ValueFormats.id(record.getRecordedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(record.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(record.getUpdatedAt()));
        return vo;
    }

    private static String actionReason(ForkliftOperationActionRequest request) {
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
