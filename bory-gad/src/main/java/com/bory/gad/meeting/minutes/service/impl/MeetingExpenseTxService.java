package com.bory.gad.meeting.minutes.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingExpense;
import com.bory.gad.meeting.minutes.domain.MeetingExpenseLine;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseLineMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 会议费用登记写事务（gad_meeting_expense / gad_meeting_expense_line）：
 * 主档 CAS 流转 + 明细整单替换 + 状态审计 + 幂等键同事务。
 *
 * <p>表无 data_version 列：以 {@code id + company_id + registration_status = 当前状态}
 * 且 {@code gad10_collect_status IN (PENDING, FAILED)} 作为 CAS 条件，影响 0 行翻译为 409 CONFLICT；
 * 已归集成功（SYNCED）/已冲销（REVERSED）的费用在主档层不可变，禁止编辑与一切流转。
 */
@Service
public class MeetingExpenseTxService {

    static final String BIZ = MeetingMinutesConstants.BIZ_EXPENSE;

    private static final String EXPENSE_LABEL = "GAD会议费用登记";

    private static final int STATUS_REASON_MAX_LENGTH =
            MeetingMinutesConstants.STATUS_LOG_REASON_MAX_LEN;

    private final MeetingExpenseMapper expenseMapper;

    private final MeetingExpenseLineMapper lineMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingExpenseTxService(MeetingExpenseMapper expenseMapper,
                                   MeetingExpenseLineMapper lineMapper,
                                   AuditTrail auditTrail,
                                   IdempotencyGuard idempotencyGuard) {
        this.expenseMapper = expenseMapper;
        this.lineMapper = lineMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 新建 DRAFT / PENDING + 明细

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingExpense entity, List<MeetingExpenseLine> lines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        entity.setRegistrationStatus(MeetingMinutesConstants.EXPENSE_STATUS_DRAFT);
        entity.setGad10CollectStatus(MeetingMinutesConstants.COLLECT_PENDING);
        if (entity.getRegisteredAt() == null) {
            entity.setRegisteredAt(now);
        }
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        try {
            expenseMapper.insert(entity);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用登记编号已存在");
        }
        insertLines(entity.getId(), lines, now);
        auditTrail.logStatus(entity.getCompanyId(), BIZ, entity.getId(), StatusLog.DIM_BUSINESS,
                null, MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                MeetingMinutesConstants.ACTION_CREATE, operator,
                truncate(MinutesSupport.defaultIfBlank(entity.getExpenseDescription(),
                        MeetingMinutesConstants.DEFAULT_EXPENSE_CREATE_REASON, STATUS_REASON_MAX_LENGTH)));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, entity.getId(),
                entity.getCompanyId(), operator.getOperatorId());
        return entity.getId();
    }

    // ------------------------------------------------------------ 编辑（仅 DRAFT/REJECTED 且未归集/未冲销）+ 明细整单替换

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingExpense current, MeetingExpense patch, List<MeetingExpenseLine> lines,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = expenseMapper.update(null, Wrappers.<MeetingExpense>lambdaUpdate()
                .set(MeetingExpense::getExpenseType, patch.getExpenseType())
                .set(MeetingExpense::getExpenseDate, patch.getExpenseDate())
                .set(MeetingExpense::getExpenseDescription, patch.getExpenseDescription())
                .set(MeetingExpense::getSupplierId, patch.getSupplierId())
                .set(MeetingExpense::getQuantity, patch.getQuantity())
                .set(MeetingExpense::getUnitPrice, patch.getUnitPrice())
                .set(MeetingExpense::getAmount, patch.getAmount())
                .set(MeetingExpense::getTaxAmount, patch.getTaxAmount())
                .set(MeetingExpense::getCurrencyCode, patch.getCurrencyCode())
                .set(MeetingExpense::getExchangeRate, patch.getExchangeRate())
                .set(MeetingExpense::getBaseCurrencyAmount, patch.getBaseCurrencyAmount())
                .set(MeetingExpense::getCostCenterId, patch.getCostCenterId())
                .set(MeetingExpense::getExpenseCategoryId, patch.getExpenseCategoryId())
                .set(MeetingExpense::getRemark, patch.getRemark())
                .set(MeetingExpense::getUpdatedAt, now)
                .eq(MeetingExpense::getId, current.getId())
                .eq(MeetingExpense::getCompanyId, current.getCompanyId())
                .eq(MeetingExpense::getRegistrationStatus, current.getRegistrationStatus())
                .in(MeetingExpense::getGad10CollectStatus,
                        MeetingMinutesConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(rows, EXPENSE_LABEL);
        lineMapper.delete(Wrappers.<MeetingExpenseLine>lambdaQuery()
                .eq(MeetingExpenseLine::getExpenseId, current.getId()));
        insertLines(current.getId(), lines, now);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getRegistrationStatus(), current.getRegistrationStatus(),
                MeetingMinutesConstants.ACTION_UPDATE, operator,
                MeetingMinutesConstants.DEFAULT_EXPENSE_UPDATE_REASON);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 明细整单替换（仅 DRAFT/REJECTED 且未归集/未冲销）

    @Transactional(rollbackFor = Exception.class)
    public void replaceLines(MeetingExpense current, List<MeetingExpenseLine> lines,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = expenseMapper.update(null, Wrappers.<MeetingExpense>lambdaUpdate()
                .set(MeetingExpense::getUpdatedAt, now)
                .eq(MeetingExpense::getId, current.getId())
                .eq(MeetingExpense::getCompanyId, current.getCompanyId())
                .eq(MeetingExpense::getRegistrationStatus, current.getRegistrationStatus())
                .in(MeetingExpense::getGad10CollectStatus,
                        MeetingMinutesConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(rows, EXPENSE_LABEL);
        lineMapper.delete(Wrappers.<MeetingExpenseLine>lambdaQuery()
                .eq(MeetingExpenseLine::getExpenseId, current.getId()));
        insertLines(current.getId(), lines, now);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getRegistrationStatus(), current.getRegistrationStatus(),
                MeetingMinutesConstants.ACTION_LINE, operator,
                MeetingMinutesConstants.DEFAULT_EXPENSE_LINE_REASON);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 提交 DRAFT/REJECTED → SUBMITTED

    @Transactional(rollbackFor = Exception.class)
    public void submit(MeetingExpense current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = expenseMapper.update(null, Wrappers.<MeetingExpense>lambdaUpdate()
                .set(MeetingExpense::getRegistrationStatus, MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED)
                .set(MeetingExpense::getUpdatedAt, now)
                .eq(MeetingExpense::getId, current.getId())
                .eq(MeetingExpense::getCompanyId, current.getCompanyId())
                .eq(MeetingExpense::getRegistrationStatus, current.getRegistrationStatus())
                .in(MeetingExpense::getGad10CollectStatus,
                        MeetingMinutesConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(rows, EXPENSE_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getRegistrationStatus(), MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                MeetingMinutesConstants.ACTION_SUBMIT, operator,
                MeetingMinutesConstants.DEFAULT_EXPENSE_SUBMIT_REASON);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 确认 SUBMITTED → CONFIRMED

    @Transactional(rollbackFor = Exception.class)
    public void confirm(MeetingExpense current, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = expenseMapper.update(null, Wrappers.<MeetingExpense>lambdaUpdate()
                .set(MeetingExpense::getRegistrationStatus, MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED)
                .set(MeetingExpense::getConfirmedBy, operator.getOperatorId())
                .set(MeetingExpense::getConfirmedAt, now)
                .set(MeetingExpense::getUpdatedAt, now)
                .eq(MeetingExpense::getId, current.getId())
                .eq(MeetingExpense::getCompanyId, current.getCompanyId())
                .eq(MeetingExpense::getRegistrationStatus,
                        MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED)
                .in(MeetingExpense::getGad10CollectStatus,
                        MeetingMinutesConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(rows, EXPENSE_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED,
                MeetingMinutesConstants.ACTION_CONFIRM, operator,
                truncate(MinutesSupport.defaultIfBlank(reason,
                        MeetingMinutesConstants.DEFAULT_EXPENSE_CONFIRM_REASON, STATUS_REASON_MAX_LENGTH)));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 驳回 SUBMITTED → REJECTED（原因仅入状态日志）

    @Transactional(rollbackFor = Exception.class)
    public void reject(MeetingExpense current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = expenseMapper.update(null, Wrappers.<MeetingExpense>lambdaUpdate()
                .set(MeetingExpense::getRegistrationStatus, MeetingMinutesConstants.EXPENSE_STATUS_REJECTED)
                .set(MeetingExpense::getUpdatedAt, now)
                .eq(MeetingExpense::getId, current.getId())
                .eq(MeetingExpense::getCompanyId, current.getCompanyId())
                .eq(MeetingExpense::getRegistrationStatus,
                        MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED)
                .in(MeetingExpense::getGad10CollectStatus,
                        MeetingMinutesConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(rows, EXPENSE_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                MeetingMinutesConstants.EXPENSE_STATUS_REJECTED,
                MeetingMinutesConstants.ACTION_REJECT, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 取消 DRAFT/SUBMITTED/REJECTED → CANCELLED

    @Transactional(rollbackFor = Exception.class)
    public void cancel(MeetingExpense current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = expenseMapper.update(null, Wrappers.<MeetingExpense>lambdaUpdate()
                .set(MeetingExpense::getRegistrationStatus, MeetingMinutesConstants.EXPENSE_STATUS_CANCELLED)
                .set(MeetingExpense::getUpdatedAt, now)
                .eq(MeetingExpense::getId, current.getId())
                .eq(MeetingExpense::getCompanyId, current.getCompanyId())
                .eq(MeetingExpense::getRegistrationStatus, current.getRegistrationStatus())
                .in(MeetingExpense::getGad10CollectStatus,
                        MeetingMinutesConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(rows, EXPENSE_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getRegistrationStatus(), MeetingMinutesConstants.EXPENSE_STATUS_CANCELLED,
                MeetingMinutesConstants.ACTION_CANCEL, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 内部

    private void insertLines(Long expenseId, List<MeetingExpenseLine> lines, LocalDateTime now) {
        if (lines == null) {
            return;
        }
        List<MeetingExpenseLine> snapshot = new ArrayList<>(lines);
        for (MeetingExpenseLine line : snapshot) {
            line.setId(null);
            line.setExpenseId(expenseId);
            line.setCreatedAt(now);
            try {
                lineMapper.insert(line);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("会议费用明细行号重复：" + line.getLineNo());
            }
        }
    }

    private static String truncate(String value) {
        return MinutesSupport.truncate(value, STATUS_REASON_MAX_LENGTH);
    }
}
