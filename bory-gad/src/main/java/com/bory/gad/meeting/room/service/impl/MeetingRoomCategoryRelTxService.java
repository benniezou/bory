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
import com.bory.gad.meeting.room.domain.MeetingRoomCategoryRel;
import com.bory.gad.meeting.room.mapper.MeetingRoomCategoryRelMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 会议室分类关联写事务：绑定、解绑、状态审计与幂等键同事务。 */
@Service
public class MeetingRoomCategoryRelTxService {

    static final String BIZ = MeetingRoomConstants.BIZ_CATEGORY_REL;

    private static final String REL_LABEL = "会议室分类关联";

    private final MeetingRoomCategoryRelMapper relMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingRoomCategoryRelTxService(MeetingRoomCategoryRelMapper relMapper,
                                           AuditTrail auditTrail,
                                           IdempotencyGuard idempotencyGuard) {
        this.relMapper = relMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long bind(MeetingRoomCategoryRel rel, MeetingRoom room, OperatorContext operator,
                     String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        rel.setCreatedAt(now);
        try {
            relMapper.insert(rel);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("会议室分类关联已存在");
        }
        auditTrail.logStatus(room.getCompanyId(), BIZ, rel.getId(), StatusLog.DIM_BUSINESS,
                null, MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.ACTION_BIND, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, rel.getId(),
                room.getCompanyId(), operator.getOperatorId());
        return rel.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void unbind(MeetingRoomCategoryRel rel, MeetingRoom room, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = relMapper.delete(Wrappers.<MeetingRoomCategoryRel>lambdaQuery()
                .eq(MeetingRoomCategoryRel::getId, rel.getId())
                .eq(MeetingRoomCategoryRel::getRoomId, rel.getRoomId())
                .eq(MeetingRoomCategoryRel::getCategoryId, rel.getCategoryId()));
        OptimisticLockUtils.checkUpdated(rows, REL_LABEL);
        auditTrail.logStatus(room.getCompanyId(), BIZ, rel.getId(), StatusLog.DIM_BUSINESS,
                MeetingRoomConstants.STATUS_ACTIVE, "DELETED", MeetingRoomConstants.ACTION_UNBIND,
                operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, rel.getId(),
                room.getCompanyId(), operator.getOperatorId());
    }
}
