package com.bory.gad.dorm.inspection.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormFloor;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormFloorMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.inspection.constants.DormInspectionConstants;
import com.bory.gad.dorm.inspection.domain.DormInspectionPlan;
import com.bory.gad.dorm.inspection.dto.DormInspectionPlanQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionPlanStatusRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionPlanUpsertRequest;
import com.bory.gad.dorm.inspection.mapper.DormInspectionPlanMapper;
import com.bory.gad.dorm.inspection.service.IDormInspectionPlanService;
import com.bory.gad.dorm.inspection.vo.DormInspectionPlanVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 宿舍检查计划编排：按检查范围(BUILDING/FLOOR/ROOM/ALL)校验楼栋/楼层/房间归属；
 * 状态机 DRAFT→ACTIVE/CLOSED，ACTIVE↔SUSPENDED，DRAFT/ACTIVE/SUSPENDED→CLOSED，CLOSED 终态；
 * 非 CLOSED 状态可编辑基础信息，CLOSED 后禁止编辑与状态变更。
 */
@Service
public class DormInspectionPlanServiceImpl implements IDormInspectionPlanService {

    private static final String BIZ = DormInspectionConstants.BIZ_INSPECTION_PLAN;

    private final DormInspectionPlanTxService txService;

    private final DormInspectionPlanMapper planMapper;

    private final DormBuildingMapper buildingMapper;

    private final DormFloorMapper floorMapper;

    private final DormRoomMapper roomMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormInspectionPlanServiceImpl(DormInspectionPlanTxService txService,
                                         DormInspectionPlanMapper planMapper,
                                         DormBuildingMapper buildingMapper,
                                         DormFloorMapper floorMapper,
                                         DormRoomMapper roomMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.planMapper = planMapper;
        this.buildingMapper = buildingMapper;
        this.floorMapper = floorMapper;
        this.roomMapper = roomMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormInspectionPlanVO> page(DormInspectionPlanQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormInspectionSupport.requireCompany(query.getCompanyId());
        long pageNum = DormInspectionSupport.pageNum(query.getPageNum());
        long pageSize = DormInspectionSupport.pageSize(query.getPageSize());
        Page<DormInspectionPlan> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormInspectionPlan>lambdaQuery()
                .eq(DormInspectionPlan::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getInspectionScope()), DormInspectionPlan::getInspectionScope,
                        DormInspectionSupport.normalizeOptionalOrNull(query.getInspectionScope(),
                                DormInspectionConstants.INSPECTION_SCOPES, "检查范围"))
                .eq(StringUtils.hasText(query.getInspectionType()), DormInspectionPlan::getInspectionType,
                        DormInspectionSupport.normalizeOptionalOrNull(query.getInspectionType(),
                                DormInspectionConstants.INSPECTION_TYPES, "检查类型"))
                .eq(StringUtils.hasText(query.getFrequencyType()), DormInspectionPlan::getFrequencyType,
                        DormInspectionSupport.normalizeOptionalOrNull(query.getFrequencyType(),
                                DormInspectionConstants.FREQUENCY_TYPES, "检查频次"))
                .eq(StringUtils.hasText(query.getStatus()), DormInspectionPlan::getStatus,
                        DormInspectionSupport.normalizeOptionalOrNull(query.getStatus(),
                                DormInspectionConstants.PLAN_STATUSES, "检查计划状态"))
                .eq(query.getBuildingId() != null, DormInspectionPlan::getBuildingId, query.getBuildingId())
                .eq(query.getFloorId() != null, DormInspectionPlan::getFloorId, query.getFloorId())
                .eq(query.getRoomId() != null, DormInspectionPlan::getRoomId, query.getRoomId())
                .orderByDesc(DormInspectionPlan::getCreatedAt)
                .orderByDesc(DormInspectionPlan::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormInspectionPlan::getPlanNo, keyword)
                    .or().like(DormInspectionPlan::getPlanName, keyword));
        }
        IPage<DormInspectionPlan> source = planMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormInspectionPlanVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormInspectionPlan> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormInspectionPlanVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormInspectionSupport.requireCompany(companyId);
        Long planId = ValueFormats.requireId(id, "检查计划ID");
        return toVO(requireAccessible(resolvedCompanyId, planId));
    }

    @Override
    public String create(DormInspectionPlanUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormInspectionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        DormInspectionSupport.rejectManualNumber(request.getPlanNo(), "检查计划编号");
        Fields fields = normalizeFields(request);
        String status = DormInspectionSupport.normalizeOptionalOrNull(request.getStatus(),
                DormInspectionConstants.PLAN_INITIAL_STATUSES, "检查计划状态");
        if (status == null) {
            status = DormInspectionConstants.PLAN_STATUS_ACTIVE;
        }
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_PLAN_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormInspectionConstants.ACTION_CREATE, companyId, null, fields,
                status, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        validateScope(companyId, fields);

        DormInspectionPlan plan = new DormInspectionPlan();
        plan.setCompanyId(companyId);
        applyFields(plan, fields);
        plan.setStatus(status);
        Long id = txService.create(plan, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    @Override
    public void update(Long id, DormInspectionPlanUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormInspectionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long planId = ValueFormats.requireId(id, "检查计划ID");
        DormInspectionSupport.rejectManualNumber(request.getPlanNo(), "检查计划编号");
        Fields fields = normalizeFields(request);
        String status = DormInspectionSupport.normalizeOptionalOrNull(request.getStatus(),
                DormInspectionConstants.PLAN_STATUSES, "检查计划状态");
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_PLAN_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormInspectionConstants.ACTION_UPDATE, companyId, planId, fields,
                status, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormInspectionPlan current = requireAccessible(companyId, planId);
        if (DormInspectionConstants.PLAN_STATUS_CLOSED.equals(current.getStatus())) {
            throw new ServiceException("已关闭(CLOSED)的检查计划不允许修改");
        }
        if (status != null && !status.equals(current.getStatus())) {
            throw new ServiceException("检查计划状态请通过状态变更接口维护");
        }
        validateScope(companyId, fields);

        DormInspectionPlan patch = DormInspectionSupport.copyPlan(current);
        applyFields(patch, fields);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, DormInspectionPlanStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormInspectionSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long planId = ValueFormats.requireId(id, "检查计划ID");
        String targetStatus = DormInspectionSupport.normalizeRequired(
                DormInspectionSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                DormInspectionConstants.PLAN_STATUSES, "目标状态");
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_PLAN_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_STATUS,
                DormInspectionSupport.str(resolvedCompanyId), DormInspectionSupport.str(planId),
                targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormInspectionPlan current = requireAccessible(resolvedCompanyId, planId);
        if (targetStatus.equals(current.getStatus())) {
            throw new ServiceException("检查计划已处于该状态，不允许重复变更");
        }
        if (DormInspectionConstants.PLAN_STATUS_CLOSED.equals(current.getStatus())) {
            throw new ServiceException("已关闭(CLOSED)的检查计划不允许变更状态");
        }
        if (!DormInspectionConstants.canTransitPlan(current.getStatus(), targetStatus)) {
            throw new ServiceException("当前状态不允许变更为目标状态");
        }
        DormInspectionPlan patch = DormInspectionSupport.copyPlan(current);
        patch.setStatus(targetStatus);
        txService.changeStatus(current, patch, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormInspectionPlan requireAccessible(Long companyId, Long planId) {
        DormInspectionPlan plan = planMapper.selectById(planId);
        if (plan == null || !companyId.equals(plan.getCompanyId())) {
            throw new ServiceException("检查计划不存在或无权访问");
        }
        return plan;
    }

    private void validateScope(Long companyId, Fields fields) {
        String scope = fields.inspectionScope;
        switch (scope) {
            case DormInspectionConstants.SCOPE_ALL -> {
                if (fields.buildingId != null || fields.floorId != null || fields.roomId != null) {
                    throw new ServiceException("检查范围为全部(ALL)时不能指定楼栋/楼层/房间");
                }
            }
            case DormInspectionConstants.SCOPE_BUILDING -> {
                if (fields.buildingId == null) {
                    throw new ServiceException("检查范围为楼栋(BUILDING)时必须指定楼栋");
                }
                if (fields.floorId != null || fields.roomId != null) {
                    throw new ServiceException("检查范围为楼栋(BUILDING)时不能指定楼层或房间");
                }
                requireBuilding(companyId, fields.buildingId);
            }
            case DormInspectionConstants.SCOPE_FLOOR -> {
                if (fields.buildingId == null || fields.floorId == null) {
                    throw new ServiceException("检查范围为楼层(FLOOR)时必须指定楼栋和楼层");
                }
                if (fields.roomId != null) {
                    throw new ServiceException("检查范围为楼层(FLOOR)时不能指定房间");
                }
                requireBuilding(companyId, fields.buildingId);
                requireFloorInBuilding(fields.buildingId, fields.floorId);
            }
            case DormInspectionConstants.SCOPE_ROOM -> {
                if (fields.buildingId == null || fields.roomId == null) {
                    throw new ServiceException("检查范围为房间(ROOM)时必须指定楼栋和房间");
                }
                requireBuilding(companyId, fields.buildingId);
                DormRoom room = requireRoom(companyId, fields.roomId);
                if (!fields.buildingId.equals(room.getBuildingId())) {
                    throw new ServiceException("房间不属于所选楼栋");
                }
                if (fields.floorId != null) {
                    requireFloorInBuilding(fields.buildingId, fields.floorId);
                    if (room.getFloorId() != null && !fields.floorId.equals(room.getFloorId())) {
                        throw new ServiceException("楼层与房间归属不一致");
                    }
                }
            }
            default -> throw new ServiceException("检查范围不正确：" + scope);
        }
    }

    private void requireBuilding(Long companyId, Long buildingId) {
        DormBuilding building = buildingMapper.selectById(buildingId);
        if (building == null || !companyId.equals(building.getCompanyId())) {
            throw new ServiceException("楼栋不存在或无权访问");
        }
    }

    private void requireFloorInBuilding(Long buildingId, Long floorId) {
        DormFloor floor = floorMapper.selectById(floorId);
        if (floor == null || !buildingId.equals(floor.getBuildingId())) {
            throw new ServiceException("楼层不存在或不属于所选楼栋");
        }
    }

    private DormRoom requireRoom(Long companyId, Long roomId) {
        DormRoom room = roomMapper.selectById(roomId);
        if (room == null || !companyId.equals(room.getCompanyId())) {
            throw new ServiceException("房间不存在或无权访问");
        }
        return room;
    }

    private static Fields normalizeFields(DormInspectionPlanUpsertRequest request) {
        Fields fields = new Fields();
        fields.planName = ValueFormats.requireText(request.getPlanName(), "检查计划名称",
                DormInspectionConstants.PLAN_NAME_MAX_LEN);
        fields.inspectionScope = DormInspectionSupport.normalizeRequired(request.getInspectionScope(),
                DormInspectionConstants.INSPECTION_SCOPES, "检查范围");
        DormInspectionSupport.checkOptionalId(request.getBuildingId(), "楼栋ID");
        fields.buildingId = request.getBuildingId();
        DormInspectionSupport.checkOptionalId(request.getFloorId(), "楼层ID");
        fields.floorId = request.getFloorId();
        DormInspectionSupport.checkOptionalId(request.getRoomId(), "房间ID");
        fields.roomId = request.getRoomId();
        fields.inspectionType = DormInspectionSupport.normalizeRequired(request.getInspectionType(),
                DormInspectionConstants.INSPECTION_TYPES, "检查类型");
        fields.frequencyType = DormInspectionSupport.normalizeRequired(request.getFrequencyType(),
                DormInspectionConstants.FREQUENCY_TYPES, "检查频次");
        if (request.getPlannedStartDate() == null) {
            throw new ServiceException("计划开始日期不能为空");
        }
        fields.plannedStartDate = request.getPlannedStartDate();
        fields.plannedEndDate = request.getPlannedEndDate();
        if (fields.plannedEndDate != null && fields.plannedEndDate.isBefore(fields.plannedStartDate)) {
            throw new ServiceException("计划结束日期不能早于计划开始日期");
        }
        DormInspectionSupport.checkOptionalId(request.getResponsibleEmployeeId(), "负责人ID");
        fields.responsibleEmployeeId = request.getResponsibleEmployeeId();
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                DormInspectionConstants.PLAN_REMARK_MAX_LEN, "计划备注");
        return fields;
    }

    private static void applyFields(DormInspectionPlan plan, Fields fields) {
        plan.setPlanName(fields.planName);
        plan.setInspectionScope(fields.inspectionScope);
        plan.setBuildingId(fields.buildingId);
        plan.setFloorId(fields.floorId);
        plan.setRoomId(fields.roomId);
        plan.setInspectionType(fields.inspectionType);
        plan.setFrequencyType(fields.frequencyType);
        plan.setPlannedStartDate(fields.plannedStartDate);
        plan.setPlannedEndDate(fields.plannedEndDate);
        plan.setResponsibleEmployeeId(fields.responsibleEmployeeId);
        plan.setRemark(fields.remark);
    }

    private static String fingerprint(String action, Long companyId, Long planId, Fields fields,
                                      String status, String reason) {
        String startDate = fields.plannedStartDate == null ? null : fields.plannedStartDate.toString();
        String endDate = fields.plannedEndDate == null ? null : fields.plannedEndDate.toString();
        return RequestFingerprint.of(Arrays.asList(BIZ, action, DormInspectionSupport.str(companyId),
                DormInspectionSupport.str(planId), fields.planName, fields.inspectionScope,
                DormInspectionSupport.str(fields.buildingId), DormInspectionSupport.str(fields.floorId),
                DormInspectionSupport.str(fields.roomId), fields.inspectionType, fields.frequencyType,
                startDate, endDate, DormInspectionSupport.str(fields.responsibleEmployeeId),
                status, fields.remark, reason));
    }

    private DormInspectionPlanVO toVO(DormInspectionPlan plan) {
        DormInspectionPlanVO vo = new DormInspectionPlanVO();
        vo.setId(ValueFormats.id(plan.getId()));
        vo.setCompanyId(ValueFormats.id(plan.getCompanyId()));
        vo.setPlanNo(plan.getPlanNo());
        vo.setPlanName(plan.getPlanName());
        vo.setInspectionScope(plan.getInspectionScope());
        vo.setBuildingId(ValueFormats.id(plan.getBuildingId()));
        vo.setFloorId(ValueFormats.id(plan.getFloorId()));
        vo.setRoomId(ValueFormats.id(plan.getRoomId()));
        vo.setInspectionType(plan.getInspectionType());
        vo.setFrequencyType(plan.getFrequencyType());
        vo.setPlannedStartDate(DormInspectionSupport.date(plan.getPlannedStartDate()));
        vo.setPlannedEndDate(DormInspectionSupport.date(plan.getPlannedEndDate()));
        vo.setResponsibleEmployeeId(ValueFormats.id(plan.getResponsibleEmployeeId()));
        vo.setStatus(plan.getStatus());
        vo.setRemark(plan.getRemark());
        vo.setCreatedBy(ValueFormats.id(plan.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(plan.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(plan.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String planName;
        private String inspectionScope;
        private Long buildingId;
        private Long floorId;
        private Long roomId;
        private String inspectionType;
        private String frequencyType;
        private LocalDate plannedStartDate;
        private LocalDate plannedEndDate;
        private Long responsibleEmployeeId;
        private String remark;
    }
}
