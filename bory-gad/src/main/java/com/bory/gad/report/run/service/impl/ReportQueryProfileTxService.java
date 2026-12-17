package com.bory.gad.report.run.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.report.run.constants.ReportRunConstants;
import com.bory.gad.report.run.domain.ReportQueryProfile;
import com.bory.gad.report.run.mapper.ReportQueryProfileMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 用户报表查询方案写事务：
 * (company_id, user_id, report_id, profile_code) 唯一；同公司同用户同报表仅允许一个默认方案，
 * 设置默认/把其他方案设为默认时先清除同范围其他默认标志；全程行锁 + CAS，不物理删除，
 * 写审计(GAD_REPORT_QUERY_PROFILE)与幂等记录。
 */
@Service
public class ReportQueryProfileTxService {

    private static final String BIZ = ReportRunConstants.BIZ_QUERY_PROFILE;

    private static final String LABEL = "用户报表查询方案";

    private final ReportQueryProfileMapper profileMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportQueryProfileTxService(ReportQueryProfileMapper profileMapper,
                                       AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard) {
        this.profileMapper = profileMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ReportQueryProfile profile, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        profile.setId(null);
        profile.setProfileStatus(ReportRunConstants.PROFILE_STATUS_ACTIVE);
        profile.setCreatedAt(now);
        profile.setUpdatedAt(now);
        if (isDefault(profile.getIsDefault())) {
            clearOtherDefaults(profile.getCompanyId(), profile.getUserId(), profile.getReportId(),
                    null, now);
        }
        try {
            profileMapper.insert(profile);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("查询方案编码已存在");
        }
        auditTrail.logStatus(profile.getCompanyId(), BIZ, profile.getId(), StatusLog.DIM_BUSINESS,
                null, profile.getProfileStatus(), ReportRunConstants.ACTION_CREATE, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, profile.getId(),
                profile.getCompanyId(), operator.getOperatorId());
        return profile.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ReportQueryProfile current, ReportQueryProfile patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        ReportQueryProfile locked = requireLocked(current.getId(), current.getCompanyId());
        assertOwner(locked, operator);
        LocalDateTime now = LocalDateTime.now();
        if (isDefault(patch.getIsDefault())) {
            clearOtherDefaults(locked.getCompanyId(), locked.getUserId(), patch.getReportId(),
                    locked.getId(), now);
        }
        int rows = profileMapper.update(null, Wrappers.<ReportQueryProfile>lambdaUpdate()
                .set(ReportQueryProfile::getReportId, patch.getReportId())
                .set(ReportQueryProfile::getProfileName, patch.getProfileName())
                .set(ReportQueryProfile::getIsDefault, patch.getIsDefault())
                .set(ReportQueryProfile::getFilterConfig, patch.getFilterConfig())
                .set(ReportQueryProfile::getColumnConfig, patch.getColumnConfig())
                .set(ReportQueryProfile::getSortConfig, patch.getSortConfig())
                .set(ReportQueryProfile::getGroupConfig, patch.getGroupConfig())
                .set(ReportQueryProfile::getChartConfig, patch.getChartConfig())
                .set(ReportQueryProfile::getVisibility, patch.getVisibility())
                .set(ReportQueryProfile::getUpdatedAt, now)
                .eq(ReportQueryProfile::getId, locked.getId())
                .eq(ReportQueryProfile::getCompanyId, locked.getCompanyId())
                .eq(ReportQueryProfile::getUserId, locked.getUserId())
                .eq(ReportQueryProfile::getProfileCode, locked.getProfileCode())
                .eq(ReportQueryProfile::getProfileStatus, locked.getProfileStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                locked.getProfileStatus(), locked.getProfileStatus(),
                ReportRunConstants.ACTION_UPDATE, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void setDefault(ReportQueryProfile current, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        ReportQueryProfile locked = requireLocked(current.getId(), current.getCompanyId());
        assertOwner(locked, operator);
        if (isDefault(locked.getIsDefault())) {
            throw new ServiceException("该查询方案已是默认方案，无需重复设置");
        }
        LocalDateTime now = LocalDateTime.now();
        clearOtherDefaults(locked.getCompanyId(), locked.getUserId(), locked.getReportId(),
                locked.getId(), now);
        int rows = profileMapper.update(null, Wrappers.<ReportQueryProfile>lambdaUpdate()
                .set(ReportQueryProfile::getIsDefault, 1)
                .set(ReportQueryProfile::getUpdatedAt, now)
                .eq(ReportQueryProfile::getId, locked.getId())
                .eq(ReportQueryProfile::getCompanyId, locked.getCompanyId())
                .eq(ReportQueryProfile::getUserId, locked.getUserId())
                .eq(ReportQueryProfile::getIsDefault, 0));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                locked.getProfileStatus(), locked.getProfileStatus(),
                ReportRunConstants.ACTION_SET_DEFAULT, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(ReportQueryProfile current, String targetStatus, String reason,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        ReportQueryProfile locked = requireLocked(current.getId(), current.getCompanyId());
        assertOwner(locked, operator);
        if (targetStatus.equals(locked.getProfileStatus())) {
            throw new ServiceException("查询方案当前已处于 " + targetStatus + " 状态，无需重复操作");
        }
        if (ReportRunConstants.PROFILE_STATUS_INACTIVE.equals(targetStatus)
                && isDefault(locked.getIsDefault())) {
            throw new ServiceException("默认查询方案不允许停用，请先设置其他默认方案");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = profileMapper.update(null, Wrappers.<ReportQueryProfile>lambdaUpdate()
                .set(ReportQueryProfile::getProfileStatus, targetStatus)
                .set(ReportQueryProfile::getUpdatedAt, now)
                .eq(ReportQueryProfile::getId, locked.getId())
                .eq(ReportQueryProfile::getCompanyId, locked.getCompanyId())
                .eq(ReportQueryProfile::getUserId, locked.getUserId())
                .eq(ReportQueryProfile::getProfileStatus, locked.getProfileStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                locked.getProfileStatus(), targetStatus, ReportRunConstants.ACTION_STATUS,
                operator, ReportRunSupport.truncate(reason,
                        ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    private void clearOtherDefaults(Long companyId, Long userId, Long reportId, Long exceptId,
                                    LocalDateTime now) {
        profileMapper.update(null, Wrappers.<ReportQueryProfile>lambdaUpdate()
                .set(ReportQueryProfile::getIsDefault, 0)
                .set(ReportQueryProfile::getUpdatedAt, now)
                .eq(ReportQueryProfile::getCompanyId, companyId)
                .eq(ReportQueryProfile::getUserId, userId)
                .eq(ReportQueryProfile::getReportId, reportId)
                .eq(ReportQueryProfile::getIsDefault, 1)
                .ne(exceptId != null, ReportQueryProfile::getId, exceptId));
    }

    private void assertOwner(ReportQueryProfile profile, OperatorContext operator) {
        if (profile.getUserId() == null
                || !profile.getUserId().equals(operator.getOperatorId())) {
            throw new ServiceException("仅方案所有者可操作查询方案");
        }
    }

    private ReportQueryProfile requireLocked(Long id, Long companyId) {
        ReportQueryProfile locked = profileMapper.lockById(id);
        if (locked == null || companyId == null || !companyId.equals(locked.getCompanyId())) {
            throw new ServiceException("查询方案不存在或无权访问");
        }
        return locked;
    }

    private static boolean isDefault(Integer value) {
        return value != null && value == 1;
    }
}
