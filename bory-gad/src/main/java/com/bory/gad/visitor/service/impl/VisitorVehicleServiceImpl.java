package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.visitor.domain.VisitorCheckin;
import com.bory.gad.visitor.domain.VisitorParkingRecord;
import com.bory.gad.visitor.domain.VisitorVehicle;
import com.bory.gad.visitor.dto.VehicleParkingRequest;
import com.bory.gad.visitor.dto.VehicleQuery;
import com.bory.gad.visitor.dto.VehicleRequest;
import com.bory.gad.visitor.mapper.VisitorCheckinMapper;
import com.bory.gad.visitor.mapper.VisitorParkingRecordMapper;
import com.bory.gad.visitor.mapper.VisitorVehicleMapper;
import com.bory.gad.visitor.service.VisitorVehicleService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorDateTimes;
import com.bory.gad.visitor.support.VisitorIdentityCrypto;
import com.bory.gad.visitor.vo.ParkingRecordVO;
import com.bory.gad.visitor.vo.VehicleVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 访客车辆登记、进出场与停车登记（GAD-05 05.9）。
 *
 * <p>状态机：REGISTERED → ENTERED → PARKED → EXITED（异常可标 ABNORMAL）。
 * 停车为追加式明细，离场时把 PARKED 记录置为 DEPARTED。
 */
@Service
public class VisitorVehicleServiceImpl implements VisitorVehicleService {

    private static final String BIZ = "GAD_VISITOR_VEHICLE";

    private static final String IDEM_CREATE = "VISITOR_VEHICLE_CREATE";

    private static final String LABEL = "访客车辆";

    private static final int PAGE_MAX_SIZE = 200;

    private static final Set<String> RECORD_SOURCES = new HashSet<>(Arrays.asList(
            VisitorVehicle.SOURCE_MANUAL, VisitorVehicle.SOURCE_GATE_SYSTEM));

    private final VisitorVehicleMapper vehicleMapper;

    private final VisitorParkingRecordMapper parkingRecordMapper;

    private final VisitorCheckinMapper checkinMapper;

    private final CompanyScopeResolver companyScopeResolver;

    private final IdempotencyGuard idempotencyGuard;

    private final AuditTrail auditTrail;

    private final VisitorAuditSupport visitorAuditSupport;

    private final VisitorIdentityCrypto identityCrypto;

    public VisitorVehicleServiceImpl(VisitorVehicleMapper vehicleMapper,
                                     VisitorParkingRecordMapper parkingRecordMapper,
                                     VisitorCheckinMapper checkinMapper,
                                     CompanyScopeResolver companyScopeResolver,
                                     IdempotencyGuard idempotencyGuard,
                                     AuditTrail auditTrail,
                                     VisitorAuditSupport visitorAuditSupport,
                                     VisitorIdentityCrypto identityCrypto) {
        this.vehicleMapper = vehicleMapper;
        this.parkingRecordMapper = parkingRecordMapper;
        this.checkinMapper = checkinMapper;
        this.companyScopeResolver = companyScopeResolver;
        this.idempotencyGuard = idempotencyGuard;
        this.auditTrail = auditTrail;
        this.visitorAuditSupport = visitorAuditSupport;
        this.identityCrypto = identityCrypto;
    }

    // ------------------------------------------------------------ 读

    @Override
    public IPage<VehicleVO> page(VehicleQuery query) {
        Long companyId = query.getCompanyId();
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LambdaQueryWrapper<VisitorVehicle> wrapper = Wrappers.<VisitorVehicle>lambdaQuery()
                .eq(VisitorVehicle::getCompanyId, companyId)
                .eq(query.getCheckinId() != null, VisitorVehicle::getCheckinId, query.getCheckinId())
                .eq(StringUtils.hasText(query.getVehicleStatus()), VisitorVehicle::getVehicleStatus,
                        normalizeStatus(query.getVehicleStatus()));
        String keyword = query.getKeyword() == null ? null
                : query.getKeyword().trim().toUpperCase(Locale.ROOT);
        if (StringUtils.hasText(keyword)) {
            wrapper.like(VisitorVehicle::getVehiclePlate, keyword);
        }
        wrapper.orderByDesc(VisitorVehicle::getCreatedAt).orderByDesc(VisitorVehicle::getId);
        IPage<VisitorVehicle> result = vehicleMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Page<VehicleVO> out = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<VehicleVO> records = new ArrayList<>();
        for (VisitorVehicle row : result.getRecords()) {
            records.add(toVO(row, null));
        }
        out.setRecords(records);
        return out;
    }

    @Override
    public VehicleVO detail(Long companyId, Long id) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        VisitorVehicle current = require(companyId, id);
        List<VisitorParkingRecord> parkingRecords = parkingRecordMapper.selectList(
                Wrappers.<VisitorParkingRecord>lambdaQuery()
                        .eq(VisitorParkingRecord::getCompanyId, companyId)
                        .eq(VisitorParkingRecord::getVisitorVehicleId, id)
                        .orderByAsc(VisitorParkingRecord::getParkedAt)
                        .orderByAsc(VisitorParkingRecord::getId));
        List<ParkingRecordVO> recordVos = new ArrayList<>();
        for (VisitorParkingRecord record : parkingRecords) {
            recordVos.add(toParkingRecordVO(record));
        }
        return toVO(current, recordVos);
    }

    // ------------------------------------------------------------ 写

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long checkinId = ValueFormats.requireId(request.getCheckinId(), "到访登记");
        String vehiclePlate = ValueFormats.requireText(normalizePlate(request.getVehiclePlate()), "车牌号", 32);
        String vehicleType = ValueFormats.trimToNull(request.getVehicleType(), 24, "车辆类型");
        String vehicleBrand = ValueFormats.trimToNull(request.getVehicleBrand(), 64, "车辆品牌");
        String vehicleColor = ValueFormats.trimToNull(request.getVehicleColor(), 32, "车辆颜色");
        String driverName = ValueFormats.trimToNull(request.getDriverName(), 128, "驾驶员");
        String driverMobile = ValueFormats.trimToNull(request.getDriverMobile(), 64, "驾驶员电话");
        Integer parkingRequired = Boolean.TRUE.equals(request.getParkingRequired()) ? 1 : 0;
        Long parkingLocationId = request.getParkingLocationId();
        String parkingSpace = ValueFormats.trimToNull(request.getParkingSpace(), 64, "车位号");
        String recordSource = StringUtils.hasText(request.getRecordSource())
                ? request.getRecordSource().trim() : VisitorVehicle.SOURCE_MANUAL;
        if (!RECORD_SOURCES.contains(recordSource)) {
            throw new ServiceException("车辆记录来源只能为 MANUAL 或 GATE_SYSTEM");
        }
        String remark = ValueFormats.trimToNull(request.getRemark(), 500, "备注");

        String key = idempotencyGuard.requireKey(idempotencyKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(
                str(companyId), str(checkinId), vehiclePlate));
        Long replay = idempotencyGuard.findReplayResult(IDEM_CREATE, key, fingerprint);
        if (replay != null) {
            return replay;
        }
        VisitorCheckin checkin = checkinMapper.selectOne(Wrappers.<VisitorCheckin>lambdaQuery()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(VisitorCheckin::getId, checkinId));
        if (checkin == null) {
            throw new ServiceException("到访登记不存在");
        }
        if (!VisitorCheckin.STATUS_CHECKED_IN.equals(checkin.getStatus())
                && !VisitorCheckin.STATUS_IN_SITE.equals(checkin.getStatus())) {
            throw new ServiceException("当前到访状态不允许登记车辆");
        }

        LocalDateTime now = LocalDateTime.now();
        VisitorVehicle entity = new VisitorVehicle();
        entity.setCompanyId(companyId);
        entity.setCheckinId(checkinId);
        entity.setVehiclePlate(vehiclePlate);
        entity.setVehicleType(vehicleType);
        entity.setVehicleBrand(vehicleBrand);
        entity.setVehicleColor(vehicleColor);
        entity.setDriverName(driverName);
        entity.setDriverMobile(driverMobile);
        entity.setParkingRequired(parkingRequired);
        entity.setParkingLocationId(parkingLocationId);
        entity.setParkingSpace(parkingSpace);
        entity.setRecordSource(recordSource);
        entity.setVehicleStatus(VisitorVehicle.STATUS_REGISTERED);
        entity.setRemark(remark);
        entity.setCreatedBy(operator.getOperatorId());
        entity.setCreatedAt(now);
        entity.setUpdatedBy(operator.getOperatorId());
        entity.setUpdatedAt(now);
        entity.setVersionNo(1);
        entity.setDelFlag("0");
        vehicleMapper.insert(entity);
        visitorAuditSupport.logBusiness(companyId, BIZ, entity.getId(), "CREATE", null,
                snapshot(entity), null, operator);
        idempotencyGuard.record(IDEM_CREATE, key, fingerprint, entity.getId(), companyId,
                operator.getOperatorId());
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void entry(Long companyId, Long id, Integer version, String entryAt) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorVehicle current = require(companyId, id);
        if (!VisitorVehicle.STATUS_REGISTERED.equals(current.getVehicleStatus())) {
            throw new ServiceException("当前车辆状态不允许入场");
        }
        OptimisticLockUtils.requireVersion(version, LABEL);
        if (!version.equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        LocalDateTime actualEntryAt = VisitorDateTimes.orNow(entryAt, "入场时间");
        LocalDateTime now = LocalDateTime.now();
        int rows = vehicleMapper.update(null, Wrappers.<VisitorVehicle>lambdaUpdate()
                .eq(VisitorVehicle::getCompanyId, companyId)
                .eq(VisitorVehicle::getId, id)
                .eq(VisitorVehicle::getVersionNo, version)
                .eq(VisitorVehicle::getVehicleStatus, VisitorVehicle.STATUS_REGISTERED)
                .set(VisitorVehicle::getVehicleStatus, VisitorVehicle.STATUS_ENTERED)
                .set(VisitorVehicle::getEntryAt, actualEntryAt)
                .set(VisitorVehicle::getUpdatedBy, operator.getOperatorId())
                .set(VisitorVehicle::getUpdatedAt, now)
                .setSql("version_no = version_no + 1"));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, current.getVehicleStatus(),
                VisitorVehicle.STATUS_ENTERED, "ENTRY", operator, null);
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "UPDATE", snapshot(current),
                snapshot(require(companyId, id)), null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void exit(Long companyId, Long id, Integer version, String exitAt) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorVehicle current = require(companyId, id);
        if (!VisitorVehicle.STATUS_ENTERED.equals(current.getVehicleStatus())
                && !VisitorVehicle.STATUS_PARKED.equals(current.getVehicleStatus())) {
            throw new ServiceException("当前车辆状态不允许离场");
        }
        OptimisticLockUtils.requireVersion(version, LABEL);
        if (!version.equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        LocalDateTime actualExitAt = VisitorDateTimes.orNow(exitAt, "离场时间");
        LocalDateTime now = LocalDateTime.now();
        int rows = vehicleMapper.update(null, Wrappers.<VisitorVehicle>lambdaUpdate()
                .eq(VisitorVehicle::getCompanyId, companyId)
                .eq(VisitorVehicle::getId, id)
                .eq(VisitorVehicle::getVersionNo, version)
                .in(VisitorVehicle::getVehicleStatus, VisitorVehicle.STATUS_ENTERED,
                        VisitorVehicle.STATUS_PARKED)
                .set(VisitorVehicle::getVehicleStatus, VisitorVehicle.STATUS_EXITED)
                .set(VisitorVehicle::getExitAt, actualExitAt)
                .set(VisitorVehicle::getUpdatedBy, operator.getOperatorId())
                .set(VisitorVehicle::getUpdatedAt, now)
                .setSql("version_no = version_no + 1"));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        if (VisitorVehicle.STATUS_PARKED.equals(current.getVehicleStatus())) {
            parkingRecordMapper.update(null, Wrappers.<VisitorParkingRecord>lambdaUpdate()
                    .eq(VisitorParkingRecord::getCompanyId, companyId)
                    .eq(VisitorParkingRecord::getVisitorVehicleId, id)
                    .eq(VisitorParkingRecord::getParkingStatus, VisitorParkingRecord.STATUS_PARKED)
                    .set(VisitorParkingRecord::getParkingStatus, VisitorParkingRecord.STATUS_DEPARTED)
                    .set(VisitorParkingRecord::getDepartedAt, actualExitAt));
        }
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, current.getVehicleStatus(),
                VisitorVehicle.STATUS_EXITED, "EXIT", operator, null);
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "UPDATE", snapshot(current),
                snapshot(require(companyId, id)), null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void parking(Long id, VehicleParkingRequest request) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long vehicleId = ValueFormats.requireId(id, "车辆");
        VisitorVehicle current = require(companyId, vehicleId);
        if (!VisitorVehicle.STATUS_ENTERED.equals(current.getVehicleStatus())) {
            throw new ServiceException("车辆未入场，不能登记停车");
        }
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        if (!request.getVersion().equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        Long parkingLocationId = ValueFormats.requireId(request.getParkingLocationId(), "停车位置");
        String parkingSpace = ValueFormats.trimToNull(request.getParkingSpace(), 64, "车位号");
        LocalDateTime now = LocalDateTime.now();
        VisitorParkingRecord record = new VisitorParkingRecord();
        record.setCompanyId(companyId);
        record.setVisitorVehicleId(vehicleId);
        record.setParkingLocationId(parkingLocationId);
        record.setParkingSpace(parkingSpace);
        record.setParkedAt(now);
        record.setParkingStatus(VisitorParkingRecord.STATUS_PARKED);
        record.setRecordedBy(operator.getOperatorId());
        record.setCreatedAt(now);
        parkingRecordMapper.insert(record);
        int rows = vehicleMapper.update(null, Wrappers.<VisitorVehicle>lambdaUpdate()
                .eq(VisitorVehicle::getCompanyId, companyId)
                .eq(VisitorVehicle::getId, vehicleId)
                .eq(VisitorVehicle::getVersionNo, request.getVersion())
                .eq(VisitorVehicle::getVehicleStatus, VisitorVehicle.STATUS_ENTERED)
                .set(VisitorVehicle::getVehicleStatus, VisitorVehicle.STATUS_PARKED)
                .set(VisitorVehicle::getParkingLocationId, parkingLocationId)
                .set(VisitorVehicle::getParkingSpace, parkingSpace)
                .set(VisitorVehicle::getParkingRequired, 1)
                .set(VisitorVehicle::getUpdatedBy, operator.getOperatorId())
                .set(VisitorVehicle::getUpdatedAt, now)
                .setSql("version_no = version_no + 1"));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        visitorAuditSupport.logBusiness(companyId, BIZ, vehicleId, "UPDATE", snapshot(current),
                snapshot(require(companyId, vehicleId)), null, operator);
    }

    // ------------------------------------------------------------ 内部

    private VisitorVehicle require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或车辆ID");
        }
        VisitorVehicle current = vehicleMapper.selectOne(Wrappers.<VisitorVehicle>lambdaQuery()
                .eq(VisitorVehicle::getCompanyId, companyId)
                .eq(VisitorVehicle::getId, id));
        if (current == null) {
            throw new ServiceException("访客车辆不存在或无权访问");
        }
        return current;
    }

    private static String normalizePlate(String value) {
        if (value == null) {
            return null;
        }
        return value.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    private static String normalizeStatus(String value) {
        return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    private Map<String, Object> snapshot(VisitorVehicle e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", ValueFormats.id(e.getId()));
        map.put("companyId", ValueFormats.id(e.getCompanyId()));
        map.put("checkinId", ValueFormats.id(e.getCheckinId()));
        map.put("vehiclePlate", e.getVehiclePlate());
        map.put("vehicleType", e.getVehicleType());
        map.put("vehicleBrand", e.getVehicleBrand());
        map.put("vehicleColor", e.getVehicleColor());
        map.put("driverName", e.getDriverName());
        map.put("driverMobile", identityCrypto.maskMobile(e.getDriverMobile()));
        map.put("parkingRequired", e.getParkingRequired());
        map.put("parkingLocationId", ValueFormats.id(e.getParkingLocationId()));
        map.put("parkingSpace", e.getParkingSpace());
        map.put("entryAt", ValueFormats.dateTime(e.getEntryAt()));
        map.put("exitAt", ValueFormats.dateTime(e.getExitAt()));
        map.put("recordSource", e.getRecordSource());
        map.put("vehicleStatus", e.getVehicleStatus());
        map.put("remark", e.getRemark());
        map.put("versionNo", e.getVersionNo());
        return map;
    }

    private VehicleVO toVO(VisitorVehicle e, List<ParkingRecordVO> parkingRecords) {
        VehicleVO vo = new VehicleVO();
        vo.setId(ValueFormats.id(e.getId()));
        vo.setCompanyId(ValueFormats.id(e.getCompanyId()));
        vo.setCheckinId(ValueFormats.id(e.getCheckinId()));
        vo.setVehiclePlate(e.getVehiclePlate());
        vo.setVehicleType(e.getVehicleType());
        vo.setVehicleBrand(e.getVehicleBrand());
        vo.setVehicleColor(e.getVehicleColor());
        vo.setDriverName(e.getDriverName());
        vo.setDriverMobile(identityCrypto.maskMobile(e.getDriverMobile()));
        vo.setParkingRequired(e.getParkingRequired() != null && e.getParkingRequired() == 1);
        vo.setParkingLocationId(ValueFormats.id(e.getParkingLocationId()));
        vo.setParkingSpace(e.getParkingSpace());
        vo.setEntryAt(ValueFormats.dateTime(e.getEntryAt()));
        vo.setExitAt(ValueFormats.dateTime(e.getExitAt()));
        vo.setRecordSource(e.getRecordSource());
        vo.setVehicleStatus(e.getVehicleStatus());
        vo.setRemark(e.getRemark());
        vo.setCreatedBy(ValueFormats.id(e.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(e.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(e.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(e.getUpdatedAt()));
        vo.setVersion(e.getVersionNo());
        vo.setParkingRecords(parkingRecords);
        return vo;
    }

    private static ParkingRecordVO toParkingRecordVO(VisitorParkingRecord e) {
        ParkingRecordVO vo = new ParkingRecordVO();
        vo.setId(ValueFormats.id(e.getId()));
        vo.setVisitorVehicleId(ValueFormats.id(e.getVisitorVehicleId()));
        vo.setParkingLocationId(ValueFormats.id(e.getParkingLocationId()));
        vo.setParkingSpace(e.getParkingSpace());
        vo.setParkedAt(ValueFormats.dateTime(e.getParkedAt()));
        vo.setDepartedAt(ValueFormats.dateTime(e.getDepartedAt()));
        vo.setParkingStatus(e.getParkingStatus());
        vo.setRecordedBy(ValueFormats.id(e.getRecordedBy()));
        vo.setRemark(e.getRemark());
        return vo;
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }
}
