package com.bory.gad.report.governance;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.catalog.domain.ReportDataset;
import com.bory.gad.report.catalog.mapper.ReportDatasetMapper;
import com.bory.gad.report.governance.constants.ReportGovernanceConstants;
import com.bory.gad.report.governance.domain.ReportDataQualityCheck;
import com.bory.gad.report.governance.dto.ReportDataQualityCheckQuery;
import com.bory.gad.report.governance.dto.ReportDataQualityCheckRecordRequest;
import com.bory.gad.report.governance.mapper.ReportDataQualityCheckMapper;
import com.bory.gad.report.governance.service.impl.ReportDataQualityCheckServiceImpl;
import com.bory.gad.report.governance.service.impl.ReportDataQualityCheckTxService;
import com.bory.gad.report.governance.vo.ReportDataQualityCheckVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表数据质量检查记录守卫（GAD-11 批次9C）：
 * check_no 走 GAD_REPORT_QUALITY_CHECK 系统发号；定位来源业务域与异常类型（COMPLETENESS/CONSISTENCY/DUPLICATE/AMOUNT/REFERENCE）；
 * 结果 PASS/WARNING/FAILED；数据集若填须存在且公司范围一致；只登记检查记录，不回写源业务数据；
 * 公司隔离、幂等记录、不物理删除。
 */
class ReportDataQualityCheckGuardTest extends ReportGovernanceGuardTestBase {

    private static final String BIZ = ReportGovernanceConstants.BIZ_DATA_QUALITY_CHECK;

    private ReportDataQualityCheckMapper checkMapper;
    private ReportDatasetMapper datasetMapper;
    private BusinessNumberGenerator numberGenerator;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportDataQualityCheckServiceImpl service;

    @BeforeEach
    void setUp() {
        checkMapper = mock(ReportDataQualityCheckMapper.class);
        datasetMapper = mock(ReportDatasetMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ReportDataQualityCheckTxService tx = new ReportDataQualityCheckTxService(checkMapper,
                numberGenerator, auditTrail, idempotencyGuard);
        service = new ReportDataQualityCheckServiceImpl(tx, checkMapper, datasetMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(numberGenerator.next(eq(ReportGovernanceConstants.NUMBER_QUALITY_CHECK), isNull()))
                .thenReturn("GAD-RCHK000001");
        when(checkMapper.selectCount(any())).thenReturn(0L);
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    private static ReportDataset dataset(Long companyId) {
        ReportDataset dataset = new ReportDataset();
        dataset.setId(4001L);
        dataset.setCompanyId(companyId);
        return dataset;
    }

    private static ReportDataQualityCheckRecordRequest recordRequest() {
        ReportDataQualityCheckRecordRequest request = new ReportDataQualityCheckRecordRequest();
        request.setCompanyId(1L);
        request.setSourceDomain("gad_expense");
        request.setCheckType("completeness");
        request.setCheckDescription("2026-12 行政费用报表金额完整性检查");
        request.setExpectedValue("0");
        request.setActualValue("0");
        request.setCheckResult("pass");
        request.setCheckDetails("{\"missingFields\":[]}");
        return request;
    }

    private static ReportDataQualityCheck check(long id, Long companyId) {
        ReportDataQualityCheck check = new ReportDataQualityCheck();
        check.setId(id);
        check.setCompanyId(companyId);
        check.setCheckNo("GAD-RCHK000001");
        check.setSourceDomain("gad_expense");
        check.setCheckType("COMPLETENESS");
        check.setCheckDescription("完整性检查");
        check.setAffectedCount(0L);
        check.setCheckResult("PASS");
        check.setCheckedAt(LocalDateTime.of(2026, 12, 31, 10, 0));
        check.setCreatedAt(LocalDateTime.of(2026, 12, 31, 10, 0));
        return check;
    }

    private void stubInsertId(long id) {
        when(checkMapper.insert(any(ReportDataQualityCheck.class))).thenAnswer(invocation -> {
            ReportDataQualityCheck entity = invocation.getArgument(0);
            entity.setId(id);
            return 1;
        });
    }

    // ------------------------------------------------------------ 登记

    @Test
    void record_generatesCheckNoStoresSourceDomainAndAudits() {
        stubInsertId(9701L);
        String id = service.record(recordRequest(), "k");
        assertEquals("9701", id);
        ArgumentCaptor<ReportDataQualityCheck> captor =
                ArgumentCaptor.forClass(ReportDataQualityCheck.class);
        verify(checkMapper).insert(captor.capture());
        ReportDataQualityCheck saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-RCHK000001", saved.getCheckNo());
        assertEquals("gad_expense", saved.getSourceDomain());
        assertNull(saved.getDatasetId());
        assertEquals("COMPLETENESS", saved.getCheckType());
        assertEquals("2026-12 行政费用报表金额完整性检查", saved.getCheckDescription());
        assertEquals("0", saved.getExpectedValue());
        assertEquals("0", saved.getActualValue());
        assertEquals(0L, saved.getAffectedCount());
        assertEquals("PASS", saved.getCheckResult());
        assertEquals("{\"missingFields\":[]}", saved.getCheckDetails());
        assertNotNull(saved.getCheckedAt());
        assertNotNull(saved.getCreatedAt());
        verify(numberGenerator).next(ReportGovernanceConstants.NUMBER_QUALITY_CHECK, null);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9701L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("PASS"), eq(ReportGovernanceConstants.ACTION_RECORD),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9701L), eq(1L), eq(2L));
    }

    @Test
    void record_normalizesEnumsKeepsAffectedCountAndRequestedCheckedAt() {
        stubInsertId(9702L);
        ReportDataQualityCheckRecordRequest request = recordRequest();
        request.setCheckType("amount");
        request.setCheckResult("failed");
        request.setAffectedCount(12L);
        LocalDateTime fixed = LocalDateTime.of(2026, 12, 30, 9, 15);
        request.setCheckedAt(fixed);
        service.record(request, "k");
        ArgumentCaptor<ReportDataQualityCheck> captor =
                ArgumentCaptor.forClass(ReportDataQualityCheck.class);
        verify(checkMapper).insert(captor.capture());
        assertEquals("AMOUNT", captor.getValue().getCheckType());
        assertEquals("FAILED", captor.getValue().getCheckResult());
        assertEquals(12L, captor.getValue().getAffectedCount());
        assertEquals(fixed, captor.getValue().getCheckedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9702L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("FAILED"), eq(ReportGovernanceConstants.ACTION_RECORD),
                eq(operator), anyString());
    }

    @Test
    void record_requiresSourceDomainDescriptionTypeAndResult() {
        ReportDataQualityCheckRecordRequest noDomain = recordRequest();
        noDomain.setSourceDomain(" ");
        assertMessage("来源业务域不能为空", () -> service.record(noDomain, "k"));

        ReportDataQualityCheckRecordRequest longDomain = recordRequest();
        longDomain.setSourceDomain("D".repeat(33));
        assertMessage("来源业务域超长，最多 32 字符", () -> service.record(longDomain, "k"));

        ReportDataQualityCheckRecordRequest noDescription = recordRequest();
        noDescription.setCheckDescription(null);
        assertMessage("检查描述不能为空", () -> service.record(noDescription, "k"));

        ReportDataQualityCheckRecordRequest longDescription = recordRequest();
        longDescription.setCheckDescription("C".repeat(2001));
        assertMessage("检查描述超长，最多 2000 字符", () -> service.record(longDescription, "k"));
    }

    @Test
    void record_rejectsInvalidCheckTypeAndResult() {
        ReportDataQualityCheckRecordRequest badType = recordRequest();
        badType.setCheckType("TIMELINESS");
        assertMessage("检查类型不正确：TIMELINESS", () -> service.record(badType, "k"));

        ReportDataQualityCheckRecordRequest noType = recordRequest();
        noType.setCheckType(null);
        assertMessage("检查类型不能为空", () -> service.record(noType, "k"));

        ReportDataQualityCheckRecordRequest badResult = recordRequest();
        badResult.setCheckResult("ERROR");
        assertMessage("检查结果不正确：ERROR", () -> service.record(badResult, "k"));

        ReportDataQualityCheckRecordRequest noResult = recordRequest();
        noResult.setCheckResult(" ");
        assertMessage("检查结果不能为空", () -> service.record(noResult, "k"));
        verify(checkMapper, never()).insert(any(ReportDataQualityCheck.class));
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void record_validatesAffectedCountValuesAndJsonDetails() {
        ReportDataQualityCheckRecordRequest negative = recordRequest();
        negative.setAffectedCount(-1L);
        assertMessage("影响数量不能为负数", () -> service.record(negative, "k"));

        ReportDataQualityCheckRecordRequest longExpected = recordRequest();
        longExpected.setExpectedValue("E".repeat(501));
        assertMessage("预期值超长，最多 500 字符", () -> service.record(longExpected, "k"));

        ReportDataQualityCheckRecordRequest longActual = recordRequest();
        longActual.setActualValue("A".repeat(501));
        assertMessage("实际值超长，最多 500 字符", () -> service.record(longActual, "k"));

        ReportDataQualityCheckRecordRequest badJson = recordRequest();
        badJson.setCheckDetails("{bad");
        assertMessage("检查明细必须是合法的 JSON", () -> service.record(badJson, "k"));
    }

    @Test
    void record_validatesDatasetExistenceAndCompanyScope() {
        ReportDataQualityCheckRecordRequest withDataset = recordRequest();
        withDataset.setDatasetId(4001L);
        when(datasetMapper.selectById(4001L)).thenReturn(null);
        assertMessage("数据集不存在或无权访问", () -> service.record(withDataset, "k"));

        when(datasetMapper.selectById(4001L)).thenReturn(dataset(2L));
        assertMessage("数据集不存在或无权访问", () -> service.record(withDataset, "k"));

        when(datasetMapper.selectById(4001L)).thenReturn(dataset(null));
        stubInsertId(9703L);
        assertEquals("9703", service.record(withDataset, "k"));

        ReportDataQualityCheckRecordRequest badDataset = recordRequest();
        badDataset.setDatasetId(0L);
        assertMessage("数据集ID格式不正确", () -> service.record(badDataset, "k"));
    }

    @Test
    void record_groupLevelSkipsWritableAndAudit() {
        stubInsertId(9704L);
        ReportDataQualityCheckRecordRequest request = recordRequest();
        request.setCompanyId(null);
        request.setDatasetId(4001L);
        when(datasetMapper.selectById(4001L)).thenReturn(dataset(2L));
        assertEquals("9704", service.record(request, "k"));
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9704L), isNull(),
                eq(2L));

        ReportDataQualityCheckRecordRequest badCompany = recordRequest();
        badCompany.setCompanyId(0L);
        assertMessage("公司ID格式不正确", () -> service.record(badCompany, "k"));
    }

    @Test
    void record_rejectsDuplicateCheckNoFromPrecheckAndUniqueKey() {
        when(checkMapper.selectCount(any())).thenReturn(1L);
        assertMessage("数据质量检查编号已存在", () -> service.record(recordRequest(), "k"));
        verify(checkMapper, never()).insert(any(ReportDataQualityCheck.class));

        when(checkMapper.selectCount(any())).thenReturn(0L);
        when(checkMapper.insert(any(ReportDataQualityCheck.class)))
                .thenThrow(new DuplicateKeyException("uk_gad_report_data_quality_no"));
        assertMessage("数据质量检查编号已存在", () -> service.record(recordRequest(), "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
    }

    @Test
    void record_replaysIdempotentResultAndRequiresKey() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(22L);
        assertEquals("22", service.record(recordRequest(), "k"));
        verify(checkMapper, never()).insert(any(ReportDataQualityCheck.class));
        verify(numberGenerator, never()).next(anyString(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(idempotencyGuard.requireKey(null)).thenThrow(new ServiceException("幂等键不能为空"));
        assertMessage("幂等键不能为空", () -> service.record(recordRequest(), null));
    }

    @Test
    void txRecord_directCallDefaultsTimestampsAndSkipsGroupAudit() {
        ReportDataQualityCheck entity = new ReportDataQualityCheck();
        entity.setCompanyId(null);
        entity.setSourceDomain("gad_expense");
        entity.setCheckType("REFERENCE");
        entity.setCheckDescription("引用完整性检查");
        entity.setAffectedCount(2L);
        entity.setCheckResult("WARNING");
        when(checkMapper.insert(entity)).thenAnswer(invocation -> {
            entity.setId(9799L);
            return 1;
        });
        Long id = new ReportDataQualityCheckTxService(checkMapper, numberGenerator, auditTrail,
                idempotencyGuard).record(entity, "reason", operator, "k", "fp");
        assertEquals(9799L, id);
        assertEquals("GAD-RCHK000001", entity.getCheckNo());
        assertNotNull(entity.getCreatedAt());
        assertNotNull(entity.getCheckedAt());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 9799L, null, 2L);
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_enforcesCompanyIsolationAndAllowsGroupLevelRecords() {
        when(checkMapper.selectById(9801L)).thenReturn(check(9801L, 1L));
        ReportDataQualityCheckVO vo = service.detail(1L, 9801L);
        assertEquals("9801", vo.getId());
        assertEquals("GAD-RCHK000001", vo.getCheckNo());
        assertEquals("gad_expense", vo.getSourceDomain());
        assertMessage("数据质量检查记录不存在或无权访问", () -> service.detail(2L, 9801L));
        assertMessage("缺少公司ID", () -> service.detail(null, 9801L));
        assertMessage("检查记录ID不能为空", () -> service.detail(1L, 0L));

        when(checkMapper.selectById(9802L)).thenReturn(check(9802L, null));
        assertEquals("9802", service.detail(2L, 9802L).getId());
        when(checkMapper.selectById(9899L)).thenReturn(null);
        assertMessage("数据质量检查记录不存在或无权访问", () -> service.detail(1L, 9899L));
    }

    @Test
    void page_validatesFiltersTimeRangeAndMapsRecords() {
        ReportDataQualityCheckQuery query = new ReportDataQualityCheckQuery();
        assertMessage("缺少公司ID", () -> service.page(query));
        query.setCompanyId(1L);
        query.setSourceDomain("D".repeat(33));
        assertMessage("来源业务域超长，最多 32 字符", () -> service.page(query));
        query.setSourceDomain("gad_expense");
        query.setDatasetId(0L);
        assertMessage("数据集ID格式不正确", () -> service.page(query));
        query.setDatasetId(4001L);
        query.setCheckType("AMOUNT");
        query.setCheckResult("FAILED");
        query.setCheckedFrom(LocalDateTime.of(2026, 12, 31, 23, 0));
        query.setCheckedTo(LocalDateTime.of(2026, 12, 31, 0, 0));
        assertMessage("检查时间结束时间不能早于开始时间", () -> service.page(query));

        query.setCheckedTo(LocalDateTime.of(2026, 12, 31, 23, 59));
        query.setKeyword("RCHK");
        Page<ReportDataQualityCheck> page = new Page<>(1, 10);
        page.setRecords(List.of(check(9801L, 1L)));
        page.setTotal(1);
        when(checkMapper.selectPage(any(), any())).thenReturn(page);
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("9801", result.getRecords().get(0).getId());

        ReportDataQualityCheckQuery badType = new ReportDataQualityCheckQuery();
        badType.setCompanyId(1L);
        badType.setCheckType("TIMELINESS");
        assertMessage("检查类型不正确：TIMELINESS", () -> service.page(badType));
        ReportDataQualityCheckQuery badResult = new ReportDataQualityCheckQuery();
        badResult.setCompanyId(1L);
        badResult.setCheckResult("ERROR");
        assertMessage("检查结果不正确：ERROR", () -> service.page(badResult));
    }
}
