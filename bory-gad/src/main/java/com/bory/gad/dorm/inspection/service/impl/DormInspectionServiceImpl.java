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
import com.bory.gad.dorm.inspection.domain.DormInspection;
import com.bory.gad.dorm.inspection.domain.DormInspectionItem;
import com.bory.gad.dorm.inspection.domain.DormInspectionPlan;
import com.bory.gad.dorm.inspection.domain.DormInspectionResult;
import com.bory.gad.dorm.inspection.dto.DormInspectionActionRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionUpsertRequest;
import com.bory.gad.dorm.inspection.mapper.DormInspectionItemMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionPlanMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionResultMapper;
import com.bory.gad.dorm.inspection.service.IDormInspectionService;
import com.bory.gad.dorm.inspection.vo.DormInspectionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 宿舍检查执行记录编排：
 * <ul>
 *   <li>基础信息仅草稿(DRAFT)可编辑，已录入结果明细时不允许变更检查计划；</li>
 *   <li>完成(DRAFT→COMPLETED)：校验至少一条结果、必检项目覆盖、FAIL/需整改的问题描述；
 *       汇总得分与检查结论(RECTIFICATION &gt; FAILED &gt; PASSED)，同事务由 TxService 自动生成整改任务；</li>
 *   <li>复核(COMPLETED→VERIFIED)：复核人不得为检查人(employeeId)；取消(DRAFT/COMPLETED→CANCELLED)。</li>
 * </ul>
 */
@Service
public class DormInspectionServiceImpl implements IDormInspectionService {

    private static final String BIZ = DormInspectionConstants.BIZ_INSPECTION;

    private final DormInspectionTxService txService;

    private final DormInspectionMapper inspectionMapper;

    private final DormInspectionPlanMapper planMapper;

    private final DormInspectionItemMapper itemMapper;

    private final DormInspectionResultMapper resultMapper;

    private final DormBuildingMapper buildingMapper;

    private final DormFloorMapper floorMapper;

    private final DormRoomMapper roomMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormInspectionServiceImpl(DormInspectionTxService txService,
                                     DormInspectionMapper inspectionMapper,
                                     DormInspectionPlanMapper planMapper,
                                     DormInspectionItemMapper itemMapper,
                                     DormInspectionResultMapper resultMapper,
                                     DormBuildingMapper buildingMapper,
                                     DormFloorMapper floorMapper,
                                     DormRoomMapper roomMapper,
                                     IdempotencyGuard idempotencyGuard,
                                     CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.inspectionMapper = inspectionMapper;
        this.planMapper = planMapper;
        this.itemMapper = itemMapper;
        this.resultMapper = resultMapper;
        this.buildingMapper = buildingMapper;
        this.floorMapper = floorMapper;
        this.roomMapper = roomMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormInspectionVO> page(DormInspectionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormInspectionSupport.requireCompany(query.getCompanyId());
        long pageNum = DormInspectionSupport.pageNum(query.getPageNum());
        long pageSize = DormInspectionSupport.pageSize(query.getPageSize());
        Page<DormInspection> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormInspection>lambdaQuery()
                .eq(DormInspection::getCompanyId, companyId)
                .eq(query.getPlanId() != null, DormInspection::getPlanId, query.getPlanId())
                .eq(query.getBuildingId() != null, DormInspection::getBuildingId, query.getBuildingId())
                .eq(query.getFloorId() != null, DormInspection::getFloorId, query.getFloorId())
                .eq(query.getRoomId() != null, DormInspection::getRoomId, query.getRoomId())
                .eq(StringUtils.hasText(query.getInspectionType()), DormInspection::getInspectionType,
                        DormInspectionSupport.normalizeOptionalOrNull(query.getInspectionType(),
                                DormInspectionConstants.INSPECTION_TYPES, "检查类型"))
                .eq(StringUtils.hasText(query.getInspectionResult()), DormInspection::getInspectionResult,
                        DormInspectionSupport.normalizeOptionalOrNull(query.getInspectionResult(),
                                DormInspectionConstants.INSPECTION_RESULTS, "检查结论"))
                .eq(StringUtils.hasText(query.getStatus()), DormInspection::getStatus,
                        DormInspectionSupport.normalizeOptionalOrNull(query.getStatus(),
                                DormInspectionConstants.INSPECTION_STATUSES, "检查记录状态"))
                .eq(query.getInspectorEmployeeId() != null, DormInspection::getInspectorEmployeeId,
                        query.getInspectorEmployeeId())
                .ge(query.getInspectionFrom() != null, DormInspection::getInspectionAt,
                        query.getInspectionFrom())
                .le(query.getInspectionTo() != null, DormInspection::getInspectionAt,
                        query.getInspectionTo())
                .orderByDesc(DormInspection::getInspectionAt)
                .orderByDesc(DormInspection::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(DormInspection::getInspectionNo, query.getKeyword().trim());
        }
        IPage<DormInspection> source = inspectionMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormInspectionVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormInspection> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormInspectionVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormInspectionSupport.requireCompany(companyId);
        Long inspectionId = ValueFormats.requireId(id, "检查记录ID");
        return toVO(requireAccessible(resolvedCompanyId, inspectionId));
    }

    @Override
    public String create(DormInspectionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormInspectionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        DormInspectionSupport.rejectManualNumber(request.getInspectionNo(), "检查记录编号");
        Fields fields = normalizeFields(request);
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_INSPECTION_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormInspectionConstants.ACTION_CREATE, companyId, null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        validateLocationAndPlan(companyId, fields);

        DormInspection inspection = new DormInspection();
        inspection.setCompanyId(companyId);
        inspection.setPlanId(fields.planId);
        inspection.setBuildingId(fields.buildingId);
        inspection.setFloorId(fields.floorId);
        inspection.setRoomId(fields.roomId);
        inspection.setInspectionType(fields.inspectionType);
        inspection.setInspectionAt(fields.inspectionAt);
        inspection.setInspectorEmployeeId(fields.inspectorEmployeeId);
        inspection.setInspectedEmployeeId(fields.inspectedEmployeeId);
        inspection.setOverallRemark(fields.overallRemark);
        Long id = txService.create(inspection, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    @Override
    public void update(Long id, DormInspectionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormInspectionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long inspectionId = ValueFormats.requireId(id, "检查记录ID");
        DormInspectionSupport.rejectManualNumber(request.getInspectionNo(), "检查记录编号");
        Fields fields = normalizeFields(request);
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_INSPECTION_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormInspectionConstants.ACTION_UPDATE, companyId, inspectionId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormInspection current = requireAccessible(companyId, inspectionId);
        if (!DormInspectionConstants.INSPECTION_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的检查记录可修改");
        }
        if (!Objects.equals(current.getPlanId(), fields.planId)) {
            Long resultCount = resultMapper.selectCount(Wrappers.<DormInspectionResult>lambdaQuery()
                    .eq(DormInspectionResult::getInspectionId, inspectionId));
            if (resultCount != null && resultCount > 0L) {
                throw new ServiceException("已录入检查结果明细时不允许变更检查计划");
            }
        }
        validateLocationAndPlan(companyId, fields);

        DormInspection patch = DormInspectionSupport.copyInspection(current);
        patch.setPlanId(fields.planId);
        patch.setBuildingId(fields.buildingId);
        patch.setFloorId(fields.floorId);
        patch.setRoomId(fields.roomId);
        patch.setInspectionType(fields.inspectionType);
        patch.setInspectionAt(fields.inspectionAt);
        patch.setInspectorEmployeeId(fields.inspectorEmployeeId);
        patch.setInspectedEmployeeId(fields.inspectedEmployeeId);
        patch.setOverallRemark(fields.overallRemark);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void complete(Long companyId, Long id, DormInspectionActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormInspectionSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long inspectionId = ValueFormats.requireId(id, "检查记录ID");
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_INSPECTION_COMPLETE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_COMPLETE,
                DormInspectionSupport.str(resolvedCompanyId), DormInspectionSupport.str(inspectionId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormInspection current = requireAccessible(resolvedCompanyId, inspectionId);
        if (!DormInspectionConstants.INSPECTION_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的检查记录可完成检查");
        }
        List<DormInspectionResult> results = resultMapper.selectList(
                Wrappers.<DormInspectionResult>lambdaQuery()
                        .eq(DormInspectionResult::getInspectionId, inspectionId)
                        .orderByAsc(DormInspectionResult::getId));
        if (results == null || results.isEmpty()) {
            throw new ServiceException("至少需要一条检查结果明细才能完成检查");
        }
        BigDecimal totalScore = null;
        boolean anyRectification = false;
        boolean anyFail = false;
        Set<Long> resultItemIds = new HashSet<>();
        for (DormInspectionResult result : results) {
            boolean fail = DormInspectionConstants.RESULT_VALUE_FAIL.equals(result.getResultValue());
            boolean rectification = Integer.valueOf(DormInspectionConstants.FLAG_YES)
                    .equals(result.getRectificationRequired());
            if ((fail || rectification) && !StringUtils.hasText(result.getFindingDescription())) {
                throw new ServiceException("检查结果不合格或需整改时必须填写问题描述");
            }
            if (fail) {
                anyFail = true;
            }
            if (rectification) {
                anyRectification = true;
            }
            if (result.getScore() != null) {
                totalScore = totalScore == null ? result.getScore() : totalScore.add(result.getScore());
            }
            resultItemIds.add(result.getInspectionItemId());
        }
        if (current.getPlanId() != null) {
            DormInspectionPlan plan = planMapper.selectById(current.getPlanId());
            if (plan == null || !resolvedCompanyId.equals(plan.getCompanyId())) {
                throw new ServiceException("检查计划不存在或无权访问");
            }
            List<DormInspectionItem> requiredItems = itemMapper.selectList(
                    Wrappers.<DormInspectionItem>lambdaQuery()
                            .eq(DormInspectionItem::getPlanId, current.getPlanId())
                            .eq(DormInspectionItem::getRequiredFlag, DormInspectionConstants.FLAG_YES)
                            .eq(DormInspectionItem::getStatus, DormInspectionConstants.ACTIVE_STATUS_ACTIVE));
            if (requiredItems != null) {
                for (DormInspectionItem item : requiredItems) {
                    if (!resultItemIds.contains(item.getId())) {
                        throw new ServiceException("缺少必检项目检查结果：" + item.getItemName());
                    }
                }
            }
        }
        String inspectionResult = anyRectification
                ? DormInspectionConstants.INSPECTION_RESULT_RECTIFICATION
                : (anyFail ? DormInspectionConstants.INSPECTION_RESULT_FAILED
                : DormInspectionConstants.INSPECTION_RESULT_PASSED);

        DormInspection patch = DormInspectionSupport.copyInspection(current);
        patch.setTotalScore(totalScore);
        patch.setInspectionResult(inspectionResult);
        txService.complete(current, patch, results, reason, operator, key, fingerprint);
    }

    @Override
    public void verify(Long companyId, Long id, DormInspectionActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormInspectionSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long inspectionId = ValueFormats.requireId(id, "检查记录ID");
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_INSPECTION_VERIFY_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_VERIFY,
                DormInspectionSupport.str(resolvedCompanyId), DormInspectionSupport.str(inspectionId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormInspection current = requireAccessible(resolvedCompanyId, inspectionId);
        if (DormInspectionConstants.INSPECTION_STATUS_VERIFIED.equals(current.getStatus())) {
            throw new ServiceException("检查记录已复核，不允许重复复核");
        }
        if (!DormInspectionConstants.canTransitInspection(current.getStatus(),
                DormInspectionConstants.INSPECTION_STATUS_VERIFIED)) {
            throw new ServiceException("当前状态不允许复核检查记录");
        }
        if (current.getInspectorEmployeeId() != null
                && current.getInspectorEmployeeId().equals(operator.getOperatorId())) {
            throw new ServiceException("复核人不得为检查人");
        }
        LocalDateTime now = LocalDateTime.now();
        DormInspection patch = DormInspectionSupport.copyInspection(current);
        patch.setVerifiedBy(operator.getOperatorId());
        patch.setVerifiedAt(now);
        txService.verify(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, DormInspectionActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormInspectionSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long inspectionId = ValueFormats.requireId(id, "检查记录ID");
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_INSPECTION_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_CANCEL,
                DormInspectionSupport.str(resolvedCompanyId), DormInspectionSupport.str(inspectionId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormInspection current = requireAccessible(resolvedCompanyId, inspectionId);
        if (DormInspectionConstants.INSPECTION_STATUS_VERIFIED.equals(current.getStatus())) {
            throw new ServiceException("已复核(VERIFIED)的检查记录不允许取消");
        }
        if (DormInspectionConstants.INSPECTION_STATUS_CANCELLED.equals(current.getStatus())) {
            throw new ServiceException("检查记录已取消，不允许重复取消");
        }
        if (!DormInspectionConstants.canTransitInspection(current.getStatus(),
                DormInspectionConstants.INSPECTION_STATUS_CANCELLED)) {
            throw new ServiceException("当前状态不允许取消检查记录");
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormInspection requireAccessible(Long companyId, Long inspectionId) {
        DormInspection inspection = inspectionMapper.selectById(inspectionId);
        if (inspection == null || !companyId.equals(inspection.getCompanyId())) {
            throw new ServiceException("检查记录不存在或无权访问");
        }
        return inspection;
    }

    private void validateLocationAndPlan(Long companyId, Fields fields) {
        DormBuilding building = buildingMapper.selectById(fields.buildingId);
        if (building == null || !companyId.equals(building.getCompanyId())) {
            throw new ServiceException("楼栋不存在或无权访问");
        }
        if (fields.floorId != null) {
            DormFloor floor = floorMapper.selectById(fields.floorId);
            if (floor == null || !fields.buildingId.equals(floor.getBuildingId())) {
                throw new ServiceException("楼层不存在或不属于所选楼栋");
            }
        }
        if (fields.roomId != null) {
            DormRoom room = roomMapper.selectById(fields.roomId);
            if (room == null || !companyId.equals(room.getCompanyId())) {
                throw new ServiceException("房间不存在或无权访问");
            }
            if (!fields.buildingId.equals(room.getBuildingId())) {
                throw new ServiceException("房间不属于所选楼栋");
            }
            if (fields.floorId != null && room.getFloorId() != null
                    && !fields.floorId.equals(room.getFloorId())) {
                throw new ServiceException("楼层与房间归属不一致");
            }
        }
        if (fields.planId != null) {
            DormInspectionPlan plan = planMapper.selectById(fields.planId);
            if (plan == null || !companyId.equals(plan.getCompanyId())) {
                throw new ServiceException("检查计划不存在或无权访问");
            }
            if (DormInspectionConstants.PLAN_STATUS_CLOSED.equals(plan.getStatus())) {
                throw new ServiceException("已关闭(CLOSED)的检查计划不允许执行检查");
            }
            if (fields.inspectionType == null) {
                fields.inspectionType = plan.getInspectionType();
            } else if (!fields.inspectionType.equals(plan.getInspectionType())) {
                throw new ServiceException("检查类型与检查计划不一致");
            }
        } else if (fields.inspectionType == null) {
            throw new ServiceException("检查类型不能为空");
        }
    }

    private static Fields normalizeFields(DormInspectionUpsertRequest request) {
        Fields fields = new Fields();
        DormInspectionSupport.checkOptionalId(request.getPlanId(), "检查计划ID");
        fields.planId = request.getPlanId();
        fields.buildingId = ValueFormats.requireId(request.getBuildingId(), "楼栋ID");
        DormInspectionSupport.checkOptionalId(request.getFloorId(), "楼层ID");
        fields.floorId = request.getFloorId();
        DormInspectionSupport.checkOptionalId(request.getRoomId(), "房间ID");
        fields.roomId = request.getRoomId();
        fields.inspectionType = DormInspectionSupport.normalizeOptionalOrNull(request.getInspectionType(),
                DormInspectionConstants.INSPECTION_TYPES, "检查类型");
        if (request.getInspectionAt() == null) {
            throw new ServiceException("检查时间不能为空");
        }
        fields.inspectionAt = request.getInspectionAt();
        fields.inspectorEmployeeId = ValueFormats.requireId(request.getInspectorEmployeeId(), "检查人");
        DormInspectionSupport.checkOptionalId(request.getInspectedEmployeeId(), "被检查人ID");
        fields.inspectedEmployeeId = request.getInspectedEmployeeId();
        fields.overallRemark = ValueFormats.trimToNull(request.getOverallRemark(),
                DormInspectionConstants.OVERALL_REMARK_MAX_LEN, "总体备注");
        return fields;
    }

    private static String fingerprint(String action, Long companyId, Long inspectionId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, DormInspectionSupport.str(companyId),
                DormInspectionSupport.str(inspectionId), DormInspectionSupport.str(fields.planId),
                DormInspectionSupport.str(fields.buildingId), DormInspectionSupport.str(fields.floorId),
                DormInspectionSupport.str(fields.roomId), fields.inspectionType,
                DormInspectionSupport.dateTime(fields.inspectionAt),
                DormInspectionSupport.str(fields.inspectorEmployeeId),
                DormInspectionSupport.str(fields.inspectedEmployeeId), fields.overallRemark, reason));
    }

    private DormInspectionVO toVO(DormInspection inspection) {
        DormInspectionVO vo = new DormInspectionVO();
        vo.setId(ValueFormats.id(inspection.getId()));
        vo.setCompanyId(ValueFormats.id(inspection.getCompanyId()));
        vo.setInspectionNo(inspection.getInspectionNo());
        vo.setPlanId(ValueFormats.id(inspection.getPlanId()));
        vo.setBuildingId(ValueFormats.id(inspection.getBuildingId()));
        vo.setFloorId(ValueFormats.id(inspection.getFloorId()));
        vo.setRoomId(ValueFormats.id(inspection.getRoomId()));
        vo.setInspectionType(inspection.getInspectionType());
        vo.setInspectionAt(DormInspectionSupport.dateTime(inspection.getInspectionAt()));
        vo.setInspectorEmployeeId(ValueFormats.id(inspection.getInspectorEmployeeId()));
        vo.setInspectedEmployeeId(ValueFormats.id(inspection.getInspectedEmployeeId()));
        vo.setTotalScore(DormInspectionSupport.decimal(inspection.getTotalScore()));
        vo.setInspectionResult(inspection.getInspectionResult());
        vo.setOverallRemark(inspection.getOverallRemark());
        vo.setVerifiedBy(ValueFormats.id(inspection.getVerifiedBy()));
        vo.setVerifiedAt(DormInspectionSupport.dateTime(inspection.getVerifiedAt()));
        vo.setStatus(inspection.getStatus());
        vo.setCreatedAt(DormInspectionSupport.dateTime(inspection.getCreatedAt()));
        vo.setUpdatedAt(DormInspectionSupport.dateTime(inspection.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long planId;
        private Long buildingId;
        private Long floorId;
        private Long roomId;
        private String inspectionType;
        private LocalDateTime inspectionAt;
        private Long inspectorEmployeeId;
        private Long inspectedEmployeeId;
        private String overallRemark;
    }
}
