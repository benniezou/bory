package com.bory.gad.vehicle.operation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.vehicle.operation.constants.VehicleMeterConstants;
import com.bory.gad.vehicle.operation.constants.VehicleTripConstants;
import com.bory.gad.vehicle.operation.domain.VehicleTrip;
import com.bory.gad.vehicle.operation.domain.VehicleTripStop;
import com.bory.gad.vehicle.operation.mapper.VehicleTripMapper;
import com.bory.gad.vehicle.operation.mapper.VehicleTripStopMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 车辆行程写事务（gad_vehicle_trip / gad_vehicle_trip_stop）。
 *
 * <p>状态机：PREPARED（已准备）→ DEPARTED（已出发）→ RETURNED（已收车）→ COMPLETED（已完成）；
 * PREPARED → CANCELLED（已取消）。出车/收车与联动计量记录（gad_vehicle_meter_record）、
 * 车辆里程/工时缓存回写处于同一事务边界（业务规则 09.5 #6）。停靠点整体替换与行程版本 CAS 同事务。
 */
@Service
public class VehicleTripTxService {

    static final String BIZ = VehicleTripConstants.BIZ_TRIP;

    private static final String LABEL = "GAD车辆行程";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final VehicleTripMapper tripMapper;

    private final VehicleTripStopMapper stopMapper;

    private final VehicleMeterTxService meterTxService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleTripTxService(VehicleTripMapper tripMapper, VehicleTripStopMapper stopMapper,
                                VehicleMeterTxService meterTxService, AuditTrail auditTrail,
                                IdempotencyGuard idempotencyGuard) {
        this.tripMapper = tripMapper;
        this.stopMapper = stopMapper;
        this.meterTxService = meterTxService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleTrip trip, OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        trip.setCreatedAt(now);
        trip.setUpdatedAt(now);
        try {
            tripMapper.insert(trip);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("车辆行程编号已存在");
        }
        auditTrail.logStatus(trip.getCompanyId(), BIZ, trip.getId(), StatusLog.DIM_BUSINESS,
                null, trip.getTripStatus(), VehicleTripConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, trip.getId(), trip.getCompanyId(),
                operator.getOperatorId());
        return trip.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updatePrepared(Long companyId, VehicleTrip current, VehicleTrip patch,
                               OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = tripMapper.update(null, Wrappers.<VehicleTrip>lambdaUpdate()
                .set(VehicleTrip::getSiteId, patch.getSiteId())
                .set(VehicleTrip::getDispatchId, patch.getDispatchId())
                .set(VehicleTrip::getTaskId, patch.getTaskId())
                .set(VehicleTrip::getApplicationId, patch.getApplicationId())
                .set(VehicleTrip::getVehicleId, patch.getVehicleId())
                .set(VehicleTrip::getDriverId, patch.getDriverId())
                .set(VehicleTrip::getTripType, patch.getTripType())
                .set(VehicleTrip::getPlannedDepartureAt, patch.getPlannedDepartureAt())
                .set(VehicleTrip::getUpdatedAt, LocalDateTime.now())
                .setSql("version = version + 1")
                .eq(VehicleTrip::getId, current.getId())
                .eq(VehicleTrip::getCompanyId, companyId)
                .eq(VehicleTrip::getTripStatus, VehicleTripConstants.STATUS_PREPARED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getTripStatus(), current.getTripStatus(), VehicleTripConstants.ACTION_UPDATE,
                operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    /**
     * 停靠点整体替换：先对行程做状态 + 版本 CAS（允许 PREPARED / DEPARTED），再按 trip_id 删除旧停靠点并逐条插入新停靠点。
     */
    @Transactional(rollbackFor = Exception.class)
    public void replaceStops(Long companyId, VehicleTrip current, List<VehicleTripStop> stops,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = tripMapper.update(null, Wrappers.<VehicleTrip>lambdaUpdate()
                .set(VehicleTrip::getUpdatedAt, LocalDateTime.now())
                .setSql("version = version + 1")
                .eq(VehicleTrip::getId, current.getId())
                .eq(VehicleTrip::getCompanyId, companyId)
                .in(VehicleTrip::getTripStatus, VehicleTripConstants.STOPS_EDITABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        stopMapper.delete(Wrappers.<VehicleTripStop>lambdaQuery()
                .eq(VehicleTripStop::getTripId, current.getId()));
        LocalDateTime now = LocalDateTime.now();
        for (VehicleTripStop stop : stops) {
            stop.setTripId(current.getId());
            stop.setCreatedAt(now);
            stopMapper.insert(stop);
        }
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getTripStatus(), current.getTripStatus(), VehicleTripConstants.ACTION_STOP,
                operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    /**
     * 登记出车：PREPARED → DEPARTED（版本 CAS），同事务联动写入 DEPARTURE 计量记录并回写车辆里程/工时缓存。
     */
    @Transactional(rollbackFor = Exception.class)
    public void depart(Long companyId, VehicleTrip current, VehicleTrip patch,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = tripMapper.update(null, Wrappers.<VehicleTrip>lambdaUpdate()
                .set(VehicleTrip::getTripStatus, VehicleTripConstants.STATUS_DEPARTED)
                .set(VehicleTrip::getActualDepartureAt, patch.getActualDepartureAt())
                .set(VehicleTrip::getDepartureMileage, patch.getDepartureMileage())
                .set(VehicleTrip::getDepartureOperatingHours, patch.getDepartureOperatingHours())
                .set(VehicleTrip::getDepartureLocationId, patch.getDepartureLocationId())
                .set(VehicleTrip::getDepartureOperator, patch.getDepartureOperator())
                .set(VehicleTrip::getDepartureRemark, patch.getDepartureRemark())
                .set(VehicleTrip::getUpdatedAt, LocalDateTime.now())
                .setSql("version = version + 1")
                .eq(VehicleTrip::getId, current.getId())
                .eq(VehicleTrip::getCompanyId, companyId)
                .eq(VehicleTrip::getTripStatus, VehicleTripConstants.STATUS_PREPARED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        meterTxService.recordForTrip(companyId, current.getSiteId(), current.getVehicleId(), current.getId(),
                VehicleMeterConstants.RECORD_TYPE_DEPARTURE, VehicleMeterConstants.SOURCE_TRIP,
                current.getTripNo(), patch.getActualDepartureAt(), patch.getDepartureMileage(),
                patch.getDepartureOperatingHours(), operator);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                VehicleTripConstants.STATUS_PREPARED, VehicleTripConstants.STATUS_DEPARTED,
                VehicleTripConstants.ACTION_DEPART, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    /**
     * 登记收车：DEPARTED → RETURNED（版本 CAS），同事务联动写入 RETURN 计量记录并回写车辆里程/工时缓存。
     */
    @Transactional(rollbackFor = Exception.class)
    public void returnTrip(Long companyId, VehicleTrip current, VehicleTrip patch,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = tripMapper.update(null, Wrappers.<VehicleTrip>lambdaUpdate()
                .set(VehicleTrip::getTripStatus, VehicleTripConstants.STATUS_RETURNED)
                .set(VehicleTrip::getActualReturnAt, patch.getActualReturnAt())
                .set(VehicleTrip::getReturnMileage, patch.getReturnMileage())
                .set(VehicleTrip::getReturnOperatingHours, patch.getReturnOperatingHours())
                .set(VehicleTrip::getMileageDistance, patch.getMileageDistance())
                .set(VehicleTrip::getOperatingHoursUsed, patch.getOperatingHoursUsed())
                .set(VehicleTrip::getReturnLocationId, patch.getReturnLocationId())
                .set(VehicleTrip::getReturnOperator, patch.getReturnOperator())
                .set(VehicleTrip::getReturnRemark, patch.getReturnRemark())
                .set(VehicleTrip::getAbnormalFlag, patch.getAbnormalFlag())
                .set(VehicleTrip::getAbnormalDescription, patch.getAbnormalDescription())
                .set(VehicleTrip::getUpdatedAt, LocalDateTime.now())
                .setSql("version = version + 1")
                .eq(VehicleTrip::getId, current.getId())
                .eq(VehicleTrip::getCompanyId, companyId)
                .eq(VehicleTrip::getTripStatus, VehicleTripConstants.STATUS_DEPARTED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        meterTxService.recordForTrip(companyId, current.getSiteId(), current.getVehicleId(), current.getId(),
                VehicleMeterConstants.RECORD_TYPE_RETURN, VehicleMeterConstants.SOURCE_TRIP,
                current.getTripNo(), patch.getActualReturnAt(), patch.getReturnMileage(),
                patch.getReturnOperatingHours(), operator);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                VehicleTripConstants.STATUS_DEPARTED, VehicleTripConstants.STATUS_RETURNED,
                VehicleTripConstants.ACTION_RETURN, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, VehicleTrip patch, String actionCode,
                           String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = tripMapper.update(null, Wrappers.<VehicleTrip>lambdaUpdate()
                .set(VehicleTrip::getTripStatus, patch.getTripStatus())
                .set(VehicleTrip::getUpdatedAt, LocalDateTime.now())
                .setSql("version = version + 1")
                .eq(VehicleTrip::getId, id)
                .eq(VehicleTrip::getCompanyId, companyId)
                .eq(VehicleTrip::getTripStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, fromStatus, patch.getTripStatus(),
                actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public IPage<VehicleTrip> selectPage(Page<VehicleTrip> page, LambdaQueryWrapper<VehicleTrip> wrapper) {
        return tripMapper.selectPage(page, wrapper);
    }

    public VehicleTrip selectInCompany(Long companyId, Long id) {
        return tripMapper.selectOne(Wrappers.<VehicleTrip>lambdaQuery()
                .eq(VehicleTrip::getId, id)
                .eq(VehicleTrip::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    public List<VehicleTripStop> listStops(Long tripId) {
        return stopMapper.selectList(Wrappers.<VehicleTripStop>lambdaQuery()
                .eq(VehicleTripStop::getTripId, tripId)
                .orderByAsc(VehicleTripStop::getStopSequence)
                .orderByAsc(VehicleTripStop::getId));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
