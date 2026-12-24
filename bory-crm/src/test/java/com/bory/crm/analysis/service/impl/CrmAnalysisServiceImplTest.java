package com.bory.crm.analysis.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.crm.analysis.dto.CrmAnalysisDtos;
import com.bory.crm.analysis.mapper.CrmAnalysisMapper;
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

class CrmAnalysisServiceImplTest
{
    private static final String PERMISSION = "crm:analysis:view";
    private static final Long COMPANY_ID = 8L;

    private CrmAnalysisMapper analysisMapper;
    private CrmCompanyContext companyContext;
    private CrmDataScopeSupport dataScopeSupport;
    private CrmAnalysisServiceImpl service;

    @BeforeEach
    void setUp()
    {
        analysisMapper = mock(CrmAnalysisMapper.class);
        companyContext = mock(CrmCompanyContext.class);
        dataScopeSupport = mock(CrmDataScopeSupport.class);
        when(companyContext.currentCompanyId()).thenReturn(COMPANY_ID);
        service = new CrmAnalysisServiceImpl(analysisMapper, companyContext, dataScopeSupport);
    }

    // ---------- overview ----------

    @Test
    void overviewPassesCompanyAndScopeAndNormalizesResult()
    {
        CrmAnalysisDtos.AnalysisQuery query = new CrmAnalysisDtos.AnalysisQuery();
        query.setBeginDate(LocalDate.of(2026, 12, 1));
        query.setEndDate(LocalDate.of(2026, 12, 31));

        CrmAnalysisOverviewVO summary = new CrmAnalysisOverviewVO();
        summary.setTotalCustomerCount(10L);
        summary.setConfirmedQuoteAmount(new BigDecimal("1200.50"));
        summary.setActiveContractCount(null);
        when(analysisMapper.selectOverview(eq(query), eq(COMPANY_ID), any(LocalDate.class))).thenReturn(summary);

        CrmAnalysisOverviewVO result = service.overview(query);

        assertNotNull(result);
        assertEquals(10L, result.getTotalCustomerCount());
        assertEquals(new BigDecimal("1200.50"), result.getConfirmedQuoteAmount());
        assertEquals(0L, result.getActiveContractCount());
        assertEquals(BigDecimal.ZERO, result.getActiveContractAmount());
        verify(dataScopeSupport).applyListScope(query, "c", PERMISSION);
        ArgumentCaptor<LocalDate> todayCaptor = ArgumentCaptor.forClass(LocalDate.class);
        verify(analysisMapper).selectOverview(eq(query), eq(COMPANY_ID), todayCaptor.capture());
        assertEquals(LocalDate.now(), todayCaptor.getValue());
    }

    @Test
    void overviewReturnsSafeEmptyStructureWhenMapperReturnsNull()
    {
        CrmAnalysisDtos.AnalysisQuery query = new CrmAnalysisDtos.AnalysisQuery();
        when(analysisMapper.selectOverview(eq(query), eq(COMPANY_ID), any(LocalDate.class))).thenReturn(null);

        CrmAnalysisOverviewVO result = service.overview(query);

        assertNotNull(result);
        assertEquals(0L, result.getTotalCustomerCount());
        assertEquals(0L, result.getOpenServiceTicketCount());
        assertEquals(BigDecimal.ZERO, result.getReceivedAmount());
        assertEquals(BigDecimal.ZERO, result.getErpInvoiceAmount());
        verify(dataScopeSupport).applyListScope(query, "c", PERMISSION);
    }

    // ---------- customer ----------

    @Test
    void customerPagePassesCompanyAndTodayAppliesScopeAndCopiesPage()
    {
        CrmAnalysisDtos.CustomerQuery query = new CrmAnalysisDtos.CustomerQuery();
        query.setBeginDate(LocalDate.of(2026, 1, 1));
        query.setEndDate(LocalDate.of(2026, 12, 31));
        Page<CrmAnalysisCustomerVO> pageParam = new Page<>(2, 20);

        CrmAnalysisCustomerVO row = new CrmAnalysisCustomerVO();
        row.setCustomerId(101L);
        row.setCustomerName("客户A");
        row.setContractCount(null);
        Page<CrmAnalysisCustomerVO> mapperPage = new Page<>(2, 20, 35);
        mapperPage.setRecords(List.of(row));
        when(analysisMapper.selectCustomerPage(eq(pageParam), eq(query), eq(COMPANY_ID), any(LocalDate.class)))
                .thenReturn(mapperPage);

        IPage<CrmAnalysisCustomerVO> result = service.customerPage(pageParam, query);

        assertNotNull(result);
        assertEquals(2L, result.getCurrent());
        assertEquals(20L, result.getSize());
        assertEquals(35L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertEquals("客户A", result.getRecords().get(0).getCustomerName());
        assertEquals(0L, result.getRecords().get(0).getContractCount());
        verify(dataScopeSupport).applyListScope(query, "c", PERMISSION);
        ArgumentCaptor<LocalDate> todayCaptor = ArgumentCaptor.forClass(LocalDate.class);
        verify(analysisMapper).selectCustomerPage(eq(pageParam), eq(query), eq(COMPANY_ID), todayCaptor.capture());
        assertEquals(LocalDate.now(), todayCaptor.getValue());
    }

    @Test
    void customerPageReturnsSafeEmptyPageWhenMapperReturnsNull()
    {
        CrmAnalysisDtos.CustomerQuery query = new CrmAnalysisDtos.CustomerQuery();
        Page<CrmAnalysisCustomerVO> pageParam = new Page<>(3, 15);
        when(analysisMapper.selectCustomerPage(eq(pageParam), eq(query), eq(COMPANY_ID), any(LocalDate.class)))
                .thenReturn(null);

        IPage<CrmAnalysisCustomerVO> result = service.customerPage(pageParam, query);

        assertNotNull(result);
        assertEquals(3L, result.getCurrent());
        assertEquals(15L, result.getSize());
        assertEquals(0L, result.getTotal());
        assertNotNull(result.getRecords());
        assertTrue(result.getRecords().isEmpty());
        verify(dataScopeSupport).applyListScope(query, "c", PERMISSION);
    }

    // ---------- sales ----------

    @Test
    void salesAppliesBothScopesMergesGroupsAndSumsTotals()
    {
        CrmAnalysisDtos.SalesQuery query = new CrmAnalysisDtos.SalesQuery();

        when(analysisMapper.selectQuoteSalesGroup(eq(query), eq("MONTH"), eq(COMPANY_ID)))
                .thenReturn(List.of(quoteGroup("2026-12", "2026-12", 2L, 1L, "100.00")));
        when(analysisMapper.selectQuoteSalesGroup(eq(query), eq("OWNER"), eq(COMPANY_ID)))
                .thenReturn(List.of(quoteGroup("11", "11", 2L, 1L, "100.00")));
        when(analysisMapper.selectQuoteSalesGroup(eq(query), eq("CUSTOMER"), eq(COMPANY_ID)))
                .thenReturn(List.of(quoteGroup("21", "客户A", 2L, 1L, "100.00")));

        when(analysisMapper.selectContractSalesGroup(eq(query), eq("MONTH"), eq(COMPANY_ID)))
                .thenReturn(List.of(contractGroup("2026-12", "2026-12", 3L, "300.00")));
        when(analysisMapper.selectContractSalesGroup(eq(query), eq("OWNER"), eq(COMPANY_ID)))
                .thenReturn(List.of(contractGroup("11", "11", 1L, "50.00")));
        when(analysisMapper.selectContractSalesGroup(eq(query), eq("CUSTOMER"), eq(COMPANY_ID)))
                .thenReturn(List.of(contractGroup("21", "客户A", 2L, "200.00")));

        CrmAnalysisSalesVO result = service.sales(query);

        assertNotNull(result);
        assertEquals(2L, result.quoteCount());
        assertEquals(1L, result.confirmedQuoteCount());
        assertEquals(new BigDecimal("100.00"), result.confirmedQuoteAmount());
        assertEquals(3L, result.contractCount());
        assertEquals(new BigDecimal("300.00"), result.contractAmount());
        assertEquals(1, result.monthly().size());
        CrmAnalysisSalesGroupVO month = result.monthly().get(0);
        assertEquals("2026-12", month.getGroupKey());
        assertEquals(2L, month.getQuoteCount());
        assertEquals(1L, month.getConfirmedQuoteCount());
        assertEquals(new BigDecimal("100.00"), month.getConfirmedQuoteAmount());
        assertEquals(3L, month.getContractCount());
        assertEquals(new BigDecimal("300.00"), month.getContractAmount());
        assertEquals(1, result.byOwner().size());
        assertEquals("11", result.byOwner().get(0).getGroupKey());
        assertEquals(1, result.byCustomer().size());
        assertEquals("客户A", result.byCustomer().get(0).getGroupName());

        InOrder scopeOrder = inOrder(dataScopeSupport);
        scopeOrder.verify(dataScopeSupport).applyListScope(query, "q", PERMISSION);
        scopeOrder.verify(dataScopeSupport).applyListScope(query, "ct", PERMISSION);
        verify(analysisMapper).selectQuoteSalesGroup(query, "MONTH", COMPANY_ID);
        verify(analysisMapper).selectQuoteSalesGroup(query, "OWNER", COMPANY_ID);
        verify(analysisMapper).selectQuoteSalesGroup(query, "CUSTOMER", COMPANY_ID);
        verify(analysisMapper).selectContractSalesGroup(query, "MONTH", COMPANY_ID);
        verify(analysisMapper).selectContractSalesGroup(query, "OWNER", COMPANY_ID);
        verify(analysisMapper).selectContractSalesGroup(query, "CUSTOMER", COMPANY_ID);
    }

    @Test
    void salesReturnsSafeEmptyStructureWhenMapperReturnsNull()
    {
        CrmAnalysisDtos.SalesQuery query = new CrmAnalysisDtos.SalesQuery();
        when(analysisMapper.selectQuoteSalesGroup(any(), anyString(), any())).thenReturn(null);
        when(analysisMapper.selectContractSalesGroup(any(), anyString(), any())).thenReturn(null);

        CrmAnalysisSalesVO result = service.sales(query);

        assertNotNull(result);
        assertEquals(0L, result.quoteCount());
        assertEquals(0L, result.confirmedQuoteCount());
        assertEquals(BigDecimal.ZERO, result.confirmedQuoteAmount());
        assertEquals(0L, result.contractCount());
        assertEquals(BigDecimal.ZERO, result.contractAmount());
        assertNotNull(result.monthly());
        assertTrue(result.monthly().isEmpty());
        assertNotNull(result.byOwner());
        assertTrue(result.byOwner().isEmpty());
        assertNotNull(result.byCustomer());
        assertTrue(result.byCustomer().isEmpty());
    }

    // ---------- contract ----------

    @Test
    void contractAssemblesSummaryChangesAndDistributions()
    {
        CrmAnalysisDtos.ContractQuery query = new CrmAnalysisDtos.ContractQuery();
        query.setContractStatus("ACTIVE");

        CrmAnalysisContractVO summary = new CrmAnalysisContractVO();
        summary.setContractCount(4L);
        summary.setTotalAmount(new BigDecimal("1000.00"));
        summary.setActiveContractAmount(null);
        when(analysisMapper.selectContractSummary(query, COMPANY_ID)).thenReturn(summary);
        when(analysisMapper.countContractChanges(query, COMPANY_ID)).thenReturn(2L);

        CrmAnalysisDistributionVO dist = new CrmAnalysisDistributionVO();
        dist.setCode("ACTIVE");
        dist.setCount(4L);
        dist.setAmount(new BigDecimal("1000.00"));
        when(analysisMapper.selectContractStatusDistribution(query, COMPANY_ID)).thenReturn(List.of(dist));

        CrmAnalysisCustomerRankVO rank = new CrmAnalysisCustomerRankVO();
        rank.setCustomerId(21L);
        rank.setCustomerName("客户A");
        rank.setTotalAmount(new BigDecimal("800.00"));
        when(analysisMapper.selectContractCustomerRanking(query, COMPANY_ID)).thenReturn(List.of(rank));

        CrmAnalysisContractVO result = service.contract(query);

        assertNotNull(result);
        assertEquals(4L, result.getContractCount());
        assertEquals(new BigDecimal("1000.00"), result.getTotalAmount());
        assertEquals(BigDecimal.ZERO, result.getActiveContractAmount());
        assertEquals(2L, result.getChangeCount());
        assertEquals(1, result.getStatusDistribution().size());
        assertEquals("ACTIVE", result.getStatusDistribution().get(0).getCode());
        assertEquals(1, result.getCustomerRanking().size());
        assertEquals(0L, result.getCustomerRanking().get(0).getContractCount());
        assertEquals(BigDecimal.ZERO, result.getCustomerRanking().get(0).getActiveAmount());
        verify(dataScopeSupport).applyListScope(query, "ct", PERMISSION);
        verify(analysisMapper).selectContractSummary(query, COMPANY_ID);
        verify(analysisMapper).countContractChanges(query, COMPANY_ID);
        verify(analysisMapper).selectContractStatusDistribution(query, COMPANY_ID);
        verify(analysisMapper).selectContractCustomerRanking(query, COMPANY_ID);
    }

    @Test
    void contractReturnsSafeEmptyStructureWhenMapperReturnsNull()
    {
        CrmAnalysisDtos.ContractQuery query = new CrmAnalysisDtos.ContractQuery();
        when(analysisMapper.selectContractSummary(query, COMPANY_ID)).thenReturn(null);
        when(analysisMapper.selectContractStatusDistribution(query, COMPANY_ID)).thenReturn(null);
        when(analysisMapper.selectContractCustomerRanking(query, COMPANY_ID)).thenReturn(null);

        CrmAnalysisContractVO result = service.contract(query);

        assertNotNull(result);
        assertEquals(0L, result.getContractCount());
        assertEquals(BigDecimal.ZERO, result.getTotalAmount());
        assertEquals(BigDecimal.ZERO, result.getActiveContractAmount());
        assertEquals(0L, result.getChangeCount());
        assertNotNull(result.getStatusDistribution());
        assertTrue(result.getStatusDistribution().isEmpty());
        assertNotNull(result.getCustomerRanking());
        assertTrue(result.getCustomerRanking().isEmpty());
        verify(dataScopeSupport).applyListScope(query, "ct", PERMISSION);
    }

    // ---------- receivable ----------

    @Test
    void receivablePassesTodayScopesAndMergesPlanWithPayments()
    {
        CrmAnalysisDtos.ReceivableQuery query = new CrmAnalysisDtos.ReceivableQuery();
        query.setBeginDate(LocalDate.of(2026, 1, 1));
        query.setEndDate(LocalDate.of(2026, 12, 31));

        CrmAnalysisReceivableRowVO planCustomer = new CrmAnalysisReceivableRowVO();
        planCustomer.setCustomerId(1L);
        planCustomer.setCustomerName("客户A");
        planCustomer.setPlanAmount(new BigDecimal("100.00"));
        planCustomer.setOverdueAmount(new BigDecimal("30.00"));
        when(analysisMapper.selectReceivablePlanByCustomer(eq(query), eq(COMPANY_ID), any(LocalDate.class)))
                .thenReturn(List.of(planCustomer));

        CrmAnalysisReceivableRowVO payCustomer = new CrmAnalysisReceivableRowVO();
        payCustomer.setCustomerId(1L);
        payCustomer.setCustomerName("客户A");
        payCustomer.setDeclaredPaymentAmount(new BigDecimal("50.00"));
        payCustomer.setConfirmedPaymentAmount(new BigDecimal("40.00"));
        CrmAnalysisReceivableRowVO payOnlyCustomer = new CrmAnalysisReceivableRowVO();
        payOnlyCustomer.setCustomerId(2L);
        payOnlyCustomer.setCustomerName("客户B");
        payOnlyCustomer.setDeclaredPaymentAmount(new BigDecimal("20.00"));
        payOnlyCustomer.setConfirmedPaymentAmount(new BigDecimal("10.00"));
        when(analysisMapper.selectPaymentByCustomer(query, COMPANY_ID))
                .thenReturn(List.of(payCustomer, payOnlyCustomer));

        CrmAnalysisReceivableRowVO planMonth = new CrmAnalysisReceivableRowVO();
        planMonth.setMonth("2026-11");
        planMonth.setPlanAmount(new BigDecimal("100.00"));
        planMonth.setOverdueAmount(new BigDecimal("30.00"));
        when(analysisMapper.selectReceivablePlanByMonth(eq(query), eq(COMPANY_ID), any(LocalDate.class)))
                .thenReturn(List.of(planMonth));

        CrmAnalysisReceivableRowVO payMonth = new CrmAnalysisReceivableRowVO();
        payMonth.setMonth("2026-12");
        payMonth.setDeclaredPaymentAmount(new BigDecimal("70.00"));
        payMonth.setConfirmedPaymentAmount(new BigDecimal("50.00"));
        when(analysisMapper.selectPaymentByMonth(query, COMPANY_ID)).thenReturn(List.of(payMonth));

        CrmAnalysisReceivableVO result = service.receivable(query);

        assertNotNull(result);
        assertEquals(new BigDecimal("100.00"), result.getPlanAmount());
        assertEquals(new BigDecimal("30.00"), result.getOverdueAmount());
        assertEquals(new BigDecimal("70.00"), result.getDeclaredPaymentAmount());
        assertEquals(new BigDecimal("50.00"), result.getConfirmedPaymentAmount());
        assertEquals(2, result.getByCustomer().size());
        CrmAnalysisReceivableRowVO mergedA = result.getByCustomer().get(0);
        assertEquals(1L, mergedA.getCustomerId());
        assertEquals(new BigDecimal("100.00"), mergedA.getPlanAmount());
        assertEquals(new BigDecimal("30.00"), mergedA.getOverdueAmount());
        assertEquals(new BigDecimal("50.00"), mergedA.getDeclaredPaymentAmount());
        assertEquals(new BigDecimal("40.00"), mergedA.getConfirmedPaymentAmount());
        assertEquals(2L, result.getByCustomer().get(1).getCustomerId());
        assertEquals(2, result.getByMonth().size());
        assertEquals("2026-11", result.getByMonth().get(0).getMonth());
        assertEquals("2026-12", result.getByMonth().get(1).getMonth());
        assertEquals(new BigDecimal("100.00"), result.getByMonth().get(0).getPlanAmount());
        assertEquals(new BigDecimal("70.00"), result.getByMonth().get(1).getDeclaredPaymentAmount());

        verify(dataScopeSupport).applyListScope(query, "c", PERMISSION);
        ArgumentCaptor<LocalDate> todayCaptor = ArgumentCaptor.forClass(LocalDate.class);
        verify(analysisMapper).selectReceivablePlanByCustomer(eq(query), eq(COMPANY_ID), todayCaptor.capture());
        verify(analysisMapper).selectReceivablePlanByMonth(eq(query), eq(COMPANY_ID), todayCaptor.capture());
        verify(analysisMapper).selectPaymentByCustomer(query, COMPANY_ID);
        verify(analysisMapper).selectPaymentByMonth(query, COMPANY_ID);
        List<LocalDate> passedToday = todayCaptor.getAllValues();
        assertEquals(2, passedToday.size());
        assertEquals(LocalDate.now(), passedToday.get(0));
        assertEquals(LocalDate.now(), passedToday.get(1));
    }

    @Test
    void receivableReturnsSafeEmptyStructureWhenMapperReturnsNull()
    {
        CrmAnalysisDtos.ReceivableQuery query = new CrmAnalysisDtos.ReceivableQuery();
        when(analysisMapper.selectReceivablePlanByCustomer(eq(query), eq(COMPANY_ID), any(LocalDate.class)))
                .thenReturn(null);
        when(analysisMapper.selectPaymentByCustomer(query, COMPANY_ID)).thenReturn(null);
        when(analysisMapper.selectReceivablePlanByMonth(eq(query), eq(COMPANY_ID), any(LocalDate.class)))
                .thenReturn(null);
        when(analysisMapper.selectPaymentByMonth(query, COMPANY_ID)).thenReturn(null);

        CrmAnalysisReceivableVO result = service.receivable(query);

        assertNotNull(result);
        assertEquals(BigDecimal.ZERO, result.getPlanAmount());
        assertEquals(BigDecimal.ZERO, result.getOverdueAmount());
        assertEquals(BigDecimal.ZERO, result.getDeclaredPaymentAmount());
        assertEquals(BigDecimal.ZERO, result.getConfirmedPaymentAmount());
        assertNotNull(result.getByCustomer());
        assertTrue(result.getByCustomer().isEmpty());
        assertNotNull(result.getByMonth());
        assertTrue(result.getByMonth().isEmpty());
        verify(dataScopeSupport).applyListScope(query, "c", PERMISSION);
    }

    // ---------- invoice ----------

    @Test
    void invoiceAssemblesSummaryAndDistributions()
    {
        CrmAnalysisDtos.InvoiceQuery query = new CrmAnalysisDtos.InvoiceQuery();
        query.setApplicationStatus("APPROVED");

        CrmAnalysisInvoiceVO summary = new CrmAnalysisInvoiceVO();
        summary.setApplicationCount(5L);
        summary.setApplicationAmount(new BigDecimal("500.00"));
        summary.setApprovedCount(null);
        when(analysisMapper.selectInvoiceSummary(query, COMPANY_ID)).thenReturn(summary);

        CrmAnalysisDistributionVO status = new CrmAnalysisDistributionVO();
        status.setCode("APPROVED");
        status.setCount(5L);
        when(analysisMapper.selectInvoiceStatusDistribution(query, COMPANY_ID)).thenReturn(List.of(status));

        CrmAnalysisDistributionVO erpStatus = new CrmAnalysisDistributionVO();
        erpStatus.setCode("ISSUED");
        erpStatus.setCount(3L);
        erpStatus.setAmount(new BigDecimal("300.00"));
        when(analysisMapper.selectInvoiceErpStatusDistribution(query, COMPANY_ID)).thenReturn(List.of(erpStatus));

        CrmAnalysisInvoiceVO result = service.invoice(query);

        assertNotNull(result);
        assertEquals(5L, result.getApplicationCount());
        assertEquals(new BigDecimal("500.00"), result.getApplicationAmount());
        assertEquals(0L, result.getApprovedCount());
        assertEquals(BigDecimal.ZERO, result.getApprovedAmount());
        assertEquals(1, result.getApplicationStatusDistribution().size());
        assertEquals("APPROVED", result.getApplicationStatusDistribution().get(0).getCode());
        assertEquals(1, result.getErpStatusDistribution().size());
        assertEquals("ISSUED", result.getErpStatusDistribution().get(0).getCode());
        verify(dataScopeSupport).applyListScope(query, "c", PERMISSION);
        verify(analysisMapper).selectInvoiceSummary(query, COMPANY_ID);
        verify(analysisMapper).selectInvoiceStatusDistribution(query, COMPANY_ID);
        verify(analysisMapper).selectInvoiceErpStatusDistribution(query, COMPANY_ID);
    }

    @Test
    void invoiceReturnsSafeEmptyStructureWhenMapperReturnsNull()
    {
        CrmAnalysisDtos.InvoiceQuery query = new CrmAnalysisDtos.InvoiceQuery();
        when(analysisMapper.selectInvoiceSummary(query, COMPANY_ID)).thenReturn(null);
        when(analysisMapper.selectInvoiceStatusDistribution(query, COMPANY_ID)).thenReturn(null);
        when(analysisMapper.selectInvoiceErpStatusDistribution(query, COMPANY_ID)).thenReturn(null);

        CrmAnalysisInvoiceVO result = service.invoice(query);

        assertNotNull(result);
        assertEquals(0L, result.getApplicationCount());
        assertEquals(BigDecimal.ZERO, result.getApplicationAmount());
        assertEquals(0L, result.getApprovedCount());
        assertEquals(0L, result.getErpInvoiceCount());
        assertEquals(BigDecimal.ZERO, result.getErpInvoiceAmount());
        assertTrue(result.getApplicationStatusDistribution().isEmpty());
        assertTrue(result.getErpStatusDistribution().isEmpty());
        verify(dataScopeSupport).applyListScope(query, "c", PERMISSION);
    }

    // ---------- service ----------

    @Test
    void serviceAssemblesSummaryAndAllDistributions()
    {
        CrmAnalysisDtos.ServiceQuery query = new CrmAnalysisDtos.ServiceQuery();
        query.setTicketStatus("CLOSED");

        CrmAnalysisServiceVO summary = new CrmAnalysisServiceVO();
        summary.setTicketCount(6L);
        summary.setOpenTicketCount(1L);
        summary.setClosedCount(5L);
        summary.setAvgSatisfactionScore(null);
        when(analysisMapper.selectServiceSummary(query, COMPANY_ID)).thenReturn(summary);

        when(analysisMapper.selectServiceStatusDistribution(query, COMPANY_ID))
                .thenReturn(List.of(distribution("CLOSED", 5L)));
        when(analysisMapper.selectServiceTypeDistribution(query, COMPANY_ID))
                .thenReturn(List.of(distribution("QUALITY", 2L)));
        when(analysisMapper.selectServiceCategoryDistribution(query, COMPANY_ID))
                .thenReturn(List.of(distribution("UNKNOWN", 1L)));
        when(analysisMapper.selectServiceSatisfactionDistribution(query, COMPANY_ID))
                .thenReturn(List.of(distribution("SATISFIED", 3L)));

        CrmAnalysisServiceVO result = service.service(query);

        assertNotNull(result);
        assertEquals(6L, result.getTicketCount());
        assertEquals(1L, result.getOpenTicketCount());
        assertEquals(5L, result.getClosedCount());
        assertEquals(0L, result.getQualityIssueCount());
        assertEquals(BigDecimal.ZERO, result.getAvgSatisfactionScore());
        assertEquals(1, result.getStatusDistribution().size());
        assertEquals("CLOSED", result.getStatusDistribution().get(0).getCode());
        assertEquals(1, result.getTicketTypeDistribution().size());
        assertEquals("QUALITY", result.getTicketTypeDistribution().get(0).getCode());
        assertEquals(1, result.getProblemCategoryDistribution().size());
        assertEquals("UNKNOWN", result.getProblemCategoryDistribution().get(0).getCode());
        assertEquals(1, result.getSatisfactionDistribution().size());
        assertEquals("SATISFIED", result.getSatisfactionDistribution().get(0).getCode());
        verify(dataScopeSupport).applyListScope(query, "st", PERMISSION);
        verify(analysisMapper).selectServiceSummary(query, COMPANY_ID);
        verify(analysisMapper).selectServiceStatusDistribution(query, COMPANY_ID);
        verify(analysisMapper).selectServiceTypeDistribution(query, COMPANY_ID);
        verify(analysisMapper).selectServiceCategoryDistribution(query, COMPANY_ID);
        verify(analysisMapper).selectServiceSatisfactionDistribution(query, COMPANY_ID);
    }

    @Test
    void serviceReturnsSafeEmptyStructureWhenMapperReturnsNull()
    {
        CrmAnalysisDtos.ServiceQuery query = new CrmAnalysisDtos.ServiceQuery();
        when(analysisMapper.selectServiceSummary(query, COMPANY_ID)).thenReturn(null);
        when(analysisMapper.selectServiceStatusDistribution(query, COMPANY_ID)).thenReturn(null);
        when(analysisMapper.selectServiceTypeDistribution(query, COMPANY_ID)).thenReturn(null);
        when(analysisMapper.selectServiceCategoryDistribution(query, COMPANY_ID)).thenReturn(null);
        when(analysisMapper.selectServiceSatisfactionDistribution(query, COMPANY_ID)).thenReturn(null);

        CrmAnalysisServiceVO result = service.service(query);

        assertNotNull(result);
        assertEquals(0L, result.getTicketCount());
        assertEquals(0L, result.getOpenTicketCount());
        assertEquals(0L, result.getClosedCount());
        assertEquals(0L, result.getQualityIssueCount());
        assertEquals(0L, result.getFeedbackCount());
        assertEquals(BigDecimal.ZERO, result.getAvgSatisfactionScore());
        assertTrue(result.getStatusDistribution().isEmpty());
        assertTrue(result.getTicketTypeDistribution().isEmpty());
        assertTrue(result.getProblemCategoryDistribution().isEmpty());
        assertTrue(result.getSatisfactionDistribution().isEmpty());
        verify(dataScopeSupport).applyListScope(query, "st", PERMISSION);
    }

    // ---------- common validation / null query / scope ----------

    @Test
    void invalidDateRangeThrowsServiceExceptionForAllEndpoints()
    {
        LocalDate begin = LocalDate.of(2026, 12, 31);
        LocalDate end = LocalDate.of(2026, 12, 1);

        CrmAnalysisDtos.AnalysisQuery overviewQuery = new CrmAnalysisDtos.AnalysisQuery();
        overviewQuery.setBeginDate(begin);
        overviewQuery.setEndDate(end);
        assertThrows(ServiceException.class, () -> service.overview(overviewQuery));

        CrmAnalysisDtos.CustomerQuery customerQuery = new CrmAnalysisDtos.CustomerQuery();
        customerQuery.setBeginDate(begin);
        customerQuery.setEndDate(end);
        assertThrows(ServiceException.class,
                () -> service.customerPage(new Page<CrmAnalysisCustomerVO>(1, 10), customerQuery));

        CrmAnalysisDtos.SalesQuery salesQuery = new CrmAnalysisDtos.SalesQuery();
        salesQuery.setBeginDate(begin);
        salesQuery.setEndDate(end);
        assertThrows(ServiceException.class, () -> service.sales(salesQuery));

        CrmAnalysisDtos.ContractQuery contractQuery = new CrmAnalysisDtos.ContractQuery();
        contractQuery.setBeginDate(begin);
        contractQuery.setEndDate(end);
        assertThrows(ServiceException.class, () -> service.contract(contractQuery));

        CrmAnalysisDtos.ReceivableQuery receivableQuery = new CrmAnalysisDtos.ReceivableQuery();
        receivableQuery.setBeginDate(begin);
        receivableQuery.setEndDate(end);
        assertThrows(ServiceException.class, () -> service.receivable(receivableQuery));

        CrmAnalysisDtos.InvoiceQuery invoiceQuery = new CrmAnalysisDtos.InvoiceQuery();
        invoiceQuery.setBeginDate(begin);
        invoiceQuery.setEndDate(end);
        assertThrows(ServiceException.class, () -> service.invoice(invoiceQuery));

        CrmAnalysisDtos.ServiceQuery serviceQuery = new CrmAnalysisDtos.ServiceQuery();
        serviceQuery.setBeginDate(begin);
        serviceQuery.setEndDate(end);
        assertThrows(ServiceException.class, () -> service.service(serviceQuery));

        verifyNoInteractions(analysisMapper);
        verifyNoInteractions(dataScopeSupport);
    }

    @Test
    void nullQueriesDoNotInvokeScopeSupportAndUseFailClosedScope()
    {
        service.overview(null);
        service.customerPage(new Page<>(1, 10), null);
        service.sales(null);
        service.contract(null);
        service.receivable(null);
        service.invoice(null);
        service.service(null);

        verify(dataScopeSupport, never()).applyListScope(any(), anyString(), anyString());

        ArgumentCaptor<CrmAnalysisDtos.AnalysisQuery> overviewCaptor = ArgumentCaptor
                .forClass(CrmAnalysisDtos.AnalysisQuery.class);
        verify(analysisMapper).selectOverview(overviewCaptor.capture(), eq(COMPANY_ID), any(LocalDate.class));
        assertEquals(" AND 1 = 0", overviewCaptor.getValue().getParams().get("dataScope"));

        ArgumentCaptor<CrmAnalysisDtos.CustomerQuery> customerCaptor = ArgumentCaptor
                .forClass(CrmAnalysisDtos.CustomerQuery.class);
        verify(analysisMapper).selectCustomerPage(any(), customerCaptor.capture(), eq(COMPANY_ID),
                any(LocalDate.class));
        assertEquals(" AND 1 = 0", customerCaptor.getValue().getParams().get("dataScope"));

        ArgumentCaptor<CrmAnalysisDtos.SalesQuery> salesCaptor = ArgumentCaptor
                .forClass(CrmAnalysisDtos.SalesQuery.class);
        verify(analysisMapper).selectQuoteSalesGroup(salesCaptor.capture(), eq("MONTH"), eq(COMPANY_ID));
        assertEquals(" AND 1 = 0", salesCaptor.getValue().getParams().get("dataScope"));

        ArgumentCaptor<CrmAnalysisDtos.ContractQuery> contractCaptor = ArgumentCaptor
                .forClass(CrmAnalysisDtos.ContractQuery.class);
        verify(analysisMapper).selectContractSummary(contractCaptor.capture(), eq(COMPANY_ID));
        assertEquals(" AND 1 = 0", contractCaptor.getValue().getParams().get("dataScope"));

        ArgumentCaptor<CrmAnalysisDtos.ReceivableQuery> receivableCaptor = ArgumentCaptor
                .forClass(CrmAnalysisDtos.ReceivableQuery.class);
        verify(analysisMapper).selectReceivablePlanByCustomer(receivableCaptor.capture(), eq(COMPANY_ID),
                any(LocalDate.class));
        assertEquals(" AND 1 = 0", receivableCaptor.getValue().getParams().get("dataScope"));

        ArgumentCaptor<CrmAnalysisDtos.InvoiceQuery> invoiceCaptor = ArgumentCaptor
                .forClass(CrmAnalysisDtos.InvoiceQuery.class);
        verify(analysisMapper).selectInvoiceSummary(invoiceCaptor.capture(), eq(COMPANY_ID));
        assertEquals(" AND 1 = 0", invoiceCaptor.getValue().getParams().get("dataScope"));

        ArgumentCaptor<CrmAnalysisDtos.ServiceQuery> serviceCaptor = ArgumentCaptor
                .forClass(CrmAnalysisDtos.ServiceQuery.class);
        verify(analysisMapper).selectServiceSummary(serviceCaptor.capture(), eq(COMPANY_ID));
        assertEquals(" AND 1 = 0", serviceCaptor.getValue().getParams().get("dataScope"));
    }

    private CrmAnalysisSalesGroupVO quoteGroup(String key, String name, long quoteCount, long confirmedCount,
            String confirmedAmount)
    {
        CrmAnalysisSalesGroupVO group = new CrmAnalysisSalesGroupVO();
        group.setGroupKey(key);
        group.setGroupName(name);
        group.setQuoteCount(quoteCount);
        group.setConfirmedQuoteCount(confirmedCount);
        group.setConfirmedQuoteAmount(new BigDecimal(confirmedAmount));
        return group;
    }

    private CrmAnalysisSalesGroupVO contractGroup(String key, String name, long contractCount, String contractAmount)
    {
        CrmAnalysisSalesGroupVO group = new CrmAnalysisSalesGroupVO();
        group.setGroupKey(key);
        group.setGroupName(name);
        group.setContractCount(contractCount);
        group.setContractAmount(new BigDecimal(contractAmount));
        return group;
    }

    private CrmAnalysisDistributionVO distribution(String code, long count)
    {
        CrmAnalysisDistributionVO row = new CrmAnalysisDistributionVO();
        row.setCode(code);
        row.setCount(count);
        return row;
    }
}
