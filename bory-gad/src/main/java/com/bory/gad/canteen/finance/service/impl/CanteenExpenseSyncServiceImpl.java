package com.bory.gad.canteen.finance.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.finance.constants.CanteenFinanceConstants;
import com.bory.gad.canteen.finance.domain.CanteenExpense;
import com.bory.gad.canteen.finance.domain.CanteenExpenseSyncLog;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncCollectRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncFailRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncLogQuery;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncReverseRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncSuccessRequest;
import com.bory.gad.canteen.finance.mapper.CanteenExpenseMapper;
import com.bory.gad.canteen.finance.mapper.CanteenExpenseSyncLogMapper;
import com.bory.gad.canteen.finance.service.ICanteenExpenseSyncService;
import com.bory.gad.canteen.finance.vo.CanteenExpenseSyncCheckVO;
import com.bory.gad.canteen.finance.vo.CanteenExpenseSyncLogVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * GAD-07 批次7C 餐厅费用归集交接编排（gad_canteen_expense_sync_log → GAD-10）。
 *
 * <p>GAD-10 尚未实现：不调用 GAD-10、不生成财务凭证或付款，只实现交接协议与载荷快照：
 * <ul>
 *   <li>sync_key 固定 {@code GAD-CANTEEN-EXPENSE-{expenseId}}（同公司唯一）；target_module 固定 GAD-10；</li>
 *   <li>collect：仅费用 CONFIRMED 且归集状态 PENDING/FAILED 可发起；无交接记录新建 PENDING
 *       （attempt=1，写载荷 JSON）；已有 PENDING/FAILED 复用原记录刷新载荷快照并 attempt+1；
 *       已有 SUCCESS/REVERSED 拒绝；冲销后禁止再次发起；</li>
 *   <li>mark-success：写 target_record_id/result_message（缺省 SUCCESS），联动费用 SYNCED +
 *       gad10_expense_id + gad10_synced_at；已 SUCCESS 且同一目标记录且费用一致时幂等返回；</li>
 *   <li>mark-failed：仅 PENDING/FAILED 可标记失败，result_message 必填，联动费用 FAILED，可再次重试；</li>
 *   <li>reverse：仅交接 SUCCESS 且费用 SYNCED → REVERSED，结果说明记「冲销：原因」，
 *       保留费用 gad10_expense_id/gad10_synced_at 作为追踪；</li>
 *   <li>check：只读对账，比较费用归集状态/目标记录与交接记录状态/目标记录并返回差异清单，不写库。</li>
 * </ul>
 */
@Service
public class CanteenExpenseSyncServiceImpl implements ICanteenExpenseSyncService {

    private static final String BIZ = CanteenFinanceConstants.BIZ_EXPENSE_SYNC;

    private final CanteenExpenseSyncTxService txService;

    private final CanteenExpenseSyncLogMapper syncLogMapper;

    private final CanteenExpenseMapper expenseMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenExpenseSyncServiceImpl(CanteenExpenseSyncTxService txService,
                                         CanteenExpenseSyncLogMapper syncLogMapper,
                                         CanteenExpenseMapper expenseMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.syncLogMapper = syncLogMapper;
        this.expenseMapper = expenseMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<CanteenExpenseSyncLogVO> page(CanteenExpenseSyncLogQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenFinanceSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenFinanceSupport.pageNum(query.getPageNum());
        long pageSize = CanteenFinanceSupport.pageSize(query.getPageSize());
        CanteenFinanceSupport.checkOptionalId(query.getSourceId(), "来源费用ID");
        String sourceType = StringUtils.hasText(query.getSourceType())
                ? CanteenFinanceSupport.normalizeOptionalOrNull(query.getSourceType(),
                        CanteenFinanceConstants.SOURCE_TYPES, "来源类型") : null;
        String syncStatus = StringUtils.hasText(query.getSyncStatus())
                ? CanteenFinanceSupport.normalizeOptionalOrNull(query.getSyncStatus(),
                        CanteenFinanceConstants.SYNC_STATUSES, "交接状态") : null;
        Page<CanteenExpenseSyncLog> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<CanteenExpenseSyncLog>lambdaQuery()
                .eq(CanteenExpenseSyncLog::getCompanyId, companyId)
                .eq(sourceType != null, CanteenExpenseSyncLog::getSourceType, sourceType)
                .eq(query.getSourceId() != null, CanteenExpenseSyncLog::getSourceId, query.getSourceId())
                .eq(syncStatus != null, CanteenExpenseSyncLog::getSyncStatus, syncStatus);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenExpenseSyncLog::getSyncKey, keyword)
                    .or().like(CanteenExpenseSyncLog::getResultMessage, keyword));
        }
        wrapper.orderByDesc(CanteenExpenseSyncLog::getCreatedAt).orderByDesc(CanteenExpenseSyncLog::getId);
        IPage<CanteenExpenseSyncLog> source = syncLogMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenExpenseSyncLogVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<CanteenExpenseSyncLog> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenExpenseSyncLogVO detail(Long companyId, Long id) {
        return toVO(requireAccessible(companyId, id));
    }

    // ------------------------------------------------------------ 对账（只读，不写库）

    @Override
    public CanteenExpenseSyncCheckVO check(Long companyId, Long expenseId) {
        Long resolvedCompanyId = CanteenFinanceSupport.requireCompany(companyId);
        Long resolvedExpenseId = ValueFormats.requireId(expenseId, "费用ID");
        CanteenExpense expense = requireExpenseAccessible(resolvedCompanyId, resolvedExpenseId);
        String syncKey = CanteenFinanceConstants.SYNC_KEY_PREFIX + expense.getId();
        CanteenExpenseSyncLog log = findLogBySyncKey(resolvedCompanyId, expense.getId());
        List<String> differences = new ArrayList<>();
        CanteenExpenseSyncCheckVO vo = new CanteenExpenseSyncCheckVO();
        vo.setExpenseId(ValueFormats.id(expense.getId()));
        vo.setExpenseNo(expense.getExpenseNo());
        vo.setExpenseStatus(expense.getStatus());
        vo.setExpenseCollectStatus(expense.getGad10CollectStatus());
        vo.setGad10ExpenseId(ValueFormats.id(expense.getGad10ExpenseId()));
        vo.setSyncKey(syncKey);
        if (log == null) {
            if (!CanteenFinanceConstants.COLLECT_PENDING.equals(expense.getGad10CollectStatus())) {
                differences.add("费用归集状态为 " + expense.getGad10CollectStatus()
                        + "，但缺少对应的归集交接记录");
            }
            if (expense.getGad10ExpenseId() != null) {
                differences.add("费用已绑定 GAD-10 记录ID " + expense.getGad10ExpenseId()
                        + "，但缺少对应的归集交接记录");
            }
        } else {
            vo.setSyncLogId(ValueFormats.id(log.getId()));
            vo.setSyncStatus(log.getSyncStatus());
            vo.setTargetRecordId(ValueFormats.id(log.getTargetRecordId()));
            vo.setAttemptCount(log.getAttemptCount());
            String expected = CanteenFinanceSupport.expectedCollectStatus(log.getSyncStatus());
            if (expected == null) {
                differences.add("归集交接记录状态异常：" + log.getSyncStatus());
            } else if (!expected.equals(expense.getGad10CollectStatus())) {
                differences.add("费用归集状态(" + expense.getGad10CollectStatus()
                        + ")与交接记录状态(" + log.getSyncStatus()
                        + ")不一致，期望费用归集状态为 " + expected);
            }
            if (log.getSourceId() != null && !log.getSourceId().equals(expense.getId())) {
                differences.add("交接记录关联费用ID(" + log.getSourceId()
                        + ")与当前费用ID(" + expense.getId() + ")不一致");
            }
            if (log.getSourceType() != null
                    && !CanteenFinanceConstants.SOURCE_CANTEEN_EXPENSE.equals(log.getSourceType())) {
                differences.add("交接记录来源类型(" + log.getSourceType()
                        + ")与餐厅日常费用(CANTEEN_EXPENSE)不一致");
            }
            if (log.getCompanyId() != null && !log.getCompanyId().equals(resolvedCompanyId)) {
                differences.add("交接记录所属公司(" + log.getCompanyId()
                        + ")与当前公司(" + resolvedCompanyId + ")不一致");
            }
            if (!Objects.equals(log.getTargetRecordId(), expense.getGad10ExpenseId())) {
                differences.add("交接记录目标记录ID(" + log.getTargetRecordId()
                        + ")与费用 GAD-10 记录ID(" + expense.getGad10ExpenseId() + ")不一致");
            }
            if (CanteenFinanceConstants.SYNC_STATUS_SUCCESS.equals(log.getSyncStatus())
                    && log.getTargetRecordId() == null) {
                differences.add("归集交接记录已成功但缺少目标记录ID");
            }
            if (CanteenFinanceConstants.SYNC_STATUS_REVERSED.equals(log.getSyncStatus())
                    && CanteenFinanceConstants.COLLECT_SYNCED.equals(expense.getGad10CollectStatus())) {
                differences.add("交接记录已冲销(REVERSED)，但费用归集状态仍为 SYNCED");
            }
        }
        vo.setConsistent(differences.isEmpty());
        vo.setDifferences(differences);
        vo.setCheckedAt(ValueFormats.dateTime(LocalDateTime.now()));
        return vo;
    }

    // ------------------------------------------------------------ 发起归集 / 重试

    @Override
    public String collect(CanteenExpenseSyncCollectRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenFinanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long expenseId = ValueFormats.requireId(request.getExpenseId(), "费用ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = collectFingerprint(CanteenFinanceConstants.ACTION_SYNC_COLLECT, companyId, expenseId);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        CanteenExpense expense = requireExpenseAccessible(companyId, expenseId);
        String expenseStatus = expense.getStatus();
        if (expenseStatus == null
                || !CanteenFinanceConstants.SYNCABLE_EXPENSE_STATUSES.contains(expenseStatus)) {
            throw new ServiceException("当前费用状态不允许发起费用归集：" + expenseStatus);
        }
        String collectStatus = expense.getGad10CollectStatus();
        if (CanteenFinanceConstants.COLLECT_SYNCED.equals(collectStatus)) {
            throw new ServiceException("费用已归集(GAD-10 SYNCED)，禁止重复发起归集");
        }
        if (CanteenFinanceConstants.COLLECT_REVERSED.equals(collectStatus)) {
            throw new ServiceException("费用归集已冲销，禁止再次发起归集");
        }
        if (collectStatus == null || !CanteenFinanceConstants.COLLECT_RETRYABLE_STATUSES.contains(collectStatus)) {
            throw new ServiceException("当前归集状态不允许发起归集：" + collectStatus);
        }
        CanteenExpenseSyncLog existing = findLogBySyncKey(companyId, expenseId);
        if (existing != null) {
            String syncStatus = existing.getSyncStatus();
            if (CanteenFinanceConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)) {
                throw new ServiceException("费用归集已成功，禁止重复发起归集");
            }
            if (CanteenFinanceConstants.SYNC_STATUS_REVERSED.equals(syncStatus)) {
                throw new ServiceException("费用归集已冲销，禁止再次发起归集");
            }
            if (syncStatus == null || !CanteenFinanceConstants.SYNC_RETRYABLE_STATUSES.contains(syncStatus)) {
                throw new ServiceException("当前归集交接状态不允许重试：" + syncStatus);
            }
            txService.reCollect(existing, expense, CanteenFinanceSupport.expensePayload(expense),
                    null, operator, key, fingerprint);
            return String.valueOf(existing.getId());
        }
        CanteenExpenseSyncLog log = new CanteenExpenseSyncLog();
        log.setCompanyId(companyId);
        log.setSourceType(CanteenFinanceConstants.SOURCE_CANTEEN_EXPENSE);
        log.setSourceId(expense.getId());
        log.setSyncKey(CanteenFinanceConstants.SYNC_KEY_PREFIX + expense.getId());
        log.setTargetModule(CanteenFinanceConstants.SYNC_TARGET_MODULE);
        log.setPayloadSnapshot(CanteenFinanceSupport.expensePayload(expense));
        log.setSyncStatus(CanteenFinanceConstants.SYNC_STATUS_PENDING);
        return String.valueOf(txService.collectNew(log, expense,
                CanteenFinanceConstants.DEFAULT_SYNC_COLLECT_REASON, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 成功回写

    @Override
    public void markSuccess(Long companyId, Long id, CanteenExpenseSyncSuccessRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenFinanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long logId = ValueFormats.requireId(id, "归集交接记录ID");
        Long targetRecordId = ValueFormats.requireId(request.getTargetRecordId(), "目标费用记录ID");
        String resultMessage = CanteenFinanceSupport.textOrNull(request.getResultMessage(),
                CanteenFinanceConstants.RESULT_MESSAGE_MAX_LEN, "归集结果说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = writebackFingerprint(CanteenFinanceConstants.ACTION_SYNC_SUCCESS,
                resolvedCompanyId, logId, String.valueOf(targetRecordId), resultMessage);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenExpenseSyncLog log = requireAccessible(resolvedCompanyId, logId);
        String syncStatus = log.getSyncStatus();
        if (CanteenFinanceConstants.SYNC_STATUS_REVERSED.equals(syncStatus)) {
            throw new ServiceException("归集记录已冲销，不允许标记成功");
        }
        if (CanteenFinanceConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)) {
            if (!targetRecordId.equals(log.getTargetRecordId())) {
                throw new ServiceException("归集记录已成功并绑定其他目标记录，禁止重复登记");
            }
            CanteenExpense boundExpense = requireExpenseAccessible(resolvedCompanyId, log.getSourceId());
            if (CanteenFinanceConstants.COLLECT_SYNCED.equals(boundExpense.getGad10CollectStatus())
                    && targetRecordId.equals(boundExpense.getGad10ExpenseId())) {
                return;
            }
            throw new ServiceException("费用归集状态与成功回写不一致，请先核对");
        }
        if (syncStatus == null || !CanteenFinanceConstants.SYNC_RETRYABLE_STATUSES.contains(syncStatus)) {
            throw new ServiceException("当前归集状态不允许标记成功：" + syncStatus);
        }
        CanteenExpense expense = requireExpenseAccessible(resolvedCompanyId, log.getSourceId());
        String expenseStatus = expense.getStatus();
        if (expenseStatus == null
                || !CanteenFinanceConstants.SYNCABLE_EXPENSE_STATUSES.contains(expenseStatus)) {
            throw new ServiceException("当前费用状态不允许回写归集结果：" + expenseStatus);
        }
        String collectStatus = expense.getGad10CollectStatus();
        if (CanteenFinanceConstants.COLLECT_REVERSED.equals(collectStatus)) {
            throw new ServiceException("费用归集已冲销，不允许标记成功");
        }
        if (CanteenFinanceConstants.COLLECT_SYNCED.equals(collectStatus)) {
            throw new ServiceException("费用已归集成功，不允许重复标记成功");
        }
        if (collectStatus == null || !CanteenFinanceConstants.COLLECT_RETRYABLE_STATUSES.contains(collectStatus)) {
            throw new ServiceException("费用当前归集状态不允许标记成功：" + collectStatus);
        }
        txService.markSuccess(log, expense, targetRecordId, resultMessage, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 失败回写

    @Override
    public void markFailed(Long companyId, Long id, CanteenExpenseSyncFailRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenFinanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long logId = ValueFormats.requireId(id, "归集交接记录ID");
        String resultMessage = ValueFormats.requireText(request.getResultMessage(), "失败原因",
                CanteenFinanceConstants.RESULT_MESSAGE_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = writebackFingerprint(CanteenFinanceConstants.ACTION_SYNC_FAIL,
                resolvedCompanyId, logId, resultMessage, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenExpenseSyncLog log = requireAccessible(resolvedCompanyId, logId);
        String syncStatus = log.getSyncStatus();
        if (CanteenFinanceConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)) {
            throw new ServiceException("归集记录已成功，不可标记失败");
        }
        if (CanteenFinanceConstants.SYNC_STATUS_REVERSED.equals(syncStatus)) {
            throw new ServiceException("归集记录已冲销，不可标记失败");
        }
        if (syncStatus == null || !CanteenFinanceConstants.SYNC_RETRYABLE_STATUSES.contains(syncStatus)) {
            throw new ServiceException("当前归集状态不允许标记失败：" + syncStatus);
        }
        CanteenExpense expense = requireExpenseAccessible(resolvedCompanyId, log.getSourceId());
        String expenseStatus = expense.getStatus();
        if (expenseStatus == null
                || !CanteenFinanceConstants.SYNCABLE_EXPENSE_STATUSES.contains(expenseStatus)) {
            throw new ServiceException("当前费用状态不允许回写归集结果：" + expenseStatus);
        }
        String collectStatus = expense.getGad10CollectStatus();
        if (CanteenFinanceConstants.COLLECT_REVERSED.equals(collectStatus)) {
            throw new ServiceException("费用归集已冲销，不可标记失败");
        }
        if (CanteenFinanceConstants.COLLECT_SYNCED.equals(collectStatus)) {
            throw new ServiceException("费用已归集成功，不可标记失败");
        }
        if (collectStatus == null || !CanteenFinanceConstants.COLLECT_RETRYABLE_STATUSES.contains(collectStatus)) {
            throw new ServiceException("费用当前归集状态不允许标记失败：" + collectStatus);
        }
        txService.markFailed(log, expense, resultMessage, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 冲销

    @Override
    public void reverse(Long companyId, Long id, CanteenExpenseSyncReverseRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenFinanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long logId = ValueFormats.requireId(id, "归集交接记录ID");
        String reason = ValueFormats.requireText(request.getReason(), "冲销原因",
                CanteenFinanceConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = writebackFingerprint(CanteenFinanceConstants.ACTION_SYNC_REVERSE,
                resolvedCompanyId, logId, reason, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenExpenseSyncLog log = requireAccessible(resolvedCompanyId, logId);
        String syncStatus = log.getSyncStatus();
        if (CanteenFinanceConstants.SYNC_STATUS_REVERSED.equals(syncStatus)) {
            throw new ServiceException("归集记录已冲销，不允许重复冲销");
        }
        if (!CanteenFinanceConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)) {
            throw new ServiceException("仅已归集成功（SUCCESS）的交接记录允许冲销，当前状态：" + syncStatus);
        }
        CanteenExpense expense = requireExpenseAccessible(resolvedCompanyId, log.getSourceId());
        String expenseStatus = expense.getStatus();
        if (expenseStatus == null
                || !CanteenFinanceConstants.SYNCABLE_EXPENSE_STATUSES.contains(expenseStatus)) {
            throw new ServiceException("当前费用状态不允许冲销费用归集：" + expenseStatus);
        }
        String collectStatus = expense.getGad10CollectStatus();
        if (CanteenFinanceConstants.COLLECT_REVERSED.equals(collectStatus)) {
            throw new ServiceException("费用归集已冲销，不可冲销");
        }
        if (!CanteenFinanceConstants.COLLECT_SYNCED.equals(collectStatus)) {
            throw new ServiceException("费用当前归集状态不允许冲销：" + collectStatus);
        }
        txService.reverse(log, expense, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部：访问与查找

    private CanteenExpenseSyncLog requireAccessible(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenFinanceSupport.requireCompany(companyId);
        Long logId = ValueFormats.requireId(id, "归集交接记录ID");
        CanteenExpenseSyncLog log = syncLogMapper.selectById(logId);
        if (log == null || !resolvedCompanyId.equals(log.getCompanyId())) {
            throw new ServiceException("餐厅费用归集交接记录不存在或无权访问");
        }
        return log;
    }

    private CanteenExpense requireExpenseAccessible(Long companyId, Long expenseId) {
        if (expenseId == null || expenseId <= 0L) {
            throw new ServiceException("费用不存在或无权访问");
        }
        CanteenExpense expense = expenseMapper.selectById(expenseId);
        if (expense == null || !companyId.equals(expense.getCompanyId())) {
            throw new ServiceException("费用不存在或无权访问");
        }
        return expense;
    }

    private CanteenExpenseSyncLog findLogBySyncKey(Long companyId, Long expenseId) {
        String syncKey = CanteenFinanceConstants.SYNC_KEY_PREFIX + expenseId;
        List<CanteenExpenseSyncLog> rows = syncLogMapper.selectList(
                Wrappers.<CanteenExpenseSyncLog>lambdaQuery()
                        .eq(CanteenExpenseSyncLog::getCompanyId, companyId)
                        .eq(CanteenExpenseSyncLog::getSyncKey, syncKey)
                        .orderByDesc(CanteenExpenseSyncLog::getId));
        if (rows == null || rows.isEmpty()) {
            return null;
        }
        return rows.get(0);
    }

    // ------------------------------------------------------------ 内部：指纹与映射

    private static String collectFingerprint(String action, Long companyId, Long expenseId) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(CanteenFinanceSupport.str(companyId));
        parts.add(CanteenFinanceSupport.str(expenseId));
        return RequestFingerprint.of(parts);
    }

    private static String writebackFingerprint(String action, Long companyId, Long logId,
                                               String first, String second) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(CanteenFinanceSupport.str(companyId));
        parts.add(CanteenFinanceSupport.str(logId));
        parts.add(first);
        parts.add(second);
        return RequestFingerprint.of(parts);
    }

    private CanteenExpenseSyncLogVO toVO(CanteenExpenseSyncLog entity) {
        CanteenExpenseSyncLogVO vo = new CanteenExpenseSyncLogVO();
        vo.setId(ValueFormats.id(entity.getId()));
        vo.setCompanyId(ValueFormats.id(entity.getCompanyId()));
        vo.setSourceType(entity.getSourceType());
        vo.setSourceId(ValueFormats.id(entity.getSourceId()));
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
