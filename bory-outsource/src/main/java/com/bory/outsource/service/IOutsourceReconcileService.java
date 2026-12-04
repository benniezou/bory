package com.bory.outsource.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.outsource.domain.OsReconcileStatement;
import com.bory.outsource.domain.dto.OsStatementGenerateDTO;
import com.bory.outsource.domain.dto.OsStatementInvoiceDTO;
import com.bory.outsource.domain.dto.OsStatementPayDTO;
import com.bory.outsource.domain.vo.OsStatementDetailVO;

/**
 * 委外月度对账服务：按供应商 + 账期汇总未对账费用 → 确认 → 开票 → 付款核销。
 * <p>生成时锁定费用行（reconcile_status/RECONCILED + reconcile_no），
 * 状态流转 DRAFT → CONFIRMED → INVOICED → PARTIAL_PAID → PAID。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IOutsourceReconcileService
{
    /**
     * 分页查询：供应商 / 账期（yyyy-MM）/ 对账单状态。
     */
    IPage<OsReconcileStatement> selectStatementPage(Page<OsReconcileStatement> page,
            OsReconcileStatement query);

    /**
     * 聚合详情：主档 + reconcile_no 匹配的费用明细。
     */
    OsStatementDetailVO selectStatementDetail(Long id);

    /**
     * 生成对账单：校验供应商与账期唯一，汇总未对账费用，落 DRAFT 并回写费用行。
     *
     * @return 对账单 ID
     * @throws com.bory.common.exception.ServiceException 账期非法 / 重复生成 / 供应商不存在 / 无未对账费用
     */
    Long generateStatement(OsStatementGenerateDTO dto, String operator);

    /**
     * 确认对账：锁定对账单与费用行，四值比对一致后并入账期残留费用（留痕到 remark），置 CONFIRMED。
     */
    void confirmStatement(Long id, String operator);

    /**
     * 登记发票：仅 CONFIRMED 可开票，写发票号/日期后置 INVOICED。
     */
    void invoiceStatement(Long id, OsStatementInvoiceDTO dto, String operator);

    /**
     * 付款核销：仅 INVOICED/PARTIAL_PAID 可付款，累计到应付后置 PAID。
     */
    void payStatement(Long id, OsStatementPayDTO dto, String operator);
}
