package com.bory.gad.meeting.room.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomLayout;
import com.bory.gad.meeting.room.mapper.MeetingRoomLayoutMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 会议室座位布局写事务：布局主档、默认布局互斥、状态审计与幂等键同事务。 */
@Service
public class MeetingRoomLayoutTxService {

    static final String BIZ = MeetingRoomConstants.BIZ_LAYOUT;

    private static final String LAYOUT_LABEL = "会议室座位布局";

    private final MeetingRoomLayoutMapper layoutMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingRoomLayoutTxService(MeetingRoomLayoutMapper layoutMapper,
                                      AuditTrail auditTrail,
                                      IdempotencyGuard idempotencyGuard) {
        this.layoutMapper = layoutMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingRoomLayout layout, MeetingRoom room, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        layout.setCreatedAt(now);
        layout.setUpdatedAt(now);
        if (Integer.valueOf(1).equals(layout.getIsDefault())) {
            clearDefaults(layout.getRoomId(), null);
        }
        try {
            layoutMapper.insert(layout);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("布局编码已存在");
        }
        auditTrail.logStatus(room.getCompanyId(), BIZ, layout.getId(), StatusLog.DIM_BUSINESS,
                null, layout.getStatus(), MeetingRoomConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, layout.getId(),
                room.getCompanyId(), operator.getOperatorId());
        return layout.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingRoomLayout current, MeetingRoomLayout patch, MeetingRoom room,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        if (Integer.valueOf(1).equals(patch.getIsDefault())) {
            clearDefaults(current.getRoomId(), current.getId());
        }
        int rows = layoutMapper.update(null, Wrappers.<MeetingRoomLayout>lambdaUpdate()
                .set(MeetingRoomLayout::getLayoutCode, patch.getLayoutCode())
                .set(MeetingRoomLayout::getLayoutName, patch.getLayoutName())
                .set(MeetingRoomLayout::getLayoutType, patch.getLayoutType())
                .set(MeetingRoomLayout::getSeatCount, patch.getSeatCount())
                .set(MeetingRoomLayout::getLayoutConfig, patch.getLayoutConfig())
                .set(MeetingRoomLayout::getIsDefault, patch.getIsDefault())
                .set(MeetingRoomLayout::getUpdatedAt, now)
                .eq(MeetingRoomLayout::getId, current.getId())
                .eq(MeetingRoomLayout::getRoomId, current.getRoomId())
                .eq(current.getLayoutCode() != null, MeetingRoomLayout::getLayoutCode, current.getLayoutCode())
                .eq(MeetingRoomLayout::getStatus, current.getStatus())
                .eq(current.getUpdatedAt() != null, MeetingRoomLayout::getUpdatedAt, current.getUpdatedAt()));
        OptimisticLockUtils.checkUpdated(rows, LAYOUT_LABEL);
        auditTrail.logStatus(room.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), MeetingRoomConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                room.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(MeetingRoomLayout current, String targetStatus, String reason, MeetingRoom room,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = layoutMapper.update(null, Wrappers.<MeetingRoomLayout>lambdaUpdate()
                .set(MeetingRoomLayout::getStatus, targetStatus)
                .set(MeetingRoomLayout::getUpdatedAt, now)
                .eq(MeetingRoomLayout::getId, current.getId())
                .eq(MeetingRoomLayout::getRoomId, current.getRoomId())
                .eq(MeetingRoomLayout::getStatus, current.getStatus())
                .eq(current.getUpdatedAt() != null, MeetingRoomLayout::getUpdatedAt, current.getUpdatedAt()));
        OptimisticLockUtils.checkUpdated(rows, LAYOUT_LABEL);
        auditTrail.logStatus(room.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, MeetingRoomConstants.ACTION_STATUS, operator,
                MeetingRoomSupport.truncate(reason, MeetingRoomConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                room.getCompanyId(), operator.getOperatorId());
    }

    private void clearDefaults(Long roomId, Long excludeId) {
        layoutMapper.update(null, Wrappers.<MeetingRoomLayout>lambdaUpdate()
                .set(MeetingRoomLayout::getIsDefault, 0)
                .eq(MeetingRoomLayout::getRoomId, roomId)
                .eq(MeetingRoomLayout::getIsDefault, 1)
                .ne(excludeId != null, MeetingRoomLayout::getId, excludeId));
    }
}
