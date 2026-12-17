package com.bory.gad.dorm.residence.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormCheckoutApplication;
import com.bory.gad.dorm.residence.domain.DormCheckoutItem;
import com.bory.gad.dorm.residence.mapper.DormCheckoutItemMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 退宿物品明细写事务：仅草稿(DRAFT)状态的退宿申请可整体替换、核对、删除明细。
 *
 * <p>退宿物品明细表无 company_id，公司归属由父退宿申请校验；业务历史统一记入
 * BUSINESS_CHECKOUT（businessId = checkoutApplicationId）；幂等记录业务类型使用
 * GAD_DORM_CHECKOUT_ITEM（未配置发号规则，仅用于幂等去重）。
 */
@Service
public class DormCheckoutItemTxService {

    private static final String ITEM_BIZ = DormResidenceConstants.BIZ_CHECKOUT_ITEM;

    private static final String LABEL = "退宿物品明细";

    private final DormCheckoutItemMapper itemMapper;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public DormCheckoutItemTxService(DormCheckoutItemMapper itemMapper,
                                     IDormBusinessHistoryService businessHistoryService,
                                     AuditTrail auditTrail,
                                     IdempotencyGuard idempotencyGuard) {
        this.itemMapper = itemMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public int replace(DormCheckoutApplication checkout, List<DormCheckoutItem> items, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        requireDraft(checkout, "维护");
        LocalDateTime now = LocalDateTime.now();
        List<DormCheckoutItem> oldItems = itemMapper.selectList(Wrappers.<DormCheckoutItem>lambdaQuery()
                .eq(DormCheckoutItem::getCheckoutApplicationId, checkout.getId())
                .orderByAsc(DormCheckoutItem::getId));
        itemMapper.delete(Wrappers.<DormCheckoutItem>lambdaQuery()
                .eq(DormCheckoutItem::getCheckoutApplicationId, checkout.getId()));
        int inserted = 0;
        if (items != null) {
            for (DormCheckoutItem item : items) {
                item.setId(null);
                item.setCheckoutApplicationId(checkout.getId());
                item.setCreatedAt(now);
                itemMapper.insert(item);
                inserted++;
            }
        }
        businessHistoryService.record(checkout.getCompanyId(), DormBaseConstants.BUSINESS_CHECKOUT,
                checkout.getId(), DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormResidenceSupport.checkoutItemsSnapshot(oldItems),
                DormResidenceSupport.checkoutItemsSnapshot(items),
                reason, operator.getOperatorId());
        auditTrail.logStatus(checkout.getCompanyId(), DormResidenceConstants.BIZ_CHECKOUT, checkout.getId(),
                StatusLog.DIM_BUSINESS, checkout.getStatus(), checkout.getStatus(),
                DormResidenceConstants.ACTION_REPLACE, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(ITEM_BIZ, idempotencyKey, fingerprint, checkout.getId(),
                checkout.getCompanyId(), operator.getOperatorId());
        return inserted;
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(DormCheckoutApplication checkout, DormCheckoutItem item, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        requireDraft(checkout, "删除");
        int rows = itemMapper.delete(Wrappers.<DormCheckoutItem>lambdaQuery()
                .eq(DormCheckoutItem::getId, item.getId())
                .eq(DormCheckoutItem::getCheckoutApplicationId, checkout.getId()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("deleted", true);
        after.put("id", DormResidenceSupport.str(item.getId()));
        after.put("checkoutApplicationId", DormResidenceSupport.str(checkout.getId()));
        businessHistoryService.record(checkout.getCompanyId(), DormBaseConstants.BUSINESS_CHECKOUT,
                checkout.getId(), DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormResidenceSupport.checkoutItemSnapshot(item),
                DormResidenceSupport.toJson(after),
                reason, operator.getOperatorId());
        auditTrail.logStatus(checkout.getCompanyId(), DormResidenceConstants.BIZ_CHECKOUT, checkout.getId(),
                StatusLog.DIM_BUSINESS, checkout.getStatus(), checkout.getStatus(),
                DormResidenceConstants.ACTION_DELETE, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(ITEM_BIZ, idempotencyKey, fingerprint, item.getId(),
                checkout.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void check(DormCheckoutApplication checkout, DormCheckoutItem item, DormCheckoutItem patch,
                      String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        requireDraft(checkout, "核对");
        LocalDateTime now = LocalDateTime.now();
        DormCheckoutItem merged = DormResidenceSupport.copyCheckoutItem(item);
        merged.setItemType(patch.getItemType());
        merged.setItemName(patch.getItemName());
        merged.setExpectedQuantity(patch.getExpectedQuantity());
        merged.setActualQuantity(patch.getActualQuantity());
        merged.setItemCondition(patch.getItemCondition());
        merged.setDeductionAmount(patch.getDeductionAmount());
        merged.setInspectionNote(patch.getInspectionNote());
        merged.setCheckedBy(operator.getOperatorId());
        merged.setCheckedAt(now);
        int rows = itemMapper.update(null, Wrappers.<DormCheckoutItem>lambdaUpdate()
                .set(DormCheckoutItem::getItemType, merged.getItemType())
                .set(DormCheckoutItem::getItemName, merged.getItemName())
                .set(DormCheckoutItem::getExpectedQuantity, merged.getExpectedQuantity())
                .set(DormCheckoutItem::getActualQuantity, merged.getActualQuantity())
                .set(DormCheckoutItem::getItemCondition, merged.getItemCondition())
                .set(DormCheckoutItem::getDeductionAmount, merged.getDeductionAmount())
                .set(DormCheckoutItem::getInspectionNote, merged.getInspectionNote())
                .set(DormCheckoutItem::getCheckedBy, merged.getCheckedBy())
                .set(DormCheckoutItem::getCheckedAt, merged.getCheckedAt())
                .eq(DormCheckoutItem::getId, item.getId())
                .eq(DormCheckoutItem::getCheckoutApplicationId, checkout.getId()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(checkout.getCompanyId(), DormBaseConstants.BUSINESS_CHECKOUT,
                checkout.getId(), DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormResidenceSupport.checkoutItemSnapshot(item),
                DormResidenceSupport.checkoutItemSnapshot(merged),
                reason, operator.getOperatorId());
        auditTrail.logStatus(checkout.getCompanyId(), DormResidenceConstants.BIZ_CHECKOUT, checkout.getId(),
                StatusLog.DIM_BUSINESS, checkout.getStatus(), checkout.getStatus(),
                DormResidenceConstants.ACTION_CHECK, operator,
                DormResidenceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(ITEM_BIZ, idempotencyKey, fingerprint, item.getId(),
                checkout.getCompanyId(), operator.getOperatorId());
    }

    private static void requireDraft(DormCheckoutApplication checkout, String action) {
        if (!DormResidenceConstants.CHECKOUT_STATUS_DRAFT.equals(checkout.getStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的退宿申请可" + action + "物品明细");
        }
    }
}
