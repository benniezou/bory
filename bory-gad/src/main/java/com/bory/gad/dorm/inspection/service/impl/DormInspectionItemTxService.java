package com.bory.gad.dorm.inspection.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.inspection.constants.DormInspectionConstants;
import com.bory.gad.dorm.inspection.domain.DormInspectionItem;
import com.bory.gad.dorm.inspection.domain.DormInspectionPlan;
import com.bory.gad.dorm.inspection.mapper.DormInspectionItemMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 宿舍检查项目写事务：检查项目表无 company_id，归属由检查计划校验；
 * 业务历史记入 BUSINESS_INSPECTION（businessId = planId），
 * 状态审计日志业务类型 GAD_DORM_INSPECTION_ITEM（businessId = planId）。
 */
@Service
public class DormInspectionItemTxService {

    private static final String ITEM_BIZ = DormInspectionConstants.BIZ_INSPECTION_ITEM;

    private static final String LABEL = "检查项目";

    private final DormInspectionItemMapper itemMapper;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public DormInspectionItemTxService(DormInspectionItemMapper itemMapper,
                                       IDormBusinessHistoryService businessHistoryService,
                                       AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard) {
        this.itemMapper = itemMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormInspectionPlan plan, DormInspectionItem item, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        item.setId(null);
        item.setPlanId(plan.getId());
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        try {
            itemMapper.insert(item);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("检查项目编码已存在");
        }
        businessHistoryService.record(plan.getCompanyId(), DormBaseConstants.BUSINESS_INSPECTION,
                plan.getId(), DormBaseConstants.BIZ_CHANGE_CREATE, null,
                DormInspectionSupport.itemSnapshot(item), reason, operator.getOperatorId());
        auditTrail.logStatus(plan.getCompanyId(), ITEM_BIZ, plan.getId(), StatusLog.DIM_BUSINESS,
                plan.getStatus(), plan.getStatus(), DormInspectionConstants.ACTION_ADD, operator,
                DormInspectionSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(ITEM_BIZ, idempotencyKey, fingerprint, item.getId(),
                plan.getCompanyId(), operator.getOperatorId());
        return item.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(DormInspectionPlan plan, DormInspectionItem current, DormInspectionItem patch,
                       String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = itemMapper.update(null, Wrappers.<DormInspectionItem>lambdaUpdate()
                .set(DormInspectionItem::getItemCode, patch.getItemCode())
                .set(DormInspectionItem::getItemName, patch.getItemName())
                .set(DormInspectionItem::getItemCategory, patch.getItemCategory())
                .set(DormInspectionItem::getCheckDescription, patch.getCheckDescription())
                .set(DormInspectionItem::getScoringEnabled, patch.getScoringEnabled())
                .set(DormInspectionItem::getMaxScore, patch.getMaxScore())
                .set(DormInspectionItem::getRequiredFlag, patch.getRequiredFlag())
                .set(DormInspectionItem::getSortOrder, patch.getSortOrder())
                .set(DormInspectionItem::getUpdatedAt, now)
                .eq(DormInspectionItem::getId, current.getId())
                .eq(DormInspectionItem::getPlanId, plan.getId()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setUpdatedAt(now);
        businessHistoryService.record(plan.getCompanyId(), DormBaseConstants.BUSINESS_INSPECTION,
                plan.getId(), DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormInspectionSupport.itemSnapshot(current),
                DormInspectionSupport.itemSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(plan.getCompanyId(), ITEM_BIZ, plan.getId(), StatusLog.DIM_BUSINESS,
                plan.getStatus(), plan.getStatus(), DormInspectionConstants.ACTION_UPDATE, operator,
                DormInspectionSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(ITEM_BIZ, idempotencyKey, fingerprint, current.getId(),
                plan.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(DormInspectionPlan plan, DormInspectionItem item, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = itemMapper.delete(Wrappers.<DormInspectionItem>lambdaQuery()
                .eq(DormInspectionItem::getId, item.getId())
                .eq(DormInspectionItem::getPlanId, plan.getId()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        String after = DormInspectionSupport.toJson(java.util.Map.of(
                "deleted", true, "id", DormInspectionSupport.str(item.getId())));
        businessHistoryService.record(plan.getCompanyId(), DormBaseConstants.BUSINESS_INSPECTION,
                plan.getId(), DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormInspectionSupport.itemSnapshot(item), after,
                reason, operator.getOperatorId());
        auditTrail.logStatus(plan.getCompanyId(), ITEM_BIZ, plan.getId(), StatusLog.DIM_BUSINESS,
                plan.getStatus(), plan.getStatus(), DormInspectionConstants.ACTION_DELETE, operator,
                DormInspectionSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(ITEM_BIZ, idempotencyKey, fingerprint, item.getId(),
                plan.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(DormInspectionPlan plan, DormInspectionItem current, DormInspectionItem patch,
                             String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = itemMapper.update(null, Wrappers.<DormInspectionItem>lambdaUpdate()
                .set(DormInspectionItem::getStatus, patch.getStatus())
                .set(DormInspectionItem::getUpdatedAt, now)
                .eq(DormInspectionItem::getId, current.getId())
                .eq(DormInspectionItem::getPlanId, plan.getId())
                .eq(DormInspectionItem::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setUpdatedAt(now);
        businessHistoryService.record(plan.getCompanyId(), DormBaseConstants.BUSINESS_INSPECTION,
                plan.getId(), DormBaseConstants.BIZ_CHANGE_STATUS,
                DormInspectionSupport.itemSnapshot(current),
                DormInspectionSupport.itemSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(plan.getCompanyId(), ITEM_BIZ, plan.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), patch.getStatus(), DormInspectionConstants.ACTION_STATUS, operator,
                DormInspectionSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(ITEM_BIZ, idempotencyKey, fingerprint, current.getId(),
                plan.getCompanyId(), operator.getOperatorId());
    }
}
