package com.bory.gad.dorm.daily.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.daily.constants.DormDailyConstants;
import com.bory.gad.dorm.daily.domain.DormCommonAreaUsage;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageActionRequest;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageCompleteRequest;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageQuery;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageStartRequest;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageUpsertRequest;
import com.bory.gad.dorm.daily.mapper.DormCommonAreaUsageMapper;
import com.bory.gad.dorm.daily.service.IDormCommonAreaUsageService;
import com.bory.gad.dorm.daily.vo.DormCommonAreaUsageVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 宿舍公共区域使用记录编排。
 *
 * <p>状态机：SUBMITTED→CONFIRMED→IN_USE→COMPLETED；
 * SUBMITTED/CONFIRMED 可拒绝或取消（IN_USE 不可取消）；COMPLETED/REJECTED/CANCELLED 为终态。
 * 仅 SUBMITTED 可编辑；同时段同地点存在 SUBMITTED/CONFIRMED/IN_USE 记录即冲突；确认人不得为申请人。
 */
@Service
public class DormCommonAreaUsageServiceImpl implements IDormCommonAreaUsageService {

    private static final String BIZ = DormDailyConstants.BIZ_COMMON_AREA;

    private final DormCommonAreaUsageTxService txService;

    private final DormCommonAreaUsageMapper usageMapper;

    private final DormBuildingMapper buildingMapper;

    private final IdempotencyGuard idempotencyGuard;


    public DormCommonAreaUsageServiceImpl(DormCommonAreaUsageTxService txService,
                                          DormCommonAreaUsageMapper usageMapper,
                                          DormBuildingMapper buildingMapper,
                                          IdempotencyGuard idempotencyGuard) {
        this.txService = txService;
        this.usageMapper = usageMapper;
        this.buildingMapper = buildingMapper;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Override
    public IPage<DormCommonAreaUsageVO> page(DormCommonAreaUsageQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        long pageNum = DormDailySupport.pageNum(query.getPageNum());
        long pageSize = DormDailySupport.pageSize(query.getPageSize());
        Page<DormCommonAreaUsage> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormCommonAreaUsage>lambdaQuery()
                .eq(query.getBuildingId() != null, DormCommonAreaUsage::getBuildingId, query.getBuildingId())
                .eq(query.getLocationId() != null, DormCommonAreaUsage::getLocationId, query.getLocationId())
                .eq(query.getApplicantEmployeeId() != null, DormCommonAreaUsage::getApplicantEmployeeId,
                        query.getApplicantEmployeeId())
                .eq(StringUtils.hasText(query.getStatus()), DormCommonAreaUsage::getStatus,
                        DormDailySupport.normalizeOptionalOrNull(query.getStatus(),
                                DormDailyConstants.AREA_STATUSES, "公共区域使用状态"))
                .ge(query.getPlannedStartFrom() != null, DormCommonAreaUsage::getPlannedStartAt,
                        query.getPlannedStartFrom())
                .le(query.getPlannedStartTo() != null, DormCommonAreaUsage::getPlannedStartAt,
                        query.getPlannedStartTo())
                .ge(query.getPlannedEndFrom() != null, DormCommonAreaUsage::getPlannedEndAt,
                        query.getPlannedEndFrom())
                .le(query.getPlannedEndTo() != null, DormCommonAreaUsage::getPlannedEndAt,
                        query.getPlannedEndTo());
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormCommonAreaUsage::getUsageNo, keyword)
                    .or().like(DormCommonAreaUsage::getAreaName, keyword));
        }
        wrapper.orderByDesc(DormCommonAreaUsage::getPlannedStartAt)
                .orderByDesc(DormCommonAreaUsage::getId);
        IPage<DormCommonAreaUsage> source = usageMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormCommonAreaUsageVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormCommonAreaUsage> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormCommonAreaUsageVO detail( Long id) {
        Long usageId = ValueFormats.requireId(id, "公共区域使用记录ID");
        return toVO(requireAccessible( usageId));
    }

    @Override
    public String create(DormCommonAreaUsageUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        DormDailySupport.rejectManualNumber(request.getUsageNo(), "公共区域使用编号");
        Fields fields = normalizeFields(request);
        String reason = DormDailySupport.reasonOrDefault(request.getReason(),
                DormDailyConstants.DEFAULT_AREA_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormDailyConstants.ACTION_CREATE, null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        validateBuilding( fields.buildingId);
        checkAreaConflict( fields.locationId, fields.plannedStartAt, fields.plannedEndAt, null);

        DormCommonAreaUsage usage = new DormCommonAreaUsage();
        applyFields(usage, fields);
        Long id = txService.create(usage, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    @Override
    public void update(Long id, DormCommonAreaUsageUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long usageId = ValueFormats.requireId(id, "公共区域使用记录ID");
        DormDailySupport.rejectManualNumber(request.getUsageNo(), "公共区域使用编号");
        Fields fields = normalizeFields(request);
        String reason = DormDailySupport.reasonOrDefault(request.getReason(),
                DormDailyConstants.DEFAULT_AREA_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormDailyConstants.ACTION_UPDATE, usageId, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormCommonAreaUsage current = requireAccessible( usageId);
        if (!DormDailyConstants.isAreaEditable(current.getStatus())) {
            throw new ServiceException("仅已提交(SUBMITTED)状态的公共区域使用记录可修改");
        }
        validateBuilding( fields.buildingId);
        checkAreaConflict( fields.locationId, fields.plannedStartAt, fields.plannedEndAt,
                current.getId());
        DormCommonAreaUsage patch = copyUsage(current);
        applyFields(patch, fields);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void confirm( Long id, DormCommonAreaUsageActionRequest request, String rawKey) {
        DormCommonAreaUsageActionRequest req = request == null
                ? new DormCommonAreaUsageActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long usageId = ValueFormats.requireId(id, "公共区域使用记录ID");
        String reason = DormDailySupport.reasonOrDefault(req.getReason(),
                DormDailyConstants.DEFAULT_AREA_CONFIRM_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormDailyConstants.ACTION_CONFIRM, DormDailySupport.str(usageId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormCommonAreaUsage current = requireAccessible( usageId);
        if (DormDailyConstants.AREA_STATUS_CONFIRMED.equals(current.getStatus())) {
            throw new ServiceException("公共区域使用记录已确认，不允许重复确认");
        }
        if (!DormDailyConstants.AREA_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交(SUBMITTED)状态的公共区域使用记录可确认");
        }
        Long operatorId = operator.getOperatorId();
        if (operatorId.equals(current.getApplicantEmployeeId())) {
            throw new ServiceException("确认人不得为申请人");
        }
        checkAreaConflict( current.getLocationId(), current.getPlannedStartAt(),
                current.getPlannedEndAt(), current.getId());
        DormCommonAreaUsage patch = copyUsage(current);
        patch.setConfirmedBy(operatorId);
        patch.setConfirmedAt(LocalDateTime.now());
        txService.confirm(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void reject( Long id, DormCommonAreaUsageActionRequest request, String rawKey) {
        DormCommonAreaUsageActionRequest req = request == null
                ? new DormCommonAreaUsageActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long usageId = ValueFormats.requireId(id, "公共区域使用记录ID");
        String reason = DormDailySupport.reasonOrDefault(req.getReason(),
                DormDailyConstants.DEFAULT_AREA_REJECT_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormDailyConstants.ACTION_REJECT, DormDailySupport.str(usageId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormCommonAreaUsage current = requireAccessible( usageId);
        if (DormDailyConstants.AREA_STATUS_REJECTED.equals(current.getStatus())) {
            throw new ServiceException("公共区域使用记录已拒绝，不允许重复拒绝");
        }
        if (!DormDailyConstants.canTransitArea(current.getStatus(), DormDailyConstants.AREA_STATUS_REJECTED)) {
            throw new ServiceException("当前状态不允许拒绝公共区域使用记录");
        }
        txService.reject(current, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel( Long id, DormCommonAreaUsageActionRequest request, String rawKey) {
        DormCommonAreaUsageActionRequest req = request == null
                ? new DormCommonAreaUsageActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long usageId = ValueFormats.requireId(id, "公共区域使用记录ID");
        String reason = DormDailySupport.reasonOrDefault(req.getReason(),
                DormDailyConstants.DEFAULT_AREA_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormDailyConstants.ACTION_CANCEL, DormDailySupport.str(usageId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormCommonAreaUsage current = requireAccessible( usageId);
        if (DormDailyConstants.AREA_STATUS_CANCELLED.equals(current.getStatus())) {
            throw new ServiceException("公共区域使用记录已取消，不允许重复取消");
        }
        if (DormDailyConstants.AREA_STATUS_IN_USE.equals(current.getStatus())) {
            throw new ServiceException("使用中(IN_USE)的公共区域使用记录不允许取消");
        }
        if (!DormDailyConstants.canTransitArea(current.getStatus(), DormDailyConstants.AREA_STATUS_CANCELLED)) {
            throw new ServiceException("当前状态不允许取消公共区域使用记录");
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    @Override
    public void start( Long id, DormCommonAreaUsageStartRequest request, String rawKey) {
        DormCommonAreaUsageStartRequest req = request == null
                ? new DormCommonAreaUsageStartRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long usageId = ValueFormats.requireId(id, "公共区域使用记录ID");
        LocalDateTime actualStartAt = req.getActualStartAt() == null
                ? LocalDateTime.now() : req.getActualStartAt();
        String reason = DormDailySupport.reasonOrDefault(req.getReason(),
                DormDailyConstants.DEFAULT_AREA_START_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormDailyConstants.ACTION_START, DormDailySupport.str(usageId),
                DormDailySupport.dateTime(actualStartAt), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormCommonAreaUsage current = requireAccessible( usageId);
        if (DormDailyConstants.AREA_STATUS_IN_USE.equals(current.getStatus())) {
            throw new ServiceException("公共区域使用记录已开始使用，不允许重复开始");
        }
        if (!DormDailyConstants.AREA_STATUS_CONFIRMED.equals(current.getStatus())) {
            throw new ServiceException("仅已确认(CONFIRMED)状态的公共区域使用记录可开始使用");
        }
        DormCommonAreaUsage patch = copyUsage(current);
        patch.setActualStartAt(actualStartAt);
        txService.start(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void complete( Long id, DormCommonAreaUsageCompleteRequest request, String rawKey) {
        DormCommonAreaUsageCompleteRequest req = request == null
                ? new DormCommonAreaUsageCompleteRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long usageId = ValueFormats.requireId(id, "公共区域使用记录ID");
        LocalDateTime actualEndAt = req.getActualEndAt() == null
                ? LocalDateTime.now() : req.getActualEndAt();
        String reason = DormDailySupport.reasonOrDefault(req.getReason(),
                DormDailyConstants.DEFAULT_AREA_COMPLETE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormDailyConstants.ACTION_COMPLETE, DormDailySupport.str(usageId),
                DormDailySupport.dateTime(actualEndAt), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormCommonAreaUsage current = requireAccessible( usageId);
        if (DormDailyConstants.AREA_STATUS_COMPLETED.equals(current.getStatus())) {
            throw new ServiceException("公共区域使用记录已完成，不允许重复完成");
        }
        if (!DormDailyConstants.AREA_STATUS_IN_USE.equals(current.getStatus())) {
            throw new ServiceException("仅使用中(IN_USE)状态的公共区域使用记录可完成使用");
        }
        if (current.getActualStartAt() != null && actualEndAt.isBefore(current.getActualStartAt())) {
            throw new ServiceException("实际结束时间不得早于实际开始时间");
        }
        DormCommonAreaUsage patch = copyUsage(current);
        patch.setActualEndAt(actualEndAt);
        txService.complete(current, patch, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormCommonAreaUsage requireAccessible( Long usageId) {
        DormCommonAreaUsage usage = usageMapper.selectById(usageId);
        if (usage == null) {
            throw new ServiceException("公共区域使用记录不存在或无权访问");
        }
        return usage;
    }

    private void validateBuilding( Long buildingId) {
        DormBuilding building = buildingMapper.selectById(buildingId);
        if (building == null) {
            throw new ServiceException("楼栋不存在或无权访问");
        }
    }

    /**
     * 时段冲突判定：同一 location_id 且状态为 SUBMITTED/CONFIRMED/IN_USE 的记录中，
     * 存在 planned_start_at &lt; 新结束 且 planned_end_at &gt; 新开始 即视为冲突；编辑/确认时排除自身。
     */
    private void checkAreaConflict( Long locationId, LocalDateTime plannedStartAt,
                                   LocalDateTime plannedEndAt, Long excludeId) {
        Long count = usageMapper.selectCount(Wrappers.<DormCommonAreaUsage>lambdaQuery()
                .eq(DormCommonAreaUsage::getLocationId, locationId)
                .in(DormCommonAreaUsage::getStatus, DormDailyConstants.AREA_CONFLICT_STATUSES)
                .ne(excludeId != null, DormCommonAreaUsage::getId, excludeId)
                .lt(DormCommonAreaUsage::getPlannedStartAt, plannedEndAt)
                .gt(DormCommonAreaUsage::getPlannedEndAt, plannedStartAt));
        if (count != null && count > 0L) {
            throw new ServiceException("该公共区域在所选时段已被占用");
        }
    }

    private static Fields normalizeFields(DormCommonAreaUsageUpsertRequest request) {
        Fields fields = new Fields();
        fields.buildingId = ValueFormats.requireId(request.getBuildingId(), "楼栋ID");
        fields.locationId = ValueFormats.requireId(request.getLocationId(), "公共区域位置ID");
        fields.areaName = ValueFormats.requireText(request.getAreaName(), "公共区域名称",
                DormDailyConstants.AREA_NAME_MAX_LEN);
        fields.applicantEmployeeId = ValueFormats.requireId(request.getApplicantEmployeeId(), "申请人员工ID");
        if (request.getPlannedStartAt() == null) {
            throw new ServiceException("计划开始时间不能为空");
        }
        if (request.getPlannedEndAt() == null) {
            throw new ServiceException("计划结束时间不能为空");
        }
        if (!request.getPlannedStartAt().isBefore(request.getPlannedEndAt())) {
            throw new ServiceException("计划开始时间必须早于计划结束时间");
        }
        fields.plannedStartAt = request.getPlannedStartAt();
        fields.plannedEndAt = request.getPlannedEndAt();
        fields.usagePurpose = ValueFormats.trimToNull(request.getUsagePurpose(),
                DormDailyConstants.USAGE_PURPOSE_MAX_LEN, "使用用途");
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                DormDailyConstants.REMARK_MAX_LEN, "备注");
        return fields;
    }

    private static void applyFields(DormCommonAreaUsage entity, Fields fields) {
        entity.setBuildingId(fields.buildingId);
        entity.setLocationId(fields.locationId);
        entity.setAreaName(fields.areaName);
        entity.setApplicantEmployeeId(fields.applicantEmployeeId);
        entity.setPlannedStartAt(fields.plannedStartAt);
        entity.setPlannedEndAt(fields.plannedEndAt);
        entity.setUsagePurpose(fields.usagePurpose);
        entity.setRemark(fields.remark);
    }

    private static DormCommonAreaUsage copyUsage(DormCommonAreaUsage source) {
        DormCommonAreaUsage copy = new DormCommonAreaUsage();
        copy.setId(source.getId());
        copy.setUsageNo(source.getUsageNo());
        copy.setBuildingId(source.getBuildingId());
        copy.setLocationId(source.getLocationId());
        copy.setAreaName(source.getAreaName());
        copy.setApplicantEmployeeId(source.getApplicantEmployeeId());
        copy.setPlannedStartAt(source.getPlannedStartAt());
        copy.setPlannedEndAt(source.getPlannedEndAt());
        copy.setActualStartAt(source.getActualStartAt());
        copy.setActualEndAt(source.getActualEndAt());
        copy.setUsagePurpose(source.getUsagePurpose());
        copy.setStatus(source.getStatus());
        copy.setConfirmedBy(source.getConfirmedBy());
        copy.setConfirmedAt(source.getConfirmedAt());
        copy.setRemark(source.getRemark());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    private static String fingerprint(String action, Long usageId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, DormDailySupport.str(usageId),
                DormDailySupport.str(fields.buildingId), DormDailySupport.str(fields.locationId),
                fields.areaName, DormDailySupport.str(fields.applicantEmployeeId),
                DormDailySupport.dateTime(fields.plannedStartAt),
                DormDailySupport.dateTime(fields.plannedEndAt),
                fields.usagePurpose, fields.remark, reason));
    }

    private DormCommonAreaUsageVO toVO(DormCommonAreaUsage usage) {
        DormCommonAreaUsageVO vo = new DormCommonAreaUsageVO();
        vo.setId(ValueFormats.id(usage.getId()));
        vo.setUsageNo(usage.getUsageNo());
        vo.setBuildingId(ValueFormats.id(usage.getBuildingId()));
        vo.setLocationId(ValueFormats.id(usage.getLocationId()));
        vo.setAreaName(usage.getAreaName());
        vo.setApplicantEmployeeId(ValueFormats.id(usage.getApplicantEmployeeId()));
        vo.setPlannedStartAt(ValueFormats.dateTime(usage.getPlannedStartAt()));
        vo.setPlannedEndAt(ValueFormats.dateTime(usage.getPlannedEndAt()));
        vo.setActualStartAt(ValueFormats.dateTime(usage.getActualStartAt()));
        vo.setActualEndAt(ValueFormats.dateTime(usage.getActualEndAt()));
        vo.setUsagePurpose(usage.getUsagePurpose());
        vo.setStatus(usage.getStatus());
        vo.setConfirmedBy(ValueFormats.id(usage.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(usage.getConfirmedAt()));
        vo.setRemark(usage.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(usage.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(usage.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long buildingId;
        private Long locationId;
        private String areaName;
        private Long applicantEmployeeId;
        private LocalDateTime plannedStartAt;
        private LocalDateTime plannedEndAt;
        private String usagePurpose;
        private String remark;
    }
}
