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
import com.bory.gad.purchase.domain.PurchaseExecutionItem;
import com.bory.gad.purchase.domain.PurchaseTask;
import com.bory.gad.purchase.domain.PurchaseTaskItem;
import com.bory.gad.purchase.dto.PurchaseExecutionItemInput;
import com.bory.gad.purchase.dto.PurchaseExecutionUpsertRequest;
import com.bory.gad.purchase.mapper.PurchaseExecutionMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskItemMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskMapper;
import com.bory.gad.purchase.service.DirectPurchaseLimitService;
import com.bory.gad.purchase.service.PurchaseExecutionCommandService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 采购执行写侧编排（GAD-02.1.5）。
 *
 * <p>金额链四要素（数量/单价/行金额/税额）各自落库不混算；财务税额缺失存 NULL 不写 0。
 * DIRECT 类型走限额三重校验 + 拆单三式检测；REVERSED 走独立负数冲销单，原单不覆盖净额。
 */
@Service
public class PurchaseExecutionCommandServiceImpl implements PurchaseExecutionCommandService {

    private static final String BIZ = PurchaseExecutionTxService.BIZ;

    private static final String LABEL = "采购执行单";

    private static final Set<String> EXECUTABLE_TASK_STATUS = new HashSet<>(Arrays.asList(
            PurchaseTask.STATUS_ASSIGNED, PurchaseTask.STATUS_IN_PROGRESS,
            PurchaseTask.STATUS_PARTIAL_COMPLETED));

    private static final Set<String> LINE_TYPES =
            new HashSet<>(Arrays.asList(PurchaseExecutionItem.LINE_STOCK,
                    PurchaseExecutionItem.LINE_DELIVERY, PurchaseExecutionItem.LINE_NON_STOCK));

    private static final Set<String> EXECUTION_TYPES =
            new HashSet<>(Arrays.asList(PurchaseExecution.TYPE_DIRECT,
                    PurchaseExecution.TYPE_AGREEMENT, PurchaseExecution.TYPE_ORDER));

    private final PurchaseExecutionMapper executionMapper;

    private final PurchaseTaskMapper taskMapper;

    private final PurchaseTaskItemMapper taskItemMapper;

    private final PurchaseExecutionTxService txService;

    private final DirectPurchaseLimitService limitService;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    private final ObjectMapper objectMapper;

    public PurchaseExecutionCommandServiceImpl(PurchaseExecutionMapper executionMapper,
                                               PurchaseTaskMapper taskMapper,
                                               PurchaseTaskItemMapper taskItemMapper,
                                               PurchaseExecutionTxService txService,
                                               DirectPurchaseLimitService limitService,
                                               IdempotencyGuard idempotencyGuard,
                                               CompanyScopeResolver companyScopeResolver,
                                               BusinessNumberGenerator numberGenerator,
                                               ObjectMapper objectMapper) {
        this.executionMapper = executionMapper;
        this.taskMapper = taskMapper;
        this.taskItemMapper = taskItemMapper;
        this.txService = txService;
        this.limitService = limitService;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 建档/编辑

    @Override
    public String create(PurchaseExecutionUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() != null) {
            throw new ServiceException("新建执行单不允许携带ID");
        }
        PurchaseTask task = requireExecutableTask(companyId, request.getTaskId());
        List<Row> rows = validateAndBuild(companyId, task, request, null);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CREATE", str(companyId),
                str(task.getId()), trim(request.getExecutionType()), str(request.getSupplierId()),
                trim(request.getPurchaseDate()), rowsFingerprint(rows), str(request.getVersion())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DirectVerdict direct = applyDirectChecks(companyId, task, request, rows, operator, null);
        PurchaseExecution execution = new PurchaseExecution();
        execution.setCompanyId(companyId);
        execution.setExecutionNo(numberGenerator.next(BIZ, null));
        execution.setTaskId(task.getId());
        execution.setTaskNoSnapshot(task.getTaskNo());
        execution.setRequestId(task.getRequestId());
        execution.setExecutionType(request.getExecutionType().trim());
        execution.setAuthorizationBasis(direct.basis);
        execution.setSupplierId(request.getSupplierId());
        execution.setSupplierNameSnapshot(requireSupplier(request.getSupplierId()));
        execution.setExecutorId(request.getExecutorId() != null ? request.getExecutorId()
                : operator.getOperatorId());
        execution.setPurchaseDate(parseDate(request.getPurchaseDate(), "采购日期", true));
        execution.setAmount(sum(rows));
        execution.setTaxAmount(request.getTaxAmount());
        execution.setCurrencyCode(firstNonBlank(trimToNull(request.getCurrencyCode()), task.getCurrencyCode(),
                "CNY"));
        execution.setStatus(PurchaseExecution.STATUS_DRAFT);
        execution.setPoSyncStatus(PurchaseExecution.TYPE_ORDER.equals(execution.getExecutionType())
                ? PurchaseExecution.PO_PENDING : PurchaseExecution.PO_NOT_APPLICABLE);
        execution.setSplitCheckNote(direct.note);
        execution.setAttachmentRefs(writeJson(request.getAttachmentRefs()));
        execution.setRemark(trimToNull(request.getRemark()));
        List<PurchaseExecutionItem> items = new ArrayList<>();
        for (Row row : rows) {
            items.add(row.toItem(execution.getCurrencyCode()));
        }
        try {
            return String.valueOf(txService.create(execution, items, operator, key, fingerprint));
        } catch (org.springframework.dao.DuplicateKeyException ex) {
            throw new ServiceException("并发创建冲突，请刷新后重试");
        }
    }

    @Override
    public void update(PurchaseExecutionUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseExecution current = requireExecution(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        assertVersion(current, request.getVersion());
        if (!PurchaseExecution.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿执行单可整体修改；提交后请走退回/红冲通道");
        }
        PurchaseTask task = requireExecutableTask(companyId, current.getTaskId());
        List<Row> rows = validateAndBuild(companyId, task, request, current.getId());
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "UPDATE", str(companyId),
                str(current.getId()), str(request.getVersion()), trim(request.getExecutionType()),
                str(request.getSupplierId()), trim(request.getPurchaseDate()), rowsFingerprint(rows)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        DirectVerdict direct = applyDirectChecks(companyId, task, request, rows, operator, current.getId());
        PurchaseExecution patch = new PurchaseExecution();
        patch.setId(current.getId());
        patch.setCompanyId(companyId);
        patch.setVersionNo(request.getVersion());
        patch.setExecutionType(request.getExecutionType().trim());
        patch.setAuthorizationBasis(direct.basis);
        patch.setSupplierId(request.getSupplierId());
        patch.setSupplierNameSnapshot(requireSupplier(request.getSupplierId()));
        patch.setExecutorId(request.getExecutorId() != null ? request.getExecutorId()
                : current.getExecutorId());
        patch.setPurchaseDate(parseDate(request.getPurchaseDate(), "采购日期", true));
        patch.setAmount(sum(rows));
        patch.setTaxAmount(request.getTaxAmount());
        patch.setCurrencyCode(firstNonBlank(trimToNull(request.getCurrencyCode()), current.getCurrencyCode(),
                "CNY"));
        patch.setSplitCheckNote(direct.note);
        patch.setAttachmentRefs(writeJson(request.getAttachmentRefs()));
        patch.setRemark(trimToNull(request.getRemark()));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        List<PurchaseExecutionItem> items = new ArrayList<>();
        for (Row row : rows) {
            items.add(row.toItem(patch.getCurrencyCode()));
        }
        txService.update(patch, items, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 提交/确认/退回

    @Override
    public void submit(Long companyId, Long id, Integer version, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseExecution current = requireExecution(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!PurchaseExecution.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿执行单可提交，当前状态：" + current.getStatus());
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "SUBMIT", str(companyId),
                str(id), str(version)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        List<PurchaseExecutionItem> items = txService.selectItems(id);
        if (items.isEmpty()) {
            throw new ServiceException("执行单没有明细行，不能提交");
        }
        PurchaseTask task = requireTask(companyId, current.getTaskId());
        // 占用守卫（PUR-X02）：Σ(确认净额 + 在途) ≤ 任务行分配量
        for (PurchaseExecutionItem item : items) {
            if (item.getTaskItemId() == null) {
                continue;
            }
            PurchaseTaskItem line = taskItemMapper.selectById(item.getTaskItemId());
            if (line == null || !Objects.equals(line.getTaskId(), task.getId())
                    || PurchaseTaskItem.LINE_CANCELLED.equals(line.getLineStatus())) {
                throw new ServiceException("明细行引用的任务行已取消或不属于该任务");
            }
            BigDecimal occupied = nvl(executionMapper.sumOccupiedQtyByTaskItem(companyId,
                    item.getTaskItemId(), id)).add(nvl(item.getPurchasedQty()));
            BigDecimal assigned = line.getAssignedQty() == null ? BigDecimal.ZERO : line.getAssignedQty();
            if (occupied.compareTo(assigned) > 0) {
                throw new ServiceException("行「" + line.getItemNameSnapshot() + "」提交后将超出分配量："
                        + occupied.toPlainString() + " > " + assigned.toPlainString());
            }
        }
        PurchaseExecution patch = new PurchaseExecution();
        patch.setId(current.getId());
        patch.setCompanyId(companyId);
        patch.setVersionNo(version);
        patch.setStatus(PurchaseExecution.STATUS_SUBMITTED);
        patch.setRejectReason(null);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        if (PurchaseExecution.TYPE_DIRECT.equals(current.getExecutionType())) {
            // 提交时点重跑拆单检测（时间窗可能已变化）
            List<Row> rows = rowsFromItems(items, current);
            PurchaseExecutionUpsertRequest probe = new PurchaseExecutionUpsertRequest();
            probe.setExecutionType(current.getExecutionType());
            probe.setSupplierId(current.getSupplierId());
            probe.setExecutorId(current.getExecutorId());
            probe.setPurchaseDate(current.getPurchaseDate() == null ? null : current.getPurchaseDate().toString());
            DirectVerdict direct = applyDirectChecks(companyId, task, probe, rows, operator, id);
            patch.setAuthorizationBasis(direct.basis);
            patch.setSplitCheckNote(direct.note);
        }
        txService.submit(patch, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, Integer version, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseExecution current = requireExecution(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!PurchaseExecution.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交的执行单可确认，当前状态：" + current.getStatus());
        }
        // G10 / 02.1.5 §5.4：执行人不得确认自己的采购结果，前端拦截不可代替服务端校验
        Long executor = current.getExecutorId() != null ? current.getExecutorId() : current.getCreatedBy();
        if (Objects.equals(executor, operator.getOperatorId())) {
            throw new ServiceException("确认人不得为执行人本人（G10）");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CONFIRM", str(companyId),
                str(id), str(version)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        PurchaseExecution patch = new PurchaseExecution();
        patch.setId(current.getId());
        patch.setCompanyId(companyId);
        patch.setVersionNo(version);
        patch.setStatus(PurchaseExecution.STATUS_CONFIRMED);
        patch.setConfirmedBy(operator.getOperatorId());
        patch.setConfirmedAt(LocalDateTime.now());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.confirm(current, patch, txService.selectItems(id), operator, key, fingerprint);
    }

    @Override
    public void returnBack(Long companyId, Long id, Integer version, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseExecution current = requireExecution(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!PurchaseExecution.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交的执行单可退回，当前状态：" + current.getStatus());
        }
        String text = requireText(reason, "退回原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "RETURN", str(companyId),
                str(id), str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        PurchaseExecution patch = new PurchaseExecution();
        patch.setId(current.getId());
        patch.setCompanyId(companyId);
        patch.setVersionNo(version);
        patch.setStatus(PurchaseExecution.STATUS_DRAFT);
        patch.setRejectReason(text);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.returnBack(current, patch, text, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, Integer version, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseExecution current = requireExecution(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!PurchaseExecution.STATUS_DRAFT.equals(current.getStatus())
                && !PurchaseExecution.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("已确认执行单不能取消，请走红冲；当前状态：" + current.getStatus());
        }
        String text = requireText(reason, "取消原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CANCEL", str(companyId),
                str(id), str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        PurchaseExecution patch = new PurchaseExecution();
        patch.setId(current.getId());
        patch.setCompanyId(companyId);
        patch.setVersionNo(version);
        patch.setStatus(PurchaseExecution.STATUS_CANCELLED);
        patch.setRemark(appendRemark(current.getRemark(), "取消：" + text));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.cancel(current, patch, text, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 红冲/回填订单

    @Override
    public String reverse(Long companyId, Long id, Integer version, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseExecution current = requireExecution(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!PurchaseExecution.STATUS_CONFIRMED.equals(current.getStatus())) {
            throw new ServiceException("仅已确认执行单可红冲，当前状态：" + current.getStatus());
        }
        if (current.getReversalOfId() != null) {
            throw new ServiceException("冲销单本身不能再冲销");
        }
        if (executionMapper.countActiveReversals(companyId, id) > 0)
        {
            throw new ServiceException("该执行单已存在有效冲销单，不允许重复红冲");
        }
        BigDecimal covered = nvl(executionMapper.sumNetAmountCoveringReversals(companyId, id));
        if (covered.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("净额已为 0 或负数，无需再冲销");
        }
        String text = requireText(reason, "冲销原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REVERSE", str(companyId),
                str(id), str(version), text));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        List<PurchaseExecutionItem> originals = txService.selectItems(id);
        PurchaseExecution reversal = new PurchaseExecution();
        reversal.setCompanyId(companyId);
        reversal.setExecutionNo(numberGenerator.next(BIZ, null));
        reversal.setTaskId(current.getTaskId());
        reversal.setTaskNoSnapshot(current.getTaskNoSnapshot());
        reversal.setRequestId(current.getRequestId());
        reversal.setExecutionType(current.getExecutionType());
        reversal.setAuthorizationBasis(current.getAuthorizationBasis());
        reversal.setSupplierId(current.getSupplierId());
        reversal.setSupplierNameSnapshot(current.getSupplierNameSnapshot());
        reversal.setExecutorId(current.getExecutorId());
        reversal.setPurchaseDate(LocalDate.now());
        reversal.setAmount(nvl(current.getAmount()).negate());
        reversal.setTaxAmount(current.getTaxAmount() == null ? null : current.getTaxAmount().negate());
        reversal.setCurrencyCode(current.getCurrencyCode());
        reversal.setStatus(PurchaseExecution.STATUS_CONFIRMED);
        reversal.setPoSyncStatus(current.getPoSyncStatus());
        reversal.setConfirmedBy(operator.getOperatorId());
        reversal.setConfirmedAt(LocalDateTime.now());
        reversal.setReversalOfId(current.getId());
        reversal.setReverseReason(text);
        reversal.setSplitCheckNote("红冲原单 " + current.getExecutionNo() + "，全额负数冲销");
        reversal.setRemark(appendRemark(current.getRemark(), null));
        List<PurchaseExecutionItem> reversalItems = new ArrayList<>();
        for (PurchaseExecutionItem src : originals) {
            PurchaseExecutionItem neg = new PurchaseExecutionItem();
            neg.setRequestLineId(src.getRequestLineId());
            neg.setTaskItemId(src.getTaskItemId());
            neg.setItemId(src.getItemId());
            neg.setItemCodeSnapshot(src.getItemCodeSnapshot());
            neg.setItemNameSnapshot(src.getItemNameSnapshot());
            neg.setSpecificationSnapshot(src.getSpecificationSnapshot());
            neg.setUnitCode(src.getUnitCode());
            neg.setStockUnitCode(src.getStockUnitCode());
            neg.setConversionFactor(src.getConversionFactor());
            neg.setPurchasedQty(nvl(src.getPurchasedQty()).negate());
            neg.setStockQty(src.getStockQty() == null ? null : src.getStockQty().negate());
            neg.setUnitPrice(src.getUnitPrice());
            neg.setAmount(nvl(src.getAmount()).negate());
            neg.setCurrencyCode(src.getCurrencyCode());
            neg.setSupplierItemCode(src.getSupplierItemCode());
            neg.setLineType(src.getLineType());
            neg.setRemark("冲销行");
            reversalItems.add(neg);
        }
        PurchaseExecution originalPatch = new PurchaseExecution();
        originalPatch.setId(current.getId());
        originalPatch.setCompanyId(companyId);
        originalPatch.setVersionNo(version);
        originalPatch.setStatus(PurchaseExecution.STATUS_REVERSED);
        originalPatch.setUpdatedBy(operator.getOperatorId());
        originalPatch.setUpdatedAt(LocalDateTime.now());
        return String.valueOf(txService.reverse(current, originalPatch, reversal, reversalItems,
                text, operator, key, fingerprint));
    }

    @Override
    public void linkOrder(Long companyId, Long id, Integer version, String poRefNo, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        PurchaseExecution current = requireExecution(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!PurchaseExecution.TYPE_ORDER.equals(current.getExecutionType())) {
            throw new ServiceException("仅「转采购订单」类型执行单需要回填订单号");
        }
        if (PurchaseExecution.PO_SYNCED.equals(current.getPoSyncStatus())) {
            throw new ServiceException("该执行单已关联采购订单：" + current.getPoRefNo());
        }
        String text = requireText(poRefNo, "采购订单号", 64);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "LINK_ORDER", str(companyId),
                str(id), str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        PurchaseExecution patch = new PurchaseExecution();
        patch.setId(current.getId());
        patch.setCompanyId(companyId);
        patch.setVersionNo(version);
        patch.setPoRefNo(text);
        patch.setPoSyncStatus(PurchaseExecution.PO_SYNCED);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.linkOrder(current, patch, text, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验装配

    /** 行装配中间态（快照 + 金额计算结果）。 */
    private static final class Row {
        Long taskItemId;
        Long requestLineId;
        Long itemId;
        String itemCodeSnapshot;
        String itemNameSnapshot;
        String specificationSnapshot;
        String unitCode;
        String stockUnitCode;
        BigDecimal conversionFactor;
        BigDecimal requestedQtySnapshot;
        BigDecimal qty;
        BigDecimal stockQty;
        BigDecimal unitPrice;
        BigDecimal amount;
        String supplierItemCode;
        String lineType;
        String remark;

        PurchaseExecutionItem toItem(String currency) {
            PurchaseExecutionItem item = new PurchaseExecutionItem();
            item.setTaskItemId(taskItemId);
            item.setRequestLineId(requestLineId);
            item.setItemId(itemId);
            item.setItemCodeSnapshot(itemCodeSnapshot);
            item.setItemNameSnapshot(itemNameSnapshot);
            item.setSpecificationSnapshot(specificationSnapshot);
            item.setUnitCode(unitCode);
            item.setStockUnitCode(stockUnitCode);
            item.setConversionFactor(conversionFactor == null ? BigDecimal.ONE : conversionFactor);
            item.setPurchasedQty(qty);
            item.setStockQty(stockQty);
            item.setUnitPrice(unitPrice);
            item.setAmount(amount);
            item.setCurrencyCode(currency);
            item.setSupplierItemCode(supplierItemCode);
            item.setLineType(lineType);
            item.setRemark(remark);
            return item;
        }
    }

    private List<Row> validateAndBuild(Long companyId, PurchaseTask task,
                                       PurchaseExecutionUpsertRequest request, Long excludeExecutionId) {
        if (!StringUtils.hasText(request.getExecutionType())
                || !EXECUTION_TYPES.contains(request.getExecutionType().trim())) {
            throw new ServiceException("执行类型仅支持 DIRECT/AGREEMENT/ORDER");
        }
        if (request.getSupplierId() == null) {
            throw new ServiceException("请选择供应商");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new ServiceException("执行单至少包含一条明细");
        }
        List<Row> rows = new ArrayList<>();
        Set<Long> seenTaskItems = new HashSet<>();
        for (PurchaseExecutionItemInput input : request.getItems()) {
            if (input == null || input.getTaskItemId() == null) {
                throw new ServiceException("执行明细缺少任务行引用");
            }
            if (!seenTaskItems.add(input.getTaskItemId())) {
                throw new ServiceException("同一执行单内任务行重复：" + input.getTaskItemId());
            }
            if (input.getPurchasedQty() == null || input.getPurchasedQty().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("采购数量必须大于 0");
            }
            if (input.getUnitPrice() == null || input.getUnitPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("采购单价不能为空且不得为负");
            }
            String lineType = StringUtils.hasText(input.getLineType())
                    ? input.getLineType().trim() : PurchaseExecutionItem.LINE_STOCK;
            if (!LINE_TYPES.contains(lineType)) {
                throw new ServiceException("行类型仅支持 STOCK/DELIVERY/NON_STOCK");
            }
            PurchaseTaskItem line = taskItemMapper.selectOne(Wrappers.<PurchaseTaskItem>lambdaQuery()
                    .eq(PurchaseTaskItem::getId, input.getTaskItemId())
                    .eq(PurchaseTaskItem::getCompanyId, companyId)
                    .eq(PurchaseTaskItem::getTaskId, task.getId())
                    .last("LIMIT 1"));
            if (line == null) {
                throw new ServiceException("任务行不存在或不属于该任务");
            }
            if (PurchaseTaskItem.LINE_CANCELLED.equals(line.getLineStatus())) {
                throw new ServiceException("任务行已取消，不能执行：" + line.getItemNameSnapshot());
            }
            Row row = new Row();
            row.taskItemId = line.getId();
            row.requestLineId = line.getRequestLineId();
            row.itemId = line.getItemId();
            row.itemCodeSnapshot = line.getItemCodeSnapshot();
            row.itemNameSnapshot = line.getItemNameSnapshot();
            row.specificationSnapshot = line.getSpecificationSnapshot();
            row.unitCode = line.getUnitCode();
            row.stockUnitCode = line.getStockUnitCode();
            row.conversionFactor = line.getConversionFactor();
            row.qty = input.getPurchasedQty();
            BigDecimal factor = line.getConversionFactor() == null ? BigDecimal.ONE : line.getConversionFactor();
            row.stockQty = input.getPurchasedQty().multiply(factor).setScale(6, RoundingMode.HALF_UP);
            row.unitPrice = input.getUnitPrice();
            row.amount = input.getPurchasedQty().multiply(input.getUnitPrice()).setScale(6, RoundingMode.HALF_UP);
            row.supplierItemCode = trimToNull(input.getSupplierItemCode());
            row.lineType = lineType;
            row.remark = trimToNull(input.getRemark());
            rows.add(row);
        }
        return rows;
    }

    /** DIRECT 执行：限额三重校验（角色/分类/单笔）+ 拆单三式，返回依据与核查结论。 */
    private static final class DirectVerdict {
        String basis;
        String note;
    }

    private DirectVerdict applyDirectChecks(Long companyId, PurchaseTask task,
                                            PurchaseExecutionUpsertRequest request, List<Row> rows,
                                            OperatorContext operator, Long excludeExecutionId) {
        DirectVerdict verdict = new DirectVerdict();
        if (!PurchaseExecution.TYPE_DIRECT.equals(trim(request.getExecutionType()))) {
            verdict.basis = PurchaseExecution.TYPE_AGREEMENT.equals(trim(request.getExecutionType()))
                    ? PurchaseExecution.AUTH_CONTRACT : null;
            return verdict;
        }
        Long executorId = request.getExecutorId() != null ? request.getExecutorId() : operator.getOperatorId();
        LocalDate purchaseDate = parseDate(request.getPurchaseDate(), "采购日期", true);
        BigDecimal amount = sum(rows);
        Long categoryId = firstCategoryId(companyId, rows);
        verdict.basis = limitService.assertDirectPurchaseAllowed(companyId, executorId, categoryId,
                purchaseDate, amount);
        verdict.note = limitService.assertNoSplitAvoidance(companyId, task.getId(),
                request.getSupplierId(), categoryId, purchaseDate, executorId, amount, excludeExecutionId);
        return verdict;
    }

    private List<Row> rowsFromItems(List<PurchaseExecutionItem> items, PurchaseExecution execution) {
        List<Row> rows = new ArrayList<>();
        for (PurchaseExecutionItem item : items) {
            Row row = new Row();
            row.qty = item.getPurchasedQty();
            row.unitPrice = item.getUnitPrice();
            row.amount = item.getAmount();
            row.requestLineId = item.getRequestLineId();
            rows.add(row);
        }
        if (execution.getAmount() != null && rows.isEmpty()) {
            Row row = new Row();
            row.amount = execution.getAmount();
            row.qty = BigDecimal.ZERO;
            rows.add(row);
        }
        return rows;
    }

    private Long firstCategoryId(Long companyId, List<Row> rows) {
        for (Row row : rows) {
            if (row.requestLineId == null) {
                continue;
            }
            Map<String, Object> line = taskMapper.selectRequestLine(companyId, row.requestLineId);
            if (line != null && line.get("categoryId") != null) {
                return ((Number) line.get("categoryId")).longValue();
            }
        }
        return null;
    }

    // ------------------------------------------------------------ helpers

    private PurchaseTask requireTask(Long companyId, Long taskId) {
        PurchaseTask task = taskMapper.selectOne(Wrappers.<PurchaseTask>lambdaQuery()
                .eq(PurchaseTask::getId, taskId)
                .eq(PurchaseTask::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (task == null) {
            throw new ServiceException("采购任务不存在或无权访问");
        }
        return task;
    }

    private PurchaseTask requireExecutableTask(Long companyId, Long taskId) {
        PurchaseTask task = requireTask(companyId, taskId);
        if (!EXECUTABLE_TASK_STATUS.contains(task.getStatus())) {
            throw new ServiceException("任务当前状态 " + task.getStatus() + " 不允许登记执行");
        }
        return task;
    }

    private PurchaseExecution requireExecution(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或执行单ID");
        }
        PurchaseExecution current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("采购执行单不存在或无权访问");
        }
        return current;
    }

    private String requireSupplier(Long supplierId) {
        String name = executionMapper.selectSupplierName(supplierId);
        if (name == null) {
            throw new ServiceException("供应商不存在或已删除");
        }
        return name;
    }

    private void assertVersion(PurchaseExecution current, Integer version) {
        if (!Objects.equals(current.getVersionNo(), version)) {
            throw new ServiceException("执行单已被他人修改（当前版本 " + current.getVersionNo()
                    + "），请刷新后重试");
        }
    }

    private static BigDecimal sum(List<Row> rows) {
        BigDecimal total = BigDecimal.ZERO;
        for (Row row : rows) {
            total = total.add(row.amount == null ? BigDecimal.ZERO : row.amount);
        }
        return total.setScale(6, RoundingMode.HALF_UP);
    }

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

    private String rowsFingerprint(List<Row> rows) {
        StringBuilder sb = new StringBuilder();
        for (Row row : rows) {
            sb.append(row.taskItemId).append(':')
                    .append(row.qty == null ? "" : row.qty.toPlainString()).append(':')
                    .append(row.unitPrice == null ? "" : row.unitPrice.toPlainString()).append(';');
        }
        return sb.toString();
    }

    private static String appendRemark(String existing, String addition) {
        if (!StringUtils.hasText(existing)) {
            return addition;
        }
        return addition == null ? existing : existing + "；" + addition;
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

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Integer value) {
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
