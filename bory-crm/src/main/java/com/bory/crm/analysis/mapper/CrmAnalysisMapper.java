package com.bory.crm.analysis.mapper;

import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.crm.analysis.dto.CrmAnalysisDtos;
import com.bory.crm.analysis.vo.CrmAnalysisContractVO;
import com.bory.crm.analysis.vo.CrmAnalysisCustomerRankVO;
import com.bory.crm.analysis.vo.CrmAnalysisCustomerVO;
import com.bory.crm.analysis.vo.CrmAnalysisDistributionVO;
import com.bory.crm.analysis.vo.CrmAnalysisInvoiceVO;
import com.bory.crm.analysis.vo.CrmAnalysisOverviewVO;
import com.bory.crm.analysis.vo.CrmAnalysisReceivableRowVO;
import com.bory.crm.analysis.vo.CrmAnalysisSalesGroupVO;
import com.bory.crm.analysis.vo.CrmAnalysisServiceVO;

/**
 * CRM 经营分析只读聚合查询 Mapper。
 *
 * <p>所有 SQL 仅包含 SELECT，必须限定 company_id 与 del_flag = '0'，
 * 数据范围通过 {@code ${q.params.dataScope}} 注入（别名与支持类生成的 dept_id 条件一致）。</p>
 */
public interface CrmAnalysisMapper
{
    CrmAnalysisOverviewVO selectOverview(@Param("q") CrmAnalysisDtos.AnalysisQuery q,
            @Param("companyId") Long companyId, @Param("today") LocalDate today);

    IPage<CrmAnalysisCustomerVO> selectCustomerPage(IPage<CrmAnalysisCustomerVO> page,
            @Param("q") CrmAnalysisDtos.CustomerQuery q, @Param("companyId") Long companyId,
            @Param("today") LocalDate today);

    List<CrmAnalysisSalesGroupVO> selectQuoteSalesGroup(@Param("q") CrmAnalysisDtos.SalesQuery q,
            @Param("groupBy") String groupBy, @Param("companyId") Long companyId);

    List<CrmAnalysisSalesGroupVO> selectContractSalesGroup(@Param("q") CrmAnalysisDtos.SalesQuery q,
            @Param("groupBy") String groupBy, @Param("companyId") Long companyId);

    CrmAnalysisContractVO selectContractSummary(@Param("q") CrmAnalysisDtos.ContractQuery q,
            @Param("companyId") Long companyId);

    long countContractChanges(@Param("q") CrmAnalysisDtos.ContractQuery q,
            @Param("companyId") Long companyId);

    List<CrmAnalysisDistributionVO> selectContractStatusDistribution(@Param("q") CrmAnalysisDtos.ContractQuery q,
            @Param("companyId") Long companyId);

    List<CrmAnalysisCustomerRankVO> selectContractCustomerRanking(@Param("q") CrmAnalysisDtos.ContractQuery q,
            @Param("companyId") Long companyId);

    List<CrmAnalysisReceivableRowVO> selectReceivablePlanByCustomer(@Param("q") CrmAnalysisDtos.ReceivableQuery q,
            @Param("companyId") Long companyId, @Param("today") LocalDate today);

    List<CrmAnalysisReceivableRowVO> selectPaymentByCustomer(@Param("q") CrmAnalysisDtos.ReceivableQuery q,
            @Param("companyId") Long companyId);

    List<CrmAnalysisReceivableRowVO> selectReceivablePlanByMonth(@Param("q") CrmAnalysisDtos.ReceivableQuery q,
            @Param("companyId") Long companyId, @Param("today") LocalDate today);

    List<CrmAnalysisReceivableRowVO> selectPaymentByMonth(@Param("q") CrmAnalysisDtos.ReceivableQuery q,
            @Param("companyId") Long companyId);

    CrmAnalysisInvoiceVO selectInvoiceSummary(@Param("q") CrmAnalysisDtos.InvoiceQuery q,
            @Param("companyId") Long companyId);

    List<CrmAnalysisDistributionVO> selectInvoiceStatusDistribution(@Param("q") CrmAnalysisDtos.InvoiceQuery q,
            @Param("companyId") Long companyId);

    List<CrmAnalysisDistributionVO> selectInvoiceErpStatusDistribution(@Param("q") CrmAnalysisDtos.InvoiceQuery q,
            @Param("companyId") Long companyId);

    CrmAnalysisServiceVO selectServiceSummary(@Param("q") CrmAnalysisDtos.ServiceQuery q,
            @Param("companyId") Long companyId);

    List<CrmAnalysisDistributionVO> selectServiceStatusDistribution(@Param("q") CrmAnalysisDtos.ServiceQuery q,
            @Param("companyId") Long companyId);

    List<CrmAnalysisDistributionVO> selectServiceTypeDistribution(@Param("q") CrmAnalysisDtos.ServiceQuery q,
            @Param("companyId") Long companyId);

    List<CrmAnalysisDistributionVO> selectServiceCategoryDistribution(@Param("q") CrmAnalysisDtos.ServiceQuery q,
            @Param("companyId") Long companyId);

    List<CrmAnalysisDistributionVO> selectServiceSatisfactionDistribution(@Param("q") CrmAnalysisDtos.ServiceQuery q,
            @Param("companyId") Long companyId);
}
