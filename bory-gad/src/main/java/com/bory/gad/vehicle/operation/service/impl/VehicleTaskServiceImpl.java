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
import com.bory.gad.vehicle.operation.constants.VehicleTaskConstants;
import com.bory.gad.vehicle.operation.domain.VehicleTask;
import com.bory.gad.vehicle.operation.dto.VehicleTaskAssignRequest;
import com.bory.gad.vehicle.operation.dto.VehicleTaskQuery;
import com.bory.gad.vehicle.operation.dto.VehicleTaskUpsertRequest;
import com.bory.gad.vehicle.operation.service.IVehicleTaskService;
import com.bory.gad.vehicle.operation.vo.VehicleTaskVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 车辆任务编排（gad_vehicle_task）。
 *
 * <p>状态流转：REGISTERED（登记，requested_by/requested_at 后端固定）→ ASSIGNED（指派车辆/驾驶员）
 * → IN_PROGRESS（开始）→ COMPLETED（完成，记录 confirmed_by/confirmed_at）；
 * REGISTERED/ASSIGNED → CANCELLED。仅 REGISTERED 可修改。
 */
@Service
public class VehicleTaskServiceImpl implements IVehicleTaskService {

    private static final String BIZ = VehicleTaskTxService.BIZ;

    private final VehicleTaskTxService txService;

    private final VehicleMapper vehicleMapper;

    private final VehicleDriverMapper vehicleDriverMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public VehicleTaskServiceImpl(VehicleTaskTxService txService,
                                  VehicleMapper vehicleMapper,
                                  VehicleDriverMapper vehicleDriverMapper,
                                  IdempotencyGuard idempotencyGuard,
                                  CompanyScopeResolver companyScopeResolver,
                                  BusinessNumberGenerator numberGenerator) {
        this.txService = txService;
        this.vehicleMapper = vehicleMapper;
        this.vehicleDriverMapper = vehicleDriverMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleTaskVO> page(VehicleTaskQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleTask> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleTask>lambdaQuery()
                .eq(VehicleTask::getCompanyId, companyId)
                .eq(query.getSiteId() != null, VehicleTask::getSiteId, query.getSiteId())
                .eq(query.getVehicleId() != null, VehicleTask::getVehicleId, query.getVehicleId())
                .eq(query.getDriverId() != null, VehicleTask::getDriverId, query.getDriverId())
                .eq(StringUtils.hasText(query.getTaskType()), VehicleTask::getTaskType,
                        upperOrNull(query.getTaskType()))
                .eq(StringUtils.hasText(query.getTaskStatus()), VehicleTask::getTaskStatus,
                        upperOrNull(query.getTaskStatus()))
                .orderByDesc(VehicleTask::getCreatedAt)
                .orderByDesc(VehicleTask::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(VehicleTask::getTaskNo, kw).or()
                    .like(VehicleTask::getTaskName, kw));
        }
        IPage<VehicleTask> source = txService.selectPage(page, wrapper);
        Page<VehicleTaskVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleTaskVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireTask(company, id));
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(VehicleTaskUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(VehicleTaskConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        VehicleTask task = new VehicleTask();
        task.setCompanyId(companyId);
        applyTaskFields(companyId, task, request);
        task.setTaskStatus(VehicleTaskConstants.STATUS_REGISTERED);
        task.setRequestedBy(operator.getOperatorId());
        task.setRequestedAt(LocalDateTime.now());
        task.setTaskNo(numberGenerator.next(VehicleTaskConstants.NUMBER_TASK, null));
        return String.valueOf(txService.create(task, operator, key, fingerprint));
    }

    @Override
    public void update(VehicleTaskUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少车辆任务ID");
        }
        String fingerprint = upsertFingerprint(VehicleTaskConstants.ACTION_UPDATE, companyId,
                request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleTask current = requireTask(companyId, request.getId());
        if (!VehicleTaskConstants.STATUS_REGISTERED.equals(current.getTaskStatus())) {
            throw new ServiceException("仅已登记状态的车辆任务可修改，当前状态：" + current.getTaskStatus());
        }
        VehicleTask patch = new VehicleTask();
        patch.setId(current.getId());
        applyTaskFields(companyId, patch, request);
        txService.updateRegistered(companyId, current, patch, operator, key, fingerprint);
    }

    private void applyTaskFields(Long companyId, VehicleTask target, VehicleTaskUpsertRequest request) {
        target.setSiteId(ValueFormats.requireId(request.getSiteId(), "站点ID"));
        target.setTaskType(normalizeTaskType(request.getTaskType()));
        target.setTaskName(ValueFormats.requireText(request.getTaskName(), "任务名称", 128));
        target.setTaskDescription(ValueFormats.trimToNull(request.getTaskDescription(), 2000, "任务描述"));
        if (request.getVehicleId() != null) {
            requireUsableVehicle(companyId, request.getVehicleId());
            target.setVehicleId(request.getVehicleId());
        } else {
            target.setVehicleId(null);
        }
        if (request.getDriverId() != null) {
            requireActiveDriver(companyId, request.getDriverId());
            target.setDriverId(request.getDriverId());
        } else {
            target.setDriverId(null);
        }
        LocalDateTime plannedStartAt = request.getPlannedStartAt();
        LocalDateTime plannedEndAt = request.getPlannedEndAt();
        if (plannedStartAt != null && plannedEndAt != null && !plannedEndAt.isAfter(plannedStartAt)) {
            throw new ServiceException("计划结束时间必须晚于计划开始时间");
        }
        target.setPlannedStartAt(plannedStartAt);
        target.setPlannedEndAt(plannedEndAt);
        target.setStartLocationId(request.getStartLocationId());
        target.setEndLocationId(request.getEndLocationId());
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void assign(Long companyIdRaw, Long id, VehicleTaskAssignRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long taskId = ValueFormats.requireId(id, "车辆任务ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Long vehicleId = ValueFormats.requireId(request.getVehicleId(), "车辆ID");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleTaskConstants.ACTION_ASSIGN,
                str(companyId), str(taskId), str(vehicleId), str(request.getDriverId())));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleTask current = requireTask(companyId, taskId);
        if (!VehicleTaskConstants.STATUS_REGISTERED.equals(current.getTaskStatus())) {
            throw new ServiceException("仅已登记状态的车辆任务可指派，当前状态：" + current.getTaskStatus());
        }
        requireUsableVehicle(companyId, vehicleId);
        if (request.getDriverId() != null) {
            requireActiveDriver(companyId, request.getDriverId());
        }
        txService.assign(companyId, taskId, vehicleId, request.getDriverId(), operator, key, fingerprint);
    }

    @Override
    public void start(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long taskId = ValueFormats.requireId(id, "车辆任务ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleTaskConstants.ACTION_START,
                str(companyId), str(taskId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleTask current = requireTask(companyId, taskId);
        if (!VehicleTaskConstants.STATUS_ASSIGNED.equals(current.getTaskStatus())) {
            throw new ServiceException("仅已指派的车辆任务可开始，当前状态：" + current.getTaskStatus());
        }
        VehicleTask patch = new VehicleTask();
        patch.setTaskStatus(VehicleTaskConstants.STATUS_IN_PROGRESS);
        txService.transition(companyId, taskId, VehicleTaskConstants.STATUS_ASSIGNED, patch,
                VehicleTaskConstants.ACTION_START, null, operator, key, fingerprint);
    }

    @Override
    public void complete(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long taskId = ValueFormats.requireId(id, "车辆任务ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleTaskConstants.ACTION_COMPLETE,
                str(companyId), str(taskId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleTask current = requireTask(companyId, taskId);
        if (!VehicleTaskConstants.STATUS_IN_PROGRESS.equals(current.getTaskStatus())) {
            throw new ServiceException("仅执行中的车辆任务可完成，当前状态：" + current.getTaskStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        VehicleTask patch = new VehicleTask();
        patch.setTaskStatus(VehicleTaskConstants.STATUS_COMPLETED);
        patch.setConfirmedBy(operator.getOperatorId());
        patch.setConfirmedAt(now);
        txService.transition(companyId, taskId, VehicleTaskConstants.STATUS_IN_PROGRESS, patch,
                VehicleTaskConstants.ACTION_COMPLETE, null, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long taskId = ValueFormats.requireId(id, "车辆任务ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleTaskConstants.ACTION_CANCEL,
                str(companyId), str(taskId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleTask current = requireTask(companyId, taskId);
        if (!VehicleTaskConstants.CANCELLABLE_STATUSES.contains(current.getTaskStatus())) {
            throw new ServiceException("当前状态不可取消，当前状态：" + current.getTaskStatus());
        }
        VehicleTask patch = new VehicleTask();
        patch.setTaskStatus(VehicleTaskConstants.STATUS_CANCELLED);
        txService.transition(companyId, taskId, current.getTaskStatus(), patch,
                VehicleTaskConstants.ACTION_CANCEL, null, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部方法

    private VehicleTask requireTask(Long companyId, Long id) {
        Long taskId = ValueFormats.requireId(id, "车辆任务ID");
        VehicleTask task = txService.selectInCompany(companyId, taskId);
        if (task == null) {
            throw new ServiceException("车辆任务不存在或无权访问");
        }
        return task;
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
            throw new ServiceException("车辆已报废，不能指派任务");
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

    private String upsertFingerprint(String action, Long companyId, Long id, VehicleTaskUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getSiteId()), trim(request.getTaskType()), trim(request.getTaskName()),
                trim(request.getTaskDescription()), str(request.getVehicleId()), str(request.getDriverId()),
                str(request.getPlannedStartAt()), str(request.getPlannedEndAt()),
                str(request.getStartLocationId()), str(request.getEndLocationId()), trim(request.getRemark())));
    }

    private static String normalizeTaskType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("任务类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleTaskConstants.TASK_TYPES.contains(normalized)) {
            throw new ServiceException("任务类型不正确，仅支持 LOGISTICS/TRANSFER/PRODUCTION_SUPPORT/OTHER");
        }
        return normalized;
    }

    private VehicleTaskVO toVO(VehicleTask task) {
        VehicleTaskVO vo = new VehicleTaskVO();
        vo.setId(ValueFormats.id(task.getId()));
        vo.setCompanyId(ValueFormats.id(task.getCompanyId()));
        vo.setSiteId(ValueFormats.id(task.getSiteId()));
        vo.setTaskNo(task.getTaskNo());
        vo.setTaskType(task.getTaskType());
        vo.setTaskName(task.getTaskName());
        vo.setTaskDescription(task.getTaskDescription());
        vo.setVehicleId(ValueFormats.id(task.getVehicleId()));
        vo.setDriverId(ValueFormats.id(task.getDriverId()));
        vo.setRequestedBy(ValueFormats.id(task.getRequestedBy()));
        vo.setRequestedAt(ValueFormats.dateTime(task.getRequestedAt()));
        vo.setPlannedStartAt(ValueFormats.dateTime(task.getPlannedStartAt()));
        vo.setPlannedEndAt(ValueFormats.dateTime(task.getPlannedEndAt()));
        vo.setStartLocationId(ValueFormats.id(task.getStartLocationId()));
        vo.setEndLocationId(ValueFormats.id(task.getEndLocationId()));
        vo.setTaskStatus(task.getTaskStatus());
        vo.setConfirmedBy(ValueFormats.id(task.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(task.getConfirmedAt()));
        vo.setRemark(task.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(task.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(task.getUpdatedAt()));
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
