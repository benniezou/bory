package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import tools.jackson.databind.ObjectMapper;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.purchase.domain.PurchaseExecution;
import com.bory.gad.purchase.domain.PurchaseTask;
import com.bory.gad.purchase.domain.PurchaseTaskAssignee;
import com.bory.gad.purchase.domain.PurchaseTaskChange;
import com.bory.gad.purchase.domain.PurchaseTaskItem;
import com.bory.gad.purchase.dto.PurchaseTaskLineInput;
import com.bory.gad.purchase.dto.PurchaseTaskUpsertRequest;
import com.bory.gad.purchase.mapper.PurchaseExecutionMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskAssigneeMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskChangeMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskItemMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskMapper;
import com.bory.gad.purchase.service.PurchaseTaskCommandService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 采购任务写侧编排（GAD-02.1.4 冻结口径）。
 *
 * <p>双状态并列：业务轨 status（DRAFT→ASSIGNED→IN_PROGRESS→PARTIAL_COMPLETED→COMPLETED→CLOSED/CANCELLED）
 * 与复核轨 accept_status/confirm_status（+ 变更单 review_status）各走各的动作端点；
 * 复核通过（change APPROVED）≠ 业务生效，生效必须再走改派/编辑动作端点。
 * 任务锚定请购明细：(request_line_id, task_id) 唯一，跨切片读写请购域一律裸 SQL 带 company_id。
 */
@Service
public class PurchaseTaskCommandServiceImpl implements PurchaseTaskCommandService {

    private static final String BIZ = PurchaseTaskTxService.BIZ;

    private static final String LABEL = "采购任务";

    /** 可拆任务的请购状态：已审核通过且在途。 */
    private static final Set<String> ASSIGNABLE_REQUEST_STATUS =
            new HashSet<>(Arrays.asList("APPROVED", "ORDERING", "PARTIAL_RECEIVED"));

    private final PurchaseTaskMapper taskMapper;

    private final PurchaseTaskItemMapper itemMapper;

    private final PurchaseTaskAssigneeMapper assigneeMapper;

    private final PurchaseTaskChangeMapper changeMapper;

    private final PurchaseExecutionMapper executionMapper;

    private final PurchaseTaskTxService txService;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    private final ObjectMapper objectMapper;

    public PurchaseTaskCommandServiceImpl(PurchaseTaskMapper taskMapper, PurchaseTaskItemMapper itemMapper,
                                          PurchaseTaskAssigneeMapper assigneeMapper,
                                          PurchaseTaskChangeMapper changeMapper,
                                          PurchaseExecutionMapper executionMapper,
                                          PurchaseTaskTxService txService,
                                          IdempotencyGuard idempotencyGuard,
                                          CompanyScopeResolver companyScopeResolver,
                                          BusinessNumberGenerator numberGenerator,
                                          ObjectMapper objectMapper) {
        this.taskMapper = taskMapper;
        this.itemMapper = itemMapper;
        this.assigneeMapper = assigneeMapper;
        this.changeMapper = changeMapper;
        this.executionMapper = executionMapper;
        this.txService = txService;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 建档/编辑

    @Override
    public String create(PurchaseTaskUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() != null) {
            throw new ServiceException("新建任务不允许携带ID");
        }
        if (request.getRequestId() == null) {
            throw new ServiceException("任务必须锚定已审核请购单");
        }
        validateHeader(request);
        if (request.getLines() == null || request.getLines().isEmpty()) {
            throw new ServiceException("任务至少包含一条请购明细行");
        }
        List<TaskLine> lines = validateAndBuildLines(companyId, request.getRequestId(),
                request.getLines(), null);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CREATE", str(companyId),
                str(request.getRequestId()), trim(request.getTaskTitle()), str(request.getOwnerUserId()),
                linesFingerprint(lines)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        Map<String, Object> head = requireAssignableRequest(companyId, request.getRequestId());
        PurchaseTask task = new PurchaseTask();
        task.setCompanyId(companyId);
        task.setTaskNo(numberGenerator.next(BIZ, null));
        task.setTaskTitle(request.getTaskTitle().trim());
        task.setRequestId(request.getRequestId());
        task.setRequestNoSnapshot(toStr(head.get("requestNo")));
        task.setApplicantId(toLong(head.get("applicantId")));
        task.setApplicantDeptId(toLong(head.get("applicantDeptId")));
        task.setDemandType(toStr(head.get("demandType")));
        task.setStatus(PurchaseTask.STATUS_DRAFT);
        task.setAcceptStatus(PurchaseTask.ACCEPT_PENDING);
        task.setConfirmStatus(PurchaseTask.CONFIRM_NOT_CHECKED);
        task.setBudgetAmount(request.getBudgetAmount());
        task.setCurrencyCode(firstNonBlank(trimToNull(request.getCurrencyCode()),
                toStr(head.get("currencyCode")), "CNY"));
        task.setPlannedStartDate(parseDate(request.getPlannedStartDate(), "计划开始日", false));
        task.setPlannedFinishDate(parseDate(request.getPlannedFinishDate(), "计划完成日", false));
        assertDateRange(task.getPlannedStartDate(), task.getPlannedFinishDate());
        task.setDeliveryLocationId(request.getDeliveryLocationId() != null
                ? request.getDeliveryLocationId() : toLong(head.get("deliveryLocationId")));
        task.setDeliveryAddressSnapshot(firstNonBlank(trimToNull(request.getDeliveryAddressSnapshot()),
                toStr(head.get("deliveryAddressSnapshot"))));
        task.setAttachmentRefs(writeJson(request.getAttachmentRefs()));
        task.setClosedFlag("0");
        task.setRemark(trimToNull(request.getRemark()));
        List<PurchaseTaskItem> items = toEntities(lines);
        List<PurchaseTaskAssignee> assignees = buildAssignees(companyId, request.getOwnerUserId(),
                request.getCollaboratorUserIds(), operator);
        try {
            return String.valueOf(txService.create(task, items, assignees, operator, key, fingerprint));
        } catch (org.springframework.dao.DuplicateKeyException ex) {
            throw new ServiceException("并发创建冲突：同一任务内请购明细锚点重复，请刷新后重试");
        }
    }

    @Override
    public void update(PurchaseTaskUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseTask current = requireTask(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        assertVersion(current, request.getVersion());
        if (!PurchaseTask.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿任务可整体编辑；已分派任务请走改派/变更申请");
        }
        if (hasLiveExecution(companyId, current.getId())) {
            throw new ServiceException("任务已存在执行记录，不能再整体编辑明细");
        }
        validateHeader(request);
        if (request.getLines() == null || request.getLines().isEmpty()) {
            throw new ServiceException("任务至少包含一条请购明细行");
        }
        List<TaskLine> lines = validateAndBuildLines(companyId, current.getRequestId(),
                request.getLines(), current.getId());
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "UPDATE", str(companyId),
                str(current.getId()), str(request.getVersion()), trim(request.getTaskTitle()),
                str(request.getOwnerUserId()), linesFingerprint(lines)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        PurchaseTask patch = new PurchaseTask();
        patch.setId(current.getId());
        patch.setCompanyId(companyId);
        patch.setVersionNo(request.getVersion());
        patch.setTaskTitle(request.getTaskTitle().trim());
        patch.setBudgetAmount(request.getBudgetAmount());
        patch.setPlannedStartDate(parseDate(request.getPlannedStartDate(), "计划开始日", false));
        patch.setPlannedFinishDate(parseDate(request.getPlannedFinishDate(), "计划完成日", false));
        assertDateRange(patch.getPlannedStartDate(), patch.getPlannedFinishDate());
        patch.setDeliveryLocationId(request.getDeliveryLocationId());
        patch.setDeliveryAddressSnapshot(trimToNull(request.getDeliveryAddressSnapshot()));
        patch.setAttachmentRefs(writeJson(request.getAttachmentRefs()));
        patch.setRemark(trimToNull(request.getRemark()));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        List<PurchaseTaskItem> items = toEntities(lines);
        List<PurchaseTaskAssignee> assignees = buildAssignees(companyId, request.getOwnerUserId(),
                request.getCollaboratorUserIds(), operator);
        txService.updateDraft(patch, items, assignees, operator, key, fingerprint);
    }

    @Override
    public void removeDraft(Long companyId, Long id, Integer version, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseTask current = requireTask(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!PurchaseTask.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿任务可删除；已分派任务请走取消");
        }
        if (hasLiveExecution(companyId, id)) {
            throw new ServiceException("任务已存在执行记录，不能删除");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REMOVE", str(companyId),
                str(id), str(version)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.removeDraft(current, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 分派/受理

    @Override
    public void dispatch(PurchaseTaskUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseTask current = requireTask(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        assertVersion(current, request.getVersion());
        if (!PurchaseTask.STATUS_DRAFT.equals(current.getStatus())
                && !PurchaseTask.STATUS_ASSIGNED.equals(current.getStatus())) {
            throw new ServiceException("当前状态 " + current.getStatus() + " 不支持分派/改派");
        }
        if (request.getOwnerUserId() == null) {
            throw new ServiceException("分派必须指定任务负责人");
        }
        boolean redispatch = PurchaseTask.STATUS_ASSIGNED.equals(current.getStatus());
        if (redispatch && executionMapper.selectCount(Wrappers.<PurchaseExecution>lambdaQuery()
                .eq(PurchaseExecution::getTaskId, current.getId())
                .in(PurchaseExecution::getStatus, Arrays.asList(PurchaseExecution.STATUS_SUBMITTED,
                        PurchaseExecution.STATUS_CONFIRMED, PurchaseExecution.STATUS_REVERSED))) > 0) {
            throw new ServiceException("已有提交/确认的执行单，不能整体改派，请做部分数量改派或变更申请");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "DISPATCH", str(companyId),
                str(current.getId()), str(request.getVersion()), str(request.getOwnerUserId()),
                collabFingerprint(request.getCollaboratorUserIds()), trim(request.getAssignRemark())));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        List<PurchaseTaskAssignee> assignees = buildAssignees(companyId, request.getOwnerUserId(),
                request.getCollaboratorUserIds(), operator);
        PurchaseTask patch = actionPatch(current, operator);
        patch.setStatus(PurchaseTask.STATUS_ASSIGNED);
        patch.setOwnerUserId(request.getOwnerUserId());
        patch.setAcceptStatus(PurchaseTask.ACCEPT_PENDING);
        patch.setConfirmStatus(PurchaseTask.CONFIRM_NOT_CHECKED);
        patch.setAssignedBy(operator.getOperatorId());
        patch.setAssignedAt(LocalDateTime.now());
        patch.setAssignRemark(trimToNull(request.getAssignRemark()));
        patch.setTaskNo(current.getTaskNo());
        if (redispatch) {
            // 改派后受理结论作废：新负责人需重新受理（复核轨留痕）
            txService.transitionWithAssignees(patch, assignees, current.getStatus(), "ASSIGN",
                    current.getAcceptStatus(), PurchaseTask.ACCEPT_PENDING, "REASSIGN_OWNER", null,
                    trimToNull(request.getAssignRemark()), operator, key, fingerprint);
            return;
        }
        txService.transitionWithAssignees(patch, assignees, current.getStatus(), "ASSIGN",
                null, null, null, null, null, operator, key, fingerprint);
    }

    @Override
    public void accept(Long companyId, Long id, Integer version, String remark, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseTask current = requireTask(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        assertOwnerActionAllowed(current, operator, "受理");
        if (!PurchaseTask.STATUS_ASSIGNED.equals(current.getStatus())
                || !PurchaseTask.ACCEPT_PENDING.equals(current.getAcceptStatus())) {
            throw new ServiceException("仅已分派且待受理的任务可执行受理，当前："
                    + current.getStatus() + "/" + current.getAcceptStatus());
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "ACCEPT", str(companyId), str(id),
                str(version), trim(remark)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        PurchaseTask patch = actionPatch(current, operator);
        patch.setStatus(PurchaseTask.STATUS_IN_PROGRESS);
        patch.setAcceptStatus(PurchaseTask.ACCEPT_ACCEPTED);
        patch.setTaskNo(current.getTaskNo());
        txService.transition(patch, current.getStatus(), "ACCEPT",
                PurchaseTask.ACCEPT_PENDING, PurchaseTask.ACCEPT_ACCEPTED, "ACCEPT", null,
                trimToNull(remark), operator, key, fingerprint);
    }

    @Override
    public void decline(Long companyId, Long id, Integer version, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseTask current = requireTask(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        assertOwnerActionAllowed(current, operator, "拒绝");
        if (!PurchaseTask.STATUS_ASSIGNED.equals(current.getStatus())) {
            throw new ServiceException("仅已分派待受理的任务可拒绝，当前状态：" + current.getStatus());
        }
        String text = requireText(reason, "拒绝原因", 500);
        if (hasLiveExecution(companyId, id)) {
            throw new ServiceException("任务已产生执行记录，不能拒绝，请改用取消或关闭");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "DECLINE", str(companyId), str(id),
                str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        PurchaseTask patch = actionPatch(current, operator);
        patch.setStatus(PurchaseTask.STATUS_CANCELLED);
        patch.setAcceptStatus(PurchaseTask.ACCEPT_REJECTED);
        patch.setTaskNo(current.getTaskNo());
        List<PurchaseTaskItem> lines = activeLines(current.getId());
        // 拒绝即整任务作废：未执行行回写请购明细取消量（02.1.4 §9）
        txService.decline(patch, current.getStatus(), current.getAcceptStatus(), lines, text,
                operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 改派/变更

    @Override
    public void reassign(PurchaseTaskUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseTask current = requireTask(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        assertVersion(current, request.getVersion());
        if (!Arrays.asList(PurchaseTask.STATUS_ASSIGNED, PurchaseTask.STATUS_IN_PROGRESS,
                PurchaseTask.STATUS_PARTIAL_COMPLETED).contains(current.getStatus())) {
            throw new ServiceException("当前状态 " + current.getStatus() + " 不支持部分改派数量");
        }
        PurchaseTaskItem line = requireLine(companyId, current.getId(), request.getRequestLineId());
        if (PurchaseTaskItem.LINE_CANCELLED.equals(line.getLineStatus())) {
            throw new ServiceException("已取消的任务行不能再改派");
        }
        if (request.getNewAssignedQty() == null
                || request.getNewAssignedQty().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("改派数量不能为空且不得为负");
        }
        String reason = requireText(request.getReason(), "改派原因", 500);
        BigDecimal netExecuted = nvl(executionMapper.sumNetQtyByTaskItem(companyId, line.getId()));
        if (request.getNewAssignedQty().compareTo(netExecuted) < 0) {
            throw new ServiceException("改派数量 " + request.getNewAssignedQty().toPlainString()
                    + " 不得低于已执行数量 " + netExecuted.toPlainString());
        }
        BigDecimal effectiveOthers = nvl(itemMapper.sumEffectiveAssigned(companyId,
                line.getRequestLineId(), current.getId()));
        Map<String, Object> requestLine = requireRequestLine(companyId, line.getRequestLineId());
        BigDecimal approved = approvedQty(requestLine);
        if (effectiveOthers.add(request.getNewAssignedQty()).compareTo(approved) > 0) {
            throw new ServiceException("有效分配量将超过请购核准数量 " + approved.toPlainString()
                    + "（其他任务已占 " + effectiveOthers.toPlainString() + "）");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REASSIGN", str(companyId),
                str(current.getId()), str(request.getVersion()), str(line.getId()),
                request.getNewAssignedQty().toPlainString(), reason));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        PurchaseTask patch = actionPatch(current, operator);
        patch.setStatus(current.getStatus());
        patch.setTaskNo(current.getTaskNo());
        PurchaseTaskItem linePatch = new PurchaseTaskItem();
        linePatch.setId(line.getId());
        linePatch.setAssignedQty(request.getNewAssignedQty());
        linePatch.setLineStatus(request.getNewAssignedQty().compareTo(BigDecimal.ZERO) == 0
                ? PurchaseTaskItem.LINE_CANCELLED : PurchaseTaskItem.LINE_CHANGED);
        if (request.getNewAssignedQty().compareTo(BigDecimal.ZERO) == 0) {
            linePatch.setCancelReason("改派为 0：" + reason);
        }
        linePatch.setRequestLineId(line.getRequestLineId());
        linePatch.setUpdatedBy(operator.getOperatorId());
        linePatch.setUpdatedAt(LocalDateTime.now());
        PurchaseTaskChange change = newChange(current, PurchaseTaskChange.TYPE_QTY, line, reason,
                PurchaseTaskChange.REVIEW_APPROVED, operator);
        change.setBeforeJson(writeMap("assignedQty", line.getAssignedQty()));
        change.setAfterJson(writeMap("assignedQty", request.getNewAssignedQty()));
        change.setReviewedBy(operator.getOperatorId());
        change.setReviewedAt(LocalDateTime.now());
        change.setReviewOpinion("改派动作端点即时生效");
        BigDecimal cancelDelta = line.getAssignedQty().subtract(request.getNewAssignedQty());
        txService.reassign(patch, linePatch, change,
                cancelDelta.compareTo(BigDecimal.ZERO) > 0 ? cancelDelta : null,
                operator, key, fingerprint);
    }

    @Override
    public String requestChange(PurchaseTaskUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseTask current = requireTask(companyId, request.getId());
        if (!Arrays.asList(PurchaseTask.STATUS_ASSIGNED, PurchaseTask.STATUS_IN_PROGRESS,
                PurchaseTask.STATUS_PARTIAL_COMPLETED, PurchaseTask.STATUS_COMPLETED)
                .contains(current.getStatus())) {
            throw new ServiceException("当前状态 " + current.getStatus() + " 不支持提交变更申请");
        }
        String changeType = requireText(request.getChangeType(), "变更类型", 24);
        if (!Arrays.asList(PurchaseTaskChange.TYPE_QTY, PurchaseTaskChange.TYPE_ITEM,
                PurchaseTaskChange.TYPE_SUPPLIER, PurchaseTaskChange.TYPE_DATE,
                PurchaseTaskChange.TYPE_OTHER).contains(changeType)) {
            throw new ServiceException("变更类型仅支持 QTY/ITEM/SUPPLIER/DATE/OTHER");
        }
        String reason = requireText(request.getReason(), "变更原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CHANGE_REQUEST", str(companyId),
                str(current.getId()), changeType, str(request.getRequestLineId()), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        PurchaseTaskChange change = new PurchaseTaskChange();
        change.setCompanyId(companyId);
        change.setTaskId(current.getId());
        change.setChangeType(changeType);
        change.setChangeReason(reason);
        change.setReviewStatus(PurchaseTaskChange.REVIEW_PENDING);
        change.setChangedBy(operator.getOperatorId());
        change.setChangedAt(LocalDateTime.now());
        change.setDelFlag("0");
        if (request.getRequestLineId() != null) {
            PurchaseTaskItem line = requireLine(companyId, current.getId(), request.getRequestLineId());
            change.setRequestLineId(line.getRequestLineId());
        }
        if (StringUtils.hasText(request.getBeforeJson()) || StringUtils.hasText(request.getAfterJson())) {
            change.setBeforeJson(trimToNull(request.getBeforeJson()));
            change.setAfterJson(trimToNull(request.getAfterJson()));
        } else if (PurchaseTaskChange.TYPE_DATE.equals(changeType)) {
            change.setBeforeJson(writeMap("plannedFinishDate", current.getPlannedFinishDate()));
            change.setAfterJson(writeMap("plannedFinishDate",
                    parseDate(request.getNewFinishDate(), "新计划完成日", false)));
        } else if (PurchaseTaskChange.TYPE_SUPPLIER.equals(changeType)) {
            if (request.getNewSupplierId() != null
                    && executionMapper.selectSupplierName(request.getNewSupplierId()) == null) {
                throw new ServiceException("目标供应商不存在或已删除");
            }
            change.setBeforeJson(writeMap("anchor", current.getTaskNo()));
            change.setAfterJson(writeMap("supplierId", request.getNewSupplierId()));
        } else if (PurchaseTaskChange.TYPE_QTY.equals(changeType)) {
            if (change.getRequestLineId() == null) {
                throw new ServiceException("数量变更必须指定请购明细行");
            }
            PurchaseTaskItem line = requireLine(companyId, current.getId(), request.getRequestLineId());
            change.setBeforeJson(writeMap("assignedQty", line.getAssignedQty()));
            change.setAfterJson(writeMap("assignedQty", request.getNewAssignedQty()));
        }
        return String.valueOf(txService.createChange(current, change, operator, key, fingerprint));
    }

    @Override
    public void reviewChange(Long changeId, Long companyId, Integer taskVersion, boolean approve,
                             String opinion, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        OptimisticLockUtils.requireVersion(taskVersion, LABEL);
        if (changeId == null) {
            throw new ServiceException("缺少变更单ID");
        }
        PurchaseTaskChange change = changeMapper.selectOne(Wrappers.<PurchaseTaskChange>lambdaQuery()
                .eq(PurchaseTaskChange::getId, changeId)
                .eq(PurchaseTaskChange::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (change == null) {
            throw new ServiceException("变更申请不存在或无权访问");
        }
        PurchaseTask task = requireTask(companyId, change.getTaskId());
        assertVersion(task, taskVersion);
        if (!PurchaseTaskChange.REVIEW_PENDING.equals(change.getReviewStatus())) {
            throw new ServiceException("该变更申请已复核完毕，当前结论：" + change.getReviewStatus());
        }
        String text = requireText(opinion, "复核意见", 500);
        // 02.1.4 §2 引 02.1.3 G5：申请人不得复核自己的变更（服务端硬校验，前端拦截可绕过）
        if (change.getChangedBy() != null && change.getChangedBy().equals(operator.getOperatorId())) {
            throw new ServiceException("变更复核人不得与申请人为同一人");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REVIEW_CHANGE", str(companyId),
                str(changeId), str(taskVersion), String.valueOf(approve), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        PurchaseTaskChange patch = new PurchaseTaskChange();
        patch.setId(change.getId());
        patch.setReviewStatus(approve ? PurchaseTaskChange.REVIEW_APPROVED
                : PurchaseTaskChange.REVIEW_REJECTED);
        patch.setReviewedBy(operator.getOperatorId());
        patch.setReviewedAt(LocalDateTime.now());
        patch.setReviewOpinion(text);
        // APPROVED ≠ 生效：此处只落复核结论，业务数据仍需改派/编辑动作端点触发
        txService.reviewChange(task, change, patch, approve, text, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 确认/关闭/取消

    @Override
    public void confirmResult(Long companyId, Long id, Integer version, boolean pass,
                              String remark, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseTask current = requireTask(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!PurchaseTask.CONFIRM_PENDING.equals(current.getConfirmStatus())) {
            throw new ServiceException("仅结果待确认的任务可执行确认，当前确认轨：" + current.getConfirmStatus());
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CONFIRM_RESULT", str(companyId),
                str(id), str(version), String.valueOf(pass), trim(remark)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        PurchaseTask patch = actionPatch(current, operator);
        patch.setTaskNo(current.getTaskNo());
        if (pass) {
            patch.setStatus(current.getStatus());
            patch.setConfirmStatus(PurchaseTask.CONFIRM_CONFIRMED);
            txService.transition(patch, current.getStatus(), "CONFIRM",
                    PurchaseTask.CONFIRM_PENDING, PurchaseTask.CONFIRM_CONFIRMED, "CONFIRM", null,
                    trimToNull(remark), operator, key, fingerprint);
            return;
        }
        String reason = requireText(remark, "退回原因", 500);
        patch.setStatus(PurchaseTask.STATUS_IN_PROGRESS);
        patch.setConfirmStatus(PurchaseTask.CONFIRM_REJECTED);
        txService.transition(patch, current.getStatus(), "REJECT",
                PurchaseTask.CONFIRM_PENDING, PurchaseTask.CONFIRM_REJECTED, "REJECT", null,
                reason, operator, key, fingerprint);
    }

    @Override
    public void close(Long companyId, Long id, Integer version, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseTask current = requireTask(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (PurchaseTask.STATUS_DRAFT.equals(current.getStatus())
                || PurchaseTask.STATUS_CLOSED.equals(current.getStatus())
                || PurchaseTask.STATUS_CANCELLED.equals(current.getStatus())) {
            throw new ServiceException("当前状态 " + current.getStatus() + " 不支持关闭");
        }
        if (executionMapper.countByTaskAndStatus(companyId, id, PurchaseExecution.STATUS_SUBMITTED) > 0) {
            throw new ServiceException("存在待确认的执行单，请先处理（确认/退回）再关闭");
        }
        String text = requireText(reason, "关闭原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CLOSE", str(companyId), str(id),
                str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        PurchaseTask patch = actionPatch(current, operator);
        patch.setStatus(PurchaseTask.STATUS_CLOSED);
        patch.setClosedFlag("1");
        patch.setClosedBy(operator.getOperatorId());
        patch.setClosedAt(LocalDateTime.now());
        patch.setCloseReason(text);
        patch.setTaskNo(current.getTaskNo());
        txService.transition(patch, current.getStatus(), "CLOSE", null, null, null, null, text,
                operator, key, fingerprint);
    }

    @Override
    public void reopen(Long companyId, Long id, Integer version, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseTask current = requireTask(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!PurchaseTask.STATUS_CLOSED.equals(current.getStatus())
                && !PurchaseTask.STATUS_COMPLETED.equals(current.getStatus())) {
            throw new ServiceException("仅已完成/已关闭任务可重开，当前状态：" + current.getStatus());
        }
        String text = requireText(reason, "重开原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REOPEN", str(companyId), str(id),
                str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.reopen(current, text, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, Integer version, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseTask current = requireTask(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!Arrays.asList(PurchaseTask.STATUS_DRAFT, PurchaseTask.STATUS_ASSIGNED,
                PurchaseTask.STATUS_IN_PROGRESS, PurchaseTask.STATUS_PARTIAL_COMPLETED)
                .contains(current.getStatus())) {
            throw new ServiceException("当前状态 " + current.getStatus() + " 不支持取消");
        }
        List<PurchaseTaskItem> lines = activeLines(current.getId());
        for (PurchaseTaskItem line : lines) {
            BigDecimal net = nvl(executionMapper.sumNetQtyByTaskItem(companyId, line.getId()));
            if (net.compareTo(BigDecimal.ZERO) > 0) {
                throw new ServiceException("明细行已有确认执行（净量 " + net.toPlainString()
                        + "），不能整体取消，请改用关闭或红冲执行单");
            }
        }
        String text = requireText(reason, "取消原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CANCEL", str(companyId), str(id),
                str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        PurchaseTask patch = actionPatch(current, operator);
        patch.setStatus(PurchaseTask.STATUS_CANCELLED);
        patch.setTaskNo(current.getTaskNo());
        txService.cancelTask(patch, current.getStatus(), lines, text, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部件与守卫

    /** 校验后的行（快照 + 数量），供实体化与指纹复用。 */
    private static final class TaskLine {
        Long requestLineId;
        BigDecimal assignedQty;
        String remark;
        Map<String, Object> source;
    }

    private PurchaseTask actionPatch(PurchaseTask current, OperatorContext operator) {
        PurchaseTask patch = new PurchaseTask();
        patch.setId(current.getId());
        patch.setCompanyId(current.getCompanyId());
        patch.setVersionNo(current.getVersionNo());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        return patch;
    }

    private void validateHeader(PurchaseTaskUpsertRequest request) {
        requireText(request.getTaskTitle(), "任务标题", 200);
        if (request.getBudgetAmount() != null
                && request.getBudgetAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("预算金额不能为负数");
        }
        String currency = trimToNull(request.getCurrencyCode());
        if (currency != null && currency.length() != 3) {
            throw new ServiceException("币种需为 3 位 ISO 代码");
        }
    }

    private Map<String, Object> requireAssignableRequest(Long companyId, Long requestId) {
        Map<String, Object> head = taskMapper.selectRequestForAssign(companyId, requestId);
        if (head == null) {
            throw new ServiceException("请购单不存在或无权访问");
        }
        String status = toStr(head.get("status"));
        if (!ASSIGNABLE_REQUEST_STATUS.contains(status)) {
            throw new ServiceException("请购单当前状态 " + status + " 不可分派任务（需已审核通过且在途）");
        }
        if ("1".equals(toStr(head.get("closedFlag")))) {
            throw new ServiceException("请购单已关闭，不能再拆任务");
        }
        return head;
    }

    private Map<String, Object> requireRequestLine(Long companyId, Long requestLineId) {
        if (requestLineId == null) {
            throw new ServiceException("缺少请购明细ID");
        }
        Map<String, Object> line = taskMapper.selectRequestLine(companyId, requestLineId);
        if (line == null) {
            throw new ServiceException("请购明细不存在或无权访问");
        }
        return line;
    }

    private List<TaskLine> validateAndBuildLines(Long companyId, Long requestId,
                                                 List<PurchaseTaskLineInput> inputs, Long excludeTaskId) {
        List<TaskLine> result = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        for (PurchaseTaskLineInput input : inputs) {
            if (input == null || input.getRequestLineId() == null) {
                throw new ServiceException("任务行缺少请购明细ID");
            }
            if (!seen.add(input.getRequestLineId())) {
                throw new ServiceException("同一任务内请购明细锚点重复：" + input.getRequestLineId());
            }
            if (input.getAssignedQty() == null || input.getAssignedQty().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("分配数量必须大于 0");
            }
            Map<String, Object> line = requireRequestLine(companyId, input.getRequestLineId());
            if (!Objects.equals(requestId, toLong(line.get("requestId")))) {
                throw new ServiceException("明细行 " + input.getRequestLineId() + " 不属于请购单 " + requestId);
            }
            BigDecimal approved = approvedQty(line);
            BigDecimal effective = nvl(itemMapper.sumEffectiveAssigned(companyId,
                    input.getRequestLineId(), excludeTaskId));
            if (effective.add(input.getAssignedQty()).compareTo(approved) > 0) {
                throw new ServiceException("行「" + toStr(line.get("itemNameSnapshot")) + "」分配超量：有效分配 "
                        + effective.toPlainString() + " + 本次 " + input.getAssignedQty().toPlainString()
                        + " 超过核准数量 " + approved.toPlainString());
            }
            TaskLine tl = new TaskLine();
            tl.requestLineId = input.getRequestLineId();
            tl.assignedQty = input.getAssignedQty();
            tl.remark = trimToNull(input.getRemark());
            tl.source = line;
            result.add(tl);
        }
        return result;
    }

    private List<PurchaseTaskItem> toEntities(List<TaskLine> lines) {
        List<PurchaseTaskItem> entities = new ArrayList<>();
        for (TaskLine tl : lines) {
            Map<String, Object> src = tl.source;
            PurchaseTaskItem item = new PurchaseTaskItem();
            item.setRequestLineId(tl.requestLineId);
            item.setAssignedQty(tl.assignedQty);
            item.setRemark(tl.remark);
            item.setItemId(toLong(src.get("itemId")));
            item.setItemCodeSnapshot(toStr(src.get("itemCodeSnapshot")));
            item.setItemNameSnapshot(toStr(src.get("itemNameSnapshot")));
            item.setSpecificationSnapshot(toStr(src.get("specificationSnapshot")));
            item.setUnitCode(toStr(src.get("unitCode")));
            item.setStockUnitCode(toStr(src.get("stockUnitCode")));
            item.setConversionFactor(toDecimal(src.get("conversionFactor")));
            item.setRequestedQty(toDecimal(src.get("requestedQty")));
            item.setLineStatus(PurchaseTaskItem.LINE_ASSIGNED);
            entities.add(item);
        }
        return entities;
    }

    private List<PurchaseTaskAssignee> buildAssignees(Long companyId, Long ownerUserId,
                                                      List<Long> collaboratorUserIds,
                                                      OperatorContext operator) {
        List<PurchaseTaskAssignee> result = new ArrayList<>();
        Set<Long> used = new LinkedHashSet<>();
        if (ownerUserId != null) {
            result.add(newAssignee(companyId, ownerUserId, PurchaseTask.ROLE_OWNER, operator, used));
        }
        if (collaboratorUserIds != null) {
            for (Long userId : collaboratorUserIds) {
                if (userId == null || Objects.equals(userId, ownerUserId)) {
                    continue;
                }
                result.add(newAssignee(companyId, userId, PurchaseTask.ROLE_COLLABORATOR, operator, used));
            }
        }
        return result;
    }

    private PurchaseTaskAssignee newAssignee(Long companyId, Long userId, String role,
                                             OperatorContext operator, Set<Long> used) {
        if (!used.add(userId)) {
            throw new ServiceException("参与人重复：" + userId);
        }
        Map<String, Object> snapshot = assigneeMapper.selectUserSnapshot(userId);
        if (snapshot == null) {
            throw new ServiceException("用户不存在或已停用：" + userId);
        }
        PurchaseTaskAssignee assignee = new PurchaseTaskAssignee();
        assignee.setCompanyId(companyId);
        assignee.setUserId(userId);
        assignee.setUserNameSnapshot(toStr(snapshot.get("userName")));
        assignee.setNickNameSnapshot(toStr(snapshot.get("nickName")));
        assignee.setParticipantRole(role);
        assignee.setAssignedBy(operator.getOperatorId());
        return assignee;
    }

    private PurchaseTaskChange newChange(PurchaseTask task, String changeType, PurchaseTaskItem line,
                                         String reason, String reviewStatus, OperatorContext operator) {
        PurchaseTaskChange change = new PurchaseTaskChange();
        change.setCompanyId(task.getCompanyId());
        change.setTaskId(task.getId());
        change.setRequestLineId(line == null ? null : line.getRequestLineId());
        change.setChangeType(changeType);
        change.setChangeReason(reason);
        change.setReviewStatus(reviewStatus);
        change.setChangedBy(operator.getOperatorId());
        change.setChangedAt(LocalDateTime.now());
        change.setDelFlag("0");
        return change;
    }

    private void assertOwnerActionAllowed(PurchaseTask current, OperatorContext operator, String action) {
        if (Objects.equals(current.getOwnerUserId(), operator.getOperatorId())) {
            return;
        }
        long joined = assigneeMapper.selectCount(Wrappers.<PurchaseTaskAssignee>lambdaQuery()
                .eq(PurchaseTaskAssignee::getTaskId, current.getId())
                .eq(PurchaseTaskAssignee::getUserId, operator.getOperatorId())
                .isNull(PurchaseTaskAssignee::getRevokedAt));
        if (joined > 0) {
            throw new ServiceException("仅任务负责人可执行「" + action + "」，协作人无权受理/拒绝");
        }
        throw new ServiceException("当前操作人不在任务参与人范围内，无权「" + action + "」");
    }

    private boolean hasLiveExecution(Long companyId, Long taskId) {
        return executionMapper.selectCount(Wrappers.<PurchaseExecution>lambdaQuery()
                .eq(PurchaseExecution::getTaskId, taskId)
                .eq(PurchaseExecution::getCompanyId, companyId)
                .ne(PurchaseExecution::getStatus, PurchaseExecution.STATUS_CANCELLED)) > 0;
    }

    private List<PurchaseTaskItem> activeLines(Long taskId) {
        return itemMapper.selectList(Wrappers.<PurchaseTaskItem>lambdaQuery()
                .eq(PurchaseTaskItem::getTaskId, taskId)
                .ne(PurchaseTaskItem::getLineStatus, PurchaseTaskItem.LINE_CANCELLED));
    }

    private PurchaseTaskItem requireLine(Long companyId, Long taskId, Long requestLineId) {
        if (requestLineId == null) {
            throw new ServiceException("缺少请购明细ID（任务行锚点）");
        }
        PurchaseTaskItem line = itemMapper.selectOne(Wrappers.<PurchaseTaskItem>lambdaQuery()
                .eq(PurchaseTaskItem::getTaskId, taskId)
                .eq(PurchaseTaskItem::getCompanyId, companyId)
                .eq(PurchaseTaskItem::getRequestLineId, requestLineId)
                .last("LIMIT 1"));
        if (line == null) {
            throw new ServiceException("该任务不存在此请购明细行");
        }
        return line;
    }

    private PurchaseTask requireTask(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或任务ID");
        }
        PurchaseTask current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("采购任务不存在或无权访问");
        }
        return current;
    }

    private void assertVersion(PurchaseTask current, Integer version) {
        if (!Objects.equals(current.getVersionNo(), version)) {
            throw new ServiceException("任务已被他人修改（当前版本 " + current.getVersionNo()
                    + "），请刷新后重试");
        }
    }

    private static BigDecimal approvedQty(Map<String, Object> requestLine) {
        BigDecimal approved = toDecimal(requestLine.get("approvedQty"));
        if (approved == null || approved.compareTo(BigDecimal.ZERO) <= 0) {
            approved = toDecimal(requestLine.get("requestedQty"));
        }
        return approved == null ? BigDecimal.ZERO : approved;
    }

    private static void assertDateRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && to.isBefore(from)) {
            throw new ServiceException("计划完成日不能早于计划开始日");
        }
    }

    // ------------------------------------------------------------ 序列化与小件

    private String writeJson(List<String> refs) {
        if (refs == null || refs.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(refs);
        } catch (tools.jackson.core.JacksonException ex) {
            throw new ServiceException("附件引用格式无效");
        }
    }

    private String writeMap(String key, Object value) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put(key, value);
        try {
            return objectMapper.writeValueAsString(map);
        } catch (tools.jackson.core.JacksonException ex) {
            throw new ServiceException("变更内容序列化失败");
        }
    }

    private String linesFingerprint(List<TaskLine> lines) {
        StringBuilder sb = new StringBuilder();
        for (TaskLine line : lines) {
            sb.append(line.requestLineId).append(':')
                    .append(line.assignedQty == null ? "" : line.assignedQty.toPlainString()).append(';');
        }
        return sb.toString();
    }

    private String collabFingerprint(List<Long> ids) {
        return ids == null ? "" : StringUtils.collectionToCommaDelimitedString(ids);
    }

    private static LocalDate parseDate(String value, String label, boolean required) {
        if (!StringUtils.hasText(value)) {
            if (required) {
                throw new ServiceException(label + "不能为空");
            }
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            throw new ServiceException(label + "格式需为 yyyy-MM-dd");
        }
    }

    private static Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static BigDecimal toDecimal(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Number) {
            return BigDecimal.valueOf(((Number) value).doubleValue());
        }
        try {
            return new BigDecimal(value.toString().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String toStr(Object value) {
        return value == null ? null : value.toString();
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return null;
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String requireText(String value, String label, int maxLength) {
        String text = trimToNull(value);
        if (text == null) {
            throw new ServiceException(label + "不能为空");
        }
        if (text.length() > maxLength) {
            throw new ServiceException(label + "超长，最多 " + maxLength + " 字符");
        }
        return text;
    }
}
