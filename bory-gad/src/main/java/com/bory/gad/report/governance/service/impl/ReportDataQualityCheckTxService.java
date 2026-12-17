package com.bory.gad.report.governance.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.report.governance.constants.ReportGovernanceConstants;
import com.bory.gad.report.governance.domain.ReportDataQualityCheck;
import com.bory.gad.report.governance.mapper.ReportDataQualityCheckMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 报表数据质量检查写事务：check_no 走 GAD_REPORT_QUALITY_CHECK 发号，
 * (company_id, check_no) 唯一（含 company_id IS NULL 的集团级）；仅登记不回写源业务数据；
 * company_id 非空时写审计(GAD_REPORT_DATA_QUALITY_CHECK)与幂等记录。
 */
@Service
public class ReportDataQualityCheckTxService {

    private static final String BIZ = ReportGovernanceConstants.BIZ_DATA_QUALITY_CHECK;

    private final ReportDataQualityCheckMapper checkMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportDataQualityCheckTxService(ReportDataQualityCheckMapper checkMapper,
                                           BusinessNumberGenerator numberGenerator,
                                           AuditTrail auditTrail,
                                           IdempotencyGuard idempotencyGuard) {
        this.checkMapper = checkMapper;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long record(ReportDataQualityCheck check, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        check.setId(null);
        check.setCheckNo(numberGenerator.next(ReportGovernanceConstants.NUMBER_QUALITY_CHECK,
                null));
        check.setCreatedAt(now);
        if (check.getCheckedAt() == null) {
            check.setCheckedAt(now);
        }
        LambdaQueryWrapper<ReportDataQualityCheck> duplicateQuery = Wrappers
                .<ReportDataQualityCheck>lambdaQuery()
                .eq(ReportDataQualityCheck::getCheckNo, check.getCheckNo());
        if (check.getCompanyId() == null) {
            duplicateQuery.isNull(ReportDataQualityCheck::getCompanyId);
        } else {
            duplicateQuery.eq(ReportDataQualityCheck::getCompanyId, check.getCompanyId());
        }
        Long duplicated = checkMapper.selectCount(duplicateQuery);
        if (duplicated != null && duplicated > 0L) {
            throw new ServiceException("数据质量检查编号已存在");
        }
        try {
            checkMapper.insert(check);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("数据质量检查编号已存在");
        }
        if (check.getCompanyId() != null) {
            auditTrail.logStatus(check.getCompanyId(), BIZ, check.getId(),
                    StatusLog.DIM_BUSINESS, null, check.getCheckResult(),
                    ReportGovernanceConstants.ACTION_RECORD, operator,
                    ReportGovernanceSupport.truncate(reason,
                            ReportGovernanceConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, check.getId(),
                check.getCompanyId(), operator.getOperatorId());
        return check.getId();
    }
}
