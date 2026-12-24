package com.bory.gad.vehicle.archive.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.vehicle.archive.constants.VehicleCheckConstants;
import com.bory.gad.vehicle.archive.domain.VehicleCheckRecord;
import com.bory.gad.vehicle.archive.mapper.VehicleCheckRecordMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 车辆日常安全检查记录写事务。
 *
 * <p>检查记录落库、复核确认、审计留痕与幂等键同事务；CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class VehicleCheckTxService {

    static final String BIZ = VehicleCheckConstants.BIZ_TYPE;

    private static final String LABEL = "GAD车辆检查记录";

    private final VehicleCheckRecordMapper checkMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleCheckTxService(VehicleCheckRecordMapper checkMapper, AuditTrail auditTrail,
                                 IdempotencyGuard idempotencyGuard) {
        this.checkMapper = checkMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleCheckRecord record, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        record.setCreatedAt(LocalDateTime.now());
        try {
            checkMapper.insert(record);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("检查编号已存在");
        }
        auditTrail.logStatus( BIZ, record.getId(), StatusLog.DIM_BUSINESS,
                null, null, VehicleCheckConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, record.getId(), operator.getOperatorId());
        return record.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirm( Long id, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = checkMapper.update(null, Wrappers.<VehicleCheckRecord>lambdaUpdate()
                .set(VehicleCheckRecord::getConfirmedBy, operator.getOperatorId())
                .set(VehicleCheckRecord::getConfirmedAt, now)
                .eq(VehicleCheckRecord::getId, id)
                .isNull(VehicleCheckRecord::getConfirmedBy));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus( BIZ, id, StatusLog.DIM_BUSINESS,
                null, null, VehicleCheckConstants.ACTION_CONFIRM, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, operator.getOperatorId());
    }

    public VehicleCheckRecord selectInCompany( Long id) {
        return checkMapper.selectOne(Wrappers.<VehicleCheckRecord>lambdaQuery()
                .eq(VehicleCheckRecord::getId, id)
                .last("LIMIT 1"));
    }
}
