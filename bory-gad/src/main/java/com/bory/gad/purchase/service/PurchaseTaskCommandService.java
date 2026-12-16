package com.bory.gad.purchase.service;

import com.bory.gad.purchase.dto.PurchaseTaskUpsertRequest;

/**
 * 采购任务写侧（GAD-02.1.4）：动作各走各的端点，无通用改状态入口。
 *
 * <p>每次状态流转同事务写 DIM_BUSINESS/DIM_REVIEW 状态日志与审核留痕；
 * 复核通过（change.review APPROVED）≠ 业务生效，生效以动作端点为准。
 */
public interface PurchaseTaskCommandService {

    /** 从已审核请购明细拆任务：落 ASSIGNED（发号 + 锚点唯一校验 + 有效分配量守卫）。 */
    String create(PurchaseTaskUpsertRequest request, String idempotencyKey);

    /** 仅 DRAFT 且无执行引用可编辑（标题/预算/日期/协作人/行整体替换）。 */
    void update(PurchaseTaskUpsertRequest request, String idempotencyKey);

    /** 删除草稿（逻辑删 + 明细/参与人清理）。 */
    void removeDraft(Long companyId, Long id, Integer version, String idempotencyKey);

    /** 分派/改派执行人（OWNER + 协作人；改派量不得低于已执行量）。 */
    void dispatch(PurchaseTaskUpsertRequest request, String idempotencyKey);

    /** 负责人接受任务（accept_status: PENDING → ACCEPTED，DIM_REVIEW 留痕）。 */
    void accept(Long companyId, Long id, Integer version, String remark, String idempotencyKey);

    /** 负责人拒绝任务（accept_status → REJECTED，任务转 CANCELLED 并回写取消量）。 */
    void decline(Long companyId, Long id, Integer version, String reason, String idempotencyKey);

    /** 任务执行中部分改派数量（不得低于已执行量；行转 CHANGED）。 */
    void reassign(PurchaseTaskUpsertRequest request, String idempotencyKey);

    /** 提交变更申请（QTY/ITEM/SUPPLIER/DATE/OTHER，进 PENDING 复核队列）。 */
    String requestChange(PurchaseTaskUpsertRequest request, String idempotencyKey);

    /** 复核变更申请：APPROVED 仅记录复核结论，业务生效仍需对应动作端点。 */
    void reviewChange(Long changeId, Long companyId, Integer taskVersion, boolean approve,
                      String opinion, String idempotencyKey);

    /** 确认采购结果（confirm_status → CONFIRMED/REJECTED，DIM_REVIEW 留痕）。 */
    void confirmResult(Long companyId, Long id, Integer version, boolean pass,
                       String remark, String idempotencyKey);

    /** 关闭任务（终态守卫：无在途执行；CLOSED 后不可重开执行）。 */
    void close(Long companyId, Long id, Integer version, String reason, String idempotencyKey);

    /** 重开已完成/已关闭任务（仅未完成执行允许）。 */
    void reopen(Long companyId, Long id, Integer version, String reason, String idempotencyKey);

    /** 取消任务（行级取消回写请购明细 cancelled_qty；已执行行不可整体取消）。 */
    void cancel(Long companyId, Long id, Integer version, String reason, String idempotencyKey);
}
