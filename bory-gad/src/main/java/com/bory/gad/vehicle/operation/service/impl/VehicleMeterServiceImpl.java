package com.bory.gad.vehicle.operation.service.impl;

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
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.operation.constants.VehicleMeterConstants;
import com.bory.gad.vehicle.operation.domain.VehicleMeterRecord;
import com.bory.gad.vehicle.operation.domain.VehicleTrip;
import com.bory.gad.vehicle.operation.dto.VehicleMeterCreateRequest;
import com.bory.gad.vehicle.operation.dto.VehicleMeterQuery;
import com.bory.gad.vehicle.operation.mapper.VehicleTripMapper;
import com.bory.gad.vehicle.operation.service.IVehicleMeterService;
import com.bory.gad.vehicle.operation.vo.VehicleMeterRecordVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 车辆计量记录编排（gad_vehicle_meter_record）。
 *
 * <p>手工登记 PERIODIC/MAINTENANCE/IMPORT/CORRECTION 计量记录（DEPARTURE/RETURN 由行程出车/收车联动生成）；
 * 非 CORRECTION 记录执行里程与运行小时单调校验并回写车辆缓存；CORRECTION 必须填写修正原因，
 * 复核（confirm）时复核人不得与登记人相同，复核通过后才回写车辆缓存（业务规则 09.5 #6）。
 */
@Service
public class VehicleMeterServiceImpl implements IVehicleMeterService {

    private static final String BIZ = VehicleMeterTxService.BIZ;

    private final VehicleMeterTxService txService;

    private final VehicleTripMapper tripMapper;

    private final VehicleMapper vehicleMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public VehicleMeterServiceImpl(VehicleMeterTxService txService,
                                   VehicleTripMapper tripMapper,
                                   VehicleMapper vehicleMapper,
                                   IdempotencyGuard idempotencyGuard,
                                   CompanyScopeResolver companyScopeResolver,
                                   BusinessNumberGenerator numberGenerator) {
        this.txService = txService;
        this.tripMapper = tripMapper;
        this.vehicleMapper = vehicleMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleMeterRecordVO> page(VehicleMeterQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleMeterRecord> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleMeterRecord>lambdaQuery()
                .eq(VehicleMeterRecord::getCompanyId, companyId)
                .eq(query.getSiteId() != null, VehicleMeterRecord::getSiteId, query.getSiteId())
                .eq(query.getVehicleId() != null, VehicleMeterRecord::getVehicleId, query.getVehicleId())
                .eq(StringUtils.hasText(query.getRecordType()), VehicleMeterRecord::getRecordType,
                        upperOrNull(query.getRecordType()))
                .eq(StringUtils.hasText(query.getSourceType()), VehicleMeterRecord::getSourceType,
                        upperOrNull(query.getSourceType()))
                .orderByDesc(VehicleMeterRecord::getRecordedAt)
                .orderByDesc(VehicleMeterRecord::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(VehicleMeterRecord::getRecordNo, kw).or()
                    .like(VehicleMeterRecord::getSourceReference, kw));
        }
        IPage<VehicleMeterRecord> source = txService.selectPage(page, wrapper);
        Page<VehicleMeterRecordVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleMeterRecordVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireMeter(company, id));
    }

    // ------------------------------------------------------------ 登记

    @Override
    public String create(VehicleMeterCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleMeterConstants.ACTION_CREATE,
                str(companyId), str(request.getSiteId()), str(request.getVehicleId()), str(request.getTripId()),
                trim(request.getRecordType()), str(request.getRecordedAt()), str(request.getMileageValue()),
                str(request.getOperatingHoursValue()), trim(request.getSourceType()),
                trim(request.getSourceReference()), trim(request.getCorrectionReason())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        Long siteId = ValueFormats.requireId(request.getSiteId(), "站点ID");
        Long vehicleId = ValueFormats.requireId(request.getVehicleId(), "车辆ID");
        requireUsableVehicle(companyId, vehicleId);
        if (request.getTripId() != null) {
            VehicleTrip trip = tripMapper.selectOne(Wrappers.<VehicleTrip>lambdaQuery()
                    .eq(VehicleTrip::getId, request.getTripId())
                    .eq(VehicleTrip::getCompanyId, companyId)
                    .last("LIMIT 1"));
            if (trip == null) {
                throw new ServiceException("关联车辆行程不存在或无权访问");
            }
        }
        String recordType = normalizeRecordType(request.getRecordType());
        String sourceType = normalizeSourceType(request.getSourceType());
        String sourceReference = ValueFormats.trimToNull(request.getSourceReference(), 128, "来源标识");
        if (request.getRecordedAt() == null) {
            throw new ServiceException("记录时间不能为空");
        }
        BigDecimal mileageValue = request.getMileageValue();
        BigDecimal operatingHoursValue = request.getOperatingHoursValue();
        if (mileageValue != null && mileageValue.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("里程读数不能为负数");
        }
        if (operatingHoursValue != null && operatingHoursValue.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("运行小时读数不能为负数");
        }
        if (mileageValue == null && operatingHoursValue == null) {
            throw new ServiceException("里程读数和运行小时读数至少填写一项");
        }
        boolean correction = VehicleMeterConstants.RECORD_TYPE_CORRECTION.equals(recordType);
        String correctionReason = correction
                ? ValueFormats.requireText(request.getCorrectionReason(), "修正原因", 1000) : null;
        VehicleMeterRecord latest = txService.latestRecord(vehicleId);
        if (!correction && latest != null) {
            if (mileageValue != null && latest.getMileageValue() != null
                    && mileageValue.compareTo(latest.getMileageValue()) < 0) {
                throw new ServiceException("里程读数回退，不能小于上次读数");
            }
            if (operatingHoursValue != null && latest.getOperatingHoursValue() != null
                    && operatingHoursValue.compareTo(latest.getOperatingHoursValue()) < 0) {
                throw new ServiceException("运行小时读数回退，不能小于上次读数");
            }
        }
        VehicleMeterRecord record = new VehicleMeterRecord();
        record.setCompanyId(companyId);
        record.setSiteId(siteId);
        record.setVehicleId(vehicleId);
        record.setTripId(request.getTripId());
        record.setRecordNo(numberGenerator.next(VehicleMeterConstants.NUMBER_METER, null));
        record.setRecordType(recordType);
        record.setRecordedAt(request.getRecordedAt());
        record.setMileageValue(mileageValue);
        record.setOperatingHoursValue(operatingHoursValue);
        record.setMileageDelta(delta(mileageValue, latest == null ? null : latest.getMileageValue()));
        record.setOperatingHoursDelta(delta(operatingHoursValue,
                latest == null ? null : latest.getOperatingHoursValue()));
        record.setSourceType(sourceType);
        record.setSourceReference(sourceReference);
        record.setCorrectionReason(correctionReason);
        record.setRecordedBy(operator.getOperatorId());
        return String.valueOf(txService.create(record, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 复核

    @Override
    public void confirm(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long recordId = ValueFormats.requireId(id, "计量记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleMeterConstants.ACTION_CONFIRM,
                str(companyId), str(recordId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleMeterRecord current = requireMeter(companyId, recordId);
        if (current.getConfirmedBy() != null) {
            throw new ServiceException("计量记录已确认，不能重复确认");
        }
        if (VehicleMeterConstants.RECORD_TYPE_CORRECTION.equals(current.getRecordType())
                && operator.getOperatorId().equals(current.getRecordedBy())) {
            throw new ServiceException("修正记录的复核人不能与登记人相同");
        }
        txService.confirm(companyId, current, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部方法

    private VehicleMeterRecord requireMeter(Long companyId, Long id) {
        Long recordId = ValueFormats.requireId(id, "计量记录ID");
        VehicleMeterRecord record = txService.selectInCompany(companyId, recordId);
        if (record == null) {
            throw new ServiceException("计量记录不存在或无权访问");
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
            throw new ServiceException("车辆已报废，不能登记计量");
        }
        return vehicle;
    }

    private static String normalizeRecordType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("计量记录类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleMeterConstants.RECORD_TYPES.contains(normalized)) {
            throw new ServiceException(
                    "计量记录类型不正确，仅支持 DEPARTURE/RETURN/PERIODIC/MAINTENANCE/IMPORT/CORRECTION");
        }
        return normalized;
    }

    private static String normalizeSourceType(String value) {
        if (!StringUtils.hasText(value)) {
            return VehicleMeterConstants.SOURCE_MANUAL;
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleMeterConstants.SOURCE_TYPES.contains(normalized)) {
            throw new ServiceException("来源类型不正确，仅支持 MANUAL/TRIP/DEVICE/IMPORT");
        }
        return normalized;
    }

    private static BigDecimal delta(BigDecimal current, BigDecimal previous) {
        if (current == null || previous == null) {
            return null;
        }
        return current.subtract(previous);
    }

    private VehicleMeterRecordVO toVO(VehicleMeterRecord record) {
        VehicleMeterRecordVO vo = new VehicleMeterRecordVO();
        vo.setId(ValueFormats.id(record.getId()));
        vo.setCompanyId(ValueFormats.id(record.getCompanyId()));
        vo.setSiteId(ValueFormats.id(record.getSiteId()));
        vo.setVehicleId(ValueFormats.id(record.getVehicleId()));
        vo.setTripId(ValueFormats.id(record.getTripId()));
        vo.setRecordNo(record.getRecordNo());
        vo.setRecordType(record.getRecordType());
        vo.setRecordedAt(ValueFormats.dateTime(record.getRecordedAt()));
        vo.setMileageValue(ValueFormats.decimal(record.getMileageValue()));
        vo.setOperatingHoursValue(ValueFormats.decimal(record.getOperatingHoursValue()));
        vo.setMileageDelta(ValueFormats.decimal(record.getMileageDelta()));
        vo.setOperatingHoursDelta(ValueFormats.decimal(record.getOperatingHoursDelta()));
        vo.setSourceType(record.getSourceType());
        vo.setSourceReference(record.getSourceReference());
        vo.setCorrectionReason(record.getCorrectionReason());
        vo.setRecordedBy(ValueFormats.id(record.getRecordedBy()));
        vo.setConfirmedBy(ValueFormats.id(record.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(record.getConfirmedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(record.getCreatedAt()));
        return vo;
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
