package com.bory.crm.analysis.vo;

import java.math.BigDecimal;
import java.util.List;

/**
 * CRM 销售分析：报价确认与合同金额按月份/负责人/客户维度汇总。
 */
public record CrmAnalysisSalesVO(
        Long quoteCount,
        Long confirmedQuoteCount,
        BigDecimal confirmedQuoteAmount,
        Long contractCount,
        BigDecimal contractAmount,
        List<CrmAnalysisSalesGroupVO> monthly,
        List<CrmAnalysisSalesGroupVO> byOwner,
        List<CrmAnalysisSalesGroupVO> byCustomer)
{
}
