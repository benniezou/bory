package com.bory.gad.expense.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.expense.base.constants.ExpenseBaseConstants;
import com.bory.gad.expense.base.domain.ExpenseCategory;
import com.bory.gad.expense.base.mapper.ExpenseCategoryMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 行政费用分类写事务：落库、CAS 条件更新、状态审计（GAD_EXPENSE_CATEGORY）与幂等记录。 */
@Service
public class ExpenseCategoryTxService {

    private static final String BIZ = ExpenseBaseConstants.BIZ_CATEGORY;

    private static final String LABEL = "行政费用分类";

    private final ExpenseCategoryMapper categoryMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ExpenseCategoryTxService(ExpenseCategoryMapper categoryMapper,
                                    AuditTrail auditTrail,
                                    IdempotencyGuard idempotencyGuard) {
        this.categoryMapper = categoryMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ExpenseCategory category, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        category.setId(null);
        category.setCreatedBy(operator.getOperatorId());
        category.setCreatedAt(now);
        category.setUpdatedAt(now);
        try {
            categoryMapper.insert(category);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用分类编码已存在");
        }
        auditTrail.logStatus(category.getCompanyId(), BIZ, category.getId(), StatusLog.DIM_BUSINESS,
                null, category.getStatus(), ExpenseBaseConstants.ACTION_CREATE, operator,
                ExpenseBaseSupport.truncate(reason, ExpenseBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, category.getId(),
                category.getCompanyId(), operator.getOperatorId());
        return category.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ExpenseCategory current, ExpenseCategory patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = categoryMapper.update(null, Wrappers.<ExpenseCategory>lambdaUpdate()
                .set(ExpenseCategory::getCategoryName, patch.getCategoryName())
                .set(ExpenseCategory::getParentId, patch.getParentId())
                .set(ExpenseCategory::getCategoryPath, patch.getCategoryPath())
                .set(ExpenseCategory::getExpenseNature, patch.getExpenseNature())
                .set(ExpenseCategory::getDefaultTaxRate, patch.getDefaultTaxRate())
                .set(ExpenseCategory::getRequiresInvoice, patch.getRequiresInvoice())
                .set(ExpenseCategory::getRequiresBudget, patch.getRequiresBudget())
                .set(ExpenseCategory::getSortOrder, patch.getSortOrder())
                .set(ExpenseCategory::getRemark, patch.getRemark())
                .set(ExpenseCategory::getUpdatedBy, operator.getOperatorId())
                .set(ExpenseCategory::getUpdatedAt, now)
                .eq(ExpenseCategory::getId, current.getId())
                .eq(ExpenseCategory::getCompanyId, current.getCompanyId())
                .eq(ExpenseCategory::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), ExpenseBaseConstants.ACTION_UPDATE, operator,
                ExpenseBaseSupport.truncate(reason, ExpenseBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(ExpenseCategory current, String targetStatus, String reason,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = categoryMapper.update(null, Wrappers.<ExpenseCategory>lambdaUpdate()
                .set(ExpenseCategory::getStatus, targetStatus)
                .set(ExpenseCategory::getUpdatedBy, operator.getOperatorId())
                .set(ExpenseCategory::getUpdatedAt, now)
                .eq(ExpenseCategory::getId, current.getId())
                .eq(ExpenseCategory::getCompanyId, current.getCompanyId())
                .eq(ExpenseCategory::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, ExpenseBaseConstants.ACTION_STATUS_CHANGE, operator,
                ExpenseBaseSupport.truncate(reason, ExpenseBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
