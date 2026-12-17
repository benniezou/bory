package com.bory.gad.expense.bill.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.expense.bill.constants.ExpenseBillConstants;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.domain.ExpenseBillLine;
import com.bory.gad.expense.bill.mapper.ExpenseBillLineMapper;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 行政费用明细写事务：明细增改删/整体替换、主单金额联动（CAS + version 乐观锁）、
 * 审计（businessType=GAD_EXPENSE_LINE）与幂等记录。
 */
@Service
public class ExpenseBillLineTxService {

    private static final String BIZ = ExpenseBillConstants.BIZ_BILL_LINE;

    private static final String LINE_LABEL = "行政费用明细";

    private static final String BILL_LABEL = "行政费用单";

    private final ExpenseBillLineMapper lineMapper;

    private final ExpenseBillMapper billMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ExpenseBillLineTxService(ExpenseBillLineMapper lineMapper,
                                    ExpenseBillMapper billMapper,
                                    AuditTrail auditTrail,
                                    IdempotencyGuard idempotencyGuard) {
        this.lineMapper = lineMapper;
        this.billMapper = billMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long add(ExpenseBill bill, ExpenseBillLine line, BigDecimal newNet, BigDecimal newTax,
                    BigDecimal newGross, String reason, OperatorContext operator,
                    String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        line.setId(null);
        line.setExpenseId(bill.getId());
        line.setCreatedAt(now);
        line.setUpdatedAt(now);
        try {
            lineMapper.insert(line);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用明细行号已存在");
        }
        syncBillTotals(bill, newNet, newTax, newGross, operator);
        auditTrail.logStatus(bill.getCompanyId(), BIZ, line.getId(), StatusLog.DIM_BUSINESS,
                bill.getExpenseStatus(), bill.getExpenseStatus(), ExpenseBillConstants.ACTION_ADD,
                operator, ExpenseBillSupport.truncate(reason,
                        ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, line.getId(),
                bill.getCompanyId(), operator.getOperatorId());
        return line.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ExpenseBill bill, ExpenseBillLine current, ExpenseBillLine patch,
                       BigDecimal newNet, BigDecimal newTax, BigDecimal newGross, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows;
        try {
            rows = lineMapper.update(null, Wrappers.<ExpenseBillLine>lambdaUpdate()
                    .set(ExpenseBillLine::getLineNo, patch.getLineNo())
                    .set(ExpenseBillLine::getSourceLineId, patch.getSourceLineId())
                    .set(ExpenseBillLine::getLineDescription, patch.getLineDescription())
                    .set(ExpenseBillLine::getExpenseCategoryId, patch.getExpenseCategoryId())
                    .set(ExpenseBillLine::getQuantity, patch.getQuantity())
                    .set(ExpenseBillLine::getUnitCode, patch.getUnitCode())
                    .set(ExpenseBillLine::getUnitPrice, patch.getUnitPrice())
                    .set(ExpenseBillLine::getNetAmount, patch.getNetAmount())
                    .set(ExpenseBillLine::getTaxRate, patch.getTaxRate())
                    .set(ExpenseBillLine::getTaxAmount, patch.getTaxAmount())
                    .set(ExpenseBillLine::getGrossAmount, patch.getGrossAmount())
                    .set(ExpenseBillLine::getDepartmentId, patch.getDepartmentId())
                    .set(ExpenseBillLine::getCostCenterCode, patch.getCostCenterCode())
                    .set(ExpenseBillLine::getProjectCode, patch.getProjectCode())
                    .set(ExpenseBillLine::getRemark, patch.getRemark())
                    .set(ExpenseBillLine::getUpdatedAt, now)
                    .eq(ExpenseBillLine::getId, current.getId())
                    .eq(ExpenseBillLine::getExpenseId, current.getExpenseId()));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用明细行号已存在");
        }
        OptimisticLockUtils.checkUpdated(rows, LINE_LABEL);
        syncBillTotals(bill, newNet, newTax, newGross, operator);
        auditTrail.logStatus(bill.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                bill.getExpenseStatus(), bill.getExpenseStatus(), ExpenseBillConstants.ACTION_UPDATE,
                operator, ExpenseBillSupport.truncate(reason,
                        ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                bill.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(ExpenseBill bill, ExpenseBillLine current, BigDecimal newNet, BigDecimal newTax,
                       BigDecimal newGross, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows;
        try {
            rows = lineMapper.delete(Wrappers.<ExpenseBillLine>lambdaQuery()
                    .eq(ExpenseBillLine::getId, current.getId())
                    .eq(ExpenseBillLine::getExpenseId, current.getExpenseId()));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用明细已存在业务引用，无法删除");
        }
        OptimisticLockUtils.checkUpdated(rows, LINE_LABEL);
        syncBillTotals(bill, newNet, newTax, newGross, operator);
        auditTrail.logStatus(bill.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                bill.getExpenseStatus(), bill.getExpenseStatus(), ExpenseBillConstants.ACTION_DELETE,
                operator, ExpenseBillSupport.truncate(reason,
                        ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                bill.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public String replace(ExpenseBill bill, List<ExpenseBillLine> lines, BigDecimal newNet,
                          BigDecimal newTax, BigDecimal newGross, String reason,
                          OperatorContext operator, String idempotencyKey, String fingerprint) {
        lineMapper.delete(Wrappers.<ExpenseBillLine>lambdaQuery()
                .eq(ExpenseBillLine::getExpenseId, bill.getId()));
        LocalDateTime now = LocalDateTime.now();
        for (ExpenseBillLine line : lines) {
            line.setId(null);
            line.setExpenseId(bill.getId());
            line.setCreatedAt(now);
            line.setUpdatedAt(now);
            try {
                lineMapper.insert(line);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("费用明细行号已存在");
            }
        }
        syncBillTotals(bill, newNet, newTax, newGross, operator);
        auditTrail.logStatus(bill.getCompanyId(), BIZ, bill.getId(), StatusLog.DIM_BUSINESS,
                bill.getExpenseStatus(), bill.getExpenseStatus(), ExpenseBillConstants.ACTION_REPLACE,
                operator, ExpenseBillSupport.truncate(reason,
                        ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, bill.getId(),
                bill.getCompanyId(), operator.getOperatorId());
        return String.valueOf(bill.getId());
    }

    /** 主单金额联动：仅 DRAFT 可写，version 乐观锁 + 状态 CAS，同时更新主单合计金额。 */
    private void syncBillTotals(ExpenseBill bill, BigDecimal net, BigDecimal tax, BigDecimal gross,
                                OperatorContext operator) {
        LocalDateTime now = LocalDateTime.now();
        int currentVersion = ExpenseBillSupport.versionOf(bill.getVersion());
        int rows = billMapper.update(null, Wrappers.<ExpenseBill>lambdaUpdate()
                .set(ExpenseBill::getNetAmount, net)
                .set(ExpenseBill::getTaxAmount, tax)
                .set(ExpenseBill::getGrossAmount, gross)
                .set(ExpenseBill::getVersion, currentVersion + 1)
                .set(ExpenseBill::getUpdatedBy, operator.getOperatorId())
                .set(ExpenseBill::getUpdatedAt, now)
                .eq(ExpenseBill::getId, bill.getId())
                .eq(ExpenseBill::getCompanyId, bill.getCompanyId())
                .eq(ExpenseBill::getExpenseStatus, ExpenseBillConstants.BILL_STATUS_DRAFT)
                .eq(ExpenseBill::getVersion, currentVersion));
        OptimisticLockUtils.checkUpdated(rows, BILL_LABEL);
    }
}
