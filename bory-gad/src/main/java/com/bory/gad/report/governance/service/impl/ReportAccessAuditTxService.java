package com.bory.gad.report.governance.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.report.governance.constants.ReportGovernanceConstants;
import com.bory.gad.report.governance.domain.ReportAccessAudit;
import com.bory.gad.report.governance.mapper.ReportAccessAuditMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 报表访问审计写事务：只追加不修改/删除，accessed_at 缺省服务端当前时间，写幂等记录。
 */
@Service
public class ReportAccessAuditTxService {

    private static final String BIZ = ReportGovernanceConstants.BIZ_ACCESS_AUDIT;

    private final ReportAccessAuditMapper auditMapper;

    private final IdempotencyGuard idempotencyGuard;

    public ReportAccessAuditTxService(ReportAccessAuditMapper auditMapper,
                                      IdempotencyGuard idempotencyGuard) {
        this.auditMapper = auditMapper;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long record(ReportAccessAudit audit, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        audit.setId(null);
        if (audit.getAccessedAt() == null) {
            audit.setAccessedAt(LocalDateTime.now());
        }
        auditMapper.insert(audit);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, audit.getId(),
                audit.getCompanyId(), operator.getOperatorId());
        return audit.getId();
    }
}
