package com.bory.gad.base.file.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.base.file.constants.FileConstants;
import com.bory.gad.base.file.domain.GadFileRelation;
import com.bory.gad.base.file.mapper.GadFileRelationMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * GAD 公共附件关系写事务。
 *
 * <p>绑定逐行落库并逐行写状态日志（null → ACTIVE，action BIND），幂等结果记录首个关联 ID；
 * 解绑为 CAS（id + companyId + ACTIVE）+ 状态日志（ACTIVE → INACTIVE，action UNBIND）+ 幂等，同事务提交。
 */
@Service
public class FileRelationTxService {

    static final String BIZ = FileConstants.BIZ_TYPE;

    private static final String LABEL = "附件关联记录";

    /** gad_status_log.reason 为 VARCHAR(500)，超长原因截断后再落审计，避免严格模式写失败。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final GadFileRelationMapper relationMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public FileRelationTxService(GadFileRelationMapper relationMapper, AuditTrail auditTrail,
                                 IdempotencyGuard idempotencyGuard) {
        this.relationMapper = relationMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long bind(Long companyId, List<GadFileRelation> rows, OperatorContext operator,
                     String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        Long firstId = null;
        for (GadFileRelation row : rows) {
            row.setCompanyId(companyId);
            row.setCreatedBy(operator.getOperatorId());
            row.setCreatedAt(now);
            row.setUpdatedAt(now);
            relationMapper.insert(row);
            if (firstId == null) {
                firstId = row.getId();
            }
            auditTrail.logStatus(companyId, BIZ, row.getId(), StatusLog.DIM_BUSINESS,
                    null, row.getRelationStatus(), FileConstants.ACTION_BIND, operator, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, firstId,
                companyId, operator.getOperatorId());
        return firstId;
    }

    @Transactional(rollbackFor = Exception.class)
    public void unbind(Long companyId, GadFileRelation current, GadFileRelation patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = relationMapper.update(patch, Wrappers.<GadFileRelation>lambdaUpdate()
                .eq(GadFileRelation::getId, current.getId())
                .eq(GadFileRelation::getCompanyId, companyId)
                .eq(GadFileRelation::getRelationStatus, FileConstants.STATUS_ACTIVE));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                FileConstants.STATUS_ACTIVE, FileConstants.STATUS_INACTIVE, FileConstants.ACTION_UNBIND,
                operator, truncate(reason, STATUS_REASON_MAX_LENGTH));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                companyId, operator.getOperatorId());
    }

    public GadFileRelation selectInCompany(Long companyId, Long id) {
        return relationMapper.selectOne(Wrappers.<GadFileRelation>lambdaQuery()
                .eq(GadFileRelation::getId, id)
                .eq(GadFileRelation::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
