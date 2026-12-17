package com.bory.gad.expense.finance.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.expense.finance.constants.ExpenseFinanceConstants;
import com.bory.gad.expense.finance.domain.ExpenseFile;
import com.bory.gad.expense.finance.mapper.ExpenseFileMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 行政费用附件关联写事务：(company_id, expense_id, file_relation_id) 唯一；
 * 首次绑定落 ACTIVE，解绑仅 ACTIVE → INACTIVE，重复解绑拒绝；已解绑记录可重新绑定回 ACTIVE。
 * 全程行锁 + CAS，不物理删除，写审计(GAD_EXPENSE_FILE)与幂等记录。
 */
@Service
public class ExpenseFileTxService {

    private static final String BIZ = ExpenseFinanceConstants.BIZ_FILE;

    private static final String LABEL = "附件关联";

    private final ExpenseFileMapper fileMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ExpenseFileTxService(ExpenseFileMapper fileMapper, AuditTrail auditTrail,
                                IdempotencyGuard idempotencyGuard) {
        this.fileMapper = fileMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    /** 首次绑定：新增 ACTIVE 关联记录。 */
    @Transactional(rollbackFor = Exception.class)
    public Long bindNew(ExpenseFile file, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        file.setId(null);
        file.setRelationStatus(ExpenseFinanceConstants.FILE_STATUS_ACTIVE);
        file.setCreatedBy(operator.getOperatorId());
        file.setCreatedAt(now);
        try {
            fileMapper.insert(file);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用附件关联已存在");
        }
        auditTrail.logStatus(file.getCompanyId(), BIZ, file.getId(), StatusLog.DIM_BUSINESS,
                null, ExpenseFinanceConstants.FILE_STATUS_ACTIVE,
                ExpenseFinanceConstants.ACTION_BIND, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, file.getId(),
                file.getCompanyId(), operator.getOperatorId());
        return file.getId();
    }

    /** 重新绑定：INACTIVE → ACTIVE，更新附件分类与关联人。 */
    @Transactional(rollbackFor = Exception.class)
    public ExpenseFile rebind(ExpenseFile current, String fileCategory, String reason,
                              OperatorContext operator, String idempotencyKey,
                              String fingerprint) {
        ExpenseFile locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ExpenseFinanceConstants.FILE_STATUS_INACTIVE.equals(locked.getRelationStatus())) {
            throw new ServiceException("附件关联已处于绑定状态，不能重复绑定");
        }
        int rows = fileMapper.update(null, Wrappers.<ExpenseFile>lambdaUpdate()
                .set(ExpenseFile::getRelationStatus, ExpenseFinanceConstants.FILE_STATUS_ACTIVE)
                .set(ExpenseFile::getFileCategory, fileCategory)
                .set(ExpenseFile::getCreatedBy, operator.getOperatorId())
                .eq(ExpenseFile::getId, locked.getId())
                .eq(ExpenseFile::getCompanyId, locked.getCompanyId())
                .eq(ExpenseFile::getRelationStatus, ExpenseFinanceConstants.FILE_STATUS_INACTIVE));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                ExpenseFinanceConstants.FILE_STATUS_INACTIVE,
                ExpenseFinanceConstants.FILE_STATUS_ACTIVE,
                ExpenseFinanceConstants.ACTION_REBIND, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        locked.setRelationStatus(ExpenseFinanceConstants.FILE_STATUS_ACTIVE);
        locked.setFileCategory(fileCategory);
        locked.setCreatedBy(operator.getOperatorId());
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
        return locked;
    }

    /** 解绑：仅 ACTIVE → INACTIVE，重复解绑拒绝。 */
    @Transactional(rollbackFor = Exception.class)
    public ExpenseFile unbind(ExpenseFile current, String reason, OperatorContext operator,
                              String idempotencyKey, String fingerprint) {
        ExpenseFile locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ExpenseFinanceConstants.FILE_STATUS_ACTIVE.equals(locked.getRelationStatus())) {
            throw new ServiceException("附件关联已解绑，不能重复解绑");
        }
        int rows = fileMapper.update(null, Wrappers.<ExpenseFile>lambdaUpdate()
                .set(ExpenseFile::getRelationStatus, ExpenseFinanceConstants.FILE_STATUS_INACTIVE)
                .eq(ExpenseFile::getId, locked.getId())
                .eq(ExpenseFile::getCompanyId, locked.getCompanyId())
                .eq(ExpenseFile::getRelationStatus, ExpenseFinanceConstants.FILE_STATUS_ACTIVE));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                ExpenseFinanceConstants.FILE_STATUS_ACTIVE,
                ExpenseFinanceConstants.FILE_STATUS_INACTIVE,
                ExpenseFinanceConstants.ACTION_UNBIND, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        locked.setRelationStatus(ExpenseFinanceConstants.FILE_STATUS_INACTIVE);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
        return locked;
    }

    private ExpenseFile requireLocked(Long id, Long companyId) {
        ExpenseFile locked = fileMapper.lockById(id);
        if (locked == null || companyId == null || !companyId.equals(locked.getCompanyId())) {
            throw new ServiceException("附件关联不存在");
        }
        return locked;
    }
}
