package com.bory.gad.purchase.service;

import com.bory.gad.purchase.vo.FinanceSyncLogVO;

import java.util.List;

/**
 * 财务同步（GAD-02.1.8 §8）。
 *
 * <p>同步只追加日志，不改业务状态：失败 / 缺数一律落 FAILED / MISSING，
 * 台账与结账的付款列保持 null（缺失 ≠ 0，裁决 2）。同键同内容重放返回原结果（裁决 4）。
 */
public interface FinanceSyncService {

    /**
     * 触发一次期间同步并落日志。
     *
     * @param syncType INVOICE / PAYMENT / PAYABLE / LEDGER
     */
    FinanceSyncLogVO sync(Long companyId, String syncType, String periodKey, String remark, String idempotencyKey);

    /**
     * 单张发票推送财务（台账页 /invoice/{id}/sync）：只追加日志，发票登记本身不因同步失败而改变。
     *
     * @return 本次同步日志
     */
    FinanceSyncLogVO syncInvoice(Long companyId, Long invoiceId, String remark, String idempotencyKey);

    /** 最近同步日志（默认 20 条）。 */
    List<FinanceSyncLogVO> history(Long companyId, Integer limit);

    /** 某期间某类型的最后一次同步结果，台账页提示数据新鲜度。 */
    FinanceSyncLogVO latest(Long companyId, String syncType, String periodKey);
}
