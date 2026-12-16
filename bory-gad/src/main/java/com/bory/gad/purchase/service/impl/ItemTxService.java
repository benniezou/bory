package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.purchase.constants.ItemRules;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.ItemChangeLog;
import com.bory.gad.purchase.mapper.ItemChangeLogMapper;
import com.bory.gad.purchase.mapper.ItemMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 物品档案的写事务（与编排服务分开，避免 Spring 自调用绕过事务代理）。
 *
 * <p>每个方法内部顺序固定：主表 CAS → 关键资料留痕 → 状态流转日志 → 审核留痕 → 幂等记录，
 * 同事务提交，失败一起回滚（幂等键因此可复用）。
 */
@Service
public class ItemTxService {

    static final String BIZ = ItemRules.NUMBER_BUSINESS_TYPE;

    private static final String LABEL = "行政物品档案";

    private final ItemMapper itemMapper;

    private final ItemChangeLogMapper changeLogMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ItemTxService(ItemMapper itemMapper, ItemChangeLogMapper changeLogMapper,
                         AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.itemMapper = itemMapper;
        this.changeLogMapper = changeLogMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    /** @return 新建物品主键 */
    @Transactional(rollbackFor = Exception.class)
    public Long create(Item item, OperatorContext operator, String idempotencyKey,
                       String fingerprint, String actionCode) {
        LocalDateTime now = LocalDateTime.now();
        item.setVersionNo(0);
        item.setDelFlag("0");
        item.setCreatedBy(operator.getOperatorId());
        item.setCreatedAt(now);
        item.setUpdatedBy(operator.getOperatorId());
        item.setUpdatedAt(now);
        // 判重唯一索引（uk_gad_item_duplicate）在此兜底并发：DuplicateKeyException 由编排层翻译成「已有物品」
        itemMapper.insert(item);
        auditTrail.logStatus(item.getCompanyId(), BIZ, item.getId(), StatusLog.DIM_BUSINESS,
                null, item.getStatus(), actionCode, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, item.getId(),
                item.getCompanyId(), operator.getOperatorId());
        return item.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Item patch, List<ItemChangeLog> changeLogs, OperatorContext operator,
                       String idempotencyKey, String fingerprint, String reason) {
        int rows = itemMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        for (ItemChangeLog log : changeLogs) {
            changeLogMapper.insert(log);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    /**
     * 状态流转：目标状态与随状态一并落库的字段由调用方放在 patch 里。
     *
     * @param reviewAction 非空时同时写一条审核留痕（确认/驳回类动作必须留痕）
     */
    @Transactional(rollbackFor = Exception.class)
    public void transition(Item patch, String fromStatus, String actionCode, String reviewAction,
                           String changeType, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = itemMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, patch.getStatus(), actionCode, operator, reason);
        if (reviewAction != null) {
            auditTrail.logReview(patch.getCompanyId(), BIZ, patch.getId(), patch.getItemCode(),
                    reviewAction, fromStatus, patch.getStatus(), operator, reason, changeType);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void supersede(Item current, Long winnerId, OperatorContext operator, String reason) {
        Item patch = new Item();
        patch.setId(current.getId());
        patch.setVersionNo(current.getVersionNo());
        patch.setCompanyId(current.getCompanyId());
        patch.setStatus(ItemRules.STATUS_CLOSED);
        patch.setSupersededByItemId(winnerId);
        patch.setSuspendReason(reason);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        int rows = itemMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), ItemRules.STATUS_CLOSED, "SUPERSEDE", operator, reason);
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Item current, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = itemMapper.deleteById(current.getId());
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), "DELETED", "REMOVE", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    /** 归属校验放在写事务里，防跨租户越权（company_id 谓词必须出现在同一条语句）。 */
    Item selectInCompany(Long companyId, Long id) {
        return itemMapper.selectOne(Wrappers.<Item>lambdaQuery()
                .eq(Item::getId, id)
                .eq(Item::getCompanyId, companyId)
                .last("LIMIT 1"));
    }
}
