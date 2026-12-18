package com.bory.gad.purchase.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.domain.MonthClose;
import com.bory.gad.purchase.domain.MonthCloseSnapshot;
import com.bory.gad.purchase.dto.MonthCloseQuery;
import com.bory.gad.purchase.dto.MonthCloseUpsertRequest;
import com.bory.gad.purchase.mapper.InvoiceRegisterMapper;
import com.bory.gad.purchase.mapper.MonthCloseMapper;
import com.bory.gad.purchase.mapper.MonthCloseSnapshotMapper;
import com.bory.gad.purchase.mapper.PurchaseLedgerMapper;
import com.bory.gad.purchase.mapper.ReconciliationDiffMapper;
import com.bory.gad.purchase.mapper.SupplyUserMapper;
import com.bory.gad.purchase.service.MonthCloseService;
import com.bory.gad.purchase.service.ReconciliationService;
import com.bory.gad.purchase.support.LedgerRules;
import com.bory.gad.purchase.vo.MonthCloseSnapshotVO;
import com.bory.gad.purchase.vo.MonthCloseVO;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 月度结账写读实现（GAD-02.1.8 §8~§12）。
 *
 * <p>两条状态轨分列：{@code status} 是审核轨（DRAFT/SUBMITTED/REVIEWED/REJECTED），
 * {@code close_state} 是批次生命周期（PROVISIONAL/FINAL/SUPERSEDED/CANCELLED）。
 * 期间锁只在审核通过的批次上生效（裁决 3：审核通过才代表业务生效）。
 *
 * <p>快照与批次同事务落库：一次 run 生成一套不可改写、不可删除的账，
 * 重跑生成新批次并把旧的未生效批次置 SUPERSEDED，历史快照一律保留（§12 批次不覆盖）。
 */
@Service
public class MonthCloseServiceImpl implements MonthCloseService {

    private static final Logger log = LoggerFactory.getLogger(MonthCloseServiceImpl.class);

    private static final String LABEL = "月度结账批次";

    private static final String BIZ = LedgerRules.BIZ_MONTH_CLOSE;

    private static final int SNAPSHOT_DIMENSION_LIMIT = 200;

    private static final ObjectMapper JSON = new ObjectMapper();

    private final MonthCloseMapper closeMapper;

    private final MonthCloseSnapshotMapper snapshotMapper;

    private final PurchaseLedgerMapper ledgerMapper;

    private final InvoiceRegisterMapper invoiceMapper;

    private final ReconciliationDiffMapper diffMapper;

    private final SupplyUserMapper userMapper;

    private final ReconciliationService reconciliationService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public MonthCloseServiceImpl(MonthCloseMapper closeMapper, MonthCloseSnapshotMapper snapshotMapper,
                                 PurchaseLedgerMapper ledgerMapper, InvoiceRegisterMapper invoiceMapper,
                                 ReconciliationDiffMapper diffMapper, SupplyUserMapper userMapper,
                                 ReconciliationService reconciliationService, AuditTrail auditTrail,
                                 IdempotencyGuard idempotencyGuard, CompanyScopeResolver companyScopeResolver,
                                 BusinessNumberGenerator numberGenerator) {
        this.closeMapper = closeMapper;
        this.snapshotMapper = snapshotMapper;
        this.ledgerMapper = ledgerMapper;
        this.invoiceMapper = invoiceMapper;
        this.diffMapper = diffMapper;
        this.userMapper = userMapper;
        this.reconciliationService = reconciliationService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 读侧

    @Override
    public IPage<MonthCloseVO> page(MonthCloseQuery query) {
        if (query == null || query.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        assertReadable(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<MonthClose> wrapper =
                Wrappers.<MonthClose>lambdaQuery()
                        .eq(MonthClose::getCompanyId, query.getCompanyId())
                        .eq(StringUtils.hasText(query.getPeriodKey()), MonthClose::getPeriodKey,
                                trim(query.getPeriodKey()))
                        .eq(StringUtils.hasText(query.getStatus()), MonthClose::getStatus, trim(query.getStatus()))
                        .eq(StringUtils.hasText(query.getCloseState()), MonthClose::getCloseState,
                                trim(query.getCloseState()))
                        .eq(StringUtils.hasText(query.getBatchType()), MonthClose::getBatchType,
                                trim(query.getBatchType()))
                        .orderByDesc(MonthClose::getPeriodKey).orderByDesc(MonthClose::getId);
        if (!Integer.valueOf(1).equals(query.getIncludeHistory())) {
            wrapper.in(MonthClose::getCloseState,
                    Arrays.asList(LedgerRules.STATE_PROVISIONAL, LedgerRules.STATE_FINAL));
        }
        IPage<MonthClose> source = closeMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<Long> operators = new ArrayList<>();
        for (MonthClose batch : source.getRecords()) {
            addId(operators, batch.getSubmittedBy());
            addId(operators, batch.getReviewedBy());
            addId(operators, batch.getReopenedBy());
        }
        Map<Long, String> names = loadNames(operators);
        return source.convert(batch -> toVO(batch, names));
    }

    @Override
    public MonthCloseVO detail(Long companyId, Long id) {
        ValueFormats.requireId(companyId, "公司ID");
        MonthClose batch = require(companyId, id);
        List<Long> operators = new ArrayList<>();
        addId(operators, batch.getSubmittedBy());
        addId(operators, batch.getReviewedBy());
        addId(operators, batch.getReopenedBy());
        MonthCloseVO vo = toVO(batch, loadNames(operators));
        vo.setSnapshotCount(snapshotMapper.selectByClose(companyId, batch.getId(), null).size());
        return vo;
    }

    @Override
    public List<MonthCloseSnapshotVO> snapshots(Long companyId, Long id, String snapshotType) {
        ValueFormats.requireId(companyId, "公司ID");
        require(companyId, id);
        List<MonthCloseSnapshotVO> result = new ArrayList<>();
        for (MonthCloseSnapshot row : snapshotMapper.selectByClose(companyId, id, trim(snapshotType))) {
            result.add(toSnapshotVO(row));
        }
        return result;
    }

    // ------------------------------------------------------------ 写侧（后续分节实现）

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String run(MonthCloseUpsertRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        String period = LedgerRules.requirePeriodKey(
                StringUtils.hasText(request.getPeriodKey()) ? request.getPeriodKey().trim() : currentPeriod());
        String batchType = requireBatchType(request.getBatchType());
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, LedgerRules.ACTION_RUN, str(companyId),
                period, batchType, trim(request.getRemark())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MonthClose active = closeMapper.selectActiveBatch(companyId, period);
        if (active != null && periodLocked(active)) {
            throw new ServiceException("期间 " + period + " 已完成结账（批次 " + active.getCloseNo()
                    + "），重跑请先反结账并填写原因");
        }
        Map<String, CurrencyBucket> buckets = aggregate(companyId, period);
        if (buckets.isEmpty()) {
            throw new ServiceException("期间 " + period + " 没有台账数据，不生成空结账批次");
        }
        String primary = primaryCurrency(buckets);
        CurrencyBucket head = buckets.get(primary);
        MonthClose batch = new MonthClose();
        batch.setCompanyId(companyId);
        batch.setCloseNo(numberGenerator.next(LedgerRules.NUMBER_MONTH_CLOSE, null));
        batch.setPeriodKey(period);
        batch.setBatchType(batchType);
        batch.setStatus(LedgerRules.CLOSE_STATUS_DRAFT);
        batch.setCloseState(LedgerRules.STATE_PROVISIONAL);
        batch.setProcurementAmount(head.procurement);
        batch.setAcceptanceAmount(head.acceptance);
        batch.setInvoiceAmount(head.invoice);
        // 付款只有财务回传后才有：缺失留 NULL，绝不用 0 顶替（裁决 7）
        batch.setPaymentAmount(null);
        // 差异合计必须在结转前取：结转会把本期未结差异推进下期
        BigDecimal diffAmount = diffMapper.sumOpenAmount(companyId, period, primary);
        batch.setDiffAmount(diffAmount);
        batch.setCurrencyCode(primary);
        batch.setDataMissingFlags(writeJson(missingFlags(buckets, primary, head, diffAmount)));
        batch.setDataAsOf(LocalDateTime.now());
        batch.setRemark(trim(request.getRemark()));
        batch.setVersionNo(0);
        batch.setDelFlag("0");
        closeMapper.insert(batch);
        writeSnapshots(companyId, period, batch.getId(), buckets);
        if (active != null) {
            supersede(active, batch.getId(), operator, "同期间重新结账，批次 " + batch.getCloseNo() + " 取代");
        }
        reconciliationService.rollForward(companyId, period);
        auditTrail.logStatus(companyId, LedgerRules.LOG_MONTH_CLOSE, batch.getId(), LedgerRules.DIM_CLOSE,
                null, batch.getStatus(), LedgerRules.ACTION_RUN, operator,
                "生成结账快照 " + buckets.size() + " 个币种");
        idempotencyGuard.record(BIZ, key, fingerprint, batch.getId(), companyId, operator.getOperatorId());
        return String.valueOf(batch.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long companyId, Long id, Integer version, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        MonthClose current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        if (!LedgerRules.CLOSE_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("只有草稿结账批次可以提交审核，当前状态：" + current.getStatus());
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, SupplyActions.SUBMIT, str(companyId),
                str(current.getId()), str(version)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (snapshotMapper.countByCloseAndType(current.getId(), LedgerRules.SNAPSHOT_LEDGER_SUMMARY) <= 0L) {
            throw new ServiceException("该批次尚无结账快照，请先生成快照再提交审核");
        }
        LocalDateTime now = LocalDateTime.now();
        MonthClose patch = basePatch(current, version);
        patch.setStatus(LedgerRules.CLOSE_STATUS_SUBMITTED);
        patch.setSubmittedBy(operator.getOperatorId());
        patch.setSubmittedAt(now);
        int submittedRows = closeMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(submittedRows, LABEL);
        auditTrail.logStatus(companyId, LedgerRules.LOG_MONTH_CLOSE, current.getId(), LedgerRules.DIM_CLOSE,
                current.getStatus(), LedgerRules.CLOSE_STATUS_SUBMITTED, SupplyActions.SUBMIT, operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, current.getId(), companyId, operator.getOperatorId());
    }

    /** 审核轨推进 + 批次生命周期落定：approved 时按 batch_type 固化为 PROVISIONAL / FINAL（期间锁生效）。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void review(MonthCloseUpsertRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        MonthClose current = require(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        if (!LedgerRules.CLOSE_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("只有已提交的结账批次可以复核，当前状态：" + current.getStatus());
        }
        boolean approved = Boolean.TRUE.equals(request.getApproved());
        // 驳回必填意见，通过时意见可空（不落空串，保持 null 语义）
        String opinion = approved ? ValueFormats.trimToNull(request.getOpinion(), 1000, "复核意见")
                : ValueFormats.requireText(request.getOpinion(), "驳回原因", 1000);
        if (current.getSubmittedBy() != null && current.getSubmittedBy().equals(operator.getOperatorId())) {
            throw new ServiceException("月结复核人不得与提交人为同一人");
        }
        String toStatus = approved ? LedgerRules.CLOSE_STATUS_REVIEWED : LedgerRules.CLOSE_STATUS_REJECTED;
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, SupplyActions.REVIEW, str(companyId),
                str(current.getId()), str(request.getVersion()), String.valueOf(approved), opinion));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        MonthClose patch = basePatch(current, request.getVersion());
        patch.setStatus(toStatus);
        patch.setReviewedBy(operator.getOperatorId());
        patch.setReviewedAt(now);
        patch.setReviewOpinion(opinion);
        if (approved) {
            patch.setCloseState(LedgerRules.BATCH_FINAL.equals(current.getBatchType())
                    ? LedgerRules.STATE_FINAL : LedgerRules.STATE_PROVISIONAL);
        }
        int rows = closeMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, LedgerRules.LOG_MONTH_CLOSE, current.getId(), LedgerRules.DIM_CLOSE,
                current.getStatus(), toStatus, SupplyActions.REVIEW, operator, opinion);
        auditTrail.logReview(companyId, LedgerRules.LOG_MONTH_CLOSE, current.getId(), current.getCloseNo(),
                approved ? "APPROVE" : "REJECT", current.getStatus(), toStatus, operator, opinion,
                current.getBatchType());
        idempotencyGuard.record(BIZ, key, fingerprint, current.getId(), companyId, operator.getOperatorId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reopen(MonthCloseUpsertRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        MonthClose current = require(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        String reason = ValueFormats.requireText(request.getReason(), "反结账原因", 1000);
        if (!periodLocked(current)) {
            throw new ServiceException("只有已生效（审核通过）的结账批次需要反结账，当前状态："
                    + current.getStatus() + "/" + current.getCloseState());
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, LedgerRules.ACTION_REOPEN, str(companyId),
                str(current.getId()), str(request.getVersion()), reason));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        MonthClose patch = basePatch(current, request.getVersion());
        patch.setCloseState(LedgerRules.STATE_CANCELLED);
        patch.setReopenedBy(operator.getOperatorId());
        patch.setReopenedAt(LocalDateTime.now());
        patch.setReopenReason(reason);
        int rows = closeMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, LedgerRules.LOG_MONTH_CLOSE, current.getId(), LedgerRules.DIM_CLOSE,
                current.getCloseState(), LedgerRules.STATE_CANCELLED, LedgerRules.ACTION_REOPEN, operator, reason);
        auditTrail.logReview(companyId, LedgerRules.LOG_MONTH_CLOSE, current.getId(), current.getCloseNo(),
                LedgerRules.ACTION_REOPEN, current.getCloseState(), LedgerRules.STATE_CANCELLED, operator,
                reason, current.getBatchType());
        idempotencyGuard.record(BIZ, key, fingerprint, current.getId(), companyId, operator.getOperatorId());
    }

    /** 取消未生效批次：审核通过的批次只能走反结账，否则等于绕过留痕改历史。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(MonthCloseUpsertRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        MonthClose current = require(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        String reason = ValueFormats.requireText(request.getReason(), "取消原因", 1000);
        if (!LedgerRules.CLOSE_STATUS_DRAFT.equals(current.getStatus())
                && !LedgerRules.CLOSE_STATUS_SUBMITTED.equals(current.getStatus())
                && !LedgerRules.CLOSE_STATUS_REJECTED.equals(current.getStatus())) {
            throw new ServiceException("已生效的结账批次请走反结账，当前状态：" + current.getStatus());
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, SupplyActions.CANCEL, str(companyId),
                str(current.getId()), str(request.getVersion()), reason));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        MonthClose patch = basePatch(current, request.getVersion());
        patch.setCloseState(LedgerRules.STATE_CANCELLED);
        patch.setRemark(joinRemark(current.getRemark(), reason));
        int rows = closeMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, LedgerRules.LOG_MONTH_CLOSE, current.getId(), LedgerRules.DIM_CLOSE,
                current.getCloseState(), LedgerRules.STATE_CANCELLED, SupplyActions.CANCEL, operator, reason);
        idempotencyGuard.record(BIZ, key, fingerprint, current.getId(), companyId, operator.getOperatorId());
    }

    // ------------------------------------------------------------ 期间写锁

    @Override
    public void assertPeriodWritable(Long companyId, String periodKey) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        String period = StringUtils.hasText(periodKey)
                ? LedgerRules.requirePeriodKey(periodKey.trim()) : currentPeriod();
        for (String locked : closedPeriods(companyId)) {
            // 本期已结、或写入落在最后一个已结账期间之前（历史期），都拦下：改已结账数据属数据事故
            if (period.compareTo(locked) <= 0) {
                throw new ServiceException("期间 " + period + " 不早于最后一个已结账期间 " + locked
                        + "，业务单据不允许写入或改写；确需调整请先反结账");
            }
        }
    }

    @Override
    public List<String> closedPeriods(Long companyId) {
        ValueFormats.requireId(companyId, "公司ID");
        Set<String> periods = new LinkedHashSet<>();
        for (MonthClose batch : closeMapper.selectList(Wrappers.<MonthClose>lambdaQuery()
                .select(MonthClose::getPeriodKey)
                .eq(MonthClose::getCompanyId, companyId)
                .eq(MonthClose::getStatus, LedgerRules.CLOSE_STATUS_REVIEWED)
                .in(MonthClose::getCloseState,
                        Arrays.asList(LedgerRules.STATE_PROVISIONAL, LedgerRules.STATE_FINAL)))) {
            if (StringUtils.hasText(batch.getPeriodKey())) {
                periods.add(batch.getPeriodKey());
            }
        }
        List<String> sorted = new ArrayList<>(periods);
        Collections.sort(sorted);
        return sorted;
    }

    // ------------------------------------------------------------ 快照聚合

    /** 按币种分块聚合本期四类金额：跨币种永不相加，付款列固定缺失（NULL）。 */
    private Map<String, CurrencyBucket> aggregate(Long companyId, String period) {
        Map<String, CurrencyBucket> buckets = new TreeMap<>();
        for (Map<String, Object> row : ledgerMapper.sumProcurementByPeriod(companyId, period)) {
            CurrencyBucket bucket = bucket(buckets, row.get("currencyCode"));
            bucket.procurement = bucket.procurement.add(zero(decimal(row.get("procurementAmount"))));
            bucket.rows += intValue(row.get("rowCount"));
        }
        for (Map<String, Object> row : ledgerMapper.sumAcceptanceByPeriodCurrency(companyId, period, period)) {
            CurrencyBucket bucket = bucket(buckets, row.get("currencyCode"));
            bucket.acceptance = bucket.acceptance.add(zero(decimal(row.get("acceptanceAmount"))));
        }
        for (Map<String, Object> row : invoiceMapper.sumByPeriod(companyId, period)) {
            CurrencyBucket bucket = bucket(buckets, row.get("currencyCode"));
            bucket.invoice = bucket.invoice.add(zero(decimal(row.get("invoiceAmount"))));
        }
        return buckets;
    }

    /** 主币种：本期采购发生额绝对值最大的币种，并列取字典序最小，保证重跑口径稳定。 */
    private static String primaryCurrency(Map<String, CurrencyBucket> buckets) {
        String primary = null;
        BigDecimal best = null;
        for (Map.Entry<String, CurrencyBucket> entry : buckets.entrySet()) {
            BigDecimal weight = entry.getValue().procurement.abs();
            if (best == null || weight.compareTo(best) > 0) {
                best = weight;
                primary = entry.getKey();
            }
        }
        return primary;
    }

    private List<String> missingFlags(Map<String, CurrencyBucket> buckets, String primary,
                                      CurrencyBucket head, BigDecimal diffAmount) {
        List<String> flags = new ArrayList<>();
        flags.add("PAYMENT_NOT_SYNCED");
        if (head.acceptance.compareTo(BigDecimal.ZERO) == 0) {
            flags.add("ACCEPTANCE_NO_DATA");
        }
        if (head.invoice.compareTo(BigDecimal.ZERO) == 0) {
            flags.add("INVOICE_NO_DATA");
        }
        if (buckets.size() > 1) {
            // 批次头只落主币种，其余币种金额只在快照里，避免跨币种相加（02.1.9 §4.3）
            flags.add("MULTI_CURRENCY_PERIOD");
            for (String currency : buckets.keySet()) {
                if (!primary.equals(currency)) {
                    flags.add("SNAPSHOT_ONLY_CURRENCY:" + currency);
                }
            }
        }
        if (diffAmount != null && diffAmount.compareTo(BigDecimal.ZERO) != 0) {
            flags.add("OPEN_RECONCILIATION_DIFF");
        }
        return flags;
    }

    /** 快照落库：LEDGER_SUMMARY 按币种，其余按供应商 / 经办人 / 类别 / 物品维度，全部带币种键。 */
    private void writeSnapshots(Long companyId, String period, Long closeId,
                                Map<String, CurrencyBucket> buckets) {
        for (CurrencyBucket bucket : buckets.values()) {
            Map<String, Object> dimension = new LinkedHashMap<>();
            dimension.put("periodKey", period);
            dimension.put("currencyCode", bucket.currency);
            insertSnapshot(companyId, period, closeId, LedgerRules.SNAPSHOT_LEDGER_SUMMARY, dimension,
                    bucket.procurement, bucket.acceptance, bucket.invoice, bucket.rows);
        }
        for (Map<String, Object> row : ledgerMapper.rankSuppliers(companyId, period, period,
                SNAPSHOT_DIMENSION_LIMIT)) {
            Map<String, Object> dimension = new LinkedHashMap<>();
            dimension.put("supplierId", row.get("supplierId"));
            dimension.put("supplierName", row.get("supplierName"));
            dimension.put("currencyCode", currencyOf(row.get("currencyCode")));
            insertSnapshot(companyId, period, closeId, LedgerRules.SNAPSHOT_SUPPLIER, dimension,
                    zero(decimal(row.get("procurementAmount"))), null, null, intValue(row.get("rowCount")));
        }
        for (Map<String, Object> row : ledgerMapper.groupByExecutor(companyId, period, period)) {
            Map<String, Object> dimension = new LinkedHashMap<>();
            dimension.put("executorId", row.get("executorId"));
            dimension.put("currencyCode", currencyOf(row.get("currencyCode")));
            insertSnapshot(companyId, period, closeId, LedgerRules.SNAPSHOT_EXECUTOR, dimension,
                    zero(decimal(row.get("procurementAmount"))), null, null, intValue(row.get("rowCount")));
        }
        for (Map<String, Object> row : ledgerMapper.groupByCategory(companyId, period, period)) {
            Map<String, Object> dimension = new LinkedHashMap<>();
            dimension.put("categoryId", row.get("categoryId"));
            dimension.put("categoryName", row.get("categoryName"));
            dimension.put("currencyCode", currencyOf(row.get("currencyCode")));
            insertSnapshot(companyId, period, closeId, LedgerRules.SNAPSHOT_CATEGORY, dimension,
                    zero(decimal(row.get("procurementAmount"))), null, null, intValue(row.get("rowCount")));
        }
        for (Map<String, Object> row : ledgerMapper.groupByItem(companyId, period, period, null,
                SNAPSHOT_DIMENSION_LIMIT)) {
            Map<String, Object> dimension = new LinkedHashMap<>();
            dimension.put("itemId", row.get("itemId"));
            dimension.put("itemCode", row.get("itemCode"));
            dimension.put("itemName", row.get("itemName"));
            dimension.put("currencyCode", currencyOf(row.get("currencyCode")));
            insertSnapshot(companyId, period, closeId, LedgerRules.SNAPSHOT_ITEM, dimension,
                    zero(decimal(row.get("procurementAmount"))), null, null, 1);
        }
    }

    private void insertSnapshot(Long companyId, String period, Long closeId, String snapshotType,
                                Map<String, Object> dimension, BigDecimal procurement, BigDecimal acceptance,
                                BigDecimal invoice, int rowCount) {
        MonthCloseSnapshot snapshot = new MonthCloseSnapshot();
        snapshot.setCompanyId(companyId);
        snapshot.setCloseId(closeId);
        snapshot.setPeriodKey(period);
        snapshot.setSnapshotType(snapshotType);
        snapshot.setDimensionJson(writeJson(dimension));
        snapshot.setProcurementAmount(zero(procurement));
        snapshot.setAcceptanceAmount(zero(acceptance));
        snapshot.setInvoiceAmount(zero(invoice));
        snapshot.setPaymentAmount(null);
        snapshot.setRowCount(rowCount);
        snapshot.setCreatedAt(LocalDateTime.now());
        snapshotMapper.insert(snapshot);
    }

    /** 旧批次置 SUPERSEDED（不删、不改快照），并指向新批次。 */
    private void supersede(MonthClose current, Long winnerId, OperatorContext operator, String reason) {
        MonthClose patch = basePatch(current, current.getVersionNo());
        patch.setCloseState(LedgerRules.STATE_SUPERSEDED);
        patch.setSupersededById(winnerId);
        int rows = closeMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), LedgerRules.LOG_MONTH_CLOSE, current.getId(),
                LedgerRules.DIM_CLOSE, current.getCloseState(), LedgerRules.STATE_SUPERSEDED,
                "SUPERSEDE", operator, reason);
    }

    /** CAS 补丁：只带主键 + 版本（本表无 updated_* 列，审计靠状态日志与 submitted/reviewed 列）。 */
    private static MonthClose basePatch(MonthClose current, Integer version) {
        MonthClose patch = new MonthClose();
        patch.setId(current.getId());
        patch.setCompanyId(current.getCompanyId());
        patch.setVersionNo(version);
        return patch;
    }

    private static String requireBatchType(String batchType) {
        String value = trim(batchType);
        if (value == null) {
            return LedgerRules.BATCH_PROVISIONAL;
        }
        if (!LedgerRules.BATCH_PROVISIONAL.equals(value) && !LedgerRules.BATCH_FINAL.equals(value)) {
            throw new ServiceException("结账批次类型只支持 PROVISIONAL / FINAL：" + value);
        }
        return value;
    }

    private static CurrencyBucket bucket(Map<String, CurrencyBucket> buckets, Object currency) {
        String code = currencyOf(currency);
        CurrencyBucket bucket = buckets.get(code);
        if (bucket == null) {
            bucket = new CurrencyBucket(code);
            buckets.put(code, bucket);
        }
        return bucket;
    }

    private static String currencyOf(Object currency) {
        return currency == null || !StringUtils.hasText(currency.toString()) ? "CNY" : currency.toString().trim();
    }

    private static String joinRemark(String current, String append) {
        if (!StringUtils.hasText(current)) {
            return ValueFormats.trimToNull(append, 500, "备注");
        }
        String merged = current + "；" + append;
        return merged.length() <= 500 ? merged : merged.substring(0, 500);
    }

    private static BigDecimal zero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String str(Long value) {
        return value == null ? null : value.toString();
    }

    private static String str(Integer value) {
        return value == null ? null : value.toString();
    }

    /** 单币种金额桶：跨币种不相加，故每个币种一份。 */
    private static final class CurrencyBucket {

        private final String currency;

        private BigDecimal procurement = BigDecimal.ZERO;

        private BigDecimal acceptance = BigDecimal.ZERO;

        private BigDecimal invoice = BigDecimal.ZERO;

        int rows;

        private CurrencyBucket(String currency) {
            this.currency = currency;
        }
    }

    // ------------------------------------------------------------ 内部工具

    MonthClose require(Long companyId, Long id) {
        MonthClose batch = closeMapper.selectOne(Wrappers.<MonthClose>lambdaQuery()
                .eq(MonthClose::getId, ValueFormats.requireId(id, "结账批次ID"))
                .eq(MonthClose::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (batch == null) {
            throw new ServiceException("结账批次不存在或无权访问");
        }
        return batch;
    }

    /** 读侧收窄：请求公司不在数据权限内就拒，绝不用前端值放大范围。 */
    private void assertReadable(Long companyId) {
        OperatorContext operator = OperatorContext.current();
        if (!companyScopeResolver.readScope(operator.getOperatorId()).contains(companyId)) {
            throw new ServiceException("无权访问该公司的月度结账数据");
        }
    }

    private MonthCloseVO toVO(MonthClose batch, Map<Long, String> names) {
        MonthCloseVO vo = new MonthCloseVO();
        vo.setId(ValueFormats.id(batch.getId()));
        vo.setCompanyId(ValueFormats.id(batch.getCompanyId()));
        vo.setCloseNo(batch.getCloseNo());
        vo.setPeriodKey(batch.getPeriodKey());
        vo.setBatchType(batch.getBatchType());
        vo.setStatus(batch.getStatus());
        vo.setCloseState(batch.getCloseState());
        vo.setPeriodLocked(periodLocked(batch));
        vo.setProcurementAmount(ValueFormats.decimal(batch.getProcurementAmount()));
        vo.setAcceptanceAmount(ValueFormats.decimal(batch.getAcceptanceAmount()));
        vo.setInvoiceAmount(ValueFormats.decimal(batch.getInvoiceAmount()));
        vo.setPaymentAmount(ValueFormats.decimal(batch.getPaymentAmount()));
        vo.setDiffAmount(ValueFormats.decimal(batch.getDiffAmount()));
        vo.setCurrencyCode(batch.getCurrencyCode());
        vo.setDataMissingFlags(parseFlags(batch.getDataMissingFlags()));
        vo.setDataAsOf(ValueFormats.dateTime(batch.getDataAsOf()));
        vo.setSubmittedBy(ValueFormats.id(batch.getSubmittedBy()));
        vo.setSubmittedByName(names.get(batch.getSubmittedBy()));
        vo.setSubmittedAt(ValueFormats.dateTime(batch.getSubmittedAt()));
        vo.setReviewedBy(ValueFormats.id(batch.getReviewedBy()));
        vo.setReviewedByName(names.get(batch.getReviewedBy()));
        vo.setReviewedAt(ValueFormats.dateTime(batch.getReviewedAt()));
        vo.setReviewOpinion(batch.getReviewOpinion());
        vo.setReopenedBy(ValueFormats.id(batch.getReopenedBy()));
        vo.setReopenedByName(names.get(batch.getReopenedBy()));
        vo.setReopenedAt(ValueFormats.dateTime(batch.getReopenedAt()));
        vo.setReopenReason(batch.getReopenReason());
        vo.setSupersededById(ValueFormats.id(batch.getSupersededById()));
        vo.setRemark(batch.getRemark());
        vo.setVersion(batch.getVersionNo());
        vo.setAvailableActions(availableActions(batch));
        return vo;
    }

    private MonthCloseSnapshotVO toSnapshotVO(MonthCloseSnapshot row) {
        MonthCloseSnapshotVO vo = new MonthCloseSnapshotVO();
        vo.setId(ValueFormats.id(row.getId()));
        vo.setCloseId(ValueFormats.id(row.getCloseId()));
        vo.setPeriodKey(row.getPeriodKey());
        vo.setSnapshotType(row.getSnapshotType());
        vo.setDimension(parseDimension(row.getDimensionJson()));
        vo.setProcurementAmount(ValueFormats.decimal(row.getProcurementAmount()));
        vo.setAcceptanceAmount(ValueFormats.decimal(row.getAcceptanceAmount()));
        vo.setInvoiceAmount(ValueFormats.decimal(row.getInvoiceAmount()));
        vo.setPaymentAmount(ValueFormats.decimal(row.getPaymentAmount()));
        vo.setRowCount(row.getRowCount());
        vo.setCreatedAt(ValueFormats.dateTime(row.getCreatedAt()));
        return vo;
    }

    /** 期间是否已锁：审核通过的 PROVISIONAL / FINAL 批次才锁（未生效草稿不锁业务写入）。 */
    private static boolean periodLocked(MonthClose batch) {
        return LedgerRules.CLOSE_STATUS_REVIEWED.equals(batch.getStatus())
                && LedgerRules.isClosedState(batch.getCloseState());
    }

    private static List<String> availableActions(MonthClose batch) {
        List<String> actions = new ArrayList<>();
        actions.add(SupplyActions.VIEW);
        String status = batch.getStatus();
        boolean closedState = LedgerRules.isClosedState(batch.getCloseState());
        if (LedgerRules.CLOSE_STATUS_DRAFT.equals(status)) {
            if (can(SupplyPermissions.CLOSE_SUBMIT)) {
                actions.add(SupplyActions.SUBMIT);
                actions.add(LedgerRules.ACTION_RUN);
                actions.add(SupplyActions.CANCEL);
            }
        } else if (LedgerRules.CLOSE_STATUS_SUBMITTED.equals(status)) {
            if (can(SupplyPermissions.CLOSE_REVIEW)) {
                actions.add(SupplyActions.REVIEW);
            }
            if (can(SupplyPermissions.CLOSE_SUBMIT)) {
                actions.add(SupplyActions.CANCEL);
            }
        } else if (LedgerRules.CLOSE_STATUS_REJECTED.equals(status) && can(SupplyPermissions.CLOSE_SUBMIT)) {
            actions.add(LedgerRules.ACTION_RUN);
            actions.add(SupplyActions.CANCEL);
        } else if (LedgerRules.CLOSE_STATUS_REVIEWED.equals(status) && closedState
                && can(SupplyPermissions.CLOSE_REOPEN)) {
            actions.add(LedgerRules.ACTION_REOPEN);
        }
        return actions;
    }

    private Map<Long, String> loadNames(List<Long> ids) {
        Set<Long> distinct = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id != null) {
                distinct.add(id);
            }
        }
        Map<Long, String> names = new HashMap<>();
        if (distinct.isEmpty()) {
            return names;
        }
        for (Map<String, Object> row : userMapper.selectDisplayNames(distinct)) {
            Object userId = row.get("userId");
            if (userId == null) {
                continue;
            }
            Object nick = row.get("nickName");
            Object login = row.get("userName");
            names.put(Long.valueOf(userId.toString()),
                    nick == null ? (login == null ? null : login.toString()) : nick.toString());
        }
        return names;
    }

    private static void addId(List<Long> ids, Long value) {
        if (value != null) {
            ids.add(value);
        }
    }

    private static String trim(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static boolean can(String permission) {
        try {
            return com.bory.common.utils.SecurityUtils.hasPermi(permission);
        } catch (Exception ex) {
            log.warn("月结权限校验异常，按无权限处理: permission={}", permission, ex);
            return false;
        }
    }

    static List<String> parseFlags(String json) {
        if (!StringUtils.hasText(json)) {
            return new ArrayList<>();
        }
        try {
            return new ArrayList<>(JSON.readValue(json, new TypeReference<List<String>>() {
            }));
        } catch (Exception ex) {
            throw new ServiceException("结账批次缺失口径格式异常，请联系管理员核对批次数据");
        }
    }

    private static Map<String, Object> parseDimension(String json) {
        if (!StringUtils.hasText(json)) {
            return new LinkedHashMap<>();
        }
        try {
            return JSON.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception ex) {
            throw new ServiceException("快照维度格式异常，请联系管理员核对结账快照");
        }
    }

    private static String currentPeriod() {
        LocalDate now = LocalDate.now();
        return String.format("%04d%02d", now.getYear(), now.getMonthValue());
    }

    private static String writeJson(Object payload) {
        try {
            return JSON.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new ServiceException("快照维度序列化失败");
        }
    }

    private static BigDecimal decimal(Object value) {
        return value == null ? null : new BigDecimal(value.toString());
    }

    private static int intValue(Object value) {
        return value == null ? 0 : Integer.parseInt(value.toString());
    }
}
