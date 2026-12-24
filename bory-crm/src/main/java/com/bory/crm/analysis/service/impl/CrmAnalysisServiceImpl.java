package com.bory.crm.analysis.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.crm.analysis.dto.CrmAnalysisDtos;
import com.bory.crm.analysis.mapper.CrmAnalysisMapper;
import com.bory.crm.analysis.service.ICrmAnalysisService;
import com.bory.crm.analysis.vo.CrmAnalysisContractVO;
import com.bory.crm.analysis.vo.CrmAnalysisCustomerRankVO;
import com.bory.crm.analysis.vo.CrmAnalysisCustomerVO;
import com.bory.crm.analysis.vo.CrmAnalysisDistributionVO;
import com.bory.crm.analysis.vo.CrmAnalysisInvoiceVO;
import com.bory.crm.analysis.vo.CrmAnalysisOverviewVO;
import com.bory.crm.analysis.vo.CrmAnalysisReceivableRowVO;
import com.bory.crm.analysis.vo.CrmAnalysisReceivableVO;
import com.bory.crm.analysis.vo.CrmAnalysisSalesGroupVO;
import com.bory.crm.analysis.vo.CrmAnalysisSalesVO;
import com.bory.crm.analysis.vo.CrmAnalysisServiceVO;
import com.bory.crm.common.support.CrmCompanyContext;
import com.bory.crm.common.support.CrmDataScopeSupport;

/**
 * CRM 经营分析只读统计查询实现。
 *
 * <p>所有方法不写库，仅调用只读聚合 Mapper；数据范围统一通过
 * {@link CrmDataScopeSupport#applyListScope(com.bory.common.core.domain.BaseEntity, String, String)}
 * 写入查询对象的 params.dataScope，空查询按 fail-closed（不可见）处理。</p>
 */
@Service
public class CrmAnalysisServiceImpl implements ICrmAnalysisService
{
    private static final String PERMISSION = "crm:analysis:view";
    private static final String EMPTY_SCOPE_SQL = " AND 1 = 0";
    private static final String GROUP_MONTH = "MONTH";
    private static final String GROUP_OWNER = "OWNER";
    private static final String GROUP_CUSTOMER = "CUSTOMER";

    private final CrmAnalysisMapper analysisMapper;
    private final CrmCompanyContext companyContext;
    private final CrmDataScopeSupport dataScopeSupport;

    public CrmAnalysisServiceImpl(CrmAnalysisMapper analysisMapper, CrmCompanyContext companyContext,
            CrmDataScopeSupport dataScopeSupport)
    {
        this.analysisMapper = analysisMapper;
        this.companyContext = companyContext;
        this.dataScopeSupport = dataScopeSupport;
    }

    @Override
    public CrmAnalysisOverviewVO overview(CrmAnalysisDtos.AnalysisQuery query)
    {
        validateDateRange(query);
        CrmAnalysisDtos.AnalysisQuery effective = applyScope(query, CrmAnalysisDtos.AnalysisQuery::new, "c");
        Long companyId = companyContext.currentCompanyId();
        CrmAnalysisOverviewVO result = analysisMapper.selectOverview(effective, companyId, LocalDate.now());
        if (result == null)
        {
            return new CrmAnalysisOverviewVO();
        }
        normalizeOverview(result);
        return result;
    }

    @Override
    public IPage<CrmAnalysisCustomerVO> customerPage(Page<CrmAnalysisCustomerVO> page,
            CrmAnalysisDtos.CustomerQuery query)
    {
        validateDateRange(query);
        CrmAnalysisDtos.CustomerQuery effective = applyScope(query, CrmAnalysisDtos.CustomerQuery::new, "c");
        Long companyId = companyContext.currentCompanyId();
        Page<CrmAnalysisCustomerVO> pageParam = page != null ? page : new Page<>(1, 10);
        IPage<CrmAnalysisCustomerVO> result = analysisMapper.selectCustomerPage(pageParam, effective, companyId,
                LocalDate.now());
        if (result == null)
        {
            Page<CrmAnalysisCustomerVO> emptyPage = new Page<>(pageParam.getCurrent(), pageParam.getSize(), 0);
            emptyPage.setRecords(new ArrayList<>());
            return emptyPage;
        }
        List<CrmAnalysisCustomerVO> records = new ArrayList<>();
        if (result.getRecords() != null)
        {
            for (CrmAnalysisCustomerVO row : result.getRecords())
            {
                if (row != null)
                {
                    normalizeCustomer(row);
                    records.add(row);
                }
            }
        }
        Page<CrmAnalysisCustomerVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(records);
        return voPage;
    }

    @Override
    public CrmAnalysisSalesVO sales(CrmAnalysisDtos.SalesQuery query)
    {
        validateDateRange(query);
        boolean scoped = query != null;
        CrmAnalysisDtos.SalesQuery effective = query != null ? query : new CrmAnalysisDtos.SalesQuery();
        if (scoped)
        {
            dataScopeSupport.applyListScope(effective, "q", PERMISSION);
        }
        else
        {
            effective.getParams().put("dataScope", EMPTY_SCOPE_SQL);
        }
        Long companyId = companyContext.currentCompanyId();
        List<CrmAnalysisSalesGroupVO> quoteMonthly = safeList(
                analysisMapper.selectQuoteSalesGroup(effective, GROUP_MONTH, companyId));
        List<CrmAnalysisSalesGroupVO> quoteByOwner = safeList(
                analysisMapper.selectQuoteSalesGroup(effective, GROUP_OWNER, companyId));
        List<CrmAnalysisSalesGroupVO> quoteByCustomer = safeList(
                analysisMapper.selectQuoteSalesGroup(effective, GROUP_CUSTOMER, companyId));

        if (scoped)
        {
            dataScopeSupport.applyListScope(effective, "ct", PERMISSION);
        }
        else
        {
            effective.getParams().put("dataScope", EMPTY_SCOPE_SQL);
        }
        List<CrmAnalysisSalesGroupVO> contractMonthly = safeList(
                analysisMapper.selectContractSalesGroup(effective, GROUP_MONTH, companyId));
        List<CrmAnalysisSalesGroupVO> contractByOwner = safeList(
                analysisMapper.selectContractSalesGroup(effective, GROUP_OWNER, companyId));
        List<CrmAnalysisSalesGroupVO> contractByCustomer = safeList(
                analysisMapper.selectContractSalesGroup(effective, GROUP_CUSTOMER, companyId));

        List<CrmAnalysisSalesGroupVO> monthly = mergeSalesGroups(quoteMonthly, contractMonthly);
        List<CrmAnalysisSalesGroupVO> byOwner = mergeSalesGroups(quoteByOwner, contractByOwner);
        List<CrmAnalysisSalesGroupVO> byCustomer = mergeSalesGroups(quoteByCustomer, contractByCustomer);

        long quoteCount = 0L;
        long confirmedQuoteCount = 0L;
        BigDecimal confirmedQuoteAmount = BigDecimal.ZERO;
        long contractCount = 0L;
        BigDecimal contractAmount = BigDecimal.ZERO;
        for (CrmAnalysisSalesGroupVO row : monthly)
        {
            quoteCount += nvl(row.getQuoteCount());
            confirmedQuoteCount += nvl(row.getConfirmedQuoteCount());
            confirmedQuoteAmount = confirmedQuoteAmount.add(nvl(row.getConfirmedQuoteAmount()));
            contractCount += nvl(row.getContractCount());
            contractAmount = contractAmount.add(nvl(row.getContractAmount()));
        }
        return new CrmAnalysisSalesVO(quoteCount, confirmedQuoteCount, confirmedQuoteAmount, contractCount,
                contractAmount, monthly, byOwner, byCustomer);
    }

    @Override
    public CrmAnalysisContractVO contract(CrmAnalysisDtos.ContractQuery query)
    {
        validateDateRange(query);
        CrmAnalysisDtos.ContractQuery effective = applyScope(query, CrmAnalysisDtos.ContractQuery::new, "ct");
        Long companyId = companyContext.currentCompanyId();
        CrmAnalysisContractVO summary = analysisMapper.selectContractSummary(effective, companyId);
        long changeCount = analysisMapper.countContractChanges(effective, companyId);
        List<CrmAnalysisDistributionVO> statusRows = safeList(
                analysisMapper.selectContractStatusDistribution(effective, companyId));
        List<CrmAnalysisCustomerRankVO> rankRows = safeList(
                analysisMapper.selectContractCustomerRanking(effective, companyId));

        CrmAnalysisContractVO result = summary != null ? summary : new CrmAnalysisContractVO();
        if (result.getContractCount() == null)
        {
            result.setContractCount(0L);
        }
        if (result.getTotalAmount() == null)
        {
            result.setTotalAmount(BigDecimal.ZERO);
        }
        if (result.getActiveContractAmount() == null)
        {
            result.setActiveContractAmount(BigDecimal.ZERO);
        }
        result.setChangeCount(changeCount);
        result.setStatusDistribution(normalizeDistributions(statusRows));
        result.setCustomerRanking(normalizeRanking(rankRows));
        return result;
    }

    @Override
    public CrmAnalysisReceivableVO receivable(CrmAnalysisDtos.ReceivableQuery query)
    {
        validateDateRange(query);
        CrmAnalysisDtos.ReceivableQuery effective = applyScope(query, CrmAnalysisDtos.ReceivableQuery::new, "c");
        Long companyId = companyContext.currentCompanyId();
        LocalDate today = LocalDate.now();
        List<CrmAnalysisReceivableRowVO> planByCustomer = safeList(
                analysisMapper.selectReceivablePlanByCustomer(effective, companyId, today));
        List<CrmAnalysisReceivableRowVO> paymentByCustomer = safeList(
                analysisMapper.selectPaymentByCustomer(effective, companyId));
        List<CrmAnalysisReceivableRowVO> planByMonth = safeList(
                analysisMapper.selectReceivablePlanByMonth(effective, companyId, today));
        List<CrmAnalysisReceivableRowVO> paymentByMonth = safeList(
                analysisMapper.selectPaymentByMonth(effective, companyId));

        List<CrmAnalysisReceivableRowVO> byCustomer = mergeReceivableRows(planByCustomer, paymentByCustomer, true);
        List<CrmAnalysisReceivableRowVO> byMonth = mergeReceivableRows(planByMonth, paymentByMonth, false);

        BigDecimal planAmount = BigDecimal.ZERO;
        BigDecimal overdueAmount = BigDecimal.ZERO;
        BigDecimal declaredPaymentAmount = BigDecimal.ZERO;
        BigDecimal confirmedPaymentAmount = BigDecimal.ZERO;
        for (CrmAnalysisReceivableRowVO row : byCustomer)
        {
            planAmount = planAmount.add(nvl(row.getPlanAmount()));
            overdueAmount = overdueAmount.add(nvl(row.getOverdueAmount()));
            declaredPaymentAmount = declaredPaymentAmount.add(nvl(row.getDeclaredPaymentAmount()));
            confirmedPaymentAmount = confirmedPaymentAmount.add(nvl(row.getConfirmedPaymentAmount()));
        }
        CrmAnalysisReceivableVO result = new CrmAnalysisReceivableVO();
        result.setPlanAmount(planAmount);
        result.setOverdueAmount(overdueAmount);
        result.setDeclaredPaymentAmount(declaredPaymentAmount);
        result.setConfirmedPaymentAmount(confirmedPaymentAmount);
        result.setByCustomer(byCustomer);
        result.setByMonth(byMonth);
        return result;
    }

    @Override
    public CrmAnalysisInvoiceVO invoice(CrmAnalysisDtos.InvoiceQuery query)
    {
        validateDateRange(query);
        CrmAnalysisDtos.InvoiceQuery effective = applyScope(query, CrmAnalysisDtos.InvoiceQuery::new, "c");
        Long companyId = companyContext.currentCompanyId();
        CrmAnalysisInvoiceVO summary = analysisMapper.selectInvoiceSummary(effective, companyId);
        List<CrmAnalysisDistributionVO> statusRows = safeList(
                analysisMapper.selectInvoiceStatusDistribution(effective, companyId));
        List<CrmAnalysisDistributionVO> erpStatusRows = safeList(
                analysisMapper.selectInvoiceErpStatusDistribution(effective, companyId));

        CrmAnalysisInvoiceVO result = summary != null ? summary : new CrmAnalysisInvoiceVO();
        normalizeInvoice(result);
        result.setApplicationStatusDistribution(normalizeDistributions(statusRows));
        result.setErpStatusDistribution(normalizeDistributions(erpStatusRows));
        return result;
    }

    @Override
    public CrmAnalysisServiceVO service(CrmAnalysisDtos.ServiceQuery query)
    {
        validateDateRange(query);
        CrmAnalysisDtos.ServiceQuery effective = applyScope(query, CrmAnalysisDtos.ServiceQuery::new, "st");
        Long companyId = companyContext.currentCompanyId();
        CrmAnalysisServiceVO summary = analysisMapper.selectServiceSummary(effective, companyId);
        List<CrmAnalysisDistributionVO> statusRows = safeList(
                analysisMapper.selectServiceStatusDistribution(effective, companyId));
        List<CrmAnalysisDistributionVO> typeRows = safeList(
                analysisMapper.selectServiceTypeDistribution(effective, companyId));
        List<CrmAnalysisDistributionVO> categoryRows = safeList(
                analysisMapper.selectServiceCategoryDistribution(effective, companyId));
        List<CrmAnalysisDistributionVO> satisfactionRows = safeList(
                analysisMapper.selectServiceSatisfactionDistribution(effective, companyId));

        CrmAnalysisServiceVO result = summary != null ? summary : new CrmAnalysisServiceVO();
        normalizeService(result);
        result.setStatusDistribution(normalizeDistributions(statusRows));
        result.setTicketTypeDistribution(normalizeDistributions(typeRows));
        result.setProblemCategoryDistribution(normalizeDistributions(categoryRows));
        result.setSatisfactionDistribution(normalizeDistributions(satisfactionRows));
        return result;
    }

    private void validateDateRange(CrmAnalysisDtos.AnalysisQuery query)
    {
        if (query == null || query.getBeginDate() == null || query.getEndDate() == null)
        {
            return;
        }
        if (query.getBeginDate().isAfter(query.getEndDate()))
        {
            throw new ServiceException("开始日期不能晚于结束日期");
        }
    }

    /**
     * 处理空查询与数据范围：非空查询调用数据范围支持类注入 SQL；空查询不调用支持类，按不可见（fail-closed）处理。
     */
    private <T extends CrmAnalysisDtos.AnalysisQuery> T applyScope(T query, Supplier<T> factory, String alias)
    {
        if (query == null)
        {
            T effective = factory.get();
            effective.getParams().put("dataScope", EMPTY_SCOPE_SQL);
            return effective;
        }
        dataScopeSupport.applyListScope(query, alias, PERMISSION);
        return query;
    }

    private static <T> List<T> safeList(List<T> list)
    {
        return list == null ? new ArrayList<>() : list;
    }

    private static long nvl(Long value)
    {
        return value == null ? 0L : value;
    }

    private static BigDecimal nvl(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO : value;
    }

    private void normalizeOverview(CrmAnalysisOverviewVO vo)
    {
        if (vo.getTotalCustomerCount() == null) { vo.setTotalCustomerCount(0L); }
        if (vo.getActiveCustomerCount() == null) { vo.setActiveCustomerCount(0L); }
        if (vo.getNewCustomerCount() == null) { vo.setNewCustomerCount(0L); }
        if (vo.getFollowupPlanCount() == null) { vo.setFollowupPlanCount(0L); }
        if (vo.getPendingFollowupPlanCount() == null) { vo.setPendingFollowupPlanCount(0L); }
        if (vo.getActivityCount() == null) { vo.setActivityCount(0L); }
        if (vo.getQuoteCount() == null) { vo.setQuoteCount(0L); }
        if (vo.getConfirmedQuoteCount() == null) { vo.setConfirmedQuoteCount(0L); }
        if (vo.getConfirmedQuoteAmount() == null) { vo.setConfirmedQuoteAmount(BigDecimal.ZERO); }
        if (vo.getContractCount() == null) { vo.setContractCount(0L); }
        if (vo.getActiveContractCount() == null) { vo.setActiveContractCount(0L); }
        if (vo.getActiveContractAmount() == null) { vo.setActiveContractAmount(BigDecimal.ZERO); }
        if (vo.getReceivablePlanAmount() == null) { vo.setReceivablePlanAmount(BigDecimal.ZERO); }
        if (vo.getDeclaredPaymentAmount() == null) { vo.setDeclaredPaymentAmount(BigDecimal.ZERO); }
        if (vo.getReceivedAmount() == null) { vo.setReceivedAmount(BigDecimal.ZERO); }
        if (vo.getOverdueReceivableAmount() == null) { vo.setOverdueReceivableAmount(BigDecimal.ZERO); }
        if (vo.getInvoiceApplicationCount() == null) { vo.setInvoiceApplicationCount(0L); }
        if (vo.getInvoiceApplicationAmount() == null) { vo.setInvoiceApplicationAmount(BigDecimal.ZERO); }
        if (vo.getErpInvoiceAmount() == null) { vo.setErpInvoiceAmount(BigDecimal.ZERO); }
        if (vo.getServiceTicketCount() == null) { vo.setServiceTicketCount(0L); }
        if (vo.getOpenServiceTicketCount() == null) { vo.setOpenServiceTicketCount(0L); }
    }

    private void normalizeCustomer(CrmAnalysisCustomerVO vo)
    {
        if (vo.getFollowupPlanCount() == null) { vo.setFollowupPlanCount(0L); }
        if (vo.getActivityCount() == null) { vo.setActivityCount(0L); }
        if (vo.getQuoteCount() == null) { vo.setQuoteCount(0L); }
        if (vo.getConfirmedQuoteAmount() == null) { vo.setConfirmedQuoteAmount(BigDecimal.ZERO); }
        if (vo.getContractCount() == null) { vo.setContractCount(0L); }
        if (vo.getActiveContractAmount() == null) { vo.setActiveContractAmount(BigDecimal.ZERO); }
        if (vo.getReceivablePlanAmount() == null) { vo.setReceivablePlanAmount(BigDecimal.ZERO); }
        if (vo.getDeclaredPaymentAmount() == null) { vo.setDeclaredPaymentAmount(BigDecimal.ZERO); }
        if (vo.getReceivedAmount() == null) { vo.setReceivedAmount(BigDecimal.ZERO); }
        if (vo.getOverdueReceivableAmount() == null) { vo.setOverdueReceivableAmount(BigDecimal.ZERO); }
        if (vo.getInvoiceApplicationCount() == null) { vo.setInvoiceApplicationCount(0L); }
        if (vo.getInvoiceAmount() == null) { vo.setInvoiceAmount(BigDecimal.ZERO); }
        if (vo.getServiceTicketCount() == null) { vo.setServiceTicketCount(0L); }
        if (vo.getOpenServiceTicketCount() == null) { vo.setOpenServiceTicketCount(0L); }
    }

    private void normalizeInvoice(CrmAnalysisInvoiceVO vo)
    {
        if (vo.getApplicationCount() == null) { vo.setApplicationCount(0L); }
        if (vo.getApplicationAmount() == null) { vo.setApplicationAmount(BigDecimal.ZERO); }
        if (vo.getApprovedCount() == null) { vo.setApprovedCount(0L); }
        if (vo.getApprovedAmount() == null) { vo.setApprovedAmount(BigDecimal.ZERO); }
        if (vo.getErpInvoiceCount() == null) { vo.setErpInvoiceCount(0L); }
        if (vo.getErpInvoiceAmount() == null) { vo.setErpInvoiceAmount(BigDecimal.ZERO); }
    }

    private void normalizeService(CrmAnalysisServiceVO vo)
    {
        if (vo.getTicketCount() == null) { vo.setTicketCount(0L); }
        if (vo.getOpenTicketCount() == null) { vo.setOpenTicketCount(0L); }
        if (vo.getClosedCount() == null) { vo.setClosedCount(0L); }
        if (vo.getQualityIssueCount() == null) { vo.setQualityIssueCount(0L); }
        if (vo.getFeedbackCount() == null) { vo.setFeedbackCount(0L); }
        if (vo.getAvgSatisfactionScore() == null) { vo.setAvgSatisfactionScore(BigDecimal.ZERO); }
    }

    private List<CrmAnalysisDistributionVO> normalizeDistributions(List<CrmAnalysisDistributionVO> rows)
    {
        List<CrmAnalysisDistributionVO> result = new ArrayList<>();
        if (rows == null)
        {
            return result;
        }
        for (CrmAnalysisDistributionVO row : rows)
        {
            if (row == null)
            {
                continue;
            }
            if (row.getCount() == null)
            {
                row.setCount(0L);
            }
            if (row.getAmount() == null)
            {
                row.setAmount(BigDecimal.ZERO);
            }
            result.add(row);
        }
        return result;
    }

    private List<CrmAnalysisCustomerRankVO> normalizeRanking(List<CrmAnalysisCustomerRankVO> rows)
    {
        List<CrmAnalysisCustomerRankVO> result = new ArrayList<>();
        if (rows == null)
        {
            return result;
        }
        for (CrmAnalysisCustomerRankVO row : rows)
        {
            if (row == null)
            {
                continue;
            }
            if (row.getContractCount() == null)
            {
                row.setContractCount(0L);
            }
            if (row.getTotalAmount() == null)
            {
                row.setTotalAmount(BigDecimal.ZERO);
            }
            if (row.getActiveAmount() == null)
            {
                row.setActiveAmount(BigDecimal.ZERO);
            }
            result.add(row);
        }
        return result;
    }

    private List<CrmAnalysisSalesGroupVO> mergeSalesGroups(List<CrmAnalysisSalesGroupVO> quoteRows,
            List<CrmAnalysisSalesGroupVO> contractRows)
    {
        Map<String, CrmAnalysisSalesGroupVO> merged = new LinkedHashMap<>();
        if (quoteRows != null)
        {
            for (CrmAnalysisSalesGroupVO row : quoteRows)
            {
                if (row == null)
                {
                    continue;
                }
                String key = row.getGroupKey() == null ? "" : row.getGroupKey();
                CrmAnalysisSalesGroupVO target = merged.get(key);
                if (target == null)
                {
                    target = new CrmAnalysisSalesGroupVO();
                    target.setGroupKey(key);
                    merged.put(key, target);
                }
                mergeGroupName(target, key, row.getGroupName());
                target.setQuoteCount(nvl(target.getQuoteCount()) + nvl(row.getQuoteCount()));
                target.setConfirmedQuoteCount(nvl(target.getConfirmedQuoteCount()) + nvl(row.getConfirmedQuoteCount()));
                target.setConfirmedQuoteAmount(nvl(target.getConfirmedQuoteAmount()).add(nvl(row.getConfirmedQuoteAmount())));
            }
        }
        if (contractRows != null)
        {
            for (CrmAnalysisSalesGroupVO row : contractRows)
            {
                if (row == null)
                {
                    continue;
                }
                String key = row.getGroupKey() == null ? "" : row.getGroupKey();
                CrmAnalysisSalesGroupVO target = merged.get(key);
                if (target == null)
                {
                    target = new CrmAnalysisSalesGroupVO();
                    target.setGroupKey(key);
                    merged.put(key, target);
                }
                mergeGroupName(target, key, row.getGroupName());
                target.setContractCount(nvl(target.getContractCount()) + nvl(row.getContractCount()));
                target.setContractAmount(nvl(target.getContractAmount()).add(nvl(row.getContractAmount())));
            }
        }
        List<CrmAnalysisSalesGroupVO> result = new ArrayList<>(merged.values());
        result.sort(Comparator.comparing(row -> row.getGroupKey() == null ? "" : row.getGroupKey()));
        return result;
    }

    private void mergeGroupName(CrmAnalysisSalesGroupVO target, String key, String name)
    {
        if (name == null || name.isBlank())
        {
            return;
        }
        String existing = target.getGroupName();
        if (existing == null || existing.isBlank() || existing.equals(key))
        {
            target.setGroupName(name);
        }
    }

    private List<CrmAnalysisReceivableRowVO> mergeReceivableRows(List<CrmAnalysisReceivableRowVO> planRows,
            List<CrmAnalysisReceivableRowVO> paymentRows, boolean byCustomer)
    {
        Map<String, CrmAnalysisReceivableRowVO> merged = new LinkedHashMap<>();
        if (planRows != null)
        {
            for (CrmAnalysisReceivableRowVO row : planRows)
            {
                if (row == null)
                {
                    continue;
                }
                String key = receivableKey(row, byCustomer);
                CrmAnalysisReceivableRowVO target = merged.get(key);
                if (target == null)
                {
                    target = new CrmAnalysisReceivableRowVO();
                    target.setCustomerId(row.getCustomerId());
                    target.setCustomerName(row.getCustomerName());
                    target.setMonth(row.getMonth());
                    merged.put(key, target);
                }
                mergeReceivableBasics(target, row);
                target.setPlanAmount(nvl(target.getPlanAmount()).add(nvl(row.getPlanAmount())));
                target.setOverdueAmount(nvl(target.getOverdueAmount()).add(nvl(row.getOverdueAmount())));
            }
        }
        if (paymentRows != null)
        {
            for (CrmAnalysisReceivableRowVO row : paymentRows)
            {
                if (row == null)
                {
                    continue;
                }
                String key = receivableKey(row, byCustomer);
                CrmAnalysisReceivableRowVO target = merged.get(key);
                if (target == null)
                {
                    target = new CrmAnalysisReceivableRowVO();
                    target.setCustomerId(row.getCustomerId());
                    target.setCustomerName(row.getCustomerName());
                    target.setMonth(row.getMonth());
                    merged.put(key, target);
                }
                mergeReceivableBasics(target, row);
                target.setDeclaredPaymentAmount(nvl(target.getDeclaredPaymentAmount()).add(nvl(row.getDeclaredPaymentAmount())));
                target.setConfirmedPaymentAmount(nvl(target.getConfirmedPaymentAmount()).add(nvl(row.getConfirmedPaymentAmount())));
            }
        }
        List<CrmAnalysisReceivableRowVO> result = new ArrayList<>(merged.values());
        if (!byCustomer)
        {
            result.sort(Comparator.comparing(CrmAnalysisReceivableRowVO::getMonth,
                    Comparator.nullsLast(String::compareTo)));
        }
        return result;
    }

    private String receivableKey(CrmAnalysisReceivableRowVO row, boolean byCustomer)
    {
        if (byCustomer)
        {
            if (row.getCustomerId() != null)
            {
                return "C:" + row.getCustomerId();
            }
            return "N:" + (row.getCustomerName() == null ? "" : row.getCustomerName());
        }
        return "M:" + (row.getMonth() == null ? "" : row.getMonth());
    }

    private void mergeReceivableBasics(CrmAnalysisReceivableRowVO target, CrmAnalysisReceivableRowVO row)
    {
        if (target.getCustomerId() == null && row.getCustomerId() != null)
        {
            target.setCustomerId(row.getCustomerId());
        }
        if (row.getCustomerName() != null && !row.getCustomerName().isBlank()
                && (target.getCustomerName() == null || target.getCustomerName().isBlank()))
        {
            target.setCustomerName(row.getCustomerName());
        }
        if (target.getMonth() == null && row.getMonth() != null)
        {
            target.setMonth(row.getMonth());
        }
    }
}
