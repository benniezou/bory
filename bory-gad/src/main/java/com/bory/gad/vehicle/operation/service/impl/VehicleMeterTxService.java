package com.bory.gad.vehicle.operation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.operation.constants.VehicleMeterConstants;
import com.bory.gad.vehicle.operation.domain.VehicleMeterRecord;
import com.bory.gad.vehicle.operation.mapper.VehicleMeterRecordMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 车辆计量记录写事务（gad_vehicle_meter_record），含车辆里程/工时缓存回写。
 *
 * <p>里程与运行小时单调不减（业务规则 09.5 #6）：非 CORRECTION 的新读数低于该车上一笔记录时拒绝（读数回退）；
 * CORRECTION 必须记录原因且复核人（confirmed_by）不得与登记人（recorded_by）相同。
 * 新建非 CORRECTION 记录与复核 CORRECTION 记录时，同事务经 {@link VehicleMapper#refreshMeterCache} 回写车辆缓存；
 * 缓存回写 SQL 自带「只增不减」条件，返回 0 表示乱序/补录读数被跳过而非失败。
 */
@Service
public class VehicleMeterTxService {

    static final String BIZ = VehicleMeterConstants.BIZ_METER;

    private static final String LABEL = "GAD车辆计量记录";

    private final VehicleMeterRecordMapper meterMapper;

    private final VehicleMapper vehicleMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleMeterTxService(VehicleMeterRecordMapper meterMapper, VehicleMapper vehicleMapper,
                                 BusinessNumberGenerator numberGenerator, AuditTrail auditTrail,
                                 IdempotencyGuard idempotencyGuard) {
        this.meterMapper = meterMapper;
        this.vehicleMapper = vehicleMapper;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleMeterRecord record, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        record.setCreatedAt(LocalDateTime.now());
        try {
            meterMapper.insert(record);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("计量记录编号已存在");
        }
        if (!VehicleMeterConstants.RECORD_TYPE_CORRECTION.equals(record.getRecordType())) {
            refreshVehicleCache(record.getVehicleId(), record.getMileageValue(),
                    record.getOperatingHoursValue(), record.getId());
        }
        auditTrail.logStatus(record.getCompanyId(), BIZ, record.getId(), StatusLog.DIM_BUSINESS,
                null, record.getRecordType(), VehicleMeterConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, record.getId(), record.getCompanyId(),
                operator.getOperatorId());
        return record.getId();
    }

    /**
     * 确认（复核）计量记录：仅当 confirmed_by 为空时可确认一次；修正记录须角色分离（复核人 != 登记人），
     * 复核通过后按修正后读数回写车辆缓存。
     */
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long companyId, VehicleMeterRecord current, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        if (current.getConfirmedBy() != null) {
            throw new ServiceException("计量记录已确认，不能重复确认");
        }
        boolean correction = VehicleMeterConstants.RECORD_TYPE_CORRECTION.equals(current.getRecordType());
        if (correction && operator.getOperatorId().equals(current.getRecordedBy())) {
            throw new ServiceException("修正记录的复核人不能与登记人相同");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = meterMapper.update(null, Wrappers.<VehicleMeterRecord>lambdaUpdate()
                .set(VehicleMeterRecord::getConfirmedBy, operator.getOperatorId())
                .set(VehicleMeterRecord::getConfirmedAt, now)
                .eq(VehicleMeterRecord::getId, current.getId())
                .eq(VehicleMeterRecord::getCompanyId, companyId)
                .isNull(VehicleMeterRecord::getConfirmedBy));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        if (correction) {
            refreshVehicleCache(current.getVehicleId(), current.getMileageValue(),
                    current.getOperatingHoursValue(), current.getId());
        }
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getRecordType(), VehicleMeterConstants.STATUS_CONFIRMED,
                VehicleMeterConstants.ACTION_CONFIRM, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    /**
     * 行程出车/收车联动写计量记录：同事务做单调校验、计算增量、落库并回写车辆缓存。
     *
     * @return 新计量记录 ID；里程与运行小时均未提供时返回 null（不写记录）
     */
    @Transactional(rollbackFor = Exception.class)
    public Long recordForTrip(Long companyId, Long siteId, Long vehicleId, Long tripId, String recordType,
                              String sourceType, String sourceReference, LocalDateTime recordedAt,
                              BigDecimal mileageValue, BigDecimal operatingHoursValue, OperatorContext operator) {
        if (mileageValue == null && operatingHoursValue == null) {
            return null;
        }
        VehicleMeterRecord latest = latestRecord(vehicleId);
        if (latest != null) {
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
        record.setTripId(tripId);
        record.setRecordNo(numberGenerator.next(VehicleMeterConstants.NUMBER_METER, null));
        record.setRecordType(recordType);
        record.setRecordedAt(recordedAt);
        record.setMileageValue(mileageValue);
        record.setOperatingHoursValue(operatingHoursValue);
        record.setMileageDelta(delta(mileageValue, latest == null ? null : latest.getMileageValue()));
        record.setOperatingHoursDelta(delta(operatingHoursValue,
                latest == null ? null : latest.getOperatingHoursValue()));
        record.setSourceType(sourceType);
        record.setSourceReference(sourceReference);
        record.setRecordedBy(operator.getOperatorId());
        record.setCreatedAt(LocalDateTime.now());
        meterMapper.insert(record);
        refreshVehicleCache(vehicleId, mileageValue, operatingHoursValue, record.getId());
        auditTrail.logStatus(companyId, BIZ, record.getId(), StatusLog.DIM_BUSINESS,
                null, recordType, VehicleMeterConstants.ACTION_CREATE, operator, null);
        return record.getId();
    }

    /** 该车辆最近一笔计量记录（按 recorded_at 倒序、id 倒序取首条）；无记录返回 null。 */
    public VehicleMeterRecord latestRecord(Long vehicleId) {
        return meterMapper.selectOne(Wrappers.<VehicleMeterRecord>lambdaQuery()
                .eq(VehicleMeterRecord::getVehicleId, vehicleId)
                .orderByDesc(VehicleMeterRecord::getRecordedAt)
                .orderByDesc(VehicleMeterRecord::getId)
                .last("LIMIT 1"));
    }

    public IPage<VehicleMeterRecord> selectPage(Page<VehicleMeterRecord> page,
                                                LambdaQueryWrapper<VehicleMeterRecord> wrapper) {
        return meterMapper.selectPage(page, wrapper);
    }

    public VehicleMeterRecord selectInCompany(Long companyId, Long id) {
        return meterMapper.selectOne(Wrappers.<VehicleMeterRecord>lambdaQuery()
                .eq(VehicleMeterRecord::getId, id)
                .eq(VehicleMeterRecord::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    /**
     * 回写车辆里程/工时缓存：缺失一侧取车辆当前缓存值补齐；无法补齐两侧时跳过（条件更新无意义）。
     * Mapper 返回 0 表示新读数小于现值（乱序/补录），跳过而非报错。
     */
    private void refreshVehicleCache(Long vehicleId, BigDecimal mileageValue,
                                     BigDecimal operatingHoursValue, Long recordId) {
        if (mileageValue == null && operatingHoursValue == null) {
            return;
        }
        BigDecimal mileage = mileageValue;
        BigDecimal hours = operatingHoursValue;
        if (mileage == null || hours == null) {
            Vehicle vehicle = vehicleMapper.selectById(vehicleId);
            if (vehicle != null) {
                if (mileage == null) {
                    mileage = vehicle.getCurrentMileageKm();
                }
                if (hours == null) {
                    hours = vehicle.getCurrentWorkHours();
                }
            }
        }
        if (mileage == null || hours == null) {
            return;
        }
        vehicleMapper.refreshMeterCache(vehicleId, mileage, hours, recordId);
    }

    private static BigDecimal delta(BigDecimal current, BigDecimal previous) {
        if (current == null || previous == null) {
            return null;
        }
        return current.subtract(previous);
    }
}
