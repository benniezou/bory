package com.bory.gad.canteen.finance.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.canteen.finance.constants.CanteenFinanceConstants;
import com.bory.gad.canteen.finance.domain.CanteenExpense;
import com.bory.gad.canteen.finance.mapper.CanteenExpenseMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 餐厅日常费用写事务（gad_canteen_expense）：统一落库、CAS 条件更新、
 * 业务历史（businessType=EXPENSE，businessId=expenseId）、状态审计（GAD_CANTEEN_EXPENSE）与幂等记录。
 *
 * <p>费用编号由 BusinessNumberGenerator 按 GAD_CANTEEN_EXPENSE 规则生成（GAD-CEX + 6 位序列），不接受手工指定；
 * 仅 DRAFT 可编辑/确认，确认后金额不可变；DRAFT/CONFIRMED 可作废（已归集 SYNCED 禁止作废，须先冲销）。
 */
@Service
public class CanteenExpenseTxService {

    private static final String BIZ = CanteenFinanceConstants.BIZ_EXPENSE;

    private static final String LABEL = "餐厅日常费用";

    private final CanteenExpenseMapper expenseMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public CanteenExpenseTxService(CanteenExpenseMapper expenseMapper,
                                   ICanteenBusinessHistoryService businessHistoryService,
                                   AuditTrail auditTrail,
                                   IdempotencyGuard idempotencyGuard,
                                   BusinessNumberGenerator numberGenerator) {
        this.expenseMapper = expenseMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 新建（初始 DRAFT，归集状态 PENDING）

    @Transactional(rollbackFor = Exception.class)
    public Long create(CanteenExpense expense, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        expense.setId(null);
        expense.setExpenseNo(numberGenerator.next(CanteenFinanceConstants.NUMBER_EXPENSE, null));
        expense.setStatus(CanteenFinanceConstants.STATUS_DRAFT);
        expense.setGad10CollectStatus(CanteenFinanceConstants.COLLECT_PENDING);
        expense.setCreatedBy(operator.getOperatorId());
        expense.setCreatedAt(now);
        expense.setUpdatedAt(now);
        try {
            expenseMapper.insert(expense);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用编号已存在，请刷新后重试");
        }
        businessHistoryService.record(expense.getCompanyId(), CanteenBaseConstants.HISTORY_EXPENSE,
                expense.getId(), CanteenBaseConstants.HISTORY_CHANGE_CREATE, null,
                CanteenFinanceSupport.expenseSnapshot(expense), reason, operator.getOperatorId());
        auditTrail.logStatus(expense.getCompanyId(), BIZ, expense.getId(), StatusLog.DIM_BUSINESS,
                null, CanteenFinanceConstants.STATUS_DRAFT, CanteenFinanceConstants.ACTION_CREATE,
                operator, CanteenFinanceSupport.truncate(reason,
                        CanteenFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, expense.getId(),
                expense.getCompanyId(), operator.getOperatorId());
        return expense.getId();
    }

    // ------------------------------------------------------------ 编辑（仅 DRAFT；expense_no 不可变）

    @Transactional(rollbackFor = Exception.class)
    public void update(CanteenExpense current, CanteenExpense patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = expenseMapper.update(null, Wrappers.<CanteenExpense>lambdaUpdate()
                .set(CanteenExpense::getCanteenId, patch.getCanteenId())
                .set(CanteenExpense::getExpenseType, patch.getExpenseType())
                .set(CanteenExpense::getExpenseDate, patch.getExpenseDate())
                .set(CanteenExpense::getExpenseDescription, patch.getExpenseDescription())
                .set(CanteenExpense::getSupplierId, patch.getSupplierId())
                .set(CanteenExpense::getQuantity, patch.getQuantity())
                .set(CanteenExpense::getUnitPrice, patch.getUnitPrice())
                .set(CanteenExpense::getExpenseAmount, patch.getExpenseAmount())
                .set(CanteenExpense::getCurrencyCode, patch.getCurrencyCode())
                .set(CanteenExpense::getRemark, patch.getRemark())
                .set(CanteenExpense::getUpdatedAt, now)
                .eq(CanteenExpense::getId, current.getId())
                .eq(CanteenExpense::getCompanyId, current.getCompanyId())
                .eq(CanteenExpense::getStatus, CanteenFinanceConstants.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), CanteenBaseConstants.HISTORY_EXPENSE,
                current.getId(), CanteenBaseConstants.HISTORY_CHANGE_UPDATE,
                CanteenFinanceSupport.expenseSnapshot(current), CanteenFinanceSupport.expenseSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), CanteenFinanceConstants.ACTION_UPDATE, operator,
                CanteenFinanceSupport.truncate(reason, CanteenFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 确认（DRAFT→CONFIRMED，确认人≠创建人）

    @Transactional(rollbackFor = Exception.class)
    public void confirm(CanteenExpense current, Long confirmerId, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = expenseMapper.update(null, Wrappers.<CanteenExpense>lambdaUpdate()
                .set(CanteenExpense::getStatus, CanteenFinanceConstants.STATUS_CONFIRMED)
                .set(CanteenExpense::getConfirmedBy, confirmerId)
                .set(CanteenExpense::getConfirmedAt, now)
                .set(CanteenExpense::getUpdatedAt, now)
                .eq(CanteenExpense::getId, current.getId())
                .eq(CanteenExpense::getCompanyId, current.getCompanyId())
                .eq(CanteenExpense::getStatus, CanteenFinanceConstants.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        CanteenExpense after = CanteenFinanceSupport.copyExpense(current);
        after.setStatus(CanteenFinanceConstants.STATUS_CONFIRMED);
        after.setConfirmedBy(confirmerId);
        after.setConfirmedAt(now);
        after.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), CanteenBaseConstants.HISTORY_EXPENSE,
                current.getId(), CanteenBaseConstants.HISTORY_CHANGE_CONFIRM,
                CanteenFinanceSupport.expenseSnapshot(current), CanteenFinanceSupport.expenseSnapshot(after),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                CanteenFinanceConstants.STATUS_DRAFT, CanteenFinanceConstants.STATUS_CONFIRMED,
                CanteenFinanceConstants.ACTION_CONFIRM, operator,
                CanteenFinanceSupport.truncate(reason, CanteenFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 作废（DRAFT/CONFIRMED→CANCELLED；已归集/已冲销不可作废）

    @Transactional(rollbackFor = Exception.class)
    public void cancel(CanteenExpense current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = expenseMapper.update(null, Wrappers.<CanteenExpense>lambdaUpdate()
                .set(CanteenExpense::getStatus, CanteenFinanceConstants.STATUS_CANCELLED)
                .set(CanteenExpense::getUpdatedAt, now)
                .eq(CanteenExpense::getId, current.getId())
                .eq(CanteenExpense::getCompanyId, current.getCompanyId())
                .eq(CanteenExpense::getStatus, current.getStatus())
                .in(CanteenExpense::getGad10CollectStatus,
                        CanteenFinanceConstants.COLLECT_CANCELLABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        CanteenExpense after = CanteenFinanceSupport.copyExpense(current);
        after.setStatus(CanteenFinanceConstants.STATUS_CANCELLED);
        after.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), CanteenBaseConstants.HISTORY_EXPENSE,
                current.getId(), CanteenBaseConstants.HISTORY_CHANGE_CANCEL,
                CanteenFinanceSupport.expenseSnapshot(current), CanteenFinanceSupport.expenseSnapshot(after),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), CanteenFinanceConstants.STATUS_CANCELLED,
                CanteenFinanceConstants.ACTION_CANCEL, operator,
                CanteenFinanceSupport.truncate(reason, CanteenFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
