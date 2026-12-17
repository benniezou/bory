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
import com.bory.gad.dorm.daily.domain.DormVisitor;
import com.bory.gad.dorm.daily.mapper.DormVisitorMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 宿舍访客登记写事务：统一落库、CAS 条件更新、状态审计日志（业务类型 GAD_DORM_VISITOR）与幂等记录。
 *
 * <p>本表在 gad_business_history 枚举中无对应业务类型，仅写 gad_status_log 审计，不写业务历史快照。
 */
@Service
public class DormVisitorTxService {

    private static final String BIZ = DormDailyConstants.BIZ_VISITOR;

    private static final String LABEL = "宿舍访客登记";

    private final DormVisitorMapper visitorMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public DormVisitorTxService(DormVisitorMapper visitorMapper,
                                AuditTrail auditTrail,
                                IdempotencyGuard idempotencyGuard,
                                BusinessNumberGenerator numberGenerator) {
        this.visitorMapper = visitorMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 新建（→ REGISTERED）

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormVisitor visitor, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        visitor.setId(null);
        visitor.setVisitorRecordNo(numberGenerator.next(DormDailyConstants.NUMBER_VISITOR, null));
        visitor.setStatus(DormDailyConstants.VISITOR_STATUS_REGISTERED);
        visitor.setRecordedBy(operator.getOperatorId());
        visitor.setConfirmedBy(null);
        visitor.setConfirmedAt(null);
        visitor.setActualArrivalAt(null);
        visitor.setActualLeaveAt(null);
        visitor.setCreatedAt(now);
        visitor.setUpdatedAt(now);
        try {
            visitorMapper.insert(visitor);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("访客登记编号已存在");
        }
        auditTrail.logStatus(visitor.getCompanyId(), BIZ, visitor.getId(), StatusLog.DIM_BUSINESS,
                null, DormDailyConstants.VISITOR_STATUS_REGISTERED, DormDailyConstants.ACTION_CREATE,
                operator, DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, visitor.getId(),
                visitor.getCompanyId(), operator.getOperatorId());
        return visitor.getId();
    }

    // ------------------------------------------------------------ 编辑基础信息（仅 REGISTERED）

    @Transactional(rollbackFor = Exception.class)
    public void update(DormVisitor current, DormVisitor patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = visitorMapper.update(null, Wrappers.<DormVisitor>lambdaUpdate()
                .set(DormVisitor::getVisitorName, patch.getVisitorName())
                .set(DormVisitor::getVisitorMobile, patch.getVisitorMobile())
                .set(DormVisitor::getVisitorOrg, patch.getVisitorOrg())
                .set(DormVisitor::getRelationshipDesc, patch.getRelationshipDesc())
                .set(DormVisitor::getVisitReason, patch.getVisitReason())
                .set(DormVisitor::getExpectedArrivalAt, patch.getExpectedArrivalAt())
                .set(DormVisitor::getRemark, patch.getRemark())
                .set(DormVisitor::getUpdatedAt, now)
                .eq(DormVisitor::getId, current.getId())
                .eq(DormVisitor::getCompanyId, current.getCompanyId())
                .eq(DormVisitor::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), DormDailyConstants.ACTION_UPDATE, operator,
                DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 确认（REGISTERED→CONFIRMED）

    @Transactional(rollbackFor = Exception.class)
    public void confirm(DormVisitor current, DormVisitor patch, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = visitorMapper.update(null, Wrappers.<DormVisitor>lambdaUpdate()
                .set(DormVisitor::getStatus, DormDailyConstants.VISITOR_STATUS_CONFIRMED)
                .set(DormVisitor::getConfirmedBy, patch.getConfirmedBy())
                .set(DormVisitor::getConfirmedAt, patch.getConfirmedAt())
                .set(DormVisitor::getUpdatedAt, now)
                .eq(DormVisitor::getId, current.getId())
                .eq(DormVisitor::getCompanyId, current.getCompanyId())
                .eq(DormVisitor::getStatus, DormDailyConstants.VISITOR_STATUS_REGISTERED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormDailyConstants.VISITOR_STATUS_CONFIRMED,
                DormDailyConstants.ACTION_CONFIRM, operator,
                DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 拒绝（REGISTERED/CONFIRMED→REJECTED）

    @Transactional(rollbackFor = Exception.class)
    public void reject(DormVisitor current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        transit(current, DormDailyConstants.VISITOR_STATUS_REJECTED, DormDailyConstants.ACTION_REJECT,
                reason, operator, idempotencyKey, fingerprint);
    }

    // ------------------------------------------------------------ 取消（REGISTERED/CONFIRMED→CANCELLED）

    @Transactional(rollbackFor = Exception.class)
    public void cancel(DormVisitor current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        transit(current, DormDailyConstants.VISITOR_STATUS_CANCELLED, DormDailyConstants.ACTION_CANCEL,
                reason, operator, idempotencyKey, fingerprint);
    }

    // ------------------------------------------------------------ 到达（CONFIRMED→ARRIVED）

    @Transactional(rollbackFor = Exception.class)
    public void arrive(DormVisitor current, DormVisitor patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = visitorMapper.update(null, Wrappers.<DormVisitor>lambdaUpdate()
                .set(DormVisitor::getStatus, DormDailyConstants.VISITOR_STATUS_ARRIVED)
                .set(DormVisitor::getActualArrivalAt, patch.getActualArrivalAt())
                .set(DormVisitor::getUpdatedAt, now)
                .eq(DormVisitor::getId, current.getId())
                .eq(DormVisitor::getCompanyId, current.getCompanyId())
                .eq(DormVisitor::getStatus, DormDailyConstants.VISITOR_STATUS_CONFIRMED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormDailyConstants.VISITOR_STATUS_ARRIVED,
                DormDailyConstants.ACTION_ARRIVE, operator,
                DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 离开（ARRIVED→LEFT）

    @Transactional(rollbackFor = Exception.class)
    public void leave(DormVisitor current, DormVisitor patch, String reason, OperatorContext operator,
                      String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = visitorMapper.update(null, Wrappers.<DormVisitor>lambdaUpdate()
                .set(DormVisitor::getStatus, DormDailyConstants.VISITOR_STATUS_LEFT)
                .set(DormVisitor::getActualLeaveAt, patch.getActualLeaveAt())
                .set(DormVisitor::getUpdatedAt, now)
                .eq(DormVisitor::getId, current.getId())
                .eq(DormVisitor::getCompanyId, current.getCompanyId())
                .eq(DormVisitor::getStatus, DormDailyConstants.VISITOR_STATUS_ARRIVED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormDailyConstants.VISITOR_STATUS_LEFT,
                DormDailyConstants.ACTION_LEAVE, operator,
                DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 通用状态流转（REJECTED/CANCELLED）

    private void transit(DormVisitor current, String toStatus, String actionCode, String reason,
                         OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = visitorMapper.update(null, Wrappers.<DormVisitor>lambdaUpdate()
                .set(DormVisitor::getStatus, toStatus)
                .set(DormVisitor::getUpdatedAt, now)
                .eq(DormVisitor::getId, current.getId())
                .eq(DormVisitor::getCompanyId, current.getCompanyId())
                .eq(DormVisitor::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), toStatus, actionCode, operator,
                DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
