package com.bory.gad.affair.mail.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.affair.mail.constants.MailConstants;
import com.bory.gad.affair.mail.domain.MailHandover;
import com.bory.gad.affair.mail.domain.MailRegister;
import com.bory.gad.affair.mail.mapper.MailHandoverMapper;
import com.bory.gad.affair.mail.mapper.MailRegisterMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 邮件快递收发登记写事务。
 *
 * <p>主档状态流转、交接记录落库、状态留痕与幂等键同事务；所有 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class MailTxService {

    static final String BIZ = MailConstants.BIZ_MAIL;

    private static final String MAIL_LABEL = "GAD邮件快递登记";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final MailRegisterMapper mailMapper;

    private final MailHandoverMapper handoverMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MailTxService(MailRegisterMapper mailMapper, MailHandoverMapper handoverMapper,
                         AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.mailMapper = mailMapper;
        this.handoverMapper = handoverMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(MailRegister mail, OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        mail.setCreatedAt(now);
        mail.setUpdatedAt(now);
        try {
            mailMapper.insert(mail);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("邮件快递登记编号已存在");
        }
        auditTrail.logStatus(mail.getCompanyId(), BIZ, mail.getId(), StatusLog.DIM_BUSINESS,
                null, mail.getMailStatus(), MailConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, mail.getId(), mail.getCompanyId(),
                operator.getOperatorId());
        return mail.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateRegistered(Long companyId, MailRegister current, MailRegister patch,
                                 OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = mailMapper.update(null, Wrappers.<MailRegister>lambdaUpdate()
                .set(MailRegister::getSiteId, patch.getSiteId())
                .set(MailRegister::getMailType, patch.getMailType())
                .set(MailRegister::getMailCategory, patch.getMailCategory())
                .set(MailRegister::getTrackingNo, patch.getTrackingNo())
                .set(MailRegister::getCourierCompany, patch.getCourierCompany())
                .set(MailRegister::getSenderName, patch.getSenderName())
                .set(MailRegister::getSenderCompany, patch.getSenderCompany())
                .set(MailRegister::getSenderContact, patch.getSenderContact())
                .set(MailRegister::getRecipientEmployeeId, patch.getRecipientEmployeeId())
                .set(MailRegister::getRecipientName, patch.getRecipientName())
                .set(MailRegister::getRecipientDepartmentId, patch.getRecipientDepartmentId())
                .set(MailRegister::getRecipientMobile, patch.getRecipientMobile())
                .set(MailRegister::getReceivedLocationId, patch.getReceivedLocationId())
                .set(MailRegister::getReceivedAt, patch.getReceivedAt())
                .set(MailRegister::getSentAt, patch.getSentAt())
                .set(MailRegister::getMailDescription, patch.getMailDescription())
                .set(MailRegister::getMailQuantity, patch.getMailQuantity())
                .set(MailRegister::getRemark, patch.getRemark())
                .set(MailRegister::getUpdatedAt, now)
                .eq(MailRegister::getId, current.getId())
                .eq(MailRegister::getCompanyId, companyId)
                .eq(MailRegister::getMailStatus, MailConstants.STATUS_REGISTERED));
        OptimisticLockUtils.checkUpdated(rows, MAIL_LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getMailStatus(), current.getMailStatus(), MailConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, MailRegister patch, String actionCode,
                           String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = mailMapper.update(patch, Wrappers.<MailRegister>lambdaUpdate()
                .eq(MailRegister::getId, id)
                .eq(MailRegister::getCompanyId, companyId)
                .eq(MailRegister::getMailStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, MAIL_LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                fromStatus, patch.getMailStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    /**
     * 交接登记：写入交接记录；交接类型触发主档状态变化时同事务 CAS 更新主档与留痕。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long addHandover(Long companyId, MailRegister current, MailRegister mailPatch, MailHandover handover,
                            OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        String fromStatus = current.getMailStatus();
        String toStatus = fromStatus;
        if (mailPatch != null) {
            int rows = mailMapper.update(mailPatch, Wrappers.<MailRegister>lambdaUpdate()
                    .eq(MailRegister::getId, current.getId())
                    .eq(MailRegister::getCompanyId, companyId)
                    .eq(MailRegister::getMailStatus, fromStatus));
            OptimisticLockUtils.checkUpdated(rows, MAIL_LABEL);
            toStatus = mailPatch.getMailStatus();
        }
        handover.setCompanyId(companyId);
        handover.setMailId(current.getId());
        handover.setCreatedAt(now);
        handoverMapper.insert(handover);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, toStatus, MailConstants.ACTION_HANDOVER, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, handover.getId(), companyId,
                operator.getOperatorId());
        return handover.getId();
    }

    public MailRegister selectInCompany(Long companyId, Long id) {
        return mailMapper.selectOne(Wrappers.<MailRegister>lambdaQuery()
                .eq(MailRegister::getId, id)
                .eq(MailRegister::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    public List<MailHandover> listHandovers(Long mailId) {
        return handoverMapper.selectList(Wrappers.<MailHandover>lambdaQuery()
                .eq(MailHandover::getMailId, mailId)
                .orderByAsc(MailHandover::getHandoverAt)
                .orderByAsc(MailHandover::getId));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
