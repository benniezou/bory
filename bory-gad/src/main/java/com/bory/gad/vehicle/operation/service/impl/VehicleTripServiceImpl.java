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
import com.bory.gad.vehicle.archive.constants.VehicleDriverConstants;
import com.bory.gad.vehicle.archive.domain.VehicleDriver;
import com.bory.gad.vehicle.archive.mapper.VehicleDriverMapper;
import com.bory.gad.vehicle.constants.VehicleConstants;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.operation.constants.VehicleTripConstants;
import com.bory.gad.vehicle.operation.domain.VehicleApplication;
import com.bory.gad.vehicle.operation.domain.VehicleDispatch;
import com.bory.gad.vehicle.operation.domain.VehicleTask;
import com.bory.gad.vehicle.operation.domain.VehicleTrip;
import com.bory.gad.vehicle.operation.domain.VehicleTripStop;
import com.bory.gad.vehicle.operation.dto.VehicleTripDepartRequest;
import com.bory.gad.vehicle.operation.dto.VehicleTripQuery;
import com.bory.gad.vehicle.operation.dto.VehicleTripReturnRequest;
import com.bory.gad.vehicle.operation.dto.VehicleTripStopInput;
import com.bory.gad.vehicle.operation.dto.VehicleTripUpsertRequest;
import com.bory.gad.vehicle.operation.mapper.VehicleApplicationMapper;
import com.bory.gad.vehicle.operation.mapper.VehicleDispatchMapper;
import com.bory.gad.vehicle.operation.mapper.VehicleTaskMapper;
import com.bory.gad.vehicle.operation.service.IVehicleTripService;
import com.bory.gad.vehicle.operation.vo.VehicleTripDetailVO;
import com.bory.gad.vehicle.operation.vo.VehicleTripStopVO;
import com.bory.gad.vehicle.operation.vo.VehicleTripVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 车辆行程编排（gad_vehicle_trip / gad_vehicle_trip_stop）。
 *
 * <p>状态流转：PREPARED（已准备）→ DEPARTED（已出发，登记出车并联动计量）→ RETURNED（已收车，联动计量）
 * → COMPLETED（已完成）；PREPARED → CANCELLED。仅 PREPARED 可修改与取消；
 * PREPARED/DEPARTED 可整体替换停靠点。
 */
@Service
public class VehicleTripServiceImpl implements IVehicleTripService {

    private static final String BIZ = VehicleTripTxService.BIZ;

    private final VehicleTripTxService txService;

    private final VehicleDispatchMapper dispatchMapper;

    private final VehicleTaskMapper taskMapper;

    private final VehicleApplicationMapper applicationMapper;

    private final VehicleMapper vehicleMapper;

    private final VehicleDriverMapper vehicleDriverMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public VehicleTripServiceImpl(VehicleTripTxService txService,
                                  VehicleDispatchMapper dispatchMapper,
                                  VehicleTaskMapper taskMapper,
                                  VehicleApplicationMapper applicationMapper,
                                  VehicleMapper vehicleMapper,
                                  VehicleDriverMapper vehicleDriverMapper,
                                  IdempotencyGuard idempotencyGuard,
                                  CompanyScopeResolver companyScopeResolver,
                                  BusinessNumberGenerator numberGenerator) {
        this.txService = txService;
        this.dispatchMapper = dispatchMapper;
        this.taskMapper = taskMapper;
        this.applicationMapper = applicationMapper;
        this.vehicleMapper = vehicleMapper;
        this.vehicleDriverMapper = vehicleDriverMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleTripVO> page(VehicleTripQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleTrip> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleTrip>lambdaQuery()
                .eq(VehicleTrip::getCompanyId, companyId)
                .eq(query.getSiteId() != null, VehicleTrip::getSiteId, query.getSiteId())
                .eq(query.getVehicleId() != null, VehicleTrip::getVehicleId, query.getVehicleId())
                .eq(query.getDriverId() != null, VehicleTrip::getDriverId, query.getDriverId())
                .eq(query.getDispatchId() != null, VehicleTrip::getDispatchId, query.getDispatchId())
                .eq(query.getTaskId() != null, VehicleTrip::getTaskId, query.getTaskId())
                .eq(query.getApplicationId() != null, VehicleTrip::getApplicationId, query.getApplicationId())
                .eq(StringUtils.hasText(query.getTripType()), VehicleTrip::getTripType,
                        upperOrNull(query.getTripType()))
                .eq(StringUtils.hasText(query.getTripStatus()), VehicleTrip::getTripStatus,
                        upperOrNull(query.getTripStatus()))
                .orderByDesc(VehicleTrip::getCreatedAt)
                .orderByDesc(VehicleTrip::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(VehicleTrip::getTripNo, query.getKeyword().trim());
        }
        IPage<VehicleTrip> source = txService.selectPage(page, wrapper);
        Page<VehicleTripVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleTripDetailVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        VehicleTrip trip = requireTrip(company, id);
        VehicleTripDetailVO vo = new VehicleTripDetailVO();
        fillTripVO(trip, vo);
        List<VehicleTripStop> stops = txService.listStops(trip.getId());
        vo.setStops(stops == null ? Collections.emptyList()
                : stops.stream().map(this::toStopVO).collect(Collectors.toList()));
        return vo;
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(VehicleTripUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(VehicleTripConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        VehicleTrip trip = new VehicleTrip();
        trip.setCompanyId(companyId);
        applyTripFields(companyId, trip, request);
        trip.setTripStatus(VehicleTripConstants.STATUS_PREPARED);
        trip.setVersion(0);
        trip.setTripNo(numberGenerator.next(VehicleTripConstants.NUMBER_TRIP, null));
        return String.valueOf(txService.create(trip, operator, key, fingerprint));
    }

    @Override
    public void update(VehicleTripUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少车辆行程ID");
        }
        String fingerprint = upsertFingerprint(VehicleTripConstants.ACTION_UPDATE, companyId,
                request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleTrip current = requireTrip(companyId, request.getId());
        if (!VehicleTripConstants.STATUS_PREPARED.equals(current.getTripStatus())) {
            throw new ServiceException("仅准备状态的车辆行程可修改，当前状态：" + current.getTripStatus());
        }
        VehicleTrip patch = new VehicleTrip();
        patch.setId(current.getId());
        applyTripFields(companyId, patch, request);
        txService.updatePrepared(companyId, current, patch, operator, key, fingerprint);
    }

    private void applyTripFields(Long companyId, VehicleTrip target, VehicleTripUpsertRequest request) {
        target.setSiteId(ValueFormats.requireId(request.getSiteId(), "站点ID"));
        target.setTripType(normalizeTripType(request.getTripType()));
        Long vehicleId = ValueFormats.requireId(request.getVehicleId(), "车辆ID");
        requireUsableVehicle(companyId, vehicleId);
        target.setVehicleId(vehicleId);
        if (request.getDriverId() != null) {
            requireActiveDriver(companyId, request.getDriverId());
            target.setDriverId(request.getDriverId());
        } else {
            target.setDriverId(null);
        }
        if (request.getDispatchId() != null) {
            requireDispatchExists(companyId, request.getDispatchId());
            target.setDispatchId(request.getDispatchId());
        } else {
            target.setDispatchId(null);
        }
        if (request.getTaskId() != null) {
            requireTaskExists(companyId, request.getTaskId());
            target.setTaskId(request.getTaskId());
        } else {
            target.setTaskId(null);
        }
        if (request.getApplicationId() != null) {
            requireApplicationExists(companyId, request.getApplicationId());
            target.setApplicationId(request.getApplicationId());
        } else {
            target.setApplicationId(null);
        }
        target.setPlannedDepartureAt(request.getPlannedDepartureAt());
    }

    // ------------------------------------------------------------ 停靠点

    @Override
    public void replaceStops(Long companyIdRaw, Long id, List<VehicleTripStopInput> stops, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long tripId = ValueFormats.requireId(id, "车辆行程ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        List<VehicleTripStopInput> inputs = stops == null ? Collections.emptyList() : stops;
        List<VehicleTripStop> entities = buildStops(inputs);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleTripConstants.ACTION_STOP,
                str(companyId), str(tripId), stopsFingerprint(inputs)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleTrip current = requireTrip(companyId, tripId);
        if (!VehicleTripConstants.STOPS_EDITABLE_STATUSES.contains(current.getTripStatus())) {
            throw new ServiceException("仅准备或已出发状态的行程可维护停靠点，当前状态：" + current.getTripStatus());
        }
        txService.replaceStops(companyId, current, entities, operator, key, fingerprint);
    }

    private List<VehicleTripStop> buildStops(List<VehicleTripStopInput> inputs) {
        List<VehicleTripStop> result = new ArrayList<>();
        Set<Integer> sequences = new HashSet<>();
        for (VehicleTripStopInput input : inputs) {
            if (input == null) {
                throw new ServiceException("停靠点信息不能为空");
            }
            Integer sequence = input.getStopSequence();
            if (sequence == null || sequence <= 0) {
                throw new ServiceException("停靠顺序必须大于 0");
            }
            if (!sequences.add(sequence)) {
                throw new ServiceException("停靠顺序不能重复");
            }
            VehicleTripStop stop = new VehicleTripStop();
            stop.setStopSequence(sequence);
            stop.setStopType(normalizeStopType(input.getStopType()));
            stop.setLocationId(input.getLocationId());
            stop.setAddressSnapshot(ValueFormats.trimToNull(input.getAddressSnapshot(), 500, "地址快照"));
            stop.setPlannedArrivalAt(input.getPlannedArrivalAt());
            stop.setActualArrivalAt(input.getActualArrivalAt());
            stop.setPlannedDepartureAt(input.getPlannedDepartureAt());
            stop.setActualDepartureAt(input.getActualDepartureAt());
            stop.setStopDescription(ValueFormats.trimToNull(input.getStopDescription(), 1000, "停靠说明"));
            result.add(stop);
        }
        return result;
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void depart(Long companyIdRaw, Long id, VehicleTripDepartRequest request, String rawKey) {
        VehicleTripDepartRequest action = request == null ? new VehicleTripDepartRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long tripId = ValueFormats.requireId(id, "车辆行程ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleTripConstants.ACTION_DEPART,
                str(companyId), str(tripId), str(action.getActualDepartureAt()),
                str(action.getDepartureMileage()), str(action.getDepartureOperatingHours()),
                str(action.getDepartureLocationId()), trim(action.getDepartureRemark())));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleTrip current = requireTrip(companyId, tripId);
        if (!VehicleTripConstants.STATUS_PREPARED.equals(current.getTripStatus())) {
            throw new ServiceException("仅准备状态的车辆行程可登记出车，当前状态：" + current.getTripStatus());
        }
        BigDecimal departureMileage = action.getDepartureMileage();
        BigDecimal departureHours = action.getDepartureOperatingHours();
        if (departureMileage != null && departureMileage.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("出车里程不能为负数");
        }
        if (departureHours != null && departureHours.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("出车运行小时不能为负数");
        }
        if (departureMileage != null || departureHours != null) {
            Vehicle vehicle = vehicleMapper.selectById(current.getVehicleId());
            if (vehicle != null) {
                if (departureMileage != null && vehicle.getCurrentMileageKm() != null
                        && departureMileage.compareTo(vehicle.getCurrentMileageKm()) < 0) {
                    throw new ServiceException("出车里程不能低于车辆当前里程");
                }
                if (departureHours != null && vehicle.getCurrentWorkHours() != null
                        && departureHours.compareTo(vehicle.getCurrentWorkHours()) < 0) {
                    throw new ServiceException("出车运行小时不能低于车辆当前运行小时");
                }
            }
        }
        LocalDateTime actualDepartureAt = action.getActualDepartureAt() != null
                ? action.getActualDepartureAt() : LocalDateTime.now();
        VehicleTrip patch = new VehicleTrip();
        patch.setActualDepartureAt(actualDepartureAt);
        patch.setDepartureMileage(departureMileage);
        patch.setDepartureOperatingHours(departureHours);
        patch.setDepartureLocationId(action.getDepartureLocationId());
        patch.setDepartureOperator(operator.getOperatorId());
        patch.setDepartureRemark(ValueFormats.trimToNull(action.getDepartureRemark(), 1000, "出车备注"));
        txService.depart(companyId, current, patch, operator, key, fingerprint);
    }

    @Override
    public void returnTrip(Long companyIdRaw, Long id, VehicleTripReturnRequest request, String rawKey) {
        VehicleTripReturnRequest action = request == null ? new VehicleTripReturnRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long tripId = ValueFormats.requireId(id, "车辆行程ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleTripConstants.ACTION_RETURN,
                str(companyId), str(tripId), str(action.getActualReturnAt()),
                str(action.getReturnMileage()), str(action.getReturnOperatingHours()),
                str(action.getReturnLocationId()), trim(action.getReturnRemark()),
                str(action.getAbnormalFlag()), trim(action.getAbnormalDescription())));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleTrip current = requireTrip(companyId, tripId);
        if (!VehicleTripConstants.STATUS_DEPARTED.equals(current.getTripStatus())) {
            throw new ServiceException("仅已出发的车辆行程可登记收车，当前状态：" + current.getTripStatus());
        }
        Integer abnormalFlag = action.getAbnormalFlag() == null ? 0 : action.getAbnormalFlag();
        if (abnormalFlag != 0 && abnormalFlag != 1) {
            throw new ServiceException("是否异常标识不正确，仅支持 0 或 1");
        }
        String abnormalDescription = ValueFormats.trimToNull(action.getAbnormalDescription(), 2000, "异常说明");
        BigDecimal returnMileage = action.getReturnMileage();
        BigDecimal returnHours = action.getReturnOperatingHours();
        if (returnMileage != null && returnMileage.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("收车里程不能为负数");
        }
        if (returnMileage != null && current.getDepartureMileage() != null
                && returnMileage.compareTo(current.getDepartureMileage()) < 0) {
            throw new ServiceException("收车里程不能小于出车里程");
        }
        if (returnHours != null && returnHours.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("收车运行小时不能为负数");
        }
        if (returnHours != null && current.getDepartureOperatingHours() != null
                && returnHours.compareTo(current.getDepartureOperatingHours()) < 0) {
            throw new ServiceException("收车运行小时不能小于出车运行小时");
        }
        LocalDateTime actualReturnAt = action.getActualReturnAt() != null
                ? action.getActualReturnAt() : LocalDateTime.now();
        VehicleTrip patch = new VehicleTrip();
        patch.setActualReturnAt(actualReturnAt);
        patch.setReturnMileage(returnMileage);
        patch.setReturnOperatingHours(returnHours);
        patch.setMileageDistance(returnMileage == null || current.getDepartureMileage() == null
                ? null : returnMileage.subtract(current.getDepartureMileage()));
        patch.setOperatingHoursUsed(returnHours == null || current.getDepartureOperatingHours() == null
                ? null : returnHours.subtract(current.getDepartureOperatingHours()));
        patch.setReturnLocationId(action.getReturnLocationId());
        patch.setReturnOperator(operator.getOperatorId());
        patch.setReturnRemark(ValueFormats.trimToNull(action.getReturnRemark(), 1000, "收车备注"));
        patch.setAbnormalFlag(abnormalFlag);
        patch.setAbnormalDescription(abnormalDescription);
        txService.returnTrip(companyId, current, patch, operator, key, fingerprint);
    }

    @Override
    public void complete(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long tripId = ValueFormats.requireId(id, "车辆行程ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleTripConstants.ACTION_COMPLETE,
                str(companyId), str(tripId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleTrip current = requireTrip(companyId, tripId);
        if (!VehicleTripConstants.STATUS_RETURNED.equals(current.getTripStatus())) {
            throw new ServiceException("仅已收车的车辆行程可完成，当前状态：" + current.getTripStatus());
        }
        VehicleTrip patch = new VehicleTrip();
        patch.setTripStatus(VehicleTripConstants.STATUS_COMPLETED);
        txService.transition(companyId, tripId, VehicleTripConstants.STATUS_RETURNED, patch,
                VehicleTripConstants.ACTION_COMPLETE, null, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long tripId = ValueFormats.requireId(id, "车辆行程ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleTripConstants.ACTION_CANCEL,
                str(companyId), str(tripId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleTrip current = requireTrip(companyId, tripId);
        if (!VehicleTripConstants.STATUS_PREPARED.equals(current.getTripStatus())) {
            throw new ServiceException("仅准备状态的车辆行程可取消，当前状态：" + current.getTripStatus());
        }
        VehicleTrip patch = new VehicleTrip();
        patch.setTripStatus(VehicleTripConstants.STATUS_CANCELLED);
        txService.transition(companyId, tripId, VehicleTripConstants.STATUS_PREPARED, patch,
                VehicleTripConstants.ACTION_CANCEL, null, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部方法

    private VehicleTrip requireTrip(Long companyId, Long id) {
        Long tripId = ValueFormats.requireId(id, "车辆行程ID");
        VehicleTrip trip = txService.selectInCompany(companyId, tripId);
        if (trip == null) {
            throw new ServiceException("车辆行程不存在或无权访问");
        }
        return trip;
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
            throw new ServiceException("车辆已报废，不能安排行程");
        }
        return vehicle;
    }

    private VehicleDriver requireActiveDriver(Long companyId, Long driverId) {
        ValueFormats.requireId(driverId, "驾驶员ID");
        VehicleDriver driver = vehicleDriverMapper.selectById(driverId);
        if (driver == null || !companyId.equals(driver.getCompanyId())) {
            throw new ServiceException("驾驶员不存在或无权访问");
        }
        if (!VehicleDriverConstants.STATUS_ACTIVE.equals(driver.getDriverStatus())) {
            throw new ServiceException("驾驶员不是在岗状态（ACTIVE），不能指派");
        }
        return driver;
    }

    private void requireDispatchExists(Long companyId, Long dispatchId) {
        VehicleDispatch dispatch = dispatchMapper.selectOne(Wrappers.<VehicleDispatch>lambdaQuery()
                .eq(VehicleDispatch::getId, dispatchId)
                .eq(VehicleDispatch::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (dispatch == null) {
            throw new ServiceException("关联派车单不存在或无权访问");
        }
    }

    private void requireTaskExists(Long companyId, Long taskId) {
        VehicleTask task = taskMapper.selectOne(Wrappers.<VehicleTask>lambdaQuery()
                .eq(VehicleTask::getId, taskId)
                .eq(VehicleTask::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (task == null) {
            throw new ServiceException("关联车辆任务不存在或无权访问");
        }
    }

    private void requireApplicationExists(Long companyId, Long applicationId) {
        VehicleApplication application = applicationMapper.selectOne(Wrappers.<VehicleApplication>lambdaQuery()
                .eq(VehicleApplication::getId, applicationId)
                .eq(VehicleApplication::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (application == null) {
            throw new ServiceException("关联用车申请不存在或无权访问");
        }
    }

    private String upsertFingerprint(String action, Long companyId, Long id, VehicleTripUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getSiteId()), str(request.getDispatchId()), str(request.getTaskId()),
                str(request.getApplicationId()), str(request.getVehicleId()), str(request.getDriverId()),
                trim(request.getTripType()), str(request.getPlannedDepartureAt())));
    }

    private static String stopsFingerprint(List<VehicleTripStopInput> inputs) {
        StringBuilder builder = new StringBuilder();
        for (VehicleTripStopInput input : inputs) {
            if (input == null) {
                builder.append("null;");
                continue;
            }
            builder.append(str(input.getStopSequence())).append('|')
                    .append(trim(input.getStopType())).append('|')
                    .append(str(input.getLocationId())).append('|')
                    .append(trim(input.getAddressSnapshot())).append('|')
                    .append(str(input.getPlannedArrivalAt())).append('|')
                    .append(str(input.getActualArrivalAt())).append('|')
                    .append(str(input.getPlannedDepartureAt())).append('|')
                    .append(str(input.getActualDepartureAt())).append('|')
                    .append(trim(input.getStopDescription())).append(';');
        }
        return builder.toString();
    }

    private static String normalizeTripType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("行程类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleTripConstants.TRIP_TYPES.contains(normalized)) {
            throw new ServiceException("行程类型不正确，仅支持 OFFICIAL/LOGISTICS/PLANT/FORKLIFT/SELF_USE");
        }
        return normalized;
    }

    private static String normalizeStopType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("停靠类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleTripConstants.STOP_TYPES.contains(normalized)) {
            throw new ServiceException("停靠类型不正确，仅支持 START/DESTINATION/LOADING/UNLOADING/STOP/OTHER");
        }
        return normalized;
    }

    private VehicleTripVO toVO(VehicleTrip trip) {
        VehicleTripVO vo = new VehicleTripVO();
        fillTripVO(trip, vo);
        return vo;
    }

    private void fillTripVO(VehicleTrip trip, VehicleTripVO vo) {
        vo.setId(ValueFormats.id(trip.getId()));
        vo.setCompanyId(ValueFormats.id(trip.getCompanyId()));
        vo.setSiteId(ValueFormats.id(trip.getSiteId()));
        vo.setTripNo(trip.getTripNo());
        vo.setDispatchId(ValueFormats.id(trip.getDispatchId()));
        vo.setTaskId(ValueFormats.id(trip.getTaskId()));
        vo.setApplicationId(ValueFormats.id(trip.getApplicationId()));
        vo.setVehicleId(ValueFormats.id(trip.getVehicleId()));
        vo.setDriverId(ValueFormats.id(trip.getDriverId()));
        vo.setTripType(trip.getTripType());
        vo.setTripStatus(trip.getTripStatus());
        vo.setPlannedDepartureAt(ValueFormats.dateTime(trip.getPlannedDepartureAt()));
        vo.setActualDepartureAt(ValueFormats.dateTime(trip.getActualDepartureAt()));
        vo.setActualReturnAt(ValueFormats.dateTime(trip.getActualReturnAt()));
        vo.setDepartureLocationId(ValueFormats.id(trip.getDepartureLocationId()));
        vo.setReturnLocationId(ValueFormats.id(trip.getReturnLocationId()));
        vo.setDepartureMileage(ValueFormats.decimal(trip.getDepartureMileage()));
        vo.setReturnMileage(ValueFormats.decimal(trip.getReturnMileage()));
        vo.setMileageDistance(ValueFormats.decimal(trip.getMileageDistance()));
        vo.setDepartureOperatingHours(ValueFormats.decimal(trip.getDepartureOperatingHours()));
        vo.setReturnOperatingHours(ValueFormats.decimal(trip.getReturnOperatingHours()));
        vo.setOperatingHoursUsed(ValueFormats.decimal(trip.getOperatingHoursUsed()));
        vo.setDepartureOperator(ValueFormats.id(trip.getDepartureOperator()));
        vo.setReturnOperator(ValueFormats.id(trip.getReturnOperator()));
        vo.setDepartureRemark(trip.getDepartureRemark());
        vo.setReturnRemark(trip.getReturnRemark());
        vo.setAbnormalFlag(trip.getAbnormalFlag());
        vo.setAbnormalDescription(trip.getAbnormalDescription());
        vo.setVersion(trip.getVersion());
        vo.setCreatedAt(ValueFormats.dateTime(trip.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(trip.getUpdatedAt()));
    }

    private VehicleTripStopVO toStopVO(VehicleTripStop stop) {
        VehicleTripStopVO vo = new VehicleTripStopVO();
        vo.setId(ValueFormats.id(stop.getId()));
        vo.setTripId(ValueFormats.id(stop.getTripId()));
        vo.setStopSequence(stop.getStopSequence());
        vo.setStopType(stop.getStopType());
        vo.setLocationId(ValueFormats.id(stop.getLocationId()));
        vo.setAddressSnapshot(stop.getAddressSnapshot());
        vo.setPlannedArrivalAt(ValueFormats.dateTime(stop.getPlannedArrivalAt()));
        vo.setActualArrivalAt(ValueFormats.dateTime(stop.getActualArrivalAt()));
        vo.setPlannedDepartureAt(ValueFormats.dateTime(stop.getPlannedDepartureAt()));
        vo.setActualDepartureAt(ValueFormats.dateTime(stop.getActualDepartureAt()));
        vo.setStopDescription(stop.getStopDescription());
        vo.setCreatedAt(ValueFormats.dateTime(stop.getCreatedAt()));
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
