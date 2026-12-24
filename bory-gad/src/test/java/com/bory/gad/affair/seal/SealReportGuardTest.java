package com.bory.gad.affair.seal;

import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.Affair2BGuardTestBase;
import com.bory.gad.affair.Affair2BTestSupport;
import com.bory.gad.affair.seal.constants.SealApplicationConstants;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.domain.SealApplication;
import com.bory.gad.affair.seal.domain.SealApplicationDetail;
import com.bory.gad.affair.seal.domain.SealUsageRecord;
import com.bory.gad.affair.seal.dto.SealReportQuery;
import com.bory.gad.affair.seal.mapper.SealApplicationDetailMapper;
import com.bory.gad.affair.seal.mapper.SealApplicationMapper;
import com.bory.gad.affair.seal.mapper.SealMapper;
import com.bory.gad.affair.seal.mapper.SealUsageRecordMapper;
import com.bory.gad.affair.seal.service.impl.SealReportServiceImpl;
import com.bory.gad.affair.seal.support.SealFileSupport;
import com.bory.gad.affair.seal.vo.SealApplicationReportVO;
import com.bory.gad.affair.seal.vo.SealContractReportVO;
import com.bory.gad.affair.seal.vo.SealExpiryWarningVO;
import com.bory.gad.affair.seal.vo.SealUsageReportVO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * SEAL-01..07 报表守卫：币种隔离汇总、到期预警状态判定、申请状态零补齐、使用统计分组与查询校验。
 */
class SealReportGuardTest extends Affair2BGuardTestBase {

    private SealMapper sealMapper;

    private SealApplicationMapper applicationMapper;

    private SealApplicationDetailMapper detailMapper;

    private SealUsageRecordMapper usageMapper;

    private SealFileSupport fileSupport;

    private SealReportServiceImpl service;

    @BeforeAll
    static void initTables() {
        Affair2BTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        sealMapper = mock(SealMapper.class);
        applicationMapper = mock(SealApplicationMapper.class);
        detailMapper = mock(SealApplicationDetailMapper.class);
        usageMapper = mock(SealUsageRecordMapper.class);
        fileSupport = mock(SealFileSupport.class);
        service = new SealReportServiceImpl(sealMapper, applicationMapper, detailMapper, usageMapper, fileSupport);
    }

    private Seal seal(long id) {
        Seal seal = new Seal();
        seal.setId(id);
        seal.setSealCode("ADM-SEAL-000001");
        seal.setSealName("公司公章");
        seal.setSealType("COMPANY");
        seal.setSealStatus("ACTIVE");
        return seal;
    }

    private SealApplication app(long id, String status, Long departmentId) {
        SealApplication app = new SealApplication();
        app.setId(id);
        app.setApplicationNo("ADM-SA-" + id);
        app.setSealId(50L);
        app.setDepartmentId(departmentId);
        app.setApplicationStatus(status);
        return app;
    }

    private SealApplicationDetail detail(long id, long appId, String currency, String type, String amount,
                                         LocalDate expiry) {
        SealApplicationDetail d = new SealApplicationDetail();
        d.setId(id);
        d.setApplicationId(appId);
        d.setCounterpartyName("甲方公司");
        d.setDocumentType(type);
        d.setDocumentAmount(new BigDecimal(amount));
        d.setCurrencyCode(currency);
        d.setStartDate(LocalDate.of(2026, 1, 1));
        d.setContractTerm(1);
        d.setContractTermUnit("YEAR");
        d.setExpiryDate(expiry);
        d.setExpiryManualFlag(0);
        return d;
    }

    @Test
    void contractReport_neverMixesCurrencies() {
        when(applicationMapper.selectList(any())).thenReturn(Arrays.asList(
                app(1L, SealApplicationConstants.APP_PENDING_USE, 30L),
                app(2L, SealApplicationConstants.APP_COMPLETED, 30L)));
        when(detailMapper.selectList(any())).thenReturn(Arrays.asList(
                detail(11L, 1L, "USD", "采购合同", "100.50", LocalDate.of(2027, 1, 1)),
                detail(12L, 2L, "USD", "采购合同", "200.00", LocalDate.of(2027, 1, 1)),
                detail(13L, 1L, "CNY", "采购合同", "1000.00", LocalDate.of(2027, 1, 1))));
        List<SealContractReportVO> result = service.contractReport(new SealReportQuery());
        Map<String, SealContractReportVO> byKey = result.stream()
                .collect(Collectors.toMap(vo -> vo.getCurrencyCode() + "|" + vo.getDocumentType(), vo -> vo));
        assertEquals(2, result.size());
        assertEquals(2L, byKey.get("USD|采购合同").getContractCount());
        assertEquals("300.50", byKey.get("USD|采购合同").getTotalAmount());
        assertEquals(1L, byKey.get("CNY|采购合同").getContractCount());
        assertEquals("1000.00", byKey.get("CNY|采购合同").getTotalAmount());
        assertEquals(SealApplicationConstants.COMPANY_KEY_CURRENT, result.get(0).getCompanyKey());
        assertEquals(SealApplicationConstants.COMPANY_NAME_CURRENT, result.get(0).getCompanyName());
    }

    @Test
    void expiryWarningReport_classifiesExpiredAndUpcomingAndSkipsFar() {
        when(applicationMapper.selectList(any())).thenReturn(
                Collections.singletonList(app(1L, SealApplicationConstants.APP_IN_USE, 30L)));
        when(sealMapper.selectBatchIds(any())).thenReturn(Collections.singletonList(seal(50L)));
        when(detailMapper.selectList(any())).thenReturn(Arrays.asList(
                detail(11L, 1L, "USD", "采购合同", "100.00", LocalDate.of(2026, 12, 10)),
                detail(12L, 1L, "USD", "采购合同", "200.00", LocalDate.of(2026, 12, 31)),
                detail(13L, 1L, "USD", "采购合同", "300.00", LocalDate.of(2027, 6, 1))));
        SealReportQuery query = new SealReportQuery();
        query.setAsOfDate(LocalDate.of(2026, 12, 20));
        query.setWarningDays(15);
        List<SealExpiryWarningVO> result = service.expiryWarningReport(query);
        assertEquals(2, result.size());
        assertEquals("EXPIRED", result.get(0).getExpiryState());
        assertEquals("2026-12-10", result.get(0).getExpiryDate());
        assertEquals(-10L, result.get(0).getDaysToExpiry());
        assertEquals("UPCOMING", result.get(1).getExpiryState());
        assertEquals("2026-12-31", result.get(1).getExpiryDate());
        assertEquals(11L, result.get(1).getDaysToExpiry());
        assertEquals("ADM-SEAL-000001", result.get(1).getSealCode());
        assertEquals("ADM-SA-1", result.get(1).getApplicationNo());
    }

    @Test
    void expiryWarningReport_rejectsOutOfRangeWarningDays() {
        SealReportQuery tooSmall = new SealReportQuery();
        tooSmall.setWarningDays(0);
        ServiceException exSmall = assertThrows(ServiceException.class,
                () -> service.expiryWarningReport(tooSmall));
        assertTrue(exSmall.getMessage().contains("到期预警天数需在 1~365 之间"));
        SealReportQuery tooLarge = new SealReportQuery();
        tooLarge.setWarningDays(366);
        ServiceException exLarge = assertThrows(ServiceException.class,
                () -> service.expiryWarningReport(tooLarge));
        assertTrue(exLarge.getMessage().contains("到期预警天数需在 1~365 之间"));
    }

    @Test
    void applicationReport_fillsAllStatusesWithZeroCounts() {
        when(applicationMapper.selectList(any())).thenReturn(Arrays.asList(
                app(1L, SealApplicationConstants.APP_DRAFT, 30L),
                app(2L, SealApplicationConstants.APP_COMPLETED, 30L),
                app(3L, SealApplicationConstants.APP_COMPLETED, 30L)));
        List<SealApplicationReportVO> result = service.applicationReport(null);
        assertEquals(5, result.size());
        Map<String, Long> counts = result.stream()
                .collect(Collectors.toMap(SealApplicationReportVO::getApplicationStatus,
                        SealApplicationReportVO::getCount));
        assertEquals(1L, counts.get(SealApplicationConstants.APP_DRAFT));
        assertEquals(0L, counts.get(SealApplicationConstants.APP_PENDING_USE));
        assertEquals(0L, counts.get(SealApplicationConstants.APP_IN_USE));
        assertEquals(2L, counts.get(SealApplicationConstants.APP_COMPLETED));
        assertEquals(0L, counts.get(SealApplicationConstants.APP_CANCELLED));
    }

    @Test
    void usageReport_groupsBySealMonthDepartmentAndSummarizesDocuments() {
        SealUsageRecord u1 = new SealUsageRecord();
        u1.setId(1L);
        u1.setApplicationId(1L);
        u1.setSealId(50L);
        u1.setUsageTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        u1.setUsageStatus(SealApplicationConstants.USAGE_COMPLETED);
        u1.setActualDocumentCount(2);
        SealUsageRecord u2 = new SealUsageRecord();
        u2.setId(2L);
        u2.setApplicationId(2L);
        u2.setSealId(50L);
        u2.setUsageTime(LocalDateTime.of(2026, 12, 15, 14, 0));
        u2.setUsageStatus(SealApplicationConstants.USAGE_IN_PROGRESS);
        u2.setActualDocumentCount(3);
        when(usageMapper.selectList(any())).thenReturn(Arrays.asList(u1, u2));
        when(applicationMapper.selectBatchIds(any())).thenReturn(Arrays.asList(
                app(1L, SealApplicationConstants.APP_COMPLETED, 30L),
                app(2L, SealApplicationConstants.APP_IN_USE, 30L)));
        when(sealMapper.selectBatchIds(any())).thenReturn(Collections.singletonList(seal(50L)));

        List<SealUsageReportVO> result = service.usageReport(new SealReportQuery());
        assertEquals(1, result.size());
        SealUsageReportVO row = result.get(0);
        assertEquals("2026-12", row.getMonth());
        assertEquals("50", row.getSealId());
        assertEquals("30", row.getDepartmentId());
        assertEquals(2L, row.getUsageCount());
        assertEquals(5L, row.getTotalDocumentCount());
        assertEquals("ADM-SEAL-000001", row.getSealCode());

        SealReportQuery byDept = new SealReportQuery();
        byDept.setDepartmentId(40L);
        assertTrue(service.usageReport(byDept).isEmpty());
    }

    @Test
    void archiveReport_groupsByTypeAndStatus() {
        Seal active = seal(1L);
        Seal disabled = seal(2L);
        disabled.setSealStatus("DISABLED");
        disabled.setSealType("FINANCE");
        when(sealMapper.selectList(any())).thenReturn(Arrays.asList(active, disabled));
        var result = service.archiveReport(new SealReportQuery());
        assertEquals(2, result.size());
        assertEquals("ACTIVE", result.get(0).getSealStatus());
        assertEquals(1L, result.get(0).getCount());
        assertEquals("DISABLED", result.get(1).getSealStatus());
        assertEquals("FINANCE", result.get(1).getSealType());
        assertEquals(1L, result.get(1).getCount());
    }

    @Test
    void queryValidation_rejectsInvertedDateRange() {
        SealReportQuery query = new SealReportQuery();
        query.setFromDate(LocalDate.of(2026, 12, 31));
        query.setToDate(LocalDate.of(2026, 12, 1));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.contractReport(query));
        assertTrue(ex.getMessage().contains("统计起始日期不能晚于结束日期"));
    }
}
