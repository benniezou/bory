package com.bory.gad.report.run.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.report.run.constants.ReportRunConstants;
import com.bory.gad.report.run.domain.ReportRunFile;
import com.bory.gad.report.run.mapper.ReportRunFileMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 报表运行结果文件写事务：(report_run_id, file_relation_id) 唯一，
 * 首次绑定落 ACTIVE；失效仅 ACTIVE → INACTIVE 且重复失效拒绝；
 * 行锁 + CAS，不物理删除，写审计(GAD_REPORT_RUN_FILE)与幂等记录。
 */
@Service
public class ReportRunFileTxService {

    private static final String BIZ = ReportRunConstants.BIZ_RUN_FILE;

    private static final String LABEL = "报表运行结果文件";

    private final ReportRunFileMapper runFileMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportRunFileTxService(ReportRunFileMapper runFileMapper, AuditTrail auditTrail,
                                  IdempotencyGuard idempotencyGuard) {
        this.runFileMapper = runFileMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long bind(ReportRunFile file, String reason, OperatorContext operator,
                     String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        file.setId(null);
        file.setFileStatus(ReportRunConstants.FILE_STATUS_ACTIVE);
        file.setCreatedAt(now);
        try {
            runFileMapper.insert(file);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("报表运行结果文件关联已存在，请勿重复绑定");
        }
        auditTrail.logStatus(file.getCompanyId(), BIZ, file.getId(), StatusLog.DIM_BUSINESS,
                null, ReportRunConstants.FILE_STATUS_ACTIVE,
                ReportRunConstants.ACTION_CREATE, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, file.getId(),
                file.getCompanyId(), operator.getOperatorId());
        return file.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void invalidate(ReportRunFile current, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        ReportRunFile locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportRunConstants.FILE_STATUS_ACTIVE.equals(locked.getFileStatus())) {
            throw new ServiceException("报表运行结果文件已失效，不能重复停用");
        }
        int rows = runFileMapper.update(null, Wrappers.<ReportRunFile>lambdaUpdate()
                .set(ReportRunFile::getFileStatus, ReportRunConstants.FILE_STATUS_INACTIVE)
                .eq(ReportRunFile::getId, locked.getId())
                .eq(ReportRunFile::getCompanyId, locked.getCompanyId())
                .eq(ReportRunFile::getFileStatus, ReportRunConstants.FILE_STATUS_ACTIVE));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                ReportRunConstants.FILE_STATUS_ACTIVE, ReportRunConstants.FILE_STATUS_INACTIVE,
                ReportRunConstants.ACTION_INVALIDATE, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    private ReportRunFile requireLocked(Long id, Long companyId) {
        ReportRunFile locked = runFileMapper.lockById(id);
        if (locked == null || companyId == null || !companyId.equals(locked.getCompanyId())) {
            throw new ServiceException("报表运行结果文件不存在或无权访问");
        }
        return locked;
    }
}
