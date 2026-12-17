package com.bory.gad.report.run.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.report.run.constants.ReportRunConstants;
import com.bory.gad.report.run.domain.ReportSchedule;
import com.bory.gad.report.run.mapper.ReportScheduleMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 报表定时运行计划写事务：(company_id, schedule_code) 唯一；
 * 状态机 ACTIVE↔PAUSED、ACTIVE/PAUSED→INACTIVE、INACTIVE→ACTIVE；仅 ACTIVE/PAUSED 可编辑；
 * 行锁 + CAS，不物理删除，写审计(GAD_REPORT_SCHEDULE)与幂等记录。
 */
@Service
public class ReportScheduleTxService {

    private static final String BIZ = ReportRunConstants.BIZ_SCHEDULE;

    private static final String LABEL = "报表定时运行计划";

    private final ReportScheduleMapper scheduleMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportScheduleTxService(ReportScheduleMapper scheduleMapper, AuditTrail auditTrail,
                                   IdempotencyGuard idempotencyGuard) {
        this.scheduleMapper = scheduleMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ReportSchedule schedule, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        schedule.setId(null);
        schedule.setScheduleStatus(ReportRunConstants.SCHEDULE_STATUS_ACTIVE);
        schedule.setCreatedBy(operator.getOperatorId());
        schedule.setCreatedAt(now);
        schedule.setUpdatedAt(now);
        try {
            scheduleMapper.insert(schedule);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("计划编码已存在");
        }
        auditTrail.logStatus(schedule.getCompanyId(), BIZ, schedule.getId(),
                StatusLog.DIM_BUSINESS, null, schedule.getScheduleStatus(),
                ReportRunConstants.ACTION_CREATE, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, schedule.getId(),
                schedule.getCompanyId(), operator.getOperatorId());
        return schedule.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ReportSchedule current, ReportSchedule patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        ReportSchedule locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportRunConstants.SCHEDULE_STATUS_ACTIVE.equals(locked.getScheduleStatus())
                && !ReportRunConstants.SCHEDULE_STATUS_PAUSED.equals(locked.getScheduleStatus())) {
            throw new ServiceException("已停用(INACTIVE)的计划不允许编辑，请先启用");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = scheduleMapper.update(null, Wrappers.<ReportSchedule>lambdaUpdate()
                .set(ReportSchedule::getScheduleName, patch.getScheduleName())
                .set(ReportSchedule::getReportId, patch.getReportId())
                .set(ReportSchedule::getScheduleType, patch.getScheduleType())
                .set(ReportSchedule::getScheduleExpression, patch.getScheduleExpression())
                .set(ReportSchedule::getTimezoneCode, patch.getTimezoneCode())
                .set(ReportSchedule::getParameterConfig, patch.getParameterConfig())
                .set(ReportSchedule::getExportFormat, patch.getExportFormat())
                .set(ReportSchedule::getNextRunAt, patch.getNextRunAt())
                .set(ReportSchedule::getUpdatedAt, now)
                .eq(ReportSchedule::getId, locked.getId())
                .eq(ReportSchedule::getCompanyId, locked.getCompanyId())
                .eq(ReportSchedule::getScheduleStatus, locked.getScheduleStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                locked.getScheduleStatus(), locked.getScheduleStatus(),
                ReportRunConstants.ACTION_UPDATE, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(ReportSchedule current, String targetStatus, String reason,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        ReportSchedule locked = requireLocked(current.getId(), current.getCompanyId());
        if (targetStatus.equals(locked.getScheduleStatus())) {
            throw new ServiceException("计划当前已处于 " + targetStatus + " 状态，无需重复操作");
        }
        if (!ReportRunConstants.canScheduleTransit(locked.getScheduleStatus(), targetStatus)) {
            throw new ServiceException("计划状态不允许从 " + locked.getScheduleStatus()
                    + " 变更为 " + targetStatus);
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = scheduleMapper.update(null, Wrappers.<ReportSchedule>lambdaUpdate()
                .set(ReportSchedule::getScheduleStatus, targetStatus)
                .set(ReportSchedule::getUpdatedAt, now)
                .eq(ReportSchedule::getId, locked.getId())
                .eq(ReportSchedule::getCompanyId, locked.getCompanyId())
                .eq(ReportSchedule::getScheduleStatus, locked.getScheduleStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                locked.getScheduleStatus(), targetStatus, ReportRunConstants.ACTION_STATUS,
                operator, ReportRunSupport.truncate(reason,
                        ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    private ReportSchedule requireLocked(Long id, Long companyId) {
        ReportSchedule locked = scheduleMapper.lockById(id);
        if (locked == null || companyId == null || !companyId.equals(locked.getCompanyId())) {
            throw new ServiceException("报表定时运行计划不存在或无权访问");
        }
        return locked;
    }
}
