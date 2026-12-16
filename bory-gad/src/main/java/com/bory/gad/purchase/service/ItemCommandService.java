package com.bory.gad.purchase.service;

import com.bory.gad.purchase.dto.ItemUpsertRequest;

/**
 * 物品档案写侧（GAD-02.1.1）。
 *
 * <p>每个状态动作单独成方法，不提供通用 updateStatus：状态必须由具体业务动作触发，
 * 且同事务留下流转日志与审核留痕。
 */
public interface ItemCommandService {

    /** @return 新建物品 ID（字符串，避免 JS 精度丢失） */
    String create(ItemUpsertRequest request, String idempotencyKey);

    /**
     * 采购页快速新增（02.1.1 §6，入口 B）：落 PENDING_CONFIRM 并挂到来源请购草稿。
     *
     * @return 新建或判重命中的物品 ID，前端据此回填并选中
     */
    String quickAdd(ItemUpsertRequest request, String idempotencyKey);

    void update(ItemUpsertRequest request, String idempotencyKey);

    void submit(Long companyId, Long id, Integer version, String idempotencyKey);

    /** 确认建档：确认人不得等于创建人。 */
    void confirm(Long companyId, Long id, Integer version, String remark, String idempotencyKey);

    /** 驳回：回到 DRAFT，允许修改后重新提交。 */
    void reject(Long companyId, Long id, Integer version, String remark, String idempotencyKey);

    void suspend(Long companyId, Long id, Integer version, String reason, String idempotencyKey);

    void resume(Long companyId, Long id, Integer version, String reason, String idempotencyKey);

    void close(Long companyId, Long id, Integer version, String reason, String idempotencyKey);

    void remove(Long companyId, Long id, Integer version, String idempotencyKey);
}
