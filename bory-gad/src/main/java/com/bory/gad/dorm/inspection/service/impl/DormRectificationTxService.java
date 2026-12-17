package com.bory.gad.dorm.inspection.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.inspection.constants.DormInspectionConstants;
import com.bory.gad.dorm.inspection.domain.DormInspection;
import com.bory.gad.dorm.inspection.domain.DormInspectionResult;
import com.bory.gad.dorm.inspection.domain.DormRectification;
import com.bory.gad.dorm.inspection.mapper.DormRectificationMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 宿舍整改任务写事务：业务历史记入 BUSINESS_INSPECTION（businessId = rectificationId），
 * 状态审计日志业务类型 GAD_DORM_RECTIFICATION。
 *
 * <p>提供两个入口：
 * <ul>
 *   <li>{@link #createManual}：人工新建整改任务（带幂等记录）；</li>
 *   <li>{@link #createFromInspection}：检查完成时同事务自动生成整改任务（不带幂等键，
 *       由检查完成 DRAFT→COMPLETED 的 CAS 保证每张检查记录只生成一次）。</li>
 * </ul>
 */
@Service
public class DormRectificationTxService {

    private static final String BIZ = DormInspectionConstants.BIZ_RECTIFICATION;

    private static final String LABEL = "整改任务";

    private final DormRectificationMapper rectificationMapper;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public DormRectificationTxService(DormRectificationMapper rectificationMapper,
                                      IDormBusinessHistoryService businessHistoryService,
                                      AuditTrail auditTrail,
                                      IdempotencyGuard idempotencyGuard,
                                      BusinessNumberGenerator numberGenerator) {
        this.rectificationMapper = rectificationMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 人工新建

    @Transactional(rollbackFor = Exception.class)
    public Long createManual(DormRectification rectification, String reason, OperatorContext operator,
                             String idempotencyKey, String fingerprint) {
        insertWithNumberAndHistory(rectification, reason, operator);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, rectification.getId(),
                rectification.getCompanyId(), operator.getOperatorId());
        return rectification.getId();
    }

    // ------------------------------------------------------------ 检查完成自动生成（同事务）

    @Transactional(rollbackFor = Exception.class)
    public Long createFromInspection(Long companyId, DormInspection inspection, DormInspectionResult result,
                                     OperatorContext operator, String reason) {
        DormRectification rectification = new DormRectification();
        rectification.setCompanyId(companyId);
        rectification.setInspectionId(inspection.getId());
        rectification.setInspectionResultId(result.getId());
        rectification.setBuildingId(inspection.getBuildingId());
        rectification.setRoomId(inspection.getRoomId());
        rectification.setIssueDescription(result.getFindingDescription());
        rectification.setCorrectiveAction(DormInspectionConstants.AUTO_RECTIFICATION_CORRECTIVE_ACTION);
        rectification.setStatus(DormInspectionConstants.RECTIFICATION_STATUS_OPEN);
        insertWithNumberAndHistory(rectification, reason, operator);
        return rectification.getId();
    }

    // ------------------------------------------------------------ 编辑基础信息（OPEN/IN_PROGRESS/OVERDUE）

    @Transactional(rollbackFor = Exception.class)
    public void update(DormRectification current, DormRectification patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = rectificationMapper.update(null, Wrappers.<DormRectification>lambdaUpdate()
                .set(DormRectification::getIssueDescription, patch.getIssueDescription())
                .set(DormRectification::getCorrectiveAction, patch.getCorrectiveAction())
                .set(DormRectification::getResponsibleEmployeeId, patch.getResponsibleEmployeeId())
                .set(DormRectification::getDueDate, patch.getDueDate())
                .set(DormRectification::getUpdatedAt, now)
                .eq(DormRectification::getId, current.getId())
                .eq(DormRectification::getCompanyId, current.getCompanyId())
                .eq(DormRectification::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setUpdatedAt(now);
        recordHistoryAndAudit(current, patch, DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormInspectionConstants.ACTION_UPDATE, reason, operator);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 开始处理（OPEN→IN_PROGRESS）

    @Transactional(rollbackFor = Exception.class)
    public void start(DormRectification current, DormRectification patch, String reason,
                      OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = rectificationMapper.update(null, Wrappers.<DormRectification>lambdaUpdate()
                .set(DormRectification::getStatus, DormInspectionConstants.RECTIFICATION_STATUS_IN_PROGRESS)
                .set(DormRectification::getResponsibleEmployeeId, patch.getResponsibleEmployeeId())
                .set(DormRectification::getCorrectiveAction, patch.getCorrectiveAction())
                .set(DormRectification::getUpdatedAt, now)
                .eq(DormRectification::getId, current.getId())
                .eq(DormRectification::getCompanyId, current.getCompanyId())
                .eq(DormRectification::getStatus, DormInspectionConstants.RECTIFICATION_STATUS_OPEN));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setStatus(DormInspectionConstants.RECTIFICATION_STATUS_IN_PROGRESS);
        patch.setUpdatedAt(now);
        recordHistoryAndAudit(current, patch, DormBaseConstants.BIZ_CHANGE_STATUS,
                DormInspectionConstants.ACTION_START, reason, operator);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 标记逾期（OPEN/IN_PROGRESS→OVERDUE）

    @Transactional(rollbackFor = Exception.class)
    public void markOverdue(DormRectification current, String reason, OperatorContext operator,
                            String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = rectificationMapper.update(null, Wrappers.<DormRectification>lambdaUpdate()
                .set(DormRectification::getStatus, DormInspectionConstants.RECTIFICATION_STATUS_OVERDUE)
                .set(DormRectification::getUpdatedAt, now)
                .eq(DormRectification::getId, current.getId())
                .eq(DormRectification::getCompanyId, current.getCompanyId())
                .eq(DormRectification::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        DormRectification patch = DormInspectionSupport.copyRectification(current);
        patch.setStatus(DormInspectionConstants.RECTIFICATION_STATUS_OVERDUE);
        patch.setUpdatedAt(now);
        recordHistoryAndAudit(current, patch, DormBaseConstants.BIZ_CHANGE_STATUS,
                DormInspectionConstants.ACTION_MARK_OVERDUE, reason, operator);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 恢复处理（OVERDUE→IN_PROGRESS）

    @Transactional(rollbackFor = Exception.class)
    public void resume(DormRectification current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = rectificationMapper.update(null, Wrappers.<DormRectification>lambdaUpdate()
                .set(DormRectification::getStatus, DormInspectionConstants.RECTIFICATION_STATUS_IN_PROGRESS)
                .set(DormRectification::getUpdatedAt, now)
                .eq(DormRectification::getId, current.getId())
                .eq(DormRectification::getCompanyId, current.getCompanyId())
                .eq(DormRectification::getStatus, DormInspectionConstants.RECTIFICATION_STATUS_OVERDUE));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        DormRectification patch = DormInspectionSupport.copyRectification(current);
        patch.setStatus(DormInspectionConstants.RECTIFICATION_STATUS_IN_PROGRESS);
        patch.setUpdatedAt(now);
        recordHistoryAndAudit(current, patch, DormBaseConstants.BIZ_CHANGE_STATUS,
                DormInspectionConstants.ACTION_RESUME, reason, operator);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 完成（OPEN/IN_PROGRESS/OVERDUE→COMPLETED）

    @Transactional(rollbackFor = Exception.class)
    public void complete(DormRectification current, DormRectification patch, String reason,
                         OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = rectificationMapper.update(null, Wrappers.<DormRectification>lambdaUpdate()
                .set(DormRectification::getStatus, DormInspectionConstants.RECTIFICATION_STATUS_COMPLETED)
                .set(DormRectification::getCompletionNote, patch.getCompletionNote())
                .set(DormRectification::getCompletedAt, patch.getCompletedAt())
                .set(DormRectification::getUpdatedAt, now)
                .eq(DormRectification::getId, current.getId())
                .eq(DormRectification::getCompanyId, current.getCompanyId())
                .eq(DormRectification::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setStatus(DormInspectionConstants.RECTIFICATION_STATUS_COMPLETED);
        patch.setUpdatedAt(now);
        recordHistoryAndAudit(current, patch, DormBaseConstants.BIZ_CHANGE_COMPLETE,
                DormInspectionConstants.ACTION_COMPLETE, reason, operator);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 验收（COMPLETED→VERIFIED）

    @Transactional(rollbackFor = Exception.class)
    public void verify(DormRectification current, DormRectification patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = rectificationMapper.update(null, Wrappers.<DormRectification>lambdaUpdate()
                .set(DormRectification::getStatus, DormInspectionConstants.RECTIFICATION_STATUS_VERIFIED)
                .set(DormRectification::getVerifiedBy, patch.getVerifiedBy())
                .set(DormRectification::getVerifiedAt, patch.getVerifiedAt())
                .set(DormRectification::getUpdatedAt, now)
                .eq(DormRectification::getId, current.getId())
                .eq(DormRectification::getCompanyId, current.getCompanyId())
                .eq(DormRectification::getStatus, DormInspectionConstants.RECTIFICATION_STATUS_COMPLETED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setStatus(DormInspectionConstants.RECTIFICATION_STATUS_VERIFIED);
        patch.setUpdatedAt(now);
        recordHistoryAndAudit(current, patch, DormBaseConstants.BIZ_CHANGE_CONFIRM,
                DormInspectionConstants.ACTION_VERIFY, reason, operator);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 取消（OPEN/IN_PROGRESS/OVERDUE→CANCELLED）

    @Transactional(rollbackFor = Exception.class)
    public void cancel(DormRectification current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = rectificationMapper.update(null, Wrappers.<DormRectification>lambdaUpdate()
                .set(DormRectification::getStatus, DormInspectionConstants.RECTIFICATION_STATUS_CANCELLED)
                .set(DormRectification::getUpdatedAt, now)
                .eq(DormRectification::getId, current.getId())
                .eq(DormRectification::getCompanyId, current.getCompanyId())
                .eq(DormRectification::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        DormRectification patch = DormInspectionSupport.copyRectification(current);
        patch.setStatus(DormInspectionConstants.RECTIFICATION_STATUS_CANCELLED);
        patch.setUpdatedAt(now);
        recordHistoryAndAudit(current, patch, DormBaseConstants.BIZ_CHANGE_CANCEL,
                DormInspectionConstants.ACTION_CANCEL, reason, operator);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 内部

    private void insertWithNumberAndHistory(DormRectification rectification, String reason,
                                            OperatorContext operator) {
        LocalDateTime now = LocalDateTime.now();
        rectification.setId(null);
        rectification.setRectificationNo(numberGenerator.next(DormInspectionConstants.NUMBER_RECTIFICATION, null));
        if (rectification.getStatus() == null) {
            rectification.setStatus(DormInspectionConstants.RECTIFICATION_STATUS_OPEN);
        }
        rectification.setCreatedAt(now);
        rectification.setUpdatedAt(now);
        try {
            rectificationMapper.insert(rectification);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("整改任务编号已存在");
        }
        businessHistoryService.record(rectification.getCompanyId(), DormBaseConstants.BUSINESS_INSPECTION,
                rectification.getId(), DormBaseConstants.BIZ_CHANGE_CREATE, null,
                DormInspectionSupport.rectificationSnapshot(rectification), reason, operator.getOperatorId());
        auditTrail.logStatus(rectification.getCompanyId(), BIZ, rectification.getId(), StatusLog.DIM_BUSINESS,
                null, rectification.getStatus(), DormInspectionConstants.ACTION_CREATE, operator,
                DormInspectionSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
    }

    private void recordHistoryAndAudit(DormRectification current, DormRectification patch, String changeType,
                                       String action, String reason, OperatorContext operator) {
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_INSPECTION,
                current.getId(), changeType,
                DormInspectionSupport.rectificationSnapshot(current),
                DormInspectionSupport.rectificationSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), patch.getStatus(), action, operator,
                DormInspectionSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
    }
}
