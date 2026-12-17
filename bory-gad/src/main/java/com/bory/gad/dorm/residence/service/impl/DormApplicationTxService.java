package com.bory.gad.dorm.residence.service.impl;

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
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormApplication;
import com.bory.gad.dorm.residence.domain.DormApplicationReview;
import com.bory.gad.dorm.residence.mapper.DormApplicationMapper;
import com.bory.gad.dorm.residence.mapper.DormApplicationReviewMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 住宿申请写事务：主档、审核记录追加、状态审计、业务历史与幂等键同事务。
 *
 * <p>申请单号在事务内通过编号规则 GAD_DORM_APPLICATION 生成；
 * 人工确认结果与审核记录分离：主档保存 confirm_* 字段，审核记录追加到 gad_dormitory_application_review。
 */
@Service
public class DormApplicationTxService {

    private static final String BIZ = DormResidenceConstants.BIZ_APPLICATION;

    private static final String LABEL = "住宿申请";

    private final DormApplicationMapper applicationMapper;

    private final DormApplicationReviewMapper reviewMapper;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public DormApplicationTxService(DormApplicationMapper applicationMapper,
                                    DormApplicationReviewMapper reviewMapper,
                                    IDormBusinessHistoryService businessHistoryService,
                                    AuditTrail auditTrail,
                                    IdempotencyGuard idempotencyGuard,
                                    BusinessNumberGenerator numberGenerator) {
        this.applicationMapper = applicationMapper;
        this.reviewMapper = reviewMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormApplication application, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        application.setApplicationNo(numberGenerator.next(DormResidenceConstants.NUMBER_APPLICATION, null));
        application.setStatus(DormResidenceConstants.APPLICATION_STATUS_DRAFT);
        application.setCreatedBy(operator.getOperatorId());
        application.setCreatedAt(now);
        application.setUpdatedAt(now);
        try {
            applicationMapper.insert(application);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("住宿申请编号已存在");
        }
        businessHistoryService.record(application.getCompanyId(), DormBaseConstants.BUSINESS_APPLICATION,
                application.getId(), DormBaseConstants.BIZ_CHANGE_CREATE, null,
                DormResidenceSupport.applicationSnapshot(application), reason, operator.getOperatorId());
        auditTrail.logStatus(application.getCompanyId(), BIZ, application.getId(), StatusLog.DIM_BUSINESS,
                null, DormResidenceConstants.APPLICATION_STATUS_DRAFT, DormResidenceConstants.ACTION_CREATE,
                operator, DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, application.getId(),
                application.getCompanyId(), operator.getOperatorId());
        return application.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(DormApplication current, DormApplication patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<DormApplication>lambdaUpdate()
                .set(DormApplication::getEmployeeId, patch.getEmployeeId())
                .set(DormApplication::getEmployeeName, patch.getEmployeeName())
                .set(DormApplication::getDepartmentId, patch.getDepartmentId())
                .set(DormApplication::getDepartmentName, patch.getDepartmentName())
                .set(DormApplication::getEmployeeType, patch.getEmployeeType())
                .set(DormApplication::getGender, patch.getGender())
                .set(DormApplication::getApplicationType, patch.getApplicationType())
                .set(DormApplication::getRequestedBuildingId, patch.getRequestedBuildingId())
                .set(DormApplication::getRequestedRoomTypeId, patch.getRequestedRoomTypeId())
                .set(DormApplication::getRequestedCheckinDate, patch.getRequestedCheckinDate())
                .set(DormApplication::getRequestedCheckoutDate, patch.getRequestedCheckoutDate())
                .set(DormApplication::getApplicationReason, patch.getApplicationReason())
                .set(DormApplication::getEmergencyContact, patch.getEmergencyContact())
                .set(DormApplication::getEmergencyMobile, patch.getEmergencyMobile())
                .set(DormApplication::getUpdatedAt, now)
                .eq(DormApplication::getId, current.getId())
                .eq(DormApplication::getCompanyId, current.getCompanyId())
                .eq(DormApplication::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_APPLICATION,
                current.getId(), DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormResidenceSupport.applicationSnapshot(current),
                DormResidenceSupport.applicationSnapshot(patch, current.getStatus()),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), DormResidenceConstants.ACTION_UPDATE, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void submit(DormApplication current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<DormApplication>lambdaUpdate()
                .set(DormApplication::getStatus, DormResidenceConstants.APPLICATION_STATUS_SUBMITTED)
                .set(DormApplication::getSubmittedAt, now)
                .set(DormApplication::getUpdatedAt, now)
                .eq(DormApplication::getId, current.getId())
                .eq(DormApplication::getCompanyId, current.getCompanyId())
                .eq(DormApplication::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_APPLICATION,
                current.getId(), DormBaseConstants.BIZ_CHANGE_STATUS,
                DormResidenceSupport.applicationSnapshot(current),
                DormResidenceSupport.applicationSnapshot(current,
                        DormResidenceConstants.APPLICATION_STATUS_SUBMITTED),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormResidenceConstants.APPLICATION_STATUS_SUBMITTED,
                DormResidenceConstants.ACTION_SUBMIT, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirm(DormApplication current, String confirmResult, String confirmComment, String reason,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        String nextStatus = statusForConfirmResult(confirmResult);
        if (nextStatus == null) {
            throw new ServiceException("确认结果不正确：" + confirmResult);
        }
        if (!DormResidenceConstants.APPLICATION_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交(SUBMITTED)的住宿申请可确认");
        }
        int rows = applicationMapper.update(null, Wrappers.<DormApplication>lambdaUpdate()
                .set(DormApplication::getStatus, nextStatus)
                .set(DormApplication::getConfirmedBy, operator.getOperatorId())
                .set(DormApplication::getConfirmedAt, now)
                .set(DormApplication::getConfirmResult, confirmResult)
                .set(DormApplication::getConfirmComment, confirmComment)
                .set(DormApplication::getUpdatedAt, now)
                .eq(DormApplication::getId, current.getId())
                .eq(DormApplication::getCompanyId, current.getCompanyId())
                .eq(DormApplication::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        DormApplicationReview review = new DormApplicationReview();
        review.setCompanyId(current.getCompanyId());
        review.setApplicationId(current.getId());
        review.setReviewResult(confirmResult);
        review.setReviewerId(operator.getOperatorId());
        review.setReviewComment(confirmComment);
        review.setReviewedAt(now);
        review.setCreatedAt(now);
        reviewMapper.insert(review);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_APPLICATION,
                current.getId(), DormBaseConstants.BIZ_CHANGE_CONFIRM,
                DormResidenceSupport.applicationSnapshot(current),
                DormResidenceSupport.applicationSnapshot(current, nextStatus),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), nextStatus, DormResidenceConstants.ACTION_CONFIRM, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(DormApplication current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<DormApplication>lambdaUpdate()
                .set(DormApplication::getStatus, DormResidenceConstants.APPLICATION_STATUS_CANCELLED)
                .set(DormApplication::getUpdatedAt, now)
                .eq(DormApplication::getId, current.getId())
                .eq(DormApplication::getCompanyId, current.getCompanyId())
                .eq(DormApplication::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_APPLICATION,
                current.getId(), DormBaseConstants.BIZ_CHANGE_CANCEL,
                DormResidenceSupport.applicationSnapshot(current),
                DormResidenceSupport.applicationSnapshot(current,
                        DormResidenceConstants.APPLICATION_STATUS_CANCELLED),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormResidenceConstants.APPLICATION_STATUS_CANCELLED,
                DormResidenceConstants.ACTION_CANCEL, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    private static String statusForConfirmResult(String confirmResult) {
        if (DormResidenceConstants.REVIEW_RESULT_APPROVED.equals(confirmResult)) {
            return DormResidenceConstants.APPLICATION_STATUS_CONFIRMED;
        }
        if (DormResidenceConstants.REVIEW_RESULT_REJECTED.equals(confirmResult)) {
            return DormResidenceConstants.APPLICATION_STATUS_REJECTED;
        }
        if (DormResidenceConstants.REVIEW_RESULT_RETURNED.equals(confirmResult)) {
            return DormResidenceConstants.APPLICATION_STATUS_DRAFT;
        }
        return null;
    }
}
