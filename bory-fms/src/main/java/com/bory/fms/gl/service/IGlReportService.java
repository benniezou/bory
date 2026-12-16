package com.bory.fms.gl.service;

import com.bory.fms.gl.domain.dto.BalanceSheetReport;
import com.bory.fms.gl.domain.dto.CashFlowReport;
import com.bory.fms.gl.domain.dto.GeneralLedgerReport;
import com.bory.fms.gl.domain.dto.IncomeStatementReport;
import com.bory.fms.gl.domain.dto.SubsidiaryLedgerReport;
import com.bory.fms.gl.domain.dto.TrialBalanceReport;

/**
 * 总账报表服务：试算平衡、总账、按科目明细账，全部只读。
 * <p>
 * 数据源固定为已过账物化结果（fm_gl_balance / fm_gl_ledger），不在此处做任何
 * 余额重算；余额是否可信取决于过账与 FM 余额重算链路，本服务只负责取数与展示口径。
 *
 * @author bory
 * @date 2026-12-11
 */
public interface IGlReportService
{
    /**
     * 试算平衡表：期间余额视图 + 三组借贷合计 + 平衡判定。
     *
     * @param periodId    期间ID（必填）
     * @param subjectId   科目ID（可传上级科目，自动展开后代；null 不过滤）
     * @param currencyCode 计量币种，空则默认本位币 CNY
     * @param onlyNonZero 是否过滤六列全零的科目行
     */
    TrialBalanceReport trialBalance(Long periodId, Long subjectId, String currencyCode, boolean onlyNonZero);

    /**
     * 总账：会计年度内逐期间余额行（periodNo 升序）。
     *
     * @param fiscalYear  会计年度（必填）
     * @param subjectId   科目ID（可传上级科目，自动展开后代；null 不过滤）
     * @param currencyCode 计量币种，空则默认本位币 CNY
     */
    GeneralLedgerReport generalLedger(Integer fiscalYear, Long subjectId, String currencyCode);

    /**
     * 按科目明细账：期初 + 逐行发生额与余额 + 期末。
     *
     * @param periodId    期间ID（必填）
     * @param subjectId   科目ID（必填）
     * @param currencyCode 为空表示全部币种合并为本位币口径；指定则只取该币种、金额用原币
     */
    SubsidiaryLedgerReport subsidiaryLedger(Long periodId, Long subjectId, String currencyCode);

    /**
     * 资产负债表：年初数取年度内最早期间期初，期末数取目标期间期末；
     * 未分配利润含本年累计未结转损益，年末结转前后口径连续。
     *
     * @param periodId 期间ID（必填）
     */
    BalanceSheetReport balanceSheet(Long periodId);

    /**
     * 利润表：标准行序，本期金额 + 本年累计，收入贷减借、成本费用借减贷。
     *
     * @param periodId 期间ID（必填）
     */
    IncomeStatementReport incomeStatement(Long periodId);

    /**
     * 现金流量表（直接法）：按现金流量项目汇总本期与本年累计；
     * 只统计凭证行已标注 cash_flow_item_id 的分录，未标注时全零。
     *
     * @param periodId 期间ID（必填）
     */
    CashFlowReport cashFlow(Long periodId);
}
