package com.bory.gad.vehicle.safety.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.vehicle.safety.constants.ForkliftOperationConstants;
import com.bory.gad.vehicle.safety.domain.ForkliftOperationRecord;
import com.bory.gad.vehicle.safety.mapper.ForkliftOperationRecordMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 叉车操作运行记录写事务（gad_forklift_operation_record）。
 *
 * <p>状态机：IN_PROGRESS → COMPLETED / ABNORMAL / CANCELLED（均为终态）；
 * CAS 以 operation_status 为条件，终态不可再流转。
 */
@Service
public class ForkliftOperationTxService {

    static final String BIZ = ForkliftOperationConstants.BIZ_FORKLIFT;

    private static final String LABEL = "GAD叉车运行记录";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final ForkliftOperationRecordMapper recordMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ForkliftOperationTxService(ForkliftOperationRecordMapper recordMapper, AuditTrail auditTrail,
                                      IdempotencyGuard idempotencyGuard) {
        this.recordMapper = recordMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ForkliftOperationRecord record, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        record.setCreatedAt(now);
        record.setUpdatedAt(now);
        try {
            recordMapper.insert(record);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("叉车运行记录编号已存在");
        }
        auditTrail.logStatus(record.getCompanyId(), BIZ, record.getId(), StatusLog.DIM_BUSINESS,
                null, record.getOperationStatus(), ForkliftOperationConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, record.getId(), record.getCompanyId(),
                operator.getOperatorId());
        return record.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, ForkliftOperationRecord patch,
                           String actionCode, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = recordMapper.update(null, Wrappers.<ForkliftOperationRecord>lambdaUpdate()
                .set(ForkliftOperationRecord::getOperationStatus, patch.getOperationStatus())
                .set(patch.getEndAt() != null, ForkliftOperationRecord::getEndAt, patch.getEndAt())
                .set(patch.getEndOperatingHours() != null, ForkliftOperationRecord::getEndOperatingHours,
                        patch.getEndOperatingHours())
                .set(patch.getOperatingHoursUsed() != null, ForkliftOperationRecord::getOperatingHoursUsed,
                        patch.getOperatingHoursUsed())
                .set(patch.getWorkLocationId() != null, ForkliftOperationRecord::getWorkLocationId,
                        patch.getWorkLocationId())
                .set(patch.getWorkDescription() != null, ForkliftOperationRecord::getWorkDescription,
                        patch.getWorkDescription())
                .set(patch.getAbnormalFlag() != null, ForkliftOperationRecord::getAbnormalFlag,
                        patch.getAbnormalFlag())
                .set(patch.getAbnormalDescription() != null, ForkliftOperationRecord::getAbnormalDescription,
                        patch.getAbnormalDescription())
                .set(ForkliftOperationRecord::getUpdatedAt, LocalDateTime.now())
                .eq(ForkliftOperationRecord::getId, id)
                .eq(ForkliftOperationRecord::getCompanyId, companyId)
                .eq(ForkliftOperationRecord::getOperationStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, fromStatus,
                patch.getOperationStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public IPage<ForkliftOperationRecord> selectPage(Page<ForkliftOperationRecord> page,
                                                     LambdaQueryWrapper<ForkliftOperationRecord> wrapper) {
        return recordMapper.selectPage(page, wrapper);
    }

    public ForkliftOperationRecord selectInCompany(Long companyId, Long id) {
        return recordMapper.selectOne(Wrappers.<ForkliftOperationRecord>lambdaQuery()
                .eq(ForkliftOperationRecord::getId, id)
                .eq(ForkliftOperationRecord::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
