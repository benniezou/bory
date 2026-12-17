package com.bory.gad.meeting.minutes.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingExpense;
import com.bory.gad.meeting.minutes.domain.MeetingExpenseLine;
import com.bory.gad.meeting.minutes.domain.MeetingExpenseSyncLog;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncFailRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncLogQuery;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncReverseRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncSuccessRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncTriggerRequest;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseLineMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseSyncLogMapper;
import com.bory.gad.meeting.minutes.service.IMeetingExpenseSyncService;
import com.bory.gad.meeting.minutes.vo.MeetingExpenseSyncCheckVO;
import com.bory.gad.meeting.minutes.vo.MeetingExpenseSyncLogVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * GAD-04 批次5E 会议费用归集交接编排（gad_meeting_expense_sync_log，05.7 #8）。
 *
 * <p>GAD-10 未落地：不调用 GAD-10、不写 GAD-10 数据，只实现幂等交接协议：
 * <ul>
 *   <li>sync_key 固定 {@code GAD-MEETING-EXPENSE-{expenseId}}（同公司唯一）；</li>
 *   <li>trigger：仅 CONFIRMED 且未归集/未冲销可发起；无记录新建 PENDING（attempt=1，写载荷 JSON）；
 *       已有 PENDING/FAILED 复用原记录重试（attempt+1）；已有 SUCCESS/REVERSED 拒绝重复；</li>
 *   <li>mark-success：写 target_record_id/result_message，联动费用 SYNCED + gad10_expense_id + gad10_synced_at；
 *       已 SUCCESS 且同一 target 且费用一致时幂等返回不重复写；</li>
 *   <li>mark-failed：从 SUCCESS 不允许；写 FAILED 与结果说明，联动费用 FAILED，可再次重试；</li>
 *   <li>reverse：仅 SUCCESS/SYNCED → REVERSED，结果说明记「冲销：原因」，保留 gad10_expense_id/gad10_synced_at
 *       作为冲销追踪；已 REVERSED 禁止再次归集/冲销；</li>
 *   <li>check：只读对账，比较费用归集状态/目标记录与交接记录状态/目标记录并返回差异清单。</li>
 * </ul>
 */
@Service
public class MeetingExpenseSyncServiceImpl implements IMeetingExpenseSyncService {

    private static final String BIZ = MeetingMinutesConstants.BIZ_SYNC;

    private final MeetingExpenseSyncTxService txService;

    private final MeetingExpenseSyncLogMapper syncLogMapper;

    private final MeetingExpenseMapper expenseMapper;

    private final MeetingExpenseLineMapper lineMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingExpenseSyncServiceImpl(MeetingExpenseSyncTxService txService,
                                         MeetingExpenseSyncLogMapper syncLogMapper,
                                         MeetingExpenseMapper expenseMapper,
                                         MeetingExpenseLineMapper lineMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.syncLogMapper = syncLogMapper;
        this.expenseMapper = expenseMapper;
        this.lineMapper = lineMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingExpenseSyncLogVO> page(MeetingExpenseSyncLogQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MinutesSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingExpenseSyncLog> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingExpenseSyncLog>lambdaQuery()
                .eq(MeetingExpenseSyncLog::getCompanyId, companyId)
                .eq(query.getExpenseId() != null, MeetingExpenseSyncLog::getExpenseId,
                        MinutesSupport.optionalId(query.getExpenseId(), "会议费用ID"))
                .eq(StringUtils.hasText(query.getSyncStatus()), MeetingExpenseSyncLog::getSyncStatus,
                        MinutesSupport.normalizeOptional(query.getSyncStatus(),
                                MeetingMinutesConstants.SYNC_STATUSES, "交接状态", null))
                .orderByDesc(MeetingExpenseSyncLog::getCreatedAt)
                .orderByDesc(MeetingExpenseSyncLog::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MeetingExpenseSyncLog::getSyncKey, kw)
                    .or().like(MeetingExpenseSyncLog::getResultMessage, kw));
        }
        IPage<MeetingExpenseSyncLog> source = syncLogMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingExpenseSyncLogVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingExpenseSyncLogVO detail(Long companyId, Long id) {
        return toVO(requireAccessible(companyId, id));
    }

    // ------------------------------------------------------------ 对账（只读）

    @Override
    public MeetingExpenseSyncCheckVO check(Long companyId, Long expenseId) {
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        Long resolvedExpenseId = ValueFormats.requireId(expenseId, "会议费用ID");
        MeetingExpense expense = expenseMapper.selectById(resolvedExpenseId);
        if (expense == null || !resolvedCompanyId.equals(expense.getCompanyId())) {
            throw new ServiceException("会议费用不存在或无权访问");
        }
        String syncKey = MeetingMinutesConstants.SYNC_KEY_PREFIX + expense.getId();
        MeetingExpenseSyncLog log = findLogBySyncKey(resolvedCompanyId, expense.getId());
        List<String> differences = new ArrayList<>();
        MeetingExpenseSyncCheckVO vo = new MeetingExpenseSyncCheckVO();
        vo.setExpenseId(ValueFormats.id(expense.getId()));
        vo.setExpenseNo(expense.getExpenseNo());
        vo.setExpenseCollectStatus(expense.getGad10CollectStatus());
        vo.setGad10ExpenseId(ValueFormats.id(expense.getGad10ExpenseId()));
        vo.setSyncKey(syncKey);
        if (log == null) {
            if (!MeetingMinutesConstants.COLLECT_PENDING.equals(expense.getGad10CollectStatus())) {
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
            String expected = expectedCollectStatus(log.getSyncStatus());
            if (expected == null) {
                differences.add("归集交接记录状态异常：" + log.getSyncStatus());
            } else if (!expected.equals(expense.getGad10CollectStatus())) {
                differences.add("费用归集状态(" + expense.getGad10CollectStatus()
                        + ")与交接记录状态(" + log.getSyncStatus()
                        + ")不一致，期望费用归集状态为 " + expected);
            }
            if (log.getExpenseId() != null && !log.getExpenseId().equals(expense.getId())) {
                differences.add("交接记录关联费用ID(" + log.getExpenseId()
                        + ")与当前费用ID(" + expense.getId() + ")不一致");
            }
            if (log.getCompanyId() != null && !log.getCompanyId().equals(resolvedCompanyId)) {
                differences.add("交接记录所属公司(" + log.getCompanyId()
                        + ")与当前公司(" + resolvedCompanyId + ")不一致");
            }
            if (!Objects.equals(log.getTargetRecordId(), expense.getGad10ExpenseId())) {
                differences.add("交接记录目标记录ID(" + log.getTargetRecordId()
                        + ")与费用登记 GAD-10 记录ID(" + expense.getGad10ExpenseId() + ")不一致");
            }
            if (MeetingMinutesConstants.SYNC_STATUS_SUCCESS.equals(log.getSyncStatus())
                    && log.getTargetRecordId() == null) {
                differences.add("归集交接记录已成功但缺少目标记录ID");
            }
        }
        vo.setConsistent(differences.isEmpty());
        vo.setDifferences(differences);
        vo.setCheckedAt(ValueFormats.dateTime(LocalDateTime.now()));
        return vo;
    }

    // ------------------------------------------------------------ 发起归集 / 重试

    @Override
    public String trigger(MeetingExpenseSyncTriggerRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MinutesSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long expenseId = ValueFormats.requireId(request.getExpenseId(), "会议费用ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = triggerFingerprint(MeetingMinutesConstants.ACTION_COLLECT_TRIGGER,
                companyId, expenseId);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingExpense expense = requireExpenseAccessible(companyId, expenseId);
        if (!MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED.equals(expense.getRegistrationStatus())) {
            throw new ServiceException("仅已确认的会议费用允许发起归集，当前状态："
                    + expense.getRegistrationStatus());
        }
        String collectStatus = expense.getGad10CollectStatus();
        if (MeetingMinutesConstants.COLLECT_SYNCED.equals(collectStatus)) {
            throw new ServiceException("会议费用已归集成功，禁止重复发起归集");
        }
        if (MeetingMinutesConstants.COLLECT_REVERSED.equals(collectStatus)) {
            throw new ServiceException("会议费用归集已冲销，禁止再次发起归集");
        }
        if (collectStatus == null
                || !MeetingMinutesConstants.COLLECT_RETRYABLE_STATUSES.contains(collectStatus)) {
            throw new ServiceException("当前归集状态不允许发起归集：" + collectStatus);
        }
        MeetingExpenseSyncLog existing = findLogBySyncKey(companyId, expenseId);
        if (existing != null) {
            String syncStatus = existing.getSyncStatus();
            if (MeetingMinutesConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)) {
                throw new ServiceException("费用归集已成功，禁止重复发起归集");
            }
            if (MeetingMinutesConstants.SYNC_STATUS_REVERSED.equals(syncStatus)) {
                throw new ServiceException("费用归集已冲销，禁止再次发起归集");
            }
            if (syncStatus == null || !MeetingMinutesConstants.SYNC_RETRYABLE_STATUSES.contains(syncStatus)) {
                throw new ServiceException("当前归集交接状态不允许重试：" + syncStatus);
            }
            txService.retry(existing, expense, "重新发起会议费用归集", operator, key, fingerprint);
            return String.valueOf(existing.getId());
        }
        List<MeetingExpenseLine> lines = lineMapper.selectList(
                Wrappers.<MeetingExpenseLine>lambdaQuery()
                        .eq(MeetingExpenseLine::getExpenseId, expense.getId())
                        .orderByAsc(MeetingExpenseLine::getLineNo)
                        .orderByAsc(MeetingExpenseLine::getId));
        MeetingExpenseSyncLog log = new MeetingExpenseSyncLog();
        log.setCompanyId(companyId);
        log.setExpenseId(expense.getId());
        log.setSyncKey(MeetingMinutesConstants.SYNC_KEY_PREFIX + expense.getId());
        log.setTargetModule(MeetingMinutesConstants.SYNC_TARGET_MODULE);
        log.setPayloadSnapshot(MinutesSupport.expensePayload(expense, lines));
        log.setSyncStatus(MeetingMinutesConstants.SYNC_STATUS_PENDING);
        return String.valueOf(txService.triggerNew(log, expense, operator, key, fingerprint));
    }

    @Override
    public void retry(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long logId = ValueFormats.requireId(id, "归集交接记录ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = triggerFingerprint(MeetingMinutesConstants.ACTION_COLLECT_RETRY,
                resolvedCompanyId, logId);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingExpenseSyncLog log = requireAccessible(resolvedCompanyId, logId);
        String syncStatus = log.getSyncStatus();
        if (MeetingMinutesConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)) {
            throw new ServiceException("归集已成功，无需重试");
        }
        if (MeetingMinutesConstants.SYNC_STATUS_REVERSED.equals(syncStatus)) {
            throw new ServiceException("归集已冲销，禁止重试");
        }
        if (syncStatus == null || !MeetingMinutesConstants.SYNC_RETRYABLE_STATUSES.contains(syncStatus)) {
            throw new ServiceException("当前归集状态不允许重试：" + syncStatus);
        }
        MeetingExpense expense = requireExpenseAccessible(resolvedCompanyId, log.getExpenseId());
        if (!MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED.equals(expense.getRegistrationStatus())) {
            throw new ServiceException("仅已确认的会议费用允许重试归集");
        }
        String collectStatus = expense.getGad10CollectStatus();
        if (MeetingMinutesConstants.COLLECT_SYNCED.equals(collectStatus)) {
            throw new ServiceException("会议费用已归集成功，禁止重试");
        }
        if (MeetingMinutesConstants.COLLECT_REVERSED.equals(collectStatus)) {
            throw new ServiceException("会议费用归集已冲销，禁止重试");
        }
        if (collectStatus == null
                || !MeetingMinutesConstants.COLLECT_RETRYABLE_STATUSES.contains(collectStatus)) {
            throw new ServiceException("会议费用当前归集状态不允许重试：" + collectStatus);
        }
        txService.retry(log, expense, "重试会议费用归集", operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 成功回写

    @Override
    public void markSuccess(Long companyId, Long id, MeetingExpenseSyncSuccessRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long logId = ValueFormats.requireId(id, "归集交接记录ID");
        Long targetRecordId = ValueFormats.requireId(request.getTargetRecordId(), "目标费用记录ID");
        String resultMessage = MinutesSupport.textOrNull(request.getResultMessage(),
                MeetingMinutesConstants.RESULT_MESSAGE_MAX_LEN, "归集结果说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = writebackFingerprint(MeetingMinutesConstants.ACTION_COLLECT_SUCCESS,
                resolvedCompanyId, logId, String.valueOf(targetRecordId), resultMessage);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingExpenseSyncLog log = requireAccessible(resolvedCompanyId, logId);
        String syncStatus = log.getSyncStatus();
        if (MeetingMinutesConstants.SYNC_STATUS_REVERSED.equals(syncStatus)) {
            throw new ServiceException("归集记录已冲销，不允许标记成功");
        }
        if (MeetingMinutesConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)) {
            if (!targetRecordId.equals(log.getTargetRecordId())) {
                throw new ServiceException("归集记录已成功并绑定其他目标记录，禁止重复登记");
            }
            MeetingExpense expense = requireExpenseAccessible(resolvedCompanyId, log.getExpenseId());
            if (MeetingMinutesConstants.COLLECT_SYNCED.equals(expense.getGad10CollectStatus())
                    && targetRecordId.equals(expense.getGad10ExpenseId())) {
                return;
            }
            throw new ServiceException("费用归集状态与成功回写不一致，请先核对");
        }
        if (syncStatus == null || !MeetingMinutesConstants.SYNC_RETRYABLE_STATUSES.contains(syncStatus)) {
            throw new ServiceException("当前归集状态不允许标记成功：" + syncStatus);
        }
        MeetingExpense expense = requireExpenseAccessible(resolvedCompanyId, log.getExpenseId());
        if (!MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED.equals(expense.getRegistrationStatus())) {
            throw new ServiceException("会议费用未确认，不能回写归集结果");
        }
        String collectStatus = expense.getGad10CollectStatus();
        if (MeetingMinutesConstants.COLLECT_REVERSED.equals(collectStatus)) {
            throw new ServiceException("会议费用归集已冲销，不允许标记成功");
        }
        if (MeetingMinutesConstants.COLLECT_SYNCED.equals(collectStatus)) {
            throw new ServiceException("会议费用已归集成功，不允许重复标记成功");
        }
        if (collectStatus == null
                || !MeetingMinutesConstants.COLLECT_RETRYABLE_STATUSES.contains(collectStatus)) {
            throw new ServiceException("会议费用当前归集状态不允许标记成功：" + collectStatus);
        }
        txService.markSuccess(log, expense, targetRecordId, resultMessage, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 失败回写

    @Override
    public void markFailed(Long companyId, Long id, MeetingExpenseSyncFailRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long logId = ValueFormats.requireId(id, "归集交接记录ID");
        String resultMessage = MinutesSupport.requireText(request.getResultMessage(), "失败原因",
                MeetingMinutesConstants.RESULT_MESSAGE_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = writebackFingerprint(MeetingMinutesConstants.ACTION_COLLECT_FAIL,
                resolvedCompanyId, logId, resultMessage, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingExpenseSyncLog log = requireAccessible(resolvedCompanyId, logId);
        String syncStatus = log.getSyncStatus();
        if (MeetingMinutesConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)) {
            throw new ServiceException("归集记录已成功，不可标记失败");
        }
        if (MeetingMinutesConstants.SYNC_STATUS_REVERSED.equals(syncStatus)) {
            throw new ServiceException("归集记录已冲销，不可标记失败");
        }
        if (syncStatus == null || !MeetingMinutesConstants.SYNC_RETRYABLE_STATUSES.contains(syncStatus)) {
            throw new ServiceException("当前归集状态不允许标记失败：" + syncStatus);
        }
        MeetingExpense expense = requireExpenseAccessible(resolvedCompanyId, log.getExpenseId());
        if (!MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED.equals(expense.getRegistrationStatus())) {
            throw new ServiceException("会议费用未确认，不能回写归集结果");
        }
        String collectStatus = expense.getGad10CollectStatus();
        if (MeetingMinutesConstants.COLLECT_REVERSED.equals(collectStatus)) {
            throw new ServiceException("会议费用归集已冲销，不可标记失败");
        }
        if (MeetingMinutesConstants.COLLECT_SYNCED.equals(collectStatus)) {
            throw new ServiceException("会议费用已归集成功，不可标记失败");
        }
        if (collectStatus == null
                || !MeetingMinutesConstants.COLLECT_RETRYABLE_STATUSES.contains(collectStatus)) {
            throw new ServiceException("会议费用当前归集状态不允许标记失败：" + collectStatus);
        }
        txService.markFailed(log, expense, resultMessage, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 冲销

    @Override
    public void reverse(Long companyId, Long id, MeetingExpenseSyncReverseRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long logId = ValueFormats.requireId(id, "归集交接记录ID");
        String reason = MinutesSupport.requireText(request.getReason(), "冲销原因",
                MeetingMinutesConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = writebackFingerprint(MeetingMinutesConstants.ACTION_COLLECT_REVERSE,
                resolvedCompanyId, logId, reason, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingExpenseSyncLog log = requireAccessible(resolvedCompanyId, logId);
        String syncStatus = log.getSyncStatus();
        if (MeetingMinutesConstants.SYNC_STATUS_REVERSED.equals(syncStatus)) {
            throw new ServiceException("归集记录已冲销，不允许重复冲销");
        }
        if (!MeetingMinutesConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)) {
            throw new ServiceException("仅已归集成功（SUCCESS）的交接记录允许冲销，当前状态：" + syncStatus);
        }
        MeetingExpense expense = requireExpenseAccessible(resolvedCompanyId, log.getExpenseId());
        if (!MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED.equals(expense.getRegistrationStatus())) {
            throw new ServiceException("会议费用未确认，不可冲销");
        }
        String collectStatus = expense.getGad10CollectStatus();
        if (MeetingMinutesConstants.COLLECT_REVERSED.equals(collectStatus)) {
            throw new ServiceException("会议费用归集已冲销，不可冲销");
        }
        if (!MeetingMinutesConstants.COLLECT_SYNCED.equals(collectStatus)) {
            throw new ServiceException("会议费用当前归集状态不允许冲销：" + collectStatus);
        }
        txService.reverse(log, expense, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部：访问与查找

    private MeetingExpenseSyncLog requireAccessible(Long companyId, Long id) {
        Long resolvedCompanyId = MinutesSupport.requireCompany(companyId);
        Long logId = ValueFormats.requireId(id, "归集交接记录ID");
        MeetingExpenseSyncLog log = syncLogMapper.selectById(logId);
        if (log == null || !resolvedCompanyId.equals(log.getCompanyId())) {
            throw new ServiceException("归集交接记录不存在或无权访问");
        }
        return log;
    }

    private MeetingExpense requireExpenseAccessible(Long companyId, Long expenseId) {
        if (expenseId == null || expenseId <= 0L) {
            throw new ServiceException("会议费用不存在或无权访问");
        }
        MeetingExpense expense = expenseMapper.selectById(expenseId);
        if (expense == null || !companyId.equals(expense.getCompanyId())) {
            throw new ServiceException("会议费用不存在或无权访问");
        }
        return expense;
    }

    private MeetingExpenseSyncLog findLogBySyncKey(Long companyId, Long expenseId) {
        String syncKey = MeetingMinutesConstants.SYNC_KEY_PREFIX + expenseId;
        List<MeetingExpenseSyncLog> rows = syncLogMapper.selectList(
                Wrappers.<MeetingExpenseSyncLog>lambdaQuery()
                        .eq(MeetingExpenseSyncLog::getCompanyId, companyId)
                        .eq(MeetingExpenseSyncLog::getSyncKey, syncKey)
                        .orderByDesc(MeetingExpenseSyncLog::getId));
        if (rows == null || rows.isEmpty()) {
            return null;
        }
        return rows.get(0);
    }

    private static String expectedCollectStatus(String syncStatus) {
        if (syncStatus == null) {
            return null;
        }
        switch (syncStatus) {
            case MeetingMinutesConstants.SYNC_STATUS_PENDING:
                return MeetingMinutesConstants.COLLECT_PENDING;
            case MeetingMinutesConstants.SYNC_STATUS_SUCCESS:
                return MeetingMinutesConstants.COLLECT_SYNCED;
            case MeetingMinutesConstants.SYNC_STATUS_FAILED:
                return MeetingMinutesConstants.COLLECT_FAILED;
            case MeetingMinutesConstants.SYNC_STATUS_REVERSED:
                return MeetingMinutesConstants.COLLECT_REVERSED;
            default:
                return null;
        }
    }

    // ------------------------------------------------------------ 内部：指纹与映射

    private static String triggerFingerprint(String action, Long companyId, Long secondId) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MinutesSupport.str(companyId));
        parts.add(MinutesSupport.str(secondId));
        return RequestFingerprint.of(parts);
    }

    private static String writebackFingerprint(String action, Long companyId, Long logId,
                                               String first, String second) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MinutesSupport.str(companyId));
        parts.add(MinutesSupport.str(logId));
        parts.add(first);
        parts.add(second);
        return RequestFingerprint.of(parts);
    }

    private MeetingExpenseSyncLogVO toVO(MeetingExpenseSyncLog entity) {
        MeetingExpenseSyncLogVO vo = new MeetingExpenseSyncLogVO();
        vo.setId(ValueFormats.id(entity.getId()));
        vo.setCompanyId(ValueFormats.id(entity.getCompanyId()));
        vo.setExpenseId(ValueFormats.id(entity.getExpenseId()));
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
