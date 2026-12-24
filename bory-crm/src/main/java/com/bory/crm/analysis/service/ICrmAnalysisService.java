package com.bory.crm.analysis.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.crm.analysis.dto.CrmAnalysisDtos;
import com.bory.crm.analysis.vo.CrmAnalysisContractVO;
import com.bory.crm.analysis.vo.CrmAnalysisCustomerVO;
import com.bory.crm.analysis.vo.CrmAnalysisInvoiceVO;
import com.bory.crm.analysis.vo.CrmAnalysisOverviewVO;
import com.bory.crm.analysis.vo.CrmAnalysisReceivableVO;
import com.bory.crm.analysis.vo.CrmAnalysisSalesVO;
import com.bory.crm.analysis.vo.CrmAnalysisServiceVO;

/**
 * CRM 经营分析只读统计查询服务。
 */
public interface ICrmAnalysisService
{
    CrmAnalysisOverviewVO overview(CrmAnalysisDtos.AnalysisQuery query);

    IPage<CrmAnalysisCustomerVO> customerPage(Page<CrmAnalysisCustomerVO> page, CrmAnalysisDtos.CustomerQuery query);

    CrmAnalysisSalesVO sales(CrmAnalysisDtos.SalesQuery query);

    CrmAnalysisContractVO contract(CrmAnalysisDtos.ContractQuery query);

    CrmAnalysisReceivableVO receivable(CrmAnalysisDtos.ReceivableQuery query);

    CrmAnalysisInvoiceVO invoice(CrmAnalysisDtos.InvoiceQuery query);

    CrmAnalysisServiceVO service(CrmAnalysisDtos.ServiceQuery query);
}
