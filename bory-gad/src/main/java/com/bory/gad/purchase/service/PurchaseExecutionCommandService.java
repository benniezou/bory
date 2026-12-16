package com.bory.gad.purchase.service;

import com.bory.gad.purchase.dto.PurchaseExecutionUpsertRequest;

/**
 * 采购执行写侧（GAD-02.1.5）。
 *
 * <p>确认动作同事务回写请购明细 purchased_qty 与任务完成度重算；
 * 红冲=新建负数执行单（reversal_of_id 指向原单），原单状态不覆盖。
 */
public interface PurchaseExecutionCommandService {

    /** 新建执行单（DIRECT 需过限额三重校验 + 拆单三式检测；落 DRAFT）。 */
    String create(PurchaseExecutionUpsertRequest request, String idempotencyKey);

    /** 编辑 DRAFT/SUBMITTED-RETURNED 口径下的执行单（金额链整体重算覆盖）。 */
    void update(PurchaseExecutionUpsertRequest request, String idempotencyKey);

    /** 提交确认（Σ行 ≤ 任务行分配量；DIRECT 重跑限额校验并落 split_check_note）。 */
    void submit(Long companyId, Long id, Integer version, String idempotencyKey);

    /** 确认执行：回写 purchased_qty（裸 SQL 带 company_id）+ 任务状态重算。 */
    void confirm(Long companyId, Long id, Integer version, String idempotencyKey);

    /** 退回执行单（SUBMITTED → DRAFT，reject_reason 必填）。 */
    void returnBack(Long companyId, Long id, Integer version, String reason, String idempotencyKey);

    /** 取消执行单（DRAFT/SUBMITTED 可取消；CONFIRMED 只能走红冲）。 */
    void cancel(Long companyId, Long id, Integer version, String reason, String idempotencyKey);

    /** 红冲：生成负数冲销执行单（已确认单的唯一冲销通道，不允许超冲）。 */
    String reverse(Long companyId, Long id, Integer version, String reason, String idempotencyKey);

    /** 回填采购订单号（ORDER 类型执行单，po_sync_status: PENDING → SYNCED）。 */
    void linkOrder(Long companyId, Long id, Integer version, String poRefNo, String idempotencyKey);
}
