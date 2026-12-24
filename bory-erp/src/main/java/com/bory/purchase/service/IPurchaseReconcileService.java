package com.bory.purchase.service;

import java.math.BigDecimal;

import com.bory.purchase.domain.dto.PurchaseReconcileReport;

/**
 * 采购收货链路对账服务（BORY-12-0081，只读）。
 * <p>
 * 复核「PO 行累计 received_qty vs 有效收货单明细合计」差异并按成因分桶：
 * 口径差（到货 vs 合格）、未挂接收货明细、LEGACY 迁移批次残余、
 * 新系统批次漂移（哨兵，预期恒为 0，非 0 即 newDriftAlert）。
 * 仅查询与日志输出，不回写任何表；数据修复脚本待业务裁定后另行走
 * sql/migration 纪律执行。
 */
public interface IPurchaseReconcileService
{
    /**
     * 执行一次全链路对账。
     *
     * @param tolerance   行级差异容差（数量），null 取默认 0.0001，必须 &gt; 0
     * @param sampleLimit 差异样本与未挂接样本的返回上限（1..500）
     */
    PurchaseReconcileReport reconcileReceiptChain(BigDecimal tolerance, int sampleLimit);
}
