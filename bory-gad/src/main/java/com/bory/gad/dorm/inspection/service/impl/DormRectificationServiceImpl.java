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
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.inspection.constants.DormInspectionConstants;
import com.bory.gad.dorm.inspection.domain.DormInspection;
import com.bory.gad.dorm.inspection.domain.DormInspectionResult;
import com.bory.gad.dorm.inspection.domain.DormRectification;
import com.bory.gad.dorm.inspection.dto.DormRectificationActionRequest;
import com.bory.gad.dorm.inspection.dto.DormRectificationCompleteRequest;
import com.bory.gad.dorm.inspection.dto.DormRectificationQuery;
import com.bory.gad.dorm.inspection.dto.DormRectificationStartRequest;
import com.bory.gad.dorm.inspection.dto.DormRectificationUpsertRequest;
import com.bory.gad.dorm.inspection.mapper.DormInspectionMapper;
import com.bory.gad.dorm.inspection.mapper.DormInspectionResultMapper;
import com.bory.gad.dorm.inspection.mapper.DormRectificationMapper;
import com.bory.gad.dorm.inspection.service.IDormRectificationService;
import com.bory.gad.dorm.inspection.vo.DormRectificationVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 宿舍整改任务编排：
 * <ul>
 *   <li>人工创建（来源检查记录须同公司且未取消；可选关联属于该检查记录的结果明细）与检查完成自动生成（TxService 内部入口）；</li>
 *   <li>状态机：OPEN→IN_PROGRESS/OVERDUE/COMPLETED/CANCELLED；IN_PROGRESS↔OVERDUE、→COMPLETED/CANCELLED；
 *       OVERDUE→IN_PROGRESS/COMPLETED/CANCELLED；COMPLETED→VERIFIED；VERIFIED/CANCELLED 终态；</li>
 *   <li>标记逾期要求设置了整改期限且期限早于今天；验收人不得为整改责任人；仅 OPEN/IN_PROGRESS/OVERDUE 可编辑基础信息。</li>
 * </ul>
 */
@Service
public class DormRectificationServiceImpl implements IDormRectificationService {

    private static final String BIZ = DormInspectionConstants.BIZ_RECTIFICATION;

    private final DormRectificationTxService txService;

    private final DormRectificationMapper rectificationMapper;

    private final DormInspectionMapper inspectionMapper;

    private final DormInspectionResultMapper resultMapper;

    private final DormBuildingMapper buildingMapper;

    private final DormRoomMapper roomMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormRectificationServiceImpl(DormRectificationTxService txService,
                                        DormRectificationMapper rectificationMapper,
                                        DormInspectionMapper inspectionMapper,
                                        DormInspectionResultMapper resultMapper,
                                        DormBuildingMapper buildingMapper,
                                        DormRoomMapper roomMapper,
                                        IdempotencyGuard idempotencyGuard,
                                        CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.rectificationMapper = rectificationMapper;
        this.inspectionMapper = inspectionMapper;
        this.resultMapper = resultMapper;
        this.buildingMapper = buildingMapper;
        this.roomMapper = roomMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormRectificationVO> page(DormRectificationQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormInspectionSupport.requireCompany(query.getCompanyId());
        long pageNum = DormInspectionSupport.pageNum(query.getPageNum());
        long pageSize = DormInspectionSupport.pageSize(query.getPageSize());
        Page<DormRectification> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormRectification>lambdaQuery()
                .eq(DormRectification::getCompanyId, companyId)
                .eq(query.getInspectionId() != null, DormRectification::getInspectionId,
                        query.getInspectionId())
                .eq(query.getRoomId() != null, DormRectification::getRoomId, query.getRoomId())
                .eq(query.getResponsibleEmployeeId() != null, DormRectification::getResponsibleEmployeeId,
                        query.getResponsibleEmployeeId())
                .eq(StringUtils.hasText(query.getStatus()), DormRectification::getStatus,
                        DormInspectionSupport.normalizeOptionalOrNull(query.getStatus(),
                                DormInspectionConstants.RECTIFICATION_STATUSES, "整改任务状态"))
                .ge(query.getDueFrom() != null, DormRectification::getDueDate, query.getDueFrom())
                .le(query.getDueTo() != null, DormRectification::getDueDate, query.getDueTo())
                .orderByDesc(DormRectification::getCreatedAt)
                .orderByDesc(DormRectification::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormRectification::getRectificationNo, keyword)
                    .or().like(DormRectification::getIssueDescription, keyword));
        }
        IPage<DormRectification> source = rectificationMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormRectificationVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormRectification> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormRectificationVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormInspectionSupport.requireCompany(companyId);
        Long rectificationId = ValueFormats.requireId(id, "整改任务ID");
        return toVO(requireAccessible(resolvedCompanyId, rectificationId));
    }

    @Override
    public String create(DormRectificationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormInspectionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        DormInspectionSupport.rejectManualNumber(request.getRectificationNo(), "整改任务编号");
        Long inspectionId = ValueFormats.requireId(request.getInspectionId(), "检查记录ID");
        DormInspectionSupport.checkOptionalId(request.getInspectionResultId(), "检查结果明细ID");
        Long inspectionResultId = request.getInspectionResultId();
        Long buildingId = ValueFormats.requireId(request.getBuildingId(), "楼栋ID");
        DormInspectionSupport.checkOptionalId(request.getRoomId(), "房间ID");
        Long roomId = request.getRoomId();
        String issueDescription = ValueFormats.requireText(request.getIssueDescription(), "问题描述",
                DormInspectionConstants.ISSUE_DESC_MAX_LEN);
        String correctiveAction = ValueFormats.trimToNull(request.getCorrectiveAction(),
                DormInspectionConstants.CORRECTIVE_ACTION_MAX_LEN, "整改要求");
        DormInspectionSupport.checkOptionalId(request.getResponsibleEmployeeId(), "整改责任人ID");
        Long responsibleEmployeeId = request.getResponsibleEmployeeId();
        LocalDate dueDate = request.getDueDate();
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_RECTIFICATION_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_CREATE,
                DormInspectionSupport.str(companyId), DormInspectionSupport.str(inspectionId),
                DormInspectionSupport.str(inspectionResultId), DormInspectionSupport.str(buildingId),
                DormInspectionSupport.str(roomId), issueDescription, correctiveAction,
                DormInspectionSupport.str(responsibleEmployeeId),
                dueDate == null ? null : dueDate.toString(), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DormInspection inspection = inspectionMapper.selectById(inspectionId);
        if (inspection == null || !companyId.equals(inspection.getCompanyId())
                || DormInspectionConstants.INSPECTION_STATUS_CANCELLED.equals(inspection.getStatus())) {
            throw new ServiceException("来源检查记录不存在、无权访问或已取消");
        }
        if (inspectionResultId != null) {
            DormInspectionResult result = resultMapper.selectById(inspectionResultId);
            if (result == null || !inspectionId.equals(result.getInspectionId())) {
                throw new ServiceException("检查结果明细不属于该检查记录");
            }
        }
        DormBuilding building = buildingMapper.selectById(buildingId);
        if (building == null || !companyId.equals(building.getCompanyId())) {
            throw new ServiceException("楼栋不存在或无权访问");
        }
        if (roomId != null && inspection.getRoomId() != null && !roomId.equals(inspection.getRoomId())) {
            throw new ServiceException("整改房间与来源检查记录不一致");
        }
        Long effectiveRoomId = roomId != null ? roomId : inspection.getRoomId();
        if (effectiveRoomId != null) {
            DormRoom room = roomMapper.selectById(effectiveRoomId);
            if (room == null || !companyId.equals(room.getCompanyId())) {
                throw new ServiceException("房间不存在或无权访问");
            }
        }

        DormRectification rectification = new DormRectification();
        rectification.setCompanyId(companyId);
        rectification.setInspectionId(inspectionId);
        rectification.setInspectionResultId(inspectionResultId);
        rectification.setBuildingId(buildingId);
        rectification.setRoomId(effectiveRoomId);
        rectification.setIssueDescription(issueDescription);
        rectification.setCorrectiveAction(correctiveAction);
        rectification.setResponsibleEmployeeId(responsibleEmployeeId);
        rectification.setDueDate(dueDate);
        Long id = txService.createManual(rectification, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    @Override
    public void update(Long id, DormRectificationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormInspectionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long rectificationId = ValueFormats.requireId(id, "整改任务ID");
        DormInspectionSupport.rejectManualNumber(request.getRectificationNo(), "整改任务编号");
        DormRectification current = requireAccessible(companyId, rectificationId);
        if (request.getInspectionId() != null && !request.getInspectionId().equals(current.getInspectionId())) {
            throw new ServiceException("来源检查记录不允许修改");
        }
        if (request.getBuildingId() != null && !request.getBuildingId().equals(current.getBuildingId())) {
            throw new ServiceException("整改楼栋不允许修改");
        }
        if (request.getRoomId() != null && !request.getRoomId().equals(current.getRoomId())) {
            throw new ServiceException("整改房间不允许修改");
        }
        DormInspectionSupport.checkOptionalId(request.getResponsibleEmployeeId(), "整改责任人ID");
        String issueDescription = ValueFormats.requireText(request.getIssueDescription(), "问题描述",
                DormInspectionConstants.ISSUE_DESC_MAX_LEN);
        String correctiveAction = ValueFormats.trimToNull(request.getCorrectiveAction(),
                DormInspectionConstants.CORRECTIVE_ACTION_MAX_LEN, "整改要求");
        LocalDate dueDate = request.getDueDate();
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_RECTIFICATION_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_UPDATE,
                DormInspectionSupport.str(companyId), DormInspectionSupport.str(rectificationId),
                issueDescription, correctiveAction,
                DormInspectionSupport.str(request.getResponsibleEmployeeId()),
                dueDate == null ? null : dueDate.toString(), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        if (!DormInspectionConstants.RECTIFICATION_EDITABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("仅待处理/整改中/已逾期状态的整改任务可修改");
        }
        DormRectification patch = DormInspectionSupport.copyRectification(current);
        patch.setIssueDescription(issueDescription);
        patch.setCorrectiveAction(correctiveAction);
        patch.setResponsibleEmployeeId(request.getResponsibleEmployeeId());
        patch.setDueDate(dueDate);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void start(Long companyId, Long id, DormRectificationStartRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormInspectionSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long rectificationId = ValueFormats.requireId(id, "整改任务ID");
        DormInspectionSupport.checkOptionalId(request.getResponsibleEmployeeId(), "整改责任人ID");
        String correctiveAction = ValueFormats.trimToNull(request.getCorrectiveAction(),
                DormInspectionConstants.CORRECTIVE_ACTION_MAX_LEN, "整改要求");
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_RECTIFICATION_START_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_START,
                DormInspectionSupport.str(resolvedCompanyId), DormInspectionSupport.str(rectificationId),
                DormInspectionSupport.str(request.getResponsibleEmployeeId()), correctiveAction, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormRectification current = requireAccessible(resolvedCompanyId, rectificationId);
        if (DormInspectionConstants.RECTIFICATION_STATUS_IN_PROGRESS.equals(current.getStatus())) {
            throw new ServiceException("整改任务已开始处理，不允许重复开始");
        }
        if (!DormInspectionConstants.RECTIFICATION_STATUS_OPEN.equals(current.getStatus())
                || !DormInspectionConstants.canTransitRectification(current.getStatus(),
                DormInspectionConstants.RECTIFICATION_STATUS_IN_PROGRESS)) {
            throw new ServiceException("仅待处理(OPEN)的整改任务可开始处理");
        }
        DormRectification patch = DormInspectionSupport.copyRectification(current);
        if (request.getResponsibleEmployeeId() != null) {
            patch.setResponsibleEmployeeId(request.getResponsibleEmployeeId());
        }
        if (correctiveAction != null) {
            patch.setCorrectiveAction(correctiveAction);
        }
        txService.start(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void markOverdue(Long companyId, Long id, DormRectificationActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormInspectionSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long rectificationId = ValueFormats.requireId(id, "整改任务ID");
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_RECTIFICATION_MARK_OVERDUE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                DormInspectionConstants.ACTION_MARK_OVERDUE, DormInspectionSupport.str(resolvedCompanyId),
                DormInspectionSupport.str(rectificationId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormRectification current = requireAccessible(resolvedCompanyId, rectificationId);
        if (DormInspectionConstants.RECTIFICATION_STATUS_OVERDUE.equals(current.getStatus())) {
            throw new ServiceException("整改任务已标记逾期，不允许重复标记");
        }
        if (!DormInspectionConstants.canTransitRectification(current.getStatus(),
                DormInspectionConstants.RECTIFICATION_STATUS_OVERDUE)) {
            throw new ServiceException("当前状态不允许标记逾期");
        }
        if (current.getDueDate() == null || !current.getDueDate().isBefore(LocalDate.now())) {
            throw new ServiceException("整改任务未设置整改期限或尚未逾期，不能标记逾期");
        }
        txService.markOverdue(current, reason, operator, key, fingerprint);
    }

    @Override
    public void resume(Long companyId, Long id, DormRectificationActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormInspectionSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long rectificationId = ValueFormats.requireId(id, "整改任务ID");
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_RECTIFICATION_RESUME_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_RESUME,
                DormInspectionSupport.str(resolvedCompanyId), DormInspectionSupport.str(rectificationId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormRectification current = requireAccessible(resolvedCompanyId, rectificationId);
        if (DormInspectionConstants.RECTIFICATION_STATUS_IN_PROGRESS.equals(current.getStatus())) {
            throw new ServiceException("整改任务已是整改中状态，不允许恢复");
        }
        if (!DormInspectionConstants.RECTIFICATION_STATUS_OVERDUE.equals(current.getStatus())) {
            throw new ServiceException("仅已逾期(OVERDUE)的整改任务可恢复处理");
        }
        txService.resume(current, reason, operator, key, fingerprint);
    }

    @Override
    public void complete(Long companyId, Long id, DormRectificationCompleteRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormInspectionSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long rectificationId = ValueFormats.requireId(id, "整改任务ID");
        String completionNote = ValueFormats.requireText(request.getCompletionNote(), "完成说明",
                DormInspectionConstants.COMPLETION_NOTE_MAX_LEN);
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_RECTIFICATION_COMPLETE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_COMPLETE,
                DormInspectionSupport.str(resolvedCompanyId), DormInspectionSupport.str(rectificationId),
                completionNote, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormRectification current = requireAccessible(resolvedCompanyId, rectificationId);
        if (DormInspectionConstants.RECTIFICATION_STATUS_COMPLETED.equals(current.getStatus())) {
            throw new ServiceException("整改任务已完成，不允许重复完成");
        }
        if (!DormInspectionConstants.RECTIFICATION_EDITABLE_STATUSES.contains(current.getStatus())
                || !DormInspectionConstants.canTransitRectification(current.getStatus(),
                DormInspectionConstants.RECTIFICATION_STATUS_COMPLETED)) {
            throw new ServiceException("当前状态不允许完成整改任务");
        }
        DormRectification patch = DormInspectionSupport.copyRectification(current);
        patch.setCompletionNote(completionNote);
        patch.setCompletedAt(LocalDateTime.now());
        txService.complete(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void verify(Long companyId, Long id, DormRectificationActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormInspectionSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long rectificationId = ValueFormats.requireId(id, "整改任务ID");
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_RECTIFICATION_VERIFY_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_VERIFY,
                DormInspectionSupport.str(resolvedCompanyId), DormInspectionSupport.str(rectificationId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormRectification current = requireAccessible(resolvedCompanyId, rectificationId);
        if (DormInspectionConstants.RECTIFICATION_STATUS_VERIFIED.equals(current.getStatus())) {
            throw new ServiceException("整改任务已验收，不允许重复验收");
        }
        if (!DormInspectionConstants.RECTIFICATION_STATUS_COMPLETED.equals(current.getStatus())) {
            throw new ServiceException("仅已完成(COMPLETED)的整改任务可验收");
        }
        if (current.getResponsibleEmployeeId() != null
                && current.getResponsibleEmployeeId().equals(operator.getOperatorId())) {
            throw new ServiceException("验收人不得为整改责任人");
        }
        DormRectification patch = DormInspectionSupport.copyRectification(current);
        patch.setVerifiedBy(operator.getOperatorId());
        patch.setVerifiedAt(LocalDateTime.now());
        txService.verify(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, DormRectificationActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormInspectionSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long rectificationId = ValueFormats.requireId(id, "整改任务ID");
        String reason = DormInspectionSupport.reasonOrDefault(request.getReason(), request.getChangeReason(),
                DormInspectionConstants.DEFAULT_RECTIFICATION_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormInspectionConstants.ACTION_CANCEL,
                DormInspectionSupport.str(resolvedCompanyId), DormInspectionSupport.str(rectificationId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormRectification current = requireAccessible(resolvedCompanyId, rectificationId);
        if (DormInspectionConstants.RECTIFICATION_STATUS_CANCELLED.equals(current.getStatus())) {
            throw new ServiceException("整改任务已取消，不允许重复取消");
        }
        if (DormInspectionConstants.RECTIFICATION_STATUS_COMPLETED.equals(current.getStatus())) {
            throw new ServiceException("已完成(COMPLETED)的整改任务不允许取消");
        }
        if (DormInspectionConstants.RECTIFICATION_STATUS_VERIFIED.equals(current.getStatus())) {
            throw new ServiceException("已验收(VERIFIED)的整改任务不允许取消");
        }
        if (!DormInspectionConstants.RECTIFICATION_EDITABLE_STATUSES.contains(current.getStatus())
                || !DormInspectionConstants.canTransitRectification(current.getStatus(),
                DormInspectionConstants.RECTIFICATION_STATUS_CANCELLED)) {
            throw new ServiceException("当前状态不允许取消整改任务");
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormRectification requireAccessible(Long companyId, Long rectificationId) {
        DormRectification rectification = rectificationMapper.selectById(rectificationId);
        if (rectification == null || !companyId.equals(rectification.getCompanyId())) {
            throw new ServiceException("整改任务不存在或无权访问");
        }
        return rectification;
    }

    private DormRectificationVO toVO(DormRectification rectification) {
        DormRectificationVO vo = new DormRectificationVO();
        vo.setId(ValueFormats.id(rectification.getId()));
        vo.setCompanyId(ValueFormats.id(rectification.getCompanyId()));
        vo.setRectificationNo(rectification.getRectificationNo());
        vo.setInspectionId(ValueFormats.id(rectification.getInspectionId()));
        vo.setInspectionResultId(ValueFormats.id(rectification.getInspectionResultId()));
        vo.setBuildingId(ValueFormats.id(rectification.getBuildingId()));
        vo.setRoomId(ValueFormats.id(rectification.getRoomId()));
        vo.setIssueDescription(rectification.getIssueDescription());
        vo.setCorrectiveAction(rectification.getCorrectiveAction());
        vo.setResponsibleEmployeeId(ValueFormats.id(rectification.getResponsibleEmployeeId()));
        vo.setDueDate(DormInspectionSupport.date(rectification.getDueDate()));
        vo.setCompletedAt(DormInspectionSupport.dateTime(rectification.getCompletedAt()));
        vo.setCompletionNote(rectification.getCompletionNote());
        vo.setVerifiedBy(ValueFormats.id(rectification.getVerifiedBy()));
        vo.setVerifiedAt(DormInspectionSupport.dateTime(rectification.getVerifiedAt()));
        vo.setStatus(rectification.getStatus());
        vo.setCreatedAt(DormInspectionSupport.dateTime(rectification.getCreatedAt()));
        vo.setUpdatedAt(DormInspectionSupport.dateTime(rectification.getUpdatedAt()));
        return vo;
    }
}
