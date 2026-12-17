package com.bory.gad.meeting.minutes.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingMinutes;
import com.bory.gad.meeting.minutes.domain.MeetingMinutesVersion;
import com.bory.gad.meeting.minutes.mapper.MeetingMinutesMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingMinutesVersionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 会议纪要写事务（gad_meeting_minutes / gad_meeting_minutes_version）：
 * 主档 CAS 流转 + 版本历史只追加（05.7 #6：发布后仍保留历史版本，编辑生成新版本不覆盖旧版本内容）+ 状态审计 + 幂等键同事务。
 *
 * <p>表无 data_version 列：主档编辑/流转以 {@code id + company_id + version_no + status = 当前值} 作为 CAS 条件，
 * 影响 0 行由 {@link OptimisticLockUtils#checkUpdated} 翻译为 409 CONFLICT。
 * 修订（含 CONFIRMED/PUBLISHED 修订）回到 DRAFT 并清空 confirmed_by/confirmed_at/published_at 以重新确认发布，
 * 原版本行保持只读（版本表只 insert 不 update/delete）。
 */
@Service
public class MeetingMinutesTxService {

    static final String BIZ = MeetingMinutesConstants.BIZ_MINUTES;

    private static final String MINUTES_LABEL = "GAD会议纪要";

    private static final int STATUS_REASON_MAX_LENGTH =
            MeetingMinutesConstants.STATUS_LOG_REASON_MAX_LEN;

    private final MeetingMinutesMapper minutesMapper;

    private final MeetingMinutesVersionMapper versionMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingMinutesTxService(MeetingMinutesMapper minutesMapper,
                                   MeetingMinutesVersionMapper versionMapper,
                                   AuditTrail auditTrail,
                                   IdempotencyGuard idempotencyGuard) {
        this.minutesMapper = minutesMapper;
        this.versionMapper = versionMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 新建（写 v1 全量快照）

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingMinutes entity, String changeReason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        entity.setStatus(MeetingMinutesConstants.MINUTES_STATUS_DRAFT);
        entity.setVersionNo(1);
        if (entity.getRecordedAt() == null) {
            entity.setRecordedAt(now);
        }
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        try {
            minutesMapper.insert(entity);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("纪要编号已存在");
        }
        String versionReason = MinutesSupport.defaultIfBlank(changeReason,
                MeetingMinutesConstants.DEFAULT_MINUTES_CREATE_REASON,
                MeetingMinutesConstants.CHANGE_REASON_MAX_LEN);
        insertVersion(entity.getId(), entity.getMinutesNo(), entity.getMeetingId(), entity.getMinutesTitle(),
                entity.getMinutesContent(), entity.getRecorderId(), entity.getRecordedAt(),
                1, versionReason, operator, now);
        auditTrail.logStatus(entity.getCompanyId(), BIZ, entity.getId(), StatusLog.DIM_BUSINESS,
                null, MeetingMinutesConstants.MINUTES_STATUS_DRAFT,
                MeetingMinutesConstants.ACTION_CREATE, operator, truncate(versionReason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, entity.getId(),
                entity.getCompanyId(), operator.getOperatorId());
        return entity.getId();
    }

    // ------------------------------------------------------------ 修订（版本号 +1，追加新版本行，回到 DRAFT）

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingMinutes current, MeetingMinutes patch, String changeReason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int currentVersion = versionNoOf(current);
        int newVersionNo = ValueFormats.nextVersion(current.getVersionNo());
        int rows = minutesMapper.update(null, Wrappers.<MeetingMinutes>lambdaUpdate()
                .set(MeetingMinutes::getMinutesTitle, patch.getMinutesTitle())
                .set(MeetingMinutes::getMinutesContent, patch.getMinutesContent())
                .set(MeetingMinutes::getRecorderId, patch.getRecorderId())
                .set(MeetingMinutes::getRecordedAt, patch.getRecordedAt())
                .set(MeetingMinutes::getVersionNo, newVersionNo)
                .set(MeetingMinutes::getStatus, MeetingMinutesConstants.MINUTES_STATUS_DRAFT)
                .set(MeetingMinutes::getConfirmedBy, null)
                .set(MeetingMinutes::getConfirmedAt, null)
                .set(MeetingMinutes::getPublishedAt, null)
                .set(MeetingMinutes::getUpdatedAt, now)
                .eq(MeetingMinutes::getId, current.getId())
                .eq(MeetingMinutes::getCompanyId, current.getCompanyId())
                .eq(MeetingMinutes::getVersionNo, currentVersion)
                .eq(MeetingMinutes::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, MINUTES_LABEL);
        String versionReason = MinutesSupport.defaultIfBlank(changeReason,
                MeetingMinutesConstants.DEFAULT_MINUTES_UPDATE_REASON + "（版本 v" + newVersionNo + "）",
                MeetingMinutesConstants.CHANGE_REASON_MAX_LEN);
        insertVersion(current.getId(), current.getMinutesNo(), current.getMeetingId(),
                patch.getMinutesTitle(), patch.getMinutesContent(), patch.getRecorderId(),
                patch.getRecordedAt(), newVersionNo, versionReason, operator, now);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingMinutesConstants.MINUTES_STATUS_DRAFT,
                MeetingMinutesConstants.ACTION_UPDATE, operator, truncate(versionReason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 确认 DRAFT → CONFIRMED

    @Transactional(rollbackFor = Exception.class)
    public void confirm(MeetingMinutes current, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = minutesMapper.update(null, Wrappers.<MeetingMinutes>lambdaUpdate()
                .set(MeetingMinutes::getStatus, MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED)
                .set(MeetingMinutes::getConfirmedBy, operator.getOperatorId())
                .set(MeetingMinutes::getConfirmedAt, now)
                .set(MeetingMinutes::getUpdatedAt, now)
                .eq(MeetingMinutes::getId, current.getId())
                .eq(MeetingMinutes::getCompanyId, current.getCompanyId())
                .eq(MeetingMinutes::getVersionNo, versionNoOf(current))
                .eq(MeetingMinutes::getStatus, MeetingMinutesConstants.MINUTES_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, MINUTES_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.MINUTES_STATUS_DRAFT,
                MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED,
                MeetingMinutesConstants.ACTION_CONFIRM, operator,
                truncate(MinutesSupport.defaultIfBlank(reason,
                        MeetingMinutesConstants.DEFAULT_MINUTES_CONFIRM_REASON, STATUS_REASON_MAX_LENGTH)));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 发布 CONFIRMED → PUBLISHED

    @Transactional(rollbackFor = Exception.class)
    public void publish(MeetingMinutes current, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = minutesMapper.update(null, Wrappers.<MeetingMinutes>lambdaUpdate()
                .set(MeetingMinutes::getStatus, MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED)
                .set(MeetingMinutes::getPublishedAt, now)
                .set(MeetingMinutes::getUpdatedAt, now)
                .eq(MeetingMinutes::getId, current.getId())
                .eq(MeetingMinutes::getCompanyId, current.getCompanyId())
                .eq(MeetingMinutes::getVersionNo, versionNoOf(current))
                .eq(MeetingMinutes::getStatus, MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED));
        OptimisticLockUtils.checkUpdated(rows, MINUTES_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED,
                MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED,
                MeetingMinutesConstants.ACTION_PUBLISH, operator,
                truncate(MinutesSupport.defaultIfBlank(reason,
                        MeetingMinutesConstants.DEFAULT_MINUTES_PUBLISH_REASON, STATUS_REASON_MAX_LENGTH)));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 归档 PUBLISHED → ARCHIVED

    @Transactional(rollbackFor = Exception.class)
    public void archive(MeetingMinutes current, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = minutesMapper.update(null, Wrappers.<MeetingMinutes>lambdaUpdate()
                .set(MeetingMinutes::getStatus, MeetingMinutesConstants.MINUTES_STATUS_ARCHIVED)
                .set(MeetingMinutes::getUpdatedAt, now)
                .eq(MeetingMinutes::getId, current.getId())
                .eq(MeetingMinutes::getCompanyId, current.getCompanyId())
                .eq(MeetingMinutes::getVersionNo, versionNoOf(current))
                .eq(MeetingMinutes::getStatus, MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED));
        OptimisticLockUtils.checkUpdated(rows, MINUTES_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED,
                MeetingMinutesConstants.MINUTES_STATUS_ARCHIVED,
                MeetingMinutesConstants.ACTION_ARCHIVE, operator,
                truncate(MinutesSupport.defaultIfBlank(reason,
                        MeetingMinutesConstants.DEFAULT_MINUTES_ARCHIVE_REASON, STATUS_REASON_MAX_LENGTH)));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 内部：版本追加

    private void insertVersion(Long minutesId, String minutesNo, Long meetingId, String minutesTitle,
                               String minutesContent, Long recorderId, LocalDateTime recordedAt,
                               int versionNo, String changeReason, OperatorContext operator,
                               LocalDateTime now) {
        MeetingMinutes snapshot = new MeetingMinutes();
        snapshot.setId(minutesId);
        snapshot.setMinutesNo(minutesNo);
        snapshot.setMeetingId(meetingId);
        snapshot.setMinutesTitle(minutesTitle);
        snapshot.setMinutesContent(minutesContent);
        snapshot.setRecorderId(recorderId);
        snapshot.setRecordedAt(recordedAt);
        MeetingMinutesVersion version = new MeetingMinutesVersion();
        version.setMinutesId(minutesId);
        version.setVersionNo(versionNo);
        version.setContentSnapshot(MinutesSupport.minutesSnapshot(snapshot, versionNo, changeReason));
        version.setChangeReason(changeReason);
        version.setOperatorId(operator.getOperatorId());
        version.setOperatedAt(now);
        version.setCreatedAt(now);
        try {
            versionMapper.insert(version);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("会议纪要版本号重复：" + versionNo);
        }
    }

    private static int versionNoOf(MeetingMinutes current) {
        return current.getVersionNo() == null ? 1 : current.getVersionNo();
    }

    private static String truncate(String value) {
        return MinutesSupport.truncate(value, STATUS_REASON_MAX_LENGTH);
    }
}
