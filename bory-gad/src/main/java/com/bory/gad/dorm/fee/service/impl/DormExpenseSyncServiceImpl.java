package com.bory.gad.dorm.fee.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.fee.constants.DormFeeConstants;
import com.bory.gad.dorm.fee.domain.DormBill;
import com.bory.gad.dorm.fee.domain.DormBillLine;
import com.bory.gad.dorm.fee.domain.DormExpenseSyncLog;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncFailRequest;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncLogQuery;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncReverseRequest;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncSuccessRequest;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncTriggerRequest;
import com.bory.gad.dorm.fee.mapper.DormBillLineMapper;
import com.bory.gad.dorm.fee.mapper.DormBillMapper;
import com.bory.gad.dorm.fee.mapper.DormExpenseSyncLogMapper;
import com.bory.gad.dorm.fee.service.IDormExpenseSyncService;
import com.bory.gad.dorm.fee.vo.DormExpenseSyncCheckVO;
import com.bory.gad.dorm.fee.vo.DormExpenseSyncLogVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * GAD-06 批次6D 宿舍费用归集交接编排（gad_dormitory_expense_sync_log，07.6 #6）。
 *
 * <p>GAD-10 尚未实现：不调用 GAD-10、不生成财务凭证或付款，只实现交接协议与载荷快照：
 * <ul>
 *   <li>sync_key 固定 {@code GAD-DORM-BILL-{billId}}（同公司唯一）；</li>
 *   <li>trigger：仅账单 CONFIRMED/ISSUED/PARTIAL_PAID/PAID 且归集状态 PENDING/FAILED 可发起；
 *       无交接记录新建 PENDING（attempt=1，写载荷 JSON）；已有 PENDING/FAILED 复用原记录
 *       刷新载荷快照并 attempt+1；已有 SUCCESS/REVERSED 拒绝；</li>
 *   <li>mark-success：写 target_record_id/result_message（缺省 SUCCESS），联动账单 SYNCED +
 *       gad10_expense_id + gad10_synced_at；已 SUCCESS 且同一目标记录且账单一致时幂等返回；</li>
 *   <li>mark-failed：仅 PENDING/FAILED 可标记失败，result_message 必填，联动账单 FAILED，可再次重试；</li>
 *   <li>reverse：仅交接 SUCCESS 且账单 SYNCED → REVERSED，结果说明记「冲销：原因」，
 *       保留账单 gad10_expense_id/gad10_synced_at 作为追踪；</li>
 *   <li>check：只读对账，比较账单归集状态/目标记录与交接记录状态/目标记录并返回差异清单，不写库。</li>
 * </ul>
 */
@Service
public class DormExpenseSyncServiceImpl implements IDormExpenseSyncService {

    private static final String BIZ = DormFeeConstants.BIZ_EXPENSE_SYNC;

    private final DormExpenseSyncTxService txService;

    private final DormExpenseSyncLogMapper syncLogMapper;

    private final DormBillMapper billMapper;

    private final DormBillLineMapper lineMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormExpenseSyncServiceImpl(DormExpenseSyncTxService txService,
                                      DormExpenseSyncLogMapper syncLogMapper,
                                      DormBillMapper billMapper,
                                      DormBillLineMapper lineMapper,
                                      IdempotencyGuard idempotencyGuard,
                                      CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.syncLogMapper = syncLogMapper;
        this.billMapper = billMapper;
        this.lineMapper = lineMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<DormExpenseSyncLogVO> page(DormExpenseSyncLogQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormFeeSupport.requireCompany(query.getCompanyId());
        long pageNum = DormFeeSupport.pageNum(query.getPageNum());
        long pageSize = DormFeeSupport.pageSize(query.getPageSize());
        DormFeeSupport.checkOptionalId(query.getBillId(), "账单ID");
        String syncStatus = StringUtils.hasText(query.getSyncStatus())
                ? DormFeeSupport.normalizeOptionalOrNull(query.getSyncStatus(),
                        DormFeeConstants.SYNC_STATUSES, "交接状态") : null;
        String billingPeriod = DormFeeSupport.optionalBillingPeriod(query.getBillingPeriod());
        Page<DormExpenseSyncLog> page = new Page<>(pageNum, pageSize);
        List<Long> periodBillIds = null;
        if (billingPeriod != null) {
            List<DormBill> periodBills = billMapper.selectList(Wrappers.<DormBill>lambdaQuery()
                    .eq(DormBill::getCompanyId, companyId)
                    .eq(DormBill::getBillingPeriod, billingPeriod));
            periodBillIds = new ArrayList<>();
            if (periodBills != null) {
                for (DormBill bill : periodBills) {
                    if (bill != null && bill.getId() != null) {
                        periodBillIds.add(bill.getId());
                    }
                }
            }
            if (periodBillIds.isEmpty()) {
                return new Page<>(pageNum, pageSize, 0);
            }
        }
        var wrapper = Wrappers.<DormExpenseSyncLog>lambdaQuery()
                .eq(DormExpenseSyncLog::getCompanyId, companyId)
                .eq(query.getBillId() != null, DormExpenseSyncLog::getBillId, query.getBillId())
                .eq(syncStatus != null, DormExpenseSyncLog::getSyncStatus, syncStatus)
                .in(periodBillIds != null, DormExpenseSyncLog::getBillId, periodBillIds);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormExpenseSyncLog::getSyncKey, keyword)
                    .or().like(DormExpenseSyncLog::getResultMessage, keyword));
        }
        wrapper.orderByDesc(DormExpenseSyncLog::getCreatedAt).orderByDesc(DormExpenseSyncLog::getId);
        IPage<DormExpenseSyncLog> source = syncLogMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormExpenseSyncLogVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormExpenseSyncLog> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormExpenseSyncLogVO detail(Long companyId, Long id) {
        return toVO(requireAccessible(companyId, id));
    }

    // ------------------------------------------------------------ 对账（只读，不写库）

    @Override
    public DormExpenseSyncCheckVO check(Long companyId, Long billId) {
        Long resolvedCompanyId = DormFeeSupport.requireCompany(companyId);
        Long resolvedBillId = ValueFormats.requireId(billId, "账单ID");
        DormBill bill = requireBillAccessible(resolvedCompanyId, resolvedBillId);
        String syncKey = DormFeeConstants.SYNC_KEY_PREFIX + bill.getId();
        DormExpenseSyncLog log = findLogBySyncKey(resolvedCompanyId, bill.getId());
        List<String> differences = new ArrayList<>();
        DormExpenseSyncCheckVO vo = new DormExpenseSyncCheckVO();
        vo.setBillId(ValueFormats.id(bill.getId()));
        vo.setBillNo(bill.getBillNo());
        vo.setBillCollectStatus(bill.getGad10CollectStatus());
        vo.setGad10ExpenseId(ValueFormats.id(bill.getGad10ExpenseId()));
        vo.setSyncKey(syncKey);
        if (log == null) {
            if (!DormFeeConstants.COLLECT_PENDING.equals(bill.getGad10CollectStatus())) {
                differences.add("账单归集状态为 " + bill.getGad10CollectStatus()
                        + "，但缺少对应的归集交接记录");
            }
            if (bill.getGad10ExpenseId() != null) {
                differences.add("账单已绑定 GAD-10 记录ID " + bill.getGad10ExpenseId()
                        + "，但缺少对应的归集交接记录");
            }
        } else {
            vo.setSyncLogId(ValueFormats.id(log.getId()));
            vo.setSyncStatus(log.getSyncStatus());
            vo.setTargetRecordId(ValueFormats.id(log.getTargetRecordId()));
            vo.setAttemptCount(log.getAttemptCount());
            String expected = DormFeeSupport.expectedCollectStatus(log.getSyncStatus());
            if (expected == null) {
                differences.add("归集交接记录状态异常：" + log.getSyncStatus());
            } else if (!expected.equals(bill.getGad10CollectStatus())) {
                differences.add("账单归集状态(" + bill.getGad10CollectStatus()
                        + ")与交接记录状态(" + log.getSyncStatus()
                        + ")不一致，期望账单归集状态为 " + expected);
            }
            if (log.getBillId() != null && !log.getBillId().equals(bill.getId())) {
                differences.add("交接记录关联账单ID(" + log.getBillId()
                        + ")与当前账单ID(" + bill.getId() + ")不一致");
            }
            if (log.getCompanyId() != null && !log.getCompanyId().equals(resolvedCompanyId)) {
                differences.add("交接记录所属公司(" + log.getCompanyId()
                        + ")与当前公司(" + resolvedCompanyId + ")不一致");
            }
            if (!Objects.equals(log.getTargetRecordId(), bill.getGad10ExpenseId())) {
                differences.add("交接记录目标记录ID(" + log.getTargetRecordId()
                        + ")与账单 GAD-10 记录ID(" + bill.getGad10ExpenseId() + ")不一致");
            }
            if (DormFeeConstants.SYNC_STATUS_SUCCESS.equals(log.getSyncStatus())
                    && log.getTargetRecordId() == null) {
                differences.add("归集交接记录已成功但缺少目标记录ID");
            }
            if (DormFeeConstants.SYNC_STATUS_REVERSED.equals(log.getSyncStatus())
                    && DormFeeConstants.COLLECT_SYNCED.equals(bill.getGad10CollectStatus())) {
                differences.add("交接记录已冲销(REVERSED)，但账单归集状态仍为 SYNCED");
            }
        }
        vo.setConsistent(differences.isEmpty());
        vo.setDifferences(differences);
        vo.setCheckedAt(ValueFormats.dateTime(LocalDateTime.now()));
        return vo;
    }

    // ------------------------------------------------------------ 发起归集 / 重试

    @Override
    public String trigger(DormExpenseSyncTriggerRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormFeeSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long billId = ValueFormats.requireId(request.getBillId(), "账单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = triggerFingerprint(DormFeeConstants.ACTION_SYNC_TRIGGER, companyId, billId);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DormBill bill = requireBillAccessible(companyId, billId);
        String billStatus = bill.getBillStatus();
        if (billStatus == null || !DormFeeConstants.SYNCABLE_BILL_STATUSES.contains(billStatus)) {
            throw new ServiceException("当前账单状态不允许发起费用归集：" + billStatus);
        }
        String collectStatus = bill.getGad10CollectStatus();
        if (DormFeeConstants.COLLECT_SYNCED.equals(collectStatus)) {
            throw new ServiceException("账单费用已归集(GAD-10 SYNCED)，禁止重复发起归集");
        }
        if (DormFeeConstants.COLLECT_REVERSED.equals(collectStatus)) {
            throw new ServiceException("账单费用归集已冲销，禁止再次发起归集");
        }
        if (collectStatus == null || !DormFeeConstants.COLLECT_RETRYABLE_STATUSES.contains(collectStatus)) {
            throw new ServiceException("当前归集状态不允许发起归集：" + collectStatus);
        }
        DormExpenseSyncLog existing = findLogBySyncKey(companyId, billId);
        if (existing != null) {
            String syncStatus = existing.getSyncStatus();
            if (DormFeeConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)) {
                throw new ServiceException("费用归集已成功，禁止重复发起归集");
            }
            if (DormFeeConstants.SYNC_STATUS_REVERSED.equals(syncStatus)) {
                throw new ServiceException("费用归集已冲销，禁止再次发起归集");
            }
            if (syncStatus == null || !DormFeeConstants.SYNC_RETRYABLE_STATUSES.contains(syncStatus)) {
                throw new ServiceException("当前归集交接状态不允许重试：" + syncStatus);
            }
            List<DormBillLine> lines = loadLines(bill.getId());
            txService.retry(existing, bill, DormFeeSupport.billPayload(bill, lines),
                    DormFeeConstants.DEFAULT_SYNC_RE_TRIGGER_REASON, operator, key, fingerprint);
            return String.valueOf(existing.getId());
        }
        List<DormBillLine> lines = loadLines(bill.getId());
        DormExpenseSyncLog log = new DormExpenseSyncLog();
        log.setCompanyId(companyId);
        log.setBillId(bill.getId());
        log.setSyncKey(DormFeeConstants.SYNC_KEY_PREFIX + bill.getId());
        log.setTargetModule(DormFeeConstants.SYNC_TARGET_MODULE);
        log.setPayloadSnapshot(DormFeeSupport.billPayload(bill, lines));
        log.setSyncStatus(DormFeeConstants.SYNC_STATUS_PENDING);
        return String.valueOf(txService.triggerNew(log, bill, DormFeeConstants.DEFAULT_SYNC_TRIGGER_REASON,
                operator, key, fingerprint));
    }

    @Override
    public void retry(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormFeeSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long logId = ValueFormats.requireId(id, "归集交接记录ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = triggerFingerprint(DormFeeConstants.ACTION_SYNC_RETRY, resolvedCompanyId, logId);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormExpenseSyncLog log = requireAccessible(resolvedCompanyId, logId);
        String syncStatus = log.getSyncStatus();
        if (DormFeeConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)) {
            throw new ServiceException("归集已成功，无需重试");
        }
        if (DormFeeConstants.SYNC_STATUS_REVERSED.equals(syncStatus)) {
            throw new ServiceException("归集已冲销，禁止重试");
        }
        if (syncStatus == null || !DormFeeConstants.SYNC_RETRYABLE_STATUSES.contains(syncStatus)) {
            throw new ServiceException("当前归集状态不允许重试：" + syncStatus);
        }
        DormBill bill = requireBillAccessible(resolvedCompanyId, log.getBillId());
        String billStatus = bill.getBillStatus();
        if (billStatus == null || !DormFeeConstants.SYNCABLE_BILL_STATUSES.contains(billStatus)) {
            throw new ServiceException("当前账单状态不允许重试费用归集：" + billStatus);
        }
        String collectStatus = bill.getGad10CollectStatus();
        if (DormFeeConstants.COLLECT_SYNCED.equals(collectStatus)) {
            throw new ServiceException("账单费用已归集成功，禁止重试");
        }
        if (DormFeeConstants.COLLECT_REVERSED.equals(collectStatus)) {
            throw new ServiceException("账单费用归集已冲销，禁止重试");
        }
        if (collectStatus == null || !DormFeeConstants.COLLECT_RETRYABLE_STATUSES.contains(collectStatus)) {
            throw new ServiceException("账单当前归集状态不允许重试：" + collectStatus);
        }
        List<DormBillLine> lines = loadLines(bill.getId());
        txService.retry(log, bill, DormFeeSupport.billPayload(bill, lines),
                DormFeeConstants.DEFAULT_SYNC_RETRY_REASON, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 成功回写

    @Override
    public void markSuccess(Long companyId, Long id, DormExpenseSyncSuccessRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormFeeSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long logId = ValueFormats.requireId(id, "归集交接记录ID");
        Long targetRecordId = ValueFormats.requireId(request.getTargetRecordId(), "目标费用记录ID");
        String resultMessage = DormFeeSupport.textOrNull(request.getResultMessage(),
                DormFeeConstants.RESULT_MESSAGE_MAX_LEN, "归集结果说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = writebackFingerprint(DormFeeConstants.ACTION_SYNC_SUCCESS,
                resolvedCompanyId, logId, String.valueOf(targetRecordId), resultMessage);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormExpenseSyncLog log = requireAccessible(resolvedCompanyId, logId);
        String syncStatus = log.getSyncStatus();
        if (DormFeeConstants.SYNC_STATUS_REVERSED.equals(syncStatus)) {
            throw new ServiceException("归集记录已冲销，不允许标记成功");
        }
        if (DormFeeConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)) {
            if (!targetRecordId.equals(log.getTargetRecordId())) {
                throw new ServiceException("归集记录已成功并绑定其他目标记录，禁止重复登记");
            }
            DormBill boundBill = requireBillAccessible(resolvedCompanyId, log.getBillId());
            if (DormFeeConstants.COLLECT_SYNCED.equals(boundBill.getGad10CollectStatus())
                    && targetRecordId.equals(boundBill.getGad10ExpenseId())) {
                return;
            }
            throw new ServiceException("账单归集状态与成功回写不一致，请先核对");
        }
        if (syncStatus == null || !DormFeeConstants.SYNC_RETRYABLE_STATUSES.contains(syncStatus)) {
            throw new ServiceException("当前归集状态不允许标记成功：" + syncStatus);
        }
        DormBill bill = requireBillAccessible(resolvedCompanyId, log.getBillId());
        String billStatus = bill.getBillStatus();
        if (billStatus == null || !DormFeeConstants.SYNCABLE_BILL_STATUSES.contains(billStatus)) {
            throw new ServiceException("当前账单状态不允许回写归集结果：" + billStatus);
        }
        String collectStatus = bill.getGad10CollectStatus();
        if (DormFeeConstants.COLLECT_REVERSED.equals(collectStatus)) {
            throw new ServiceException("账单费用归集已冲销，不允许标记成功");
        }
        if (DormFeeConstants.COLLECT_SYNCED.equals(collectStatus)) {
            throw new ServiceException("账单费用已归集成功，不允许重复标记成功");
        }
        if (collectStatus == null || !DormFeeConstants.COLLECT_RETRYABLE_STATUSES.contains(collectStatus)) {
            throw new ServiceException("账单当前归集状态不允许标记成功：" + collectStatus);
        }
        txService.markSuccess(log, bill, targetRecordId, resultMessage, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 失败回写

    @Override
    public void markFailed(Long companyId, Long id, DormExpenseSyncFailRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormFeeSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long logId = ValueFormats.requireId(id, "归集交接记录ID");
        String resultMessage = ValueFormats.requireText(request.getResultMessage(), "失败原因",
                DormFeeConstants.RESULT_MESSAGE_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = writebackFingerprint(DormFeeConstants.ACTION_SYNC_FAIL,
                resolvedCompanyId, logId, resultMessage, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormExpenseSyncLog log = requireAccessible(resolvedCompanyId, logId);
        String syncStatus = log.getSyncStatus();
        if (DormFeeConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)) {
            throw new ServiceException("归集记录已成功，不可标记失败");
        }
        if (DormFeeConstants.SYNC_STATUS_REVERSED.equals(syncStatus)) {
            throw new ServiceException("归集记录已冲销，不可标记失败");
        }
        if (syncStatus == null || !DormFeeConstants.SYNC_RETRYABLE_STATUSES.contains(syncStatus)) {
            throw new ServiceException("当前归集状态不允许标记失败：" + syncStatus);
        }
        DormBill bill = requireBillAccessible(resolvedCompanyId, log.getBillId());
        String billStatus = bill.getBillStatus();
        if (billStatus == null || !DormFeeConstants.SYNCABLE_BILL_STATUSES.contains(billStatus)) {
            throw new ServiceException("当前账单状态不允许回写归集结果：" + billStatus);
        }
        String collectStatus = bill.getGad10CollectStatus();
        if (DormFeeConstants.COLLECT_REVERSED.equals(collectStatus)) {
            throw new ServiceException("账单费用归集已冲销，不可标记失败");
        }
        if (DormFeeConstants.COLLECT_SYNCED.equals(collectStatus)) {
            throw new ServiceException("账单费用已归集成功，不可标记失败");
        }
        if (collectStatus == null || !DormFeeConstants.COLLECT_RETRYABLE_STATUSES.contains(collectStatus)) {
            throw new ServiceException("账单当前归集状态不允许标记失败：" + collectStatus);
        }
        txService.markFailed(log, bill, resultMessage, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 冲销

    @Override
    public void reverse(Long companyId, Long id, DormExpenseSyncReverseRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormFeeSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long logId = ValueFormats.requireId(id, "归集交接记录ID");
        String reason = ValueFormats.requireText(request.getReason(), "冲销原因",
                DormFeeConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = writebackFingerprint(DormFeeConstants.ACTION_SYNC_REVERSE,
                resolvedCompanyId, logId, reason, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormExpenseSyncLog log = requireAccessible(resolvedCompanyId, logId);
        String syncStatus = log.getSyncStatus();
        if (DormFeeConstants.SYNC_STATUS_REVERSED.equals(syncStatus)) {
            throw new ServiceException("归集记录已冲销，不允许重复冲销");
        }
        if (!DormFeeConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)) {
            throw new ServiceException("仅已归集成功（SUCCESS）的交接记录允许冲销，当前状态：" + syncStatus);
        }
        DormBill bill = requireBillAccessible(resolvedCompanyId, log.getBillId());
        String billStatus = bill.getBillStatus();
        if (billStatus == null || !DormFeeConstants.SYNCABLE_BILL_STATUSES.contains(billStatus)) {
            throw new ServiceException("当前账单状态不允许冲销费用归集：" + billStatus);
        }
        String collectStatus = bill.getGad10CollectStatus();
        if (DormFeeConstants.COLLECT_REVERSED.equals(collectStatus)) {
            throw new ServiceException("账单费用归集已冲销，不可冲销");
        }
        if (!DormFeeConstants.COLLECT_SYNCED.equals(collectStatus)) {
            throw new ServiceException("账单当前归集状态不允许冲销：" + collectStatus);
        }
        txService.reverse(log, bill, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部：访问与查找

    private DormExpenseSyncLog requireAccessible(Long companyId, Long id) {
        Long resolvedCompanyId = DormFeeSupport.requireCompany(companyId);
        Long logId = ValueFormats.requireId(id, "归集交接记录ID");
        DormExpenseSyncLog log = syncLogMapper.selectById(logId);
        if (log == null || !resolvedCompanyId.equals(log.getCompanyId())) {
            throw new ServiceException("归集交接记录不存在或无权访问");
        }
        return log;
    }

    private DormBill requireBillAccessible(Long companyId, Long billId) {
        if (billId == null || billId <= 0L) {
            throw new ServiceException("账单不存在或无权访问");
        }
        DormBill bill = billMapper.selectById(billId);
        if (bill == null || !companyId.equals(bill.getCompanyId())) {
            throw new ServiceException("账单不存在或无权访问");
        }
        return bill;
    }

    private List<DormBillLine> loadLines(Long billId) {
        List<DormBillLine> lines = lineMapper.selectList(Wrappers.<DormBillLine>lambdaQuery()
                .eq(DormBillLine::getBillId, billId)
                .orderByAsc(DormBillLine::getLineNo)
                .orderByAsc(DormBillLine::getId));
        return lines == null ? List.of() : lines;
    }

    private DormExpenseSyncLog findLogBySyncKey(Long companyId, Long billId) {
        String syncKey = DormFeeConstants.SYNC_KEY_PREFIX + billId;
        List<DormExpenseSyncLog> rows = syncLogMapper.selectList(
                Wrappers.<DormExpenseSyncLog>lambdaQuery()
                        .eq(DormExpenseSyncLog::getCompanyId, companyId)
                        .eq(DormExpenseSyncLog::getSyncKey, syncKey)
                        .orderByDesc(DormExpenseSyncLog::getId));
        if (rows == null || rows.isEmpty()) {
            return null;
        }
        return rows.get(0);
    }

    // ------------------------------------------------------------ 内部：指纹与映射

    private static String triggerFingerprint(String action, Long companyId, Long secondId) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(DormFeeSupport.str(companyId));
        parts.add(DormFeeSupport.str(secondId));
        return RequestFingerprint.of(parts);
    }

    private static String writebackFingerprint(String action, Long companyId, Long logId,
                                               String first, String second) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(DormFeeSupport.str(companyId));
        parts.add(DormFeeSupport.str(logId));
        parts.add(first);
        parts.add(second);
        return RequestFingerprint.of(parts);
    }

    private DormExpenseSyncLogVO toVO(DormExpenseSyncLog entity) {
        DormExpenseSyncLogVO vo = new DormExpenseSyncLogVO();
        vo.setId(ValueFormats.id(entity.getId()));
        vo.setCompanyId(ValueFormats.id(entity.getCompanyId()));
        vo.setBillId(ValueFormats.id(entity.getBillId()));
        vo.setSyncKey(entity.getSyncKey());
        vo.setTargetModule(entity.getTargetModule());
        vo.setTargetRecordId(ValueFormats.id(entity.getTargetRecordId()));
        vo.setPayloadSnapshot(entity.getPayloadSnapshot());
        vo.setSyncStatus(entity.getSyncStatus());
        vo.setAttemptCount(entity.getAttemptCount());
        vo.setLastAttemptAt(ValueFormats.dateTime(entity.getLastAttemptAt()));
        vo.setResultMessage(entity.getResultMessage());
        vo.setCreatedAt(ValueFormats.dateTime(entity.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(entity.getUpdatedAt()));
        return vo;
    }
}
