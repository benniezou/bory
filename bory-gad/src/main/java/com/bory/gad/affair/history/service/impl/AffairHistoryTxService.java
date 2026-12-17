package com.bory.gad.affair.history.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.affair.history.constants.AffairHistoryConstants;
import com.bory.gad.affair.history.domain.AffairFile;
import com.bory.gad.affair.history.domain.AffairHistory;
import com.bory.gad.affair.history.mapper.AffairFileMapper;
import com.bory.gad.affair.history.mapper.AffairHistoryMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 行政事务历史与档案附件写事务。
 *
 * <p>业务历史只追加；附件绑定新增/复用解绑记录/解绑均带 CAS、审计与幂等键同事务落库。
 */
@Service
public class AffairHistoryTxService {

    private static final String FILE_LABEL = "GAD行政事务附件关联";

    private static final String BIZ_FILE = AffairHistoryConstants.BIZ_FILE;

    private final AffairHistoryMapper historyMapper;

    private final AffairFileMapper fileMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public AffairHistoryTxService(AffairHistoryMapper historyMapper, AffairFileMapper fileMapper,
                                  AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.historyMapper = historyMapper;
        this.fileMapper = fileMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createHistory(AffairHistory history) {
        LocalDateTime now = LocalDateTime.now();
        history.setOperatedAt(now);
        history.setCreatedAt(now);
        historyMapper.insert(history);
        return history.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createFile(AffairFile file, OperatorContext operator, String idempotencyKey, String fingerprint) {
        file.setCreatedAt(LocalDateTime.now());
        try {
            fileMapper.insert(file);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("附件已绑定，请勿重复绑定");
        }
        auditTrail.logStatus(file.getCompanyId(), BIZ_FILE, file.getId(), StatusLog.DIM_BUSINESS,
                null, AffairHistoryConstants.RELATION_ACTIVE, AffairHistoryConstants.ACTION_BIND, operator, null);
        idempotencyGuard.record(BIZ_FILE, idempotencyKey, fingerprint, file.getId(), file.getCompanyId(),
                operator.getOperatorId());
        return file.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void reactivateFile(Long companyId, Long existingId, AffairFile patch, OperatorContext operator,
                               String idempotencyKey, String fingerprint) {
        int rows = fileMapper.update(null, Wrappers.<AffairFile>lambdaUpdate()
                .set(AffairFile::getFileCategory, patch.getFileCategory())
                .set(AffairFile::getIsCover, patch.getIsCover())
                .set(AffairFile::getCreatedBy, patch.getCreatedBy())
                .set(AffairFile::getRelationStatus, AffairHistoryConstants.RELATION_ACTIVE)
                .eq(AffairFile::getId, existingId)
                .eq(AffairFile::getCompanyId, companyId)
                .eq(AffairFile::getRelationStatus, AffairHistoryConstants.RELATION_INACTIVE));
        OptimisticLockUtils.checkUpdated(rows, FILE_LABEL);
        auditTrail.logStatus(companyId, BIZ_FILE, existingId, StatusLog.DIM_BUSINESS,
                AffairHistoryConstants.RELATION_INACTIVE, AffairHistoryConstants.RELATION_ACTIVE,
                AffairHistoryConstants.ACTION_REACTIVATE, operator, null);
        idempotencyGuard.record(BIZ_FILE, idempotencyKey, fingerprint, existingId, companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void unbindFile(Long companyId, Long fileId, OperatorContext operator, String idempotencyKey,
                           String fingerprint) {
        int rows = fileMapper.update(null, Wrappers.<AffairFile>lambdaUpdate()
                .set(AffairFile::getRelationStatus, AffairHistoryConstants.RELATION_INACTIVE)
                .eq(AffairFile::getId, fileId)
                .eq(AffairFile::getCompanyId, companyId)
                .eq(AffairFile::getRelationStatus, AffairHistoryConstants.RELATION_ACTIVE));
        OptimisticLockUtils.checkUpdated(rows, FILE_LABEL);
        auditTrail.logStatus(companyId, BIZ_FILE, fileId, StatusLog.DIM_BUSINESS,
                AffairHistoryConstants.RELATION_ACTIVE, AffairHistoryConstants.RELATION_INACTIVE,
                AffairHistoryConstants.ACTION_UNBIND, operator, null);
        idempotencyGuard.record(BIZ_FILE, idempotencyKey, fingerprint, fileId, companyId,
                operator.getOperatorId());
    }
}
