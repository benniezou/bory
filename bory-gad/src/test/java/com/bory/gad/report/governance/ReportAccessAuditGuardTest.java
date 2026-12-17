package com.bory.gad.report.governance;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.governance.constants.ReportGovernanceConstants;
import com.bory.gad.report.governance.domain.ReportAccessAudit;
import com.bory.gad.report.governance.dto.ReportAccessAuditQuery;
import com.bory.gad.report.governance.dto.ReportAccessAuditRecordRequest;
import com.bory.gad.report.governance.mapper.ReportAccessAuditMapper;
import com.bory.gad.report.governance.service.impl.ReportAccessAuditServiceImpl;
import com.bory.gad.report.governance.service.impl.ReportAccessAuditTxService;
import com.bory.gad.report.governance.vo.ReportAccessAuditVO;
import com.bory.gad.report.run.domain.ReportRun;
import com.bory.gad.report.run.mapper.ReportRunMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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
 * 报表访问审计守卫（GAD-11 批次9C）：
 * 只追加不修改/删除；访问类型 VIEW/QUERY/EXPORT/SHARE/DOWNLOAD、结果 SUCCESS/DENIED/FAILED；
 * 非 SUCCESS 必填失败原因；userId 默认当前操作人；报表/运行记录存在且公司范围一致、运行须归属报表；
 * 数据权限范围快照与参数摘要 JSON 校验；公司隔离；幂等记录；accessed_at 缺省服务端时间。
 */
class ReportAccessAuditGuardTest extends ReportGovernanceGuardTestBase {

    private static final String BIZ = ReportGovernanceConstants.BIZ_ACCESS_AUDIT;

    private ReportAccessAuditMapper auditMapper;
    private ReportDefinitionMapper definitionMapper;
    private ReportRunMapper runMapper;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportAccessAuditServiceImpl service;

    @BeforeEach
    void setUp() {
        auditMapper = mock(ReportAccessAuditMapper.class);
        definitionMapper = mock(ReportDefinitionMapper.class);
        runMapper = mock(ReportRunMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ReportAccessAuditTxService tx = new ReportAccessAuditTxService(auditMapper,
                idempotencyGuard);
        service = new ReportAccessAuditServiceImpl(tx, auditMapper, definitionMapper, runMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(auditMapper.insert(any(ReportAccessAudit.class))).thenAnswer(invocation -> {
            ReportAccessAudit entity = invocation.getArgument(0);
            entity.setId(9501L);
            return 1;
        });
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    private static ReportDefinition definition(Long companyId) {
        ReportDefinition definition = new ReportDefinition();
        definition.setId(3001L);
        definition.setCompanyId(companyId);
        return definition;
    }

    private static ReportRun run(Long companyId, Long reportId) {
        ReportRun run = new ReportRun();
        run.setId(4001L);
        run.setCompanyId(companyId);
        run.setReportId(reportId);
        return run;
    }

    private static ReportAccessAuditRecordRequest recordRequest() {
        ReportAccessAuditRecordRequest request = new ReportAccessAuditRecordRequest();
        request.setCompanyId(1L);
        request.setAccessType("view");
        request.setAccessResult("success");
        request.setDataScopeSnapshot("{\"dataScopeType\":\"DEPARTMENT\",\"deptIds\":[10]}");
        request.setParameterSummary("{\"period\":\"2026-12\"}");
        request.setClientIp("127.0.0.1");
        request.setUserAgent("Mozilla/5.0");
        return request;
    }

    private static ReportAccessAudit audit(long id, Long companyId) {
        ReportAccessAudit audit = new ReportAccessAudit();
        audit.setId(id);
        audit.setCompanyId(companyId);
        audit.setUserId(2L);
        audit.setReportId(3001L);
        audit.setAccessType("VIEW");
        audit.setAccessResult("SUCCESS");
        audit.setDataScopeSnapshot("{\"dataScopeType\":\"DEPARTMENT\"}");
        audit.setAccessedAt(LocalDateTime.of(2026, 12, 31, 10, 0));
        return audit;
    }

    // ------------------------------------------------------------ 登记

    @Test
    void record_successViewDefaultsUserIdAndServerTimeAndChecksWritable() {
        String id = service.record(recordRequest(), "k");
        assertEquals("9501", id);
        ArgumentCaptor<ReportAccessAudit> captor =
                ArgumentCaptor.forClass(ReportAccessAudit.class);
        verify(auditMapper).insert(captor.capture());
        ReportAccessAudit saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(2L, saved.getUserId());
        assertNull(saved.getReportId());
        assertNull(saved.getReportRunId());
        assertEquals("VIEW", saved.getAccessType());
        assertEquals("SUCCESS", saved.getAccessResult());
        assertEquals("{\"dataScopeType\":\"DEPARTMENT\",\"deptIds\":[10]}",
                saved.getDataScopeSnapshot());
        assertEquals("{\"period\":\"2026-12\"}", saved.getParameterSummary());
        assertEquals("127.0.0.1", saved.getClientIp());
        assertEquals("Mozilla/5.0", saved.getUserAgent());
        assertNull(saved.getFailureReason());
        assertNotNull(saved.getAccessedAt());
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9501L), eq(1L), eq(2L));
    }

    @Test
    void record_respectsExplicitUserAndRequestedAccessedAt() {
        ReportAccessAuditRecordRequest request = recordRequest();
        request.setUserId(9L);
        LocalDateTime fixed = LocalDateTime.of(2026, 12, 30, 8, 30);
        request.setAccessedAt(fixed);
        service.record(request, "k");
        ArgumentCaptor<ReportAccessAudit> captor =
                ArgumentCaptor.forClass(ReportAccessAudit.class);
        verify(auditMapper).insert(captor.capture());
        assertEquals(9L, captor.getValue().getUserId());
        assertEquals(fixed, captor.getValue().getAccessedAt());
    }

    @Test
    void record_nonSuccessResultRequiresFailureReasonWithinLimit() {
        ReportAccessAuditRecordRequest denied = recordRequest();
        denied.setAccessResult("DENIED");
        assertMessage("非成功访问结果必须填写失败原因", () -> service.record(denied, "k"));

        ReportAccessAuditRecordRequest failed = recordRequest();
        failed.setAccessResult("FAILED");
        failed.setFailureReason("F".repeat(1001));
        assertMessage("失败原因超长，最多 1000 字符", () -> service.record(failed, "k"));

        ReportAccessAuditRecordRequest ok = recordRequest();
        ok.setAccessResult("DENIED");
        ok.setFailureReason("无该报表访问授权");
        service.record(ok, "k");
        ArgumentCaptor<ReportAccessAudit> captor =
                ArgumentCaptor.forClass(ReportAccessAudit.class);
        verify(auditMapper).insert(captor.capture());
        assertEquals("DENIED", captor.getValue().getAccessResult());
        assertEquals("无该报表访问授权", captor.getValue().getFailureReason());
    }

    @Test
    void record_validatesEnumsJsonAndTextLengths() {
        ReportAccessAuditRecordRequest noType = recordRequest();
        noType.setAccessType(" ");
        assertMessage("访问类型不能为空", () -> service.record(noType, "k"));

        ReportAccessAuditRecordRequest badType = recordRequest();
        badType.setAccessType("PRINT");
        assertMessage("访问类型不正确：PRINT", () -> service.record(badType, "k"));

        ReportAccessAuditRecordRequest noResult = recordRequest();
        noResult.setAccessResult(null);
        assertMessage("访问结果不能为空", () -> service.record(noResult, "k"));

        ReportAccessAuditRecordRequest badResult = recordRequest();
        badResult.setAccessResult("OK");
        assertMessage("访问结果不正确：OK", () -> service.record(badResult, "k"));

        ReportAccessAuditRecordRequest badScope = recordRequest();
        badScope.setDataScopeSnapshot("{bad");
        assertMessage("数据权限范围快照必须是合法的 JSON", () -> service.record(badScope, "k"));

        ReportAccessAuditRecordRequest badParams = recordRequest();
        badParams.setParameterSummary("[1,");
        assertMessage("参数摘要必须是合法的 JSON", () -> service.record(badParams, "k"));

        ReportAccessAuditRecordRequest longIp = recordRequest();
        longIp.setClientIp("1".repeat(65));
        assertMessage("客户端IP超长，最多 64 字符", () -> service.record(longIp, "k"));

        ReportAccessAuditRecordRequest longAgent = recordRequest();
        longAgent.setUserAgent("U".repeat(501));
        assertMessage("客户端标识超长，最多 500 字符", () -> service.record(longAgent, "k"));
        verify(auditMapper, never()).insert(any(ReportAccessAudit.class));
    }

    @Test
    void record_validatesReportDefinitionExistenceAndCompanyScope() {
        ReportAccessAuditRecordRequest withReport = recordRequest();
        withReport.setReportId(3001L);
        when(definitionMapper.selectById(3001L)).thenReturn(null);
        assertMessage("报表定义不存在或无权访问", () -> service.record(withReport, "k"));

        when(definitionMapper.selectById(3001L)).thenReturn(definition(2L));
        assertMessage("报表定义不存在或无权访问", () -> service.record(withReport, "k"));

        org.mockito.Mockito.clearInvocations(companyScopeResolver);
        ReportAccessAuditRecordRequest groupLevel = recordRequest();
        groupLevel.setCompanyId(null);
        groupLevel.setReportId(3001L);
        service.record(groupLevel, "k");
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        verify(definitionMapper, org.mockito.Mockito.times(3)).selectById(3001L);
    }

    @Test
    void record_validatesRunExistenceCompanyAndReportConsistency() {
        ReportAccessAuditRecordRequest withRun = recordRequest();
        withRun.setReportRunId(4001L);
        when(runMapper.selectById(4001L)).thenReturn(null);
        assertMessage("报表运行记录不存在或无权访问", () -> service.record(withRun, "k"));

        when(runMapper.selectById(4001L)).thenReturn(run(2L, 3001L));
        assertMessage("报表运行记录不存在或无权访问", () -> service.record(withRun, "k"));

        ReportAccessAuditRecordRequest withBoth = recordRequest();
        withBoth.setReportId(3001L);
        withBoth.setReportRunId(4001L);
        when(definitionMapper.selectById(3001L)).thenReturn(definition(1L));
        when(runMapper.selectById(4001L)).thenReturn(run(1L, 3002L));
        assertMessage("报表运行与报表定义不一致", () -> service.record(withBoth, "k"));

        when(runMapper.selectById(4001L)).thenReturn(run(1L, 3001L));
        service.record(withBoth, "k");
        ArgumentCaptor<ReportAccessAudit> captor =
                ArgumentCaptor.forClass(ReportAccessAudit.class);
        verify(auditMapper).insert(captor.capture());
        assertEquals(3001L, captor.getValue().getReportId());
        assertEquals(4001L, captor.getValue().getReportRunId());
    }

    @Test
    void record_groupLevelSkipsWritableAndValidatesIdsAndCompany() {
        ReportAccessAuditRecordRequest group = recordRequest();
        group.setCompanyId(null);
        service.record(group, "k");
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9501L), isNull(),
                eq(2L));

        ReportAccessAuditRecordRequest badCompany = recordRequest();
        badCompany.setCompanyId(0L);
        assertMessage("公司ID格式不正确", () -> service.record(badCompany, "k"));

        ReportAccessAuditRecordRequest badUser = recordRequest();
        badUser.setUserId(0L);
        assertMessage("用户ID格式不正确", () -> service.record(badUser, "k"));

        ReportAccessAuditRecordRequest badReport = recordRequest();
        badReport.setReportId(0L);
        assertMessage("报表ID格式不正确", () -> service.record(badReport, "k"));

        ReportAccessAuditRecordRequest badRun = recordRequest();
        badRun.setReportRunId(-1L);
        assertMessage("报表运行ID格式不正确", () -> service.record(badRun, "k"));
    }

    @Test
    void record_replaysIdempotentResultAndRequiresKey() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(44L);
        assertEquals("44", service.record(recordRequest(), "k"));
        verify(auditMapper, never()).insert(any(ReportAccessAudit.class));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(idempotencyGuard.requireKey(null)).thenThrow(new ServiceException("幂等键不能为空"));
        assertMessage("幂等键不能为空", () -> service.record(recordRequest(), null));
    }

    @Test
    void txRecord_defaultsAccessedAtAndRecordsIdempotency() {
        ReportAccessAudit audit = new ReportAccessAudit();
        audit.setCompanyId(1L);
        audit.setUserId(2L);
        audit.setAccessType("VIEW");
        audit.setAccessResult("SUCCESS");
        when(auditMapper.insert(audit)).thenAnswer(invocation -> {
            audit.setId(9599L);
            return 1;
        });
        Long id = new ReportAccessAuditTxService(auditMapper, idempotencyGuard)
                .record(audit, operator, "k", "fp");
        assertEquals(9599L, id);
        assertNotNull(audit.getAccessedAt());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 9599L, 1L, 2L);
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_enforcesCompanyIsolationAndAllowsGroupLevelRecords() {
        when(auditMapper.selectById(9601L)).thenReturn(audit(9601L, 1L));
        ReportAccessAuditVO vo = service.detail(1L, 9601L);
        assertEquals("9601", vo.getId());
        assertEquals("VIEW", vo.getAccessType());
        assertMessage("访问审计记录不存在或无权访问", () -> service.detail(2L, 9601L));
        assertMessage("缺少公司ID", () -> service.detail(null, 9601L));
        assertMessage("访问审计ID不能为空", () -> service.detail(1L, 0L));

        when(auditMapper.selectById(9602L)).thenReturn(audit(9602L, null));
        assertEquals("9602", service.detail(2L, 9602L).getId());
        when(auditMapper.selectById(9699L)).thenReturn(null);
        assertMessage("访问审计记录不存在或无权访问", () -> service.detail(1L, 9699L));
    }

    @Test
    void page_validatesFiltersTimeRangeAndMapsRecords() {
        ReportAccessAuditQuery query = new ReportAccessAuditQuery();
        assertMessage("缺少公司ID", () -> service.page(query));
        query.setCompanyId(1L);
        query.setUserId(0L);
        assertMessage("用户ID格式不正确", () -> service.page(query));
        query.setUserId(2L);
        query.setReportId(0L);
        assertMessage("报表ID格式不正确", () -> service.page(query));
        query.setReportId(3001L);
        query.setReportRunId(0L);
        assertMessage("报表运行ID格式不正确", () -> service.page(query));
        query.setReportRunId(4001L);
        query.setAccessType("VIEW");
        query.setAccessResult("DENIED");
        query.setAccessedFrom(LocalDateTime.of(2026, 12, 31, 23, 0));
        query.setAccessedTo(LocalDateTime.of(2026, 12, 31, 0, 0));
        assertMessage("访问时间结束时间不能早于开始时间", () -> service.page(query));

        query.setAccessedTo(LocalDateTime.of(2026, 12, 31, 23, 59));
        query.setKeyword("127.0.0.1");
        Page<ReportAccessAudit> page = new Page<>(1, 10);
        page.setRecords(List.of(audit(9601L, 1L)));
        page.setTotal(1);
        when(auditMapper.selectPage(any(), any())).thenReturn(page);
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("9601", result.getRecords().get(0).getId());

        ReportAccessAuditQuery badType = new ReportAccessAuditQuery();
        badType.setCompanyId(1L);
        badType.setAccessType("PRINT");
        assertMessage("访问类型不正确：PRINT", () -> service.page(badType));
        ReportAccessAuditQuery badResult = new ReportAccessAuditQuery();
        badResult.setCompanyId(1L);
        badResult.setAccessResult("OK");
        assertMessage("访问结果不正确：OK", () -> service.page(badResult));
    }
}
