package com.bory.gad.meeting.room.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoomCategory;
import com.bory.gad.meeting.room.mapper.MeetingRoomCategoryMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 会议室分类写事务：分类主档、状态审计与幂等键同事务；company_id 为空（集团级）时跳过公司级状态审计。
 */
@Service
public class MeetingRoomCategoryTxService {

    static final String BIZ = MeetingRoomConstants.BIZ_CATEGORY;

    private static final String CATEGORY_LABEL = "会议室分类";

    private final MeetingRoomCategoryMapper categoryMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingRoomCategoryTxService(MeetingRoomCategoryMapper categoryMapper,
                                        AuditTrail auditTrail,
                                        IdempotencyGuard idempotencyGuard) {
        this.categoryMapper = categoryMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingRoomCategory category, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        category.setCreatedAt(now);
        category.setUpdatedAt(now);
        try {
            categoryMapper.insert(category);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("分类编码已存在");
        }
        if (category.getCompanyId() != null) {
            auditTrail.logStatus(category.getCompanyId(), BIZ, category.getId(), StatusLog.DIM_BUSINESS,
                    null, category.getStatus(), MeetingRoomConstants.ACTION_CREATE, operator, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, category.getId(),
                category.getCompanyId(), operator.getOperatorId());
        return category.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingRoomCategory current, MeetingRoomCategory patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = categoryMapper.update(null, Wrappers.<MeetingRoomCategory>lambdaUpdate()
                .set(MeetingRoomCategory::getParentId, patch.getParentId())
                .set(MeetingRoomCategory::getCategoryCode, patch.getCategoryCode())
                .set(MeetingRoomCategory::getCategoryName, patch.getCategoryName())
                .set(MeetingRoomCategory::getCategoryLevel, patch.getCategoryLevel())
                .set(MeetingRoomCategory::getDescription, patch.getDescription())
                .set(MeetingRoomCategory::getSortOrder, patch.getSortOrder())
                .set(MeetingRoomCategory::getUpdatedAt, now)
                .eq(MeetingRoomCategory::getId, current.getId())
                .eq(current.getCompanyId() != null, MeetingRoomCategory::getCompanyId, current.getCompanyId())
                .isNull(current.getCompanyId() == null, MeetingRoomCategory::getCompanyId)
                .eq(MeetingRoomCategory::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, CATEGORY_LABEL);
        if (current.getCompanyId() != null) {
            auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    current.getStatus(), current.getStatus(), MeetingRoomConstants.ACTION_UPDATE, operator, null);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(MeetingRoomCategory current, String targetStatus, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = categoryMapper.update(null, Wrappers.<MeetingRoomCategory>lambdaUpdate()
                .set(MeetingRoomCategory::getStatus, targetStatus)
                .set(MeetingRoomCategory::getUpdatedAt, now)
                .eq(MeetingRoomCategory::getId, current.getId())
                .eq(current.getCompanyId() != null, MeetingRoomCategory::getCompanyId, current.getCompanyId())
                .isNull(current.getCompanyId() == null, MeetingRoomCategory::getCompanyId)
                .eq(MeetingRoomCategory::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, CATEGORY_LABEL);
        if (current.getCompanyId() != null) {
            auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    current.getStatus(), targetStatus, MeetingRoomConstants.ACTION_STATUS, operator,
                    MeetingRoomSupport.truncate(reason, MeetingRoomConstants.STATUS_LOG_REASON_MAX_LEN));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
