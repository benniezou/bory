package com.bory.gad.dorm.daily.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.daily.constants.DormDailyConstants;
import com.bory.gad.dorm.daily.domain.DormException;
import com.bory.gad.dorm.daily.mapper.DormExceptionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 宿舍业务异常记录写事务：统一落库、CAS 条件更新、
 * 状态审计日志（业务类型 GAD_DORM_EXCEPTION）与幂等记录。
 *
 * <p>本表在 gad_business_history 枚举中无对应业务类型，仅写 gad_status_log 审计，不写业务历史快照。
 */
@Service
public class DormExceptionTxService {

    private static final String BIZ = DormDailyConstants.BIZ_EXCEPTION;

    private static final String LABEL = "宿舍业务异常记录";

    private final DormExceptionMapper exceptionMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public DormExceptionTxService(DormExceptionMapper exceptionMapper,
                                  AuditTrail auditTrail,
                                  IdempotencyGuard idempotencyGuard,
                                  BusinessNumberGenerator numberGenerator) {
        this.exceptionMapper = exceptionMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 新建（→ OPEN）

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormException exception, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        exception.setId(null);
        exception.setExceptionNo(numberGenerator.next(DormDailyConstants.NUMBER_EXCEPTION, null));
        exception.setStatus(DormDailyConstants.EXCEPTION_STATUS_OPEN);
        exception.setResolvedBy(null);
        exception.setResolvedAt(null);
        exception.setVerifiedBy(null);
        exception.setVerifiedAt(null);
        exception.setCreatedAt(now);
        exception.setUpdatedAt(now);
        try {
            exceptionMapper.insert(exception);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("异常记录编号已存在");
        }
        auditTrail.logStatus(exception.getCompanyId(), BIZ, exception.getId(), StatusLog.DIM_BUSINESS,
                null, DormDailyConstants.EXCEPTION_STATUS_OPEN, DormDailyConstants.ACTION_CREATE,
                operator, DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, exception.getId(),
                exception.getCompanyId(), operator.getOperatorId());
        return exception.getId();
    }

    // ------------------------------------------------------------ 编辑基础信息（OPEN/PROCESSING）

    @Transactional(rollbackFor = Exception.class)
    public void update(DormException current, DormException patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = exceptionMapper.update(null, Wrappers.<DormException>lambdaUpdate()
                .set(DormException::getExceptionType, patch.getExceptionType())
                .set(DormException::getSourceType, patch.getSourceType())
                .set(DormException::getSourceId, patch.getSourceId())
                .set(DormException::getEmployeeId, patch.getEmployeeId())
                .set(DormException::getBuildingId, patch.getBuildingId())
                .set(DormException::getRoomId, patch.getRoomId())
                .set(DormException::getSeverity, patch.getSeverity())
                .set(DormException::getDescription, patch.getDescription())
                .set(DormException::getOccurredAt, patch.getOccurredAt())
                .set(DormException::getAssignedTo, patch.getAssignedTo())
                .set(DormException::getUpdatedAt, now)
                .eq(DormException::getId, current.getId())
                .eq(DormException::getCompanyId, current.getCompanyId())
                .eq(DormException::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), DormDailyConstants.ACTION_UPDATE, operator,
                DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 指派（OPEN→PROCESSING / PROCESSING 重新指派）

    @Transactional(rollbackFor = Exception.class)
    public void assign(DormException current, DormException patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = exceptionMapper.update(null, Wrappers.<DormException>lambdaUpdate()
                .set(DormException::getStatus, DormDailyConstants.EXCEPTION_STATUS_PROCESSING)
                .set(DormException::getAssignedTo, patch.getAssignedTo())
                .set(DormException::getUpdatedAt, now)
                .eq(DormException::getId, current.getId())
                .eq(DormException::getCompanyId, current.getCompanyId())
                .eq(DormException::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormDailyConstants.EXCEPTION_STATUS_PROCESSING,
                DormDailyConstants.ACTION_ASSIGN, operator,
                DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 解决（PROCESSING→RESOLVED）

    @Transactional(rollbackFor = Exception.class)
    public void resolve(DormException current, DormException patch, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = exceptionMapper.update(null, Wrappers.<DormException>lambdaUpdate()
                .set(DormException::getStatus, DormDailyConstants.EXCEPTION_STATUS_RESOLVED)
                .set(DormException::getResolution, patch.getResolution())
                .set(DormException::getResolvedBy, patch.getResolvedBy())
                .set(DormException::getResolvedAt, patch.getResolvedAt())
                .set(DormException::getUpdatedAt, now)
                .eq(DormException::getId, current.getId())
                .eq(DormException::getCompanyId, current.getCompanyId())
                .eq(DormException::getStatus, DormDailyConstants.EXCEPTION_STATUS_PROCESSING));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormDailyConstants.EXCEPTION_STATUS_RESOLVED,
                DormDailyConstants.ACTION_RESOLVE, operator,
                DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 复核关闭（RESOLVED→CLOSED）

    @Transactional(rollbackFor = Exception.class)
    public void verify(DormException current, DormException patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = exceptionMapper.update(null, Wrappers.<DormException>lambdaUpdate()
                .set(DormException::getStatus, DormDailyConstants.EXCEPTION_STATUS_CLOSED)
                .set(DormException::getVerifiedBy, patch.getVerifiedBy())
                .set(DormException::getVerifiedAt, patch.getVerifiedAt())
                .set(DormException::getUpdatedAt, now)
                .eq(DormException::getId, current.getId())
                .eq(DormException::getCompanyId, current.getCompanyId())
                .eq(DormException::getStatus, DormDailyConstants.EXCEPTION_STATUS_RESOLVED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormDailyConstants.EXCEPTION_STATUS_CLOSED,
                DormDailyConstants.ACTION_VERIFY, operator,
                DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
