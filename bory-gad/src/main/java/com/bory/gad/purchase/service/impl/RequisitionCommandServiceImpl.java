package com.bory.gad.purchase.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.purchase.constants.ItemRules;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.ItemSupplier;
import com.bory.gad.purchase.domain.PurchaseRequestChange;
import com.bory.gad.purchase.domain.Requisition;
import com.bory.gad.purchase.domain.RequisitionLine;
import com.bory.gad.purchase.dto.RequisitionLineInput;
import com.bory.gad.purchase.dto.RequisitionUpsertRequest;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.ItemSupplierMapper;
import com.bory.gad.purchase.mapper.RequisitionLineMapper;
import com.bory.gad.purchase.mapper.RequisitionMapper;
import com.bory.gad.purchase.mapper.SupplyDictMapper;
import com.bory.gad.purchase.service.RequisitionCommandService;
import com.bory.gad.site.office.gateway.LocationValidationResult;
import com.bory.gad.site.office.gateway.OfficeSiteLocationGateway;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 请购单写侧编排（GAD-02.1.3 冻结口径）。
 *
 * <p>每个动作端点独立：取操作人 → 公司范围断言 → 幂等键与指纹（命中重放直接返回）→
 * 状态前置与业务闸门 → 事务落库（主表 CAS + 双维状态日志 + 审核留痕 + 幂等记录同事务）。
 *
 * <p>关键口径：APPROVED 只代表审核结论；业务态只由动作与下游回写推进；
 * 提交闸门要求全部明细物品 ACTIVE（02.1.1 §7 / IT-E06，待确认物品拒绝并列出行号与物品名）；
 * 提交闸门同时要求逐行交付地点必填且经地点端口有效（02.1.3 G1/RQ-E08），
 * 预算缺失须填说明（G8）；变更 DEMAND/COST 返审并累加 change_count，BASIC 不动状态只留痕（REQ-T01），
 * 变更前后快照落 gad_purchase_request_change（§6，编号 GAD_PURCHASE_REQUEST_CHANGE）。
 */
@Service
public class RequisitionCommandServiceImpl implements RequisitionCommandService {

    private static final Logger log = LoggerFactory.getLogger(RequisitionCommandServiceImpl.class);

    private static final String BIZ = RequisitionTxService.BIZ;

    /** 变更单编号规则（gad_number_rule 已播种：GAD-PC 前缀）。 */
    private static final String CHANGE_BIZ = "GAD_PURCHASE_REQUEST_CHANGE";

    private static final String LABEL = "行政采购申请单";

    private static final String UNIT_DICT = "gad_supply_unit";

    private static final Set<String> PRIORITIES = new HashSet<>(Arrays.asList("LOW", "NORMAL", "HIGH", "URGENT"));

    private static final Set<String> DEMAND_TYPES = new HashSet<>(Arrays.asList("BASIC", "DEMAND", "COST"));

    private static final Set<String> CHANGE_TYPES = new HashSet<>(Arrays.asList("BASIC", "DEMAND", "COST"));

    private static final Set<String> BUDGET_STATES =
            new HashSet<>(Arrays.asList("NOT_CHECKED", "CHECKED_PASS", "CHECKED_FAIL", "BUDGET_MISSING"));

    private static final Set<String> LINE_TYPES = new HashSet<>(Arrays.asList("STOCK", "DELIVERY", "NON_STOCK"));

    private final RequisitionMapper requisitionMapper;

    private final RequisitionLineMapper lineMapper;

    private final ItemMapper itemMapper;

    private final ItemSupplierMapper itemSupplierMapper;

    private final SupplyDictMapper dictMapper;

    private final RequisitionTxService txService;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    private final ObjectProvider<OfficeSiteLocationGateway> locationGatewayProvider;

    private final ObjectMapper objectMapper;

    public RequisitionCommandServiceImpl(RequisitionMapper requisitionMapper, RequisitionLineMapper lineMapper,
                                         ItemMapper itemMapper, ItemSupplierMapper itemSupplierMapper,
                                         SupplyDictMapper dictMapper, RequisitionTxService txService,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver,
                                         BusinessNumberGenerator numberGenerator,
                                         ObjectProvider<OfficeSiteLocationGateway> locationGatewayProvider,
                                         ObjectMapper objectMapper) {
        this.requisitionMapper = requisitionMapper;
        this.lineMapper = lineMapper;
        this.itemMapper = itemMapper;
        this.itemSupplierMapper = itemSupplierMapper;
        this.dictMapper = dictMapper;
        this.txService = txService;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
        this.locationGatewayProvider = locationGatewayProvider;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 草稿

    @Override
    public String create(RequisitionUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        validateHeader(request);
        List<RequisitionLineInput> inputs = inputs(request);
        String fingerprint = RequestFingerprint.of(concat(Arrays.asList(BIZ, "CREATE", str(companyId),
                trim(request.getRequestDate()), trim(request.getRequiredDate()), trim(request.getRequestReason()),
                trim(request.getPriority()), trim(request.getDemandType()), trim(request.getBudgetState()),
                trim(request.getBudgetAbsentReason())), lineParts(inputs)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        Requisition req = new Requisition();
        req.setCompanyId(companyId);
        req.setRequestNo(numberGenerator.next(BIZ, null));
        req.setRequestDate(StringUtils.hasText(request.getRequestDate())
                ? parseDate(request.getRequestDate(), "申请日期") : LocalDate.now());
        req.setRequiredDate(parseDate(request.getRequiredDate(), "期望到货日期"));
        req.setApplicantId(operator.getOperatorId());
        req.setApplicantDeptId(currentDeptId());
        req.setRequestReason(requireText(request.getRequestReason(), "申请事由", 500));
        req.setDeliveryLocationId(request.getDeliveryLocationId());
        req.setDeliveryAddressSnapshot(trimToNull(request.getDeliveryAddressSnapshot(), 300, "收货地址"));
        req.setReceiverName(trimToNull(request.getReceiverName(), 100, "收货人"));
        req.setReceiverPhone(trimToNull(request.getReceiverPhone(), 32, "收货电话"));
        req.setAttachmentRefs(normalizeAttachmentRefs(request.getAttachmentRefs()));
        req.setBudgetState(StringUtils.hasText(request.getBudgetState())
                ? request.getBudgetState().trim() : "NOT_CHECKED");
        req.setBudgetRef(trimToNull(request.getBudgetRef(), 100, "预算引用"));
        req.setBudgetAbsentReason(trimToNull(request.getBudgetAbsentReason(), 500, "预算缺失说明"));
        req.setCostCenterId(request.getCostCenterId());
        req.setProjectRef(trimToNull(request.getProjectRef(), 100, "项目引用"));
        req.setPriority(StringUtils.hasText(request.getPriority()) ? request.getPriority().trim() : "NORMAL");
        req.setDemandType(StringUtils.hasText(request.getDemandType()) ? request.getDemandType().trim() : "DEMAND");
        req.setCurrencyCode(StringUtils.hasText(request.getCurrencyCode())
                ? request.getCurrencyCode().trim().toUpperCase() : "CNY");
        req.setRemark(trimToNull(request.getRemark(), 500, "备注"));
        // D05/G1：明细交付地点与需求日期默认取主单值，行级可覆盖
        List<RequisitionLine> lines = buildLines(companyId, inputs, false, 1,
                req.getRequiredDate(), req.getDeliveryLocationId());
        req.setEstimatedAmount(totalOf(lines));
        return String.valueOf(txService.create(req, lines, operator, key, fingerprint));
    }

    @Override
    public void update(RequisitionUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Requisition current = requireEditable(companyId, request.getId());
        if (!RequisitionTxService.ST_DRAFT.equals(current.getStatus())
                && !RequisitionTxService.ST_REJECTED.equals(current.getStatus())) {
            throw new ServiceException("仅草稿或被驳回的申请单可整单编辑，当前业务态：" + current.getStatus());
        }
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        validateHeader(request);
        List<RequisitionLineInput> inputs = inputs(request);
        String fingerprint = RequestFingerprint.of(concat(Arrays.asList(BIZ, "UPDATE", str(companyId),
                str(current.getId()), str(request.getVersion()), trim(request.getRequestReason())),
                lineParts(inputs)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Requisition patch = headerPatch(current, request, operator);
        LocalDate defaultRequired = patch.getRequiredDate() != null
                ? patch.getRequiredDate() : current.getRequiredDate();
        Long defaultLocation = patch.getDeliveryLocationId() != null
                ? patch.getDeliveryLocationId() : current.getDeliveryLocationId();
        List<RequisitionLine> lines = buildLines(companyId, inputs, false, 1, defaultRequired, defaultLocation);
        patch.setEstimatedAmount(totalOf(lines));
        txService.saveDraft(patch, lines, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 审核动作

    @Override
    public void submit(Long companyId, Long id, Integer version, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Requisition current = requireEditable(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        if (!RequisitionTxService.ST_DRAFT.equals(current.getStatus())
                && !RequisitionTxService.ST_REJECTED.equals(current.getStatus())) {
            throw new ServiceException("仅草稿或被驳回的申请单可提交，当前业务态：" + current.getStatus());
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "SUBMIT", str(companyId), str(id), str(version)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (!StringUtils.hasText(current.getRequestReason())) {
            throw new ServiceException("申请事由不能为空");
        }
        long lineCount = lineMapper.selectCount(Wrappers.<RequisitionLine>lambdaQuery()
                .eq(RequisitionLine::getRequestId, id));
        if (lineCount <= 0L) {
            throw new ServiceException("请购明细至少一行才能提交（RQ-E13）");
        }
        assertItemsActive(companyId, id);
        assertDeliveryLocations(companyId, id);
        if ("CHECKED_FAIL".equals(current.getBudgetState())) {
            throw new ServiceException("预算校验不通过，不能提交（RQ-E09）；请调整需求或改走预算外流程");
        }
        if ("BUDGET_MISSING".equals(current.getBudgetState())
                && !StringUtils.hasText(current.getBudgetAbsentReason())) {
            throw new ServiceException("预算状态为「预算缺失」时必须填写预算缺失说明才能提交（G8/RQ-E09）");
        }
        Requisition patch = basePatch(current, version, operator);
        patch.setStatus(RequisitionTxService.ST_SUBMITTED);
        patch.setReviewStatus(RequisitionTxService.ST_SUBMITTED);
        patch.setSubmittedBy(operator.getOperatorId());
        patch.setSubmittedAt(LocalDateTime.now());
        txService.transition(patch, current.getRequestNo(), current.getStatus(), RequisitionTxService.ST_SUBMITTED,
                current.getReviewStatus(), RequisitionTxService.ST_SUBMITTED, "SUBMIT", "SUBMIT", null, null,
                false, operator, key, fingerprint);
    }

    @Override
    public void withdraw(Long companyId, Long id, Integer version, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Requisition current = requireEditable(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        if (!RequisitionTxService.ST_SUBMITTED.equals(current.getStatus())
                && !RequisitionTxService.ST_RETURNED.equals(current.getStatus())) {
            throw new ServiceException("仅待审核或变更返审中的申请单可撤回，当前业务态：" + current.getStatus());
        }
        if (!Objects.equals(current.getSubmittedBy(), operator.getOperatorId())) {
            throw new ServiceException("只有提交人可以撤回申请单");
        }
        String text = trimToNull(reason, 500, "撤回原因");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "WITHDRAW", str(companyId), str(id),
                str(version), nvl(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Requisition patch = basePatch(current, version, operator);
        patch.setStatus(RequisitionTxService.ST_DRAFT);
        patch.setReviewStatus(RequisitionTxService.RV_WITHDRAWN);
        txService.transition(patch, current.getRequestNo(), current.getStatus(), RequisitionTxService.ST_DRAFT,
                current.getReviewStatus(), RequisitionTxService.RV_WITHDRAWN, "WITHDRAW", "WITHDRAW", null, text,
                false, operator, key, fingerprint);
    }

    @Override
    public void approve(Long companyId, Long id, Integer version, String comment, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Requisition current = requireEditable(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertReviewable(current, operator);
        String text = trimToNull(comment, 500, "审核意见");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "APPROVE", str(companyId), str(id),
                str(version), nvl(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        // §4.4 复核时重跑提交闸门：物品在待审期间被停用同样拦住
        assertItemsActive(companyId, id);
        Requisition patch = basePatch(current, version, operator);
        patch.setStatus(RequisitionTxService.ST_APPROVED);
        patch.setReviewStatus(RequisitionTxService.ST_APPROVED);
        patch.setReviewerId(operator.getOperatorId());
        patch.setReviewedAt(LocalDateTime.now());
        patch.setReviewResult("APPROVED");
        patch.setReviewComment(text);
        // C-189 审核砍量口径未定：本实现批准量 = 请购量
        txService.transition(patch, current.getRequestNo(), current.getStatus(), RequisitionTxService.ST_APPROVED,
                current.getReviewStatus(), RequisitionTxService.ST_APPROVED, "APPROVE", "APPROVE", null, text,
                true, operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyId, Long id, Integer version, String comment, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Requisition current = requireEditable(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertReviewable(current, operator);
        String text = requireText(comment, "驳回意见", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REJECT", str(companyId), str(id),
                str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Requisition patch = basePatch(current, version, operator);
        patch.setStatus(RequisitionTxService.ST_REJECTED);
        patch.setReviewStatus(RequisitionTxService.ST_REJECTED);
        patch.setReviewerId(operator.getOperatorId());
        patch.setReviewedAt(LocalDateTime.now());
        patch.setReviewResult("REJECTED");
        patch.setReviewComment(text);
        txService.transition(patch, current.getRequestNo(), current.getStatus(), RequisitionTxService.ST_REJECTED,
                current.getReviewStatus(), RequisitionTxService.ST_REJECTED, "REJECT", "REJECT", null, text,
                false, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 变更 / 取消 / 关闭

    @Override
    public void change(RequisitionUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Requisition current = requireEditable(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        if (!RequisitionTxService.ST_APPROVED.equals(current.getStatus())) {
            throw new ServiceException("仅审核通过的申请单可发起变更，当前业务态：" + current.getStatus());
        }
        String changeType = StringUtils.hasText(request.getChangeType())
                ? request.getChangeType().trim().toUpperCase() : "DEMAND";
        if (!CHANGE_TYPES.contains(changeType)) {
            throw new ServiceException("变更类型仅支持 BASIC/DEMAND/COST");
        }
        String reason = requireText(request.getChangeReason(), "变更原因", 500);
        List<RequisitionLineInput> inputs = inputs(request);
        String fingerprint = RequestFingerprint.of(concat(Arrays.asList(BIZ, "CHANGE", str(companyId),
                str(current.getId()), str(request.getVersion()), changeType, reason), lineParts(inputs)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        List<RequisitionLine> existing = lineMapper.selectByRequest(current.getId());
        Map<Long, RequisitionLine> byId = new HashMap<>();
        for (RequisitionLine line : existing) {
            byId.put(line.getId(), line);
        }
        List<RequisitionLine> updates = new ArrayList<>();
        List<RequisitionLineInput> newInputs = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        int maxLineNo = 0;
        for (RequisitionLine line : existing) {
            maxLineNo = Math.max(maxLineNo, line.getLineNo() == null ? 0 : line.getLineNo());
        }
        for (RequisitionLineInput input : inputs) {
            if (input.getId() == null) {
                newInputs.add(input);
                continue;
            }
            RequisitionLine old = byId.get(input.getId());
            if (old == null) {
                throw new ServiceException("变更明细包含无效行 ID：" + input.getId());
            }
            if (!seen.add(input.getId())) {
                throw new ServiceException("变更明细存在重复行 ID：" + input.getId());
            }
            if (isTouched(old)) {
                if (changed(old.getRequestedQty(), input.getRequestedQty())
                        || changed(old.getEstimatedPrice(), input.getEstimatedPrice())) {
                    throw new ServiceException("第 " + old.getLineNo() + " 行已被后续单据引用，"
                            + "不能修改请购数量或预估单价（REQ-X06）");
                }
            }
            updates.add(mergeLine(old, input, companyId));
        }
        List<Long> deleteIds = new ArrayList<>();
        for (RequisitionLine old : existing) {
            if (!seen.contains(old.getId())) {
                if (isTouched(old)) {
                    throw new ServiceException("第 " + old.getLineNo() + " 行已被后续单据引用，不能删除（REQ-X06）");
                }
                deleteIds.add(old.getId());
            }
        }
        List<RequisitionLine> inserts = buildLines(companyId, newInputs, true, maxLineNo + 1,
                current.getRequiredDate(), current.getDeliveryLocationId());
        if (updates.isEmpty() && inserts.isEmpty() && deleteIds.isEmpty()) {
            throw new ServiceException("变更未涉及任何明细调整，请确认后再提交");
        }
        // 被引用行数量/单价未变（上面已拦），mergeLine 重算值与库内一致；
        // 存量行要么进入 updates、要么被删除，直接按 updates + inserts 汇总
        BigDecimal total = BigDecimal.ZERO;
        for (RequisitionLine u : updates) {
            total = total.add(nvl(u.getEstimatedAmount()));
        }
        for (RequisitionLine line : inserts) {
            total = total.add(nvl(line.getEstimatedAmount()));
        }
        Requisition patch = basePatch(current, request.getVersion(), operator);
        patch.setChangeCount((current.getChangeCount() == null ? 0 : current.getChangeCount()) + 1);
        patch.setLastChangeType(changeType);
        patch.setEstimatedAmount(total.setScale(2, RoundingMode.HALF_UP));
        boolean returnForReview = !"BASIC".equals(changeType);
        if (returnForReview) {
            patch.setStatus(RequisitionTxService.ST_RETURNED);
            patch.setReviewStatus(RequisitionTxService.ST_SUBMITTED);
        }
        // §6 变更留痕：前后 JSON 快照落 gad_purchase_request_change，与主表 change_count 同事务
        PurchaseRequestChange record = buildChangeRecord(current, existing, updates, inserts,
                deleteIds, changeType, reason, operator);
        txService.change(patch, record, current.getRequestNo(), deleteIds, updates, inserts,
                returnForReview, changeType, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, Integer version, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Requisition current = requireEditable(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        if (!RequisitionTxService.ST_APPROVED.equals(current.getStatus())) {
            throw new ServiceException("仅审核通过且未进入执行的申请单可整单取消，当前业务态：" + current.getStatus());
        }
        if (Objects.equals(current.getApplicantId(), operator.getOperatorId())) {
            throw new ServiceException("取消人不能是申请人本人，请由他人复核取消");
        }
        String text = requireText(reason, "取消原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CANCEL", str(companyId), str(id),
                str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (requisitionMapper.countTouchedLines(companyId, id) > 0) {
            throw new ServiceException("明细已被任务分派或发生交易数量，不能整单取消（D03 / RQ-E05）");
        }
        Requisition patch = basePatch(current, version, operator);
        patch.setStatus(RequisitionTxService.ST_CANCELLED);
        patch.setCancelledBy(operator.getOperatorId());
        patch.setCancelledAt(LocalDateTime.now());
        patch.setCancelReason(text);
        txService.cancel(patch, current.getRequestNo(), current.getStatus(), text, operator, key, fingerprint);
    }

    @Override
    public void close(Long companyId, Long id, Integer version, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Requisition current = requireEditable(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        if (!RequisitionTxService.ST_COMPLETED.equals(current.getStatus())) {
            throw new ServiceException("仅已完结的申请单可关闭，当前业务态：" + current.getStatus());
        }
        if (Objects.equals(current.getReviewerId(), operator.getOperatorId())) {
            throw new ServiceException("关闭人不能是该单的审核人");
        }
        String text = requireText(reason, "关闭原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CLOSE", str(companyId), str(id),
                str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (requisitionMapper.countUnassignedLines(id) > 0) {
            throw new ServiceException("仍有未分派且未取消的需求行，请先处理完需求再关闭（D06）");
        }
        if (requisitionMapper.countOpenTasks(companyId, id) > 0) {
            throw new ServiceException("存在未完结的采购任务，不能直接关闭（REQ-X08）");
        }
        Requisition patch = basePatch(current, version, operator);
        patch.setClosedFlag("2");
        patch.setClosedBy(operator.getOperatorId());
        patch.setClosedAt(LocalDateTime.now());
        patch.setCloseReason(text);
        txService.close(patch, current.getRequestNo(), text, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部件

    private Requisition requireEditable(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或申请单ID");
        }
        Requisition current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("采购申请单不存在或无权访问");
        }
        if ("2".equals(current.getClosedFlag())) {
            throw new ServiceException("申请单已关闭，不能再做任何写操作（REQ-X10）");
        }
        return current;
    }

    private void assertReviewable(Requisition current, OperatorContext operator) {
        if (!RequisitionTxService.ST_SUBMITTED.equals(current.getReviewStatus())) {
            throw new ServiceException("仅待审核的申请单可执行审核动作，当前审核态：" + current.getReviewStatus());
        }
        if (!RequisitionTxService.ST_SUBMITTED.equals(current.getStatus())
                && !RequisitionTxService.ST_RETURNED.equals(current.getStatus())) {
            throw new ServiceException("当前业务态不可审核：" + current.getStatus());
        }
        if (Objects.equals(current.getSubmittedBy(), operator.getOperatorId())
                || Objects.equals(current.getApplicantId(), operator.getOperatorId())) {
            throw new ServiceException("审核人不能是提交人或申请人本人");
        }
    }

    /** 提交 / 复核闸门：明细物品必须全部 ACTIVE，待确认物品拒绝并列出行号与名称（规则 3）。 */
    private void assertItemsActive(Long companyId, Long id) {
        List<RequisitionLineMapper.LineItemGateRow> rows = lineMapper.selectNotActiveGateRows(companyId, id);
        if (rows.isEmpty()) {
            return;
        }
        StringBuilder builder = new StringBuilder("以下物品未生效，不能提交：");
        for (RequisitionLineMapper.LineItemGateRow row : rows) {
            builder.append("；第 ").append(row.getLineNo()).append(" 行 ")
                    .append(row.getItemName() == null ? "（名称缺失）" : row.getItemName())
                    .append("（").append(statusLabel(row.getItemStatus())).append("）");
        }
        throw new ServiceException(builder.toString());
    }

    /**
     * 提交闸门（02.1.3 G1/RQ-E08）：每行交付地点必填，且经地点端口校验有效，拒绝时并列行号。
     *
     * <p>有效性取数复用仓库既有端口 {@code OfficeSiteLocationGateway}（同模块 fail-closed，
     * 与办公场所档案同口径），不新增跨模块依赖。
     */
    private void assertDeliveryLocations(Long companyId, Long id) {
        List<Integer> missing = lineMapper.selectMissingDeliveryLocationLineNos(companyId, id);
        if (!missing.isEmpty()) {
            throw new ServiceException("以下明细行未选择交付地点，不能提交：" + joinLineNos(missing));
        }
        List<RequisitionLine> lines = lineMapper.selectByRequest(id);
        Set<Long> locationIds = new LinkedHashSet<>();
        for (RequisitionLine line : lines) {
            if (line.getDeliveryLocationId() != null) {
                locationIds.add(line.getDeliveryLocationId());
            }
        }
        if (locationIds.isEmpty()) {
            return;
        }
        OfficeSiteLocationGateway gateway = locationGatewayProvider.getIfAvailable();
        if (gateway == null) {
            throw new ServiceException("地点主档服务尚未接入，暂无法校验明细交付地点，请稍后重试");
        }
        Map<Long, String> failures = new HashMap<>();
        for (Long locationId : locationIds) {
            LocationValidationResult result = gateway.validateForBusiness(companyId, locationId);
            if (result == null || !result.isValid()) {
                failures.put(locationId, result == null ? "地点不存在" : result.getMessage());
            }
        }
        if (failures.isEmpty()) {
            return;
        }
        List<Integer> badLineNos = new ArrayList<>();
        for (RequisitionLine line : lines) {
            if (line.getDeliveryLocationId() != null && failures.containsKey(line.getDeliveryLocationId())) {
                badLineNos.add(line.getLineNo());
            }
        }
        StringBuilder builder = new StringBuilder("以下明细行的交付地点无效，不能提交：")
                .append(joinLineNos(badLineNos));
        for (Map.Entry<Long, String> entry : failures.entrySet()) {
            builder.append("；地点 ").append(entry.getKey()).append("：").append(entry.getValue());
        }
        throw new ServiceException(builder.toString());
    }

    private static String joinLineNos(List<Integer> lineNos) {
        StringBuilder builder = new StringBuilder();
        for (Integer no : lineNos) {
            if (builder.length() > 0) {
                builder.append("、");
            }
            builder.append("第 ").append(no).append(" 行");
        }
        return builder.toString();
    }

    private static String statusLabel(String itemStatus) {
        if (ItemRules.STATUS_PENDING_CONFIRM.equals(itemStatus)) {
            return "待确认";
        }
        if (ItemRules.STATUS_DRAFT.equals(itemStatus)) {
            return "草稿";
        }
        if (ItemRules.STATUS_SUSPENDED.equals(itemStatus)) {
            return "已暂停";
        }
        if (ItemRules.STATUS_CLOSED.equals(itemStatus)) {
            return "已关闭";
        }
        return itemStatus == null ? "不存在" : itemStatus;
    }

    private void validateHeader(RequisitionUpsertRequest request) {
        if (StringUtils.hasText(request.getPriority()) && !PRIORITIES.contains(request.getPriority().trim())) {
            throw new ServiceException("优先级仅支持 LOW/NORMAL/HIGH/URGENT");
        }
        if (StringUtils.hasText(request.getDemandType()) && !DEMAND_TYPES.contains(request.getDemandType().trim())) {
            throw new ServiceException("需求类型仅支持 BASIC/DEMAND/COST");
        }
        if (StringUtils.hasText(request.getBudgetState())
                && !BUDGET_STATES.contains(request.getBudgetState().trim())) {
            throw new ServiceException("预算状态仅支持 NOT_CHECKED/CHECKED_PASS/CHECKED_FAIL/BUDGET_MISSING");
        }
        String currency = trimToNull(request.getCurrencyCode(), 8, "币种");
        if (currency != null && currency.length() != 3) {
            throw new ServiceException("币种需为 3 位 ISO 代码");
        }
        parseDate(request.getRequestDate(), "申请日期");
        parseDate(request.getRequiredDate(), "期望到货日期");
        normalizeAttachmentRefs(request.getAttachmentRefs());
    }

    private static List<RequisitionLineInput> inputs(RequisitionUpsertRequest request) {
        return request.getLines() == null ? new ArrayList<RequisitionLineInput>() : request.getLines();
    }

    /**
     * 明细快照构建；requireActiveItem=true 用于变更新增行（已批准单据补行须选生效物品）。
     *
     * <p>D05/G1/D06：行级交付地点、需求日期默认取主单值并可逐行覆盖；附件为 JSON 数组字符串。
     */
    private List<RequisitionLine> buildLines(Long companyId, List<RequisitionLineInput> inputs,
                                             boolean requireActiveItem, int startLineNo,
                                             LocalDate defaultRequiredDate, Long defaultLocationId) {
        List<RequisitionLine> result = new ArrayList<>();
        int lineNo = startLineNo;
        for (RequisitionLineInput input : inputs) {
            RequisitionLine line = new RequisitionLine();
            line.setLineNo(lineNo);
            if (input.getItemId() == null) {
                throw new ServiceException("第 " + lineNo + " 行未选择物品");
            }
            Item item = requireItem(companyId, input.getItemId(), lineNo);
            if (requireActiveItem && !ItemRules.STATUS_ACTIVE.equals(item.getStatus())) {
                throw new ServiceException("第 " + lineNo + " 行物品 " + item.getItemName()
                        + " 当前为" + statusLabel(item.getStatus()) + "，变更补行须选择生效物品");
            }
            BigDecimal qty = input.getRequestedQty();
            if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("第 " + lineNo + " 行请购数量必须大于 0");
            }
            line.setItemId(item.getId());
            line.setItemCodeSnapshot(item.getItemCode());
            line.setItemNameSnapshot(item.getItemName());
            line.setCategoryId(item.getCategoryId());
            line.setCategoryNameSnapshot(item.getCategoryNameSnapshot());
            line.setItemTypeSnapshot(item.getItemType());
            line.setInventoryControlSnapshot(item.getInventoryControl());
            line.setQualityControlSnapshot(item.getQualityControl());
            line.setNeedReview(Integer.valueOf(1).equals(item.getQualityControl()) ? "1" : "0");
            line.setSpecificationSnapshot(item.getSpecification());
            String unit = StringUtils.hasText(input.getUnitCode()) ? input.getUnitCode().trim() : item.getUnitCode();
            assertUnitActive(unit, lineNo);
            line.setUnitCode(unit);
            String stockUnit = StringUtils.hasText(input.getStockUnitCode())
                    ? input.getStockUnitCode().trim() : item.getStockUnitCode();
            if (StringUtils.hasText(stockUnit)) {
                assertUnitActive(stockUnit, lineNo);
            }
            line.setStockUnitCode(stockUnit);
            line.setConversionFactor(input.getConversionFactor() != null ? input.getConversionFactor()
                    : (item.getPurchaseConversion() != null ? item.getPurchaseConversion() : BigDecimal.ONE));
            String lineType = StringUtils.hasText(input.getLineType()) ? input.getLineType().trim().toUpperCase()
                    : (Integer.valueOf(1).equals(item.getInventoryControl()) ? "STOCK" : "DELIVERY");
            if (!LINE_TYPES.contains(lineType)) {
                throw new ServiceException("第 " + lineNo + " 行行类型仅支持 STOCK/DELIVERY/NON_STOCK");
            }
            line.setLineType(lineType);
            BigDecimal price = input.getEstimatedPrice() != null ? input.getEstimatedPrice() : item.getDefaultPrice();
            if (price != null && price.compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("第 " + lineNo + " 行预估单价不能为负数");
            }
            line.setEstimatedPrice(price);
            line.setEstimatedAmount(price == null ? null
                    : price.multiply(qty).setScale(2, RoundingMode.HALF_UP));
            if (input.getTaxRate() != null && input.getTaxRate().compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("第 " + lineNo + " 行税率不能为负数");
            }
            line.setTaxRate(input.getTaxRate());
            if (input.getPreferredSupplierId() != null) {
                assertPreferredSupplier(companyId, item.getId(), input.getPreferredSupplierId(), lineNo);
            }
            line.setPreferredSupplierId(input.getPreferredSupplierId());
            // D05/G1/D06：默认主单值带出，行级覆盖；提交闸门裁决必填与有效性
            line.setDeliveryLocationId(input.getDeliveryLocationId() != null
                    ? input.getDeliveryLocationId() : defaultLocationId);
            line.setRequiredDate(StringUtils.hasText(input.getRequiredDate())
                    ? parseDate(input.getRequiredDate(), "明细需求日期") : defaultRequiredDate);
            line.setAttachmentIds(normalizeAttachmentRefs(input.getAttachmentIds()));
            line.setRequestedQty(qty);
            line.setApprovedQty(null);
            line.setAssignedQty(BigDecimal.ZERO);
            line.setPurchasedQty(BigDecimal.ZERO);
            line.setOrderedQty(BigDecimal.ZERO);
            line.setReceivedQty(BigDecimal.ZERO);
            line.setStockedQty(BigDecimal.ZERO);
            line.setDeliveredQty(BigDecimal.ZERO);
            line.setCancelledQty(BigDecimal.ZERO);
            line.setLineStatus("PENDING");
            line.setDeliveryProgress("NONE");
            line.setRemark(trimToNull(input.getRemark(), 500, "行备注"));
            result.add(line);
            lineNo++;
        }
        return result;
    }

    /** 变更时的存量行合并：快照冻结不回刷（F5），只改可编辑列；被引用行仅允许非数量字段调整。 */
    private RequisitionLine mergeLine(RequisitionLine old, RequisitionLineInput input, Long companyId) {
        RequisitionLine patch = new RequisitionLine();
        patch.setId(old.getId());
        patch.setLineNo(old.getLineNo());
        BigDecimal qty = input.getRequestedQty();
        if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("第 " + old.getLineNo() + " 行请购数量必须大于 0");
        }
        patch.setRequestedQty(qty);
        if (StringUtils.hasText(input.getUnitCode())) {
            String unit = input.getUnitCode().trim();
            assertUnitActive(unit, old.getLineNo());
            patch.setUnitCode(unit);
        }
        if (StringUtils.hasText(input.getStockUnitCode())) {
            String stockUnit = input.getStockUnitCode().trim();
            assertUnitActive(stockUnit, old.getLineNo());
            patch.setStockUnitCode(stockUnit);
        }
        if (input.getConversionFactor() != null) {
            patch.setConversionFactor(input.getConversionFactor());
        }
        if (StringUtils.hasText(input.getLineType())) {
            String lineType = input.getLineType().trim().toUpperCase();
            if (!LINE_TYPES.contains(lineType)) {
                throw new ServiceException("第 " + old.getLineNo() + " 行行类型仅支持 STOCK/DELIVERY/NON_STOCK");
            }
            patch.setLineType(lineType);
        }
        BigDecimal price = input.getEstimatedPrice() == null ? old.getEstimatedPrice() : input.getEstimatedPrice();
        if (price != null && price.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("第 " + old.getLineNo() + " 行预估单价不能为负数");
        }
        patch.setEstimatedPrice(price);
        patch.setEstimatedAmount(price == null ? null : price.multiply(qty).setScale(2, RoundingMode.HALF_UP));
        if (input.getTaxRate() != null) {
            if (input.getTaxRate().compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("第 " + old.getLineNo() + " 行税率不能为负数");
            }
            patch.setTaxRate(input.getTaxRate());
        }
        if (input.getPreferredSupplierId() != null) {
            assertPreferredSupplier(companyId, old.getItemId(), input.getPreferredSupplierId(), old.getLineNo());
            patch.setPreferredSupplierId(input.getPreferredSupplierId());
        }
        if (input.getDeliveryLocationId() != null) {
            patch.setDeliveryLocationId(input.getDeliveryLocationId());
        }
        if (StringUtils.hasText(input.getRequiredDate())) {
            patch.setRequiredDate(parseDate(input.getRequiredDate(), "明细需求日期"));
        }
        if (input.getAttachmentIds() != null) {
            patch.setAttachmentIds(normalizeAttachmentRefs(input.getAttachmentIds()));
        }
        if (input.getRemark() != null) {
            patch.setRemark(trimToNull(input.getRemark(), 500, "行备注"));
        }
        return patch;
    }

    /** 变更留痕记录（02.1.3 §6）：before=变更前主单+全明细，after=头补丁+行更新/新增/删除集合。 */
    private PurchaseRequestChange buildChangeRecord(Requisition current, List<RequisitionLine> existing,
                                                    List<RequisitionLine> updates, List<RequisitionLine> inserts,
                                                    List<Long> deleteIds, String changeType, String reason,
                                                    OperatorContext operator) {
        Map<String, Object> before = new LinkedHashMap<>();
        before.put("priority", current.getPriority());
        before.put("requiredDate", current.getRequiredDate() == null ? null : current.getRequiredDate().toString());
        before.put("deliveryLocationId", current.getDeliveryLocationId());
        before.put("estimatedAmount", decStr(current.getEstimatedAmount()));
        before.put("budgetState", current.getBudgetState());
        before.put("budgetAbsentReason", current.getBudgetAbsentReason());
        before.put("changeCount", current.getChangeCount());
        before.put("lines", lineSnapshotRows(existing));
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("changeType", changeType);
        after.put("lineUpdates", lineSnapshotRows(updates));
        after.put("lineInserts", lineSnapshotRows(inserts));
        after.put("lineDeletes", deleteIds);
        LocalDateTime now = LocalDateTime.now();
        PurchaseRequestChange record = new PurchaseRequestChange();
        record.setCompanyId(current.getCompanyId());
        record.setRequestId(current.getId());
        record.setChangeNo(numberGenerator.next(CHANGE_BIZ, null));
        record.setChangeType(changeType);
        record.setBeforeSnapshot(writeJson(before));
        record.setAfterSnapshot(writeJson(after));
        record.setChangeReason(reason);
        record.setApplicantId(current.getApplicantId());
        record.setReviewStatus(PurchaseRequestChange.REVIEW_SUBMITTED);
        record.setVersionNo(0);
        record.setDelFlag("0");
        record.setCreatedBy(operator.getOperatorId());
        record.setCreatedAt(now);
        record.setUpdatedBy(operator.getOperatorId());
        record.setUpdatedAt(now);
        return record;
    }

    /** 明细快照行：仅留审计所需业务列，避免整实体冗余入 JSON。 */
    private static List<Map<String, Object>> lineSnapshotRows(List<RequisitionLine> lines) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (RequisitionLine line : lines) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", line.getId());
            row.put("lineNo", line.getLineNo());
            row.put("itemId", line.getItemId());
            row.put("itemName", line.getItemNameSnapshot());
            row.put("requestedQty", decStr(line.getRequestedQty()));
            row.put("estimatedPrice", decStr(line.getEstimatedPrice()));
            row.put("unitCode", line.getUnitCode());
            row.put("lineType", line.getLineType());
            row.put("deliveryLocationId", line.getDeliveryLocationId());
            row.put("requiredDate", line.getRequiredDate() == null ? null : line.getRequiredDate().toString());
            row.put("attachmentIds", line.getAttachmentIds());
            row.put("lineStatus", line.getLineStatus());
            rows.add(row);
        }
        return rows;
    }

    private String writeJson(Map<String, Object> payload) {
        try {
            // Jackson 3 无 copy()/setSerializationInclusion：变更快照按默认口径序列化，null 键保留语义
            return objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new ServiceException("变更快照序列化失败，请重试");
        }
    }

    private void assertPreferredSupplier(Long companyId, Long itemId, Long supplierId, int lineNo) {
        long active = itemSupplierMapper.selectCount(Wrappers.<ItemSupplier>lambdaQuery()
                .eq(ItemSupplier::getCompanyId, companyId)
                .eq(ItemSupplier::getItemId, itemId)
                .eq(ItemSupplier::getSupplierId, supplierId)
                .eq(ItemSupplier::getStatus, "ACTIVE"));
        if (active <= 0) {
            throw new ServiceException("第 " + lineNo + " 行期望供应商未与该物品建立合作中的关联（SV-E07）");
        }
    }

    private Item requireItem(Long companyId, Long itemId, int lineNo) {
        Item item = itemMapper.selectOne(Wrappers.<Item>lambdaQuery()
                .eq(Item::getId, itemId)
                .eq(Item::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (item == null) {
            throw new ServiceException("第 " + lineNo + " 行物品不存在或无权访问");
        }
        return item;
    }

    private void assertUnitActive(String unitCode, int lineNo) {
        if (!StringUtils.hasText(unitCode)) {
            throw new ServiceException("第 " + lineNo + " 行计量单位不能为空");
        }
        if (dictMapper.countActiveItem(UNIT_DICT, unitCode) <= 0) {
            throw new ServiceException("第 " + lineNo + " 行计量单位无效或已停用：" + unitCode);
        }
    }

    private static boolean isTouched(RequisitionLine line) {
        return positive(line.getAssignedQty()) || positive(line.getOrderedQty())
                || positive(line.getPurchasedQty()) || positive(line.getReceivedQty())
                || positive(line.getStockedQty()) || positive(line.getDeliveredQty())
                || positive(line.getCancelledQty());
    }

    private static boolean positive(BigDecimal value) {
        return value != null && value.compareTo(BigDecimal.ZERO) > 0;
    }

    private static boolean changed(BigDecimal before, BigDecimal after) {
        if (after == null) {
            return false;
        }
        return before == null || before.compareTo(after) != 0;
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String decStr(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private Requisition headerPatch(Requisition current, RequisitionUpsertRequest request, OperatorContext operator) {
        Requisition patch = basePatch(current, request.getVersion(), operator);
        if (StringUtils.hasText(request.getRequestDate())) {
            patch.setRequestDate(parseDate(request.getRequestDate(), "申请日期"));
        }
        if (request.getRequiredDate() != null) {
            patch.setRequiredDate(parseDate(request.getRequiredDate(), "期望到货日期"));
        }
        if (request.getRequestReason() != null) {
            patch.setRequestReason(requireText(request.getRequestReason(), "申请事由", 500));
        }
        if (request.getDeliveryLocationId() != null) {
            patch.setDeliveryLocationId(request.getDeliveryLocationId());
        }
        if (request.getDeliveryAddressSnapshot() != null) {
            patch.setDeliveryAddressSnapshot(trimToNull(request.getDeliveryAddressSnapshot(), 300, "收货地址"));
        }
        if (request.getReceiverName() != null) {
            patch.setReceiverName(trimToNull(request.getReceiverName(), 100, "收货人"));
        }
        if (request.getReceiverPhone() != null) {
            patch.setReceiverPhone(trimToNull(request.getReceiverPhone(), 32, "收货电话"));
        }
        if (request.getAttachmentRefs() != null) {
            patch.setAttachmentRefs(normalizeAttachmentRefs(request.getAttachmentRefs()));
        }
        if (request.getBudgetState() != null) {
            patch.setBudgetState(trimToNull(request.getBudgetState(), 32, "预算状态"));
        }
        if (request.getBudgetRef() != null) {
            patch.setBudgetRef(trimToNull(request.getBudgetRef(), 100, "预算引用"));
        }
        if (request.getBudgetAbsentReason() != null) {
            patch.setBudgetAbsentReason(trimToNull(request.getBudgetAbsentReason(), 500, "预算缺失说明"));
        }
        if (request.getCostCenterId() != null) {
            patch.setCostCenterId(request.getCostCenterId());
        }
        if (request.getProjectRef() != null) {
            patch.setProjectRef(trimToNull(request.getProjectRef(), 100, "项目引用"));
        }
        if (request.getPriority() != null) {
            patch.setPriority(trimToNull(request.getPriority(), 16, "优先级"));
        }
        if (request.getDemandType() != null) {
            patch.setDemandType(trimToNull(request.getDemandType(), 16, "需求类型"));
        }
        if (request.getCurrencyCode() != null) {
            patch.setCurrencyCode(trimToNull(request.getCurrencyCode(), 8, "币种"));
        }
        if (request.getRemark() != null) {
            patch.setRemark(trimToNull(request.getRemark(), 500, "备注"));
        }
        return patch;
    }

    private Requisition basePatch(Requisition current, Integer version, OperatorContext operator) {
        Requisition patch = new Requisition();
        patch.setId(current.getId());
        patch.setCompanyId(current.getCompanyId());
        patch.setVersionNo(version);
        patch.setRequestNo(current.getRequestNo());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        return patch;
    }

    private static BigDecimal totalOf(List<RequisitionLine> lines) {
        BigDecimal total = BigDecimal.ZERO;
        for (RequisitionLine line : lines) {
            total = total.add(nvl(line.getEstimatedAmount()));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    /** attachment_refs 为 JSON 数组字符串：bory-common 无 JSON 工具，入口只做形态约束。 */
    private static String normalizeAttachmentRefs(String value) {
        String trimmed = trimToNull(value, 4000, "附件引用");
        if (trimmed == null) {
            return null;
        }
        if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
            throw new ServiceException("附件引用需为 JSON 数组字符串");
        }
        return trimmed;
    }

    private static Long currentDeptId() {
        try {
            return SecurityUtils.getDeptId();
        } catch (Exception ex) {
            log.warn("RequisitionCommandServiceImpl 获取当前部门ID失败，按无部门处理", ex);
            return null;
        }
    }

    /** 指纹行签名：itemId/qty/price/remark/unit，任何可落库语义变化都要体现。 */
    private static List<String> lineParts(List<RequisitionLineInput> inputs) {
        List<String> parts = new ArrayList<>();
        for (RequisitionLineInput input : inputs) {
            parts.addAll(Arrays.asList(str(input.getId()), str(input.getItemId()),
                    input.getRequestedQty() == null ? "" : input.getRequestedQty().toPlainString(),
                    input.getEstimatedPrice() == null ? "" : input.getEstimatedPrice().toPlainString(),
                    trim(input.getUnitCode()), trim(input.getLineType()), str(input.getPreferredSupplierId()),
                    str(input.getDeliveryLocationId()), trim(input.getRequiredDate()),
                    trim(input.getAttachmentIds()), trim(input.getRemark())));
        }
        return parts;
    }

    private static List<String> concat(List<String> head, List<String> tail) {
        List<String> all = new ArrayList<>(head);
        all.addAll(tail);
        return all;
    }

    private static LocalDate parseDate(String value, String label) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception ex) {
            throw new ServiceException(label + "格式需为 yyyy-MM-dd");
        }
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

    private static String nvl(String value) {
        return value == null ? "" : value;
    }

    private static String requireText(String value, String label, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException(label + "不能为空");
        }
        return trimToNull(value, maxLength, label);
    }

    private static String trimToNull(String value, int maxLength, String label) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ServiceException(label + "超长，最多 " + maxLength + " 字符");
        }
        return trimmed;
    }
}
