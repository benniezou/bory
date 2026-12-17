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
import com.bory.gad.meeting.room.domain.MeetingRoomResource;
import com.bory.gad.meeting.room.mapper.MeetingRoomResourceMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 会议室办公资源配置写事务：配置主档、状态审计与幂等键同事务。 */
@Service
public class MeetingRoomResourceTxService {

    static final String BIZ = MeetingRoomConstants.BIZ_RESOURCE;

    private static final String RESOURCE_LABEL = "会议室办公资源配置";

    private final MeetingRoomResourceMapper resourceMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingRoomResourceTxService(MeetingRoomResourceMapper resourceMapper,
                                        AuditTrail auditTrail,
                                        IdempotencyGuard idempotencyGuard) {
        this.resourceMapper = resourceMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingRoomResource resource, MeetingRoom room, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        resource.setCreatedAt(now);
        try {
            resourceMapper.insert(resource);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("会议室办公资源关联已存在");
        }
        auditTrail.logStatus(resource.getCompanyId(), BIZ, resource.getId(), StatusLog.DIM_BUSINESS,
                null, resource.getStatus(), MeetingRoomConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, resource.getId(),
                resource.getCompanyId(), operator.getOperatorId());
        return resource.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingRoomResource current, MeetingRoomResource patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = resourceMapper.update(null, Wrappers.<MeetingRoomResource>lambdaUpdate()
                .set(MeetingRoomResource::getResourceRole, patch.getResourceRole())
                .set(MeetingRoomResource::getQuantity, patch.getQuantity())
                .set(MeetingRoomResource::getIsRequired, patch.getIsRequired())
                .set(MeetingRoomResource::getIsPermanent, patch.getIsPermanent())
                .set(MeetingRoomResource::getValidFrom, patch.getValidFrom())
                .set(MeetingRoomResource::getValidTo, patch.getValidTo())
                .set(MeetingRoomResource::getRemark, patch.getRemark())
                .eq(MeetingRoomResource::getId, current.getId())
                .eq(MeetingRoomResource::getCompanyId, current.getCompanyId())
                .eq(MeetingRoomResource::getRoomId, current.getRoomId())
                .eq(MeetingRoomResource::getResourceId, current.getResourceId())
                .eq(MeetingRoomResource::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, RESOURCE_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), MeetingRoomConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(MeetingRoomResource current, String targetStatus, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = resourceMapper.update(null, Wrappers.<MeetingRoomResource>lambdaUpdate()
                .set(MeetingRoomResource::getStatus, targetStatus)
                .eq(MeetingRoomResource::getId, current.getId())
                .eq(MeetingRoomResource::getCompanyId, current.getCompanyId())
                .eq(MeetingRoomResource::getRoomId, current.getRoomId())
                .eq(MeetingRoomResource::getResourceId, current.getResourceId())
                .eq(MeetingRoomResource::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, RESOURCE_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, MeetingRoomConstants.ACTION_STATUS, operator,
                MeetingRoomSupport.truncate(reason, MeetingRoomConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
