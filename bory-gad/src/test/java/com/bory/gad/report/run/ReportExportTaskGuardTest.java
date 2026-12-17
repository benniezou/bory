package com.bory.gad.report.run;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.run.constants.ReportRunConstants;
import com.bory.gad.report.run.domain.ReportExportTask;
import com.bory.gad.report.run.domain.ReportRun;
import com.bory.gad.report.run.dto.ReportExportTaskActionRequest;
import com.bory.gad.report.run.dto.ReportExportTaskCreateRequest;
import com.bory.gad.report.run.dto.ReportExportTaskQuery;
import com.bory.gad.report.run.mapper.ReportExportTaskMapper;
import com.bory.gad.report.run.mapper.ReportRunMapper;
import com.bory.gad.report.run.service.impl.ReportExportTaskServiceImpl;
import com.bory.gad.report.run.service.impl.ReportExportTaskTxService;
import com.bory.gad.report.run.vo.ReportExportTaskVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表导出任务守卫（GAD-11 批次9B）：
 * export_no 系统发号拒绝手工填写；创建固化申请人/字段快照/权限快照/脱敏标志并校验 JSON；
 * 关联运行记录须同公司同报表；大数据量异步状态机 PENDING→RUNNING→SUCCESS/FAILED/CANCELLED、
 * PENDING→CANCELLED、SUCCESS→EXPIRED；完成须带导出文件且过期时间晚于当前；行锁+CAS+审计+幂等。
 */
class ReportExportTaskGuardTest extends ReportRunGuardTestBase {

    private static final String BIZ = ReportRunConstants.BIZ_EXPORT_TASK;

    private ReportExportTaskMapper taskMapper;
    private ReportRunMapper runMapper;
    private ReportDefinitionMapper definitionMapper;
    private BusinessNumberGenerator numberGenerator;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportExportTaskServiceImpl service;

    @BeforeEach
    void setUp() {
        taskMapper = mock(ReportExportTaskMapper.class);
        runMapper = mock(ReportRunMapper.class);
        definitionMapper = mock(ReportDefinitionMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ReportExportTaskTxService tx = new ReportExportTaskTxService(taskMapper, numberGenerator,
                auditTrail, idempotencyGuard);
        service = new ReportExportTaskServiceImpl(tx, taskMapper, runMapper, definitionMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(numberGenerator.next(eq(ReportRunConstants.NUMBER_EXPORT), isNull()))
                .thenReturn("GAD-REXP000001");
        when(taskMapper.update(isNull(), any())).thenReturn(1);
        ReportDefinition definition = new ReportDefinition();
        definition.setId(3001L);
        definition.setCompanyId(1L);
        when(definitionMapper.selectById(3001L)).thenReturn(definition);
        when(runMapper.selectById(9101L)).thenReturn(run(9101L, 1L, 3001L));
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    private static ReportRun run(long id, long companyId, long reportId) {
        ReportRun run = new ReportRun();
        run.setId(id);
        run.setCompanyId(companyId);
        run.setReportId(reportId);
        return run;
    }

    private static ReportExportTaskCreateRequest createRequest() {
        ReportExportTaskCreateRequest request = new ReportExportTaskCreateRequest();
        request.setCompanyId(1L);
        request.setReportId(3001L);
        request.setReportRunId(9101L);
        request.setExportFormat("xlsx");
        request.setFieldSnapshot("[\"amount\",\"dept\"]");
        request.setPermissionSnapshot("{\"roleIds\":[1]}");
        return request;
    }

    private static ReportExportTask task(long id, long companyId, String status) {
        ReportExportTask task = new ReportExportTask();
        task.setId(id);
        task.setCompanyId(companyId);
        task.setExportNo("GAD-REXP000001");
        task.setReportId(3001L);
        task.setReportRunId(9101L);
        task.setExportFormat("XLSX");
        task.setTaskStatus(status);
        task.setRequestedBy(2L);
        task.setRequestedAt(LocalDateTime.of(2026, 1, 31, 9, 0));
        return task;
    }

    private static ReportExportTaskActionRequest actionRequest() {
        ReportExportTaskActionRequest request = new ReportExportTaskActionRequest();
        request.setCompanyId(1L);
        return request;
    }

    @Test
    void create_snapshotsRequesterAndDefaultsPendingWithNumber() {
        when(taskMapper.insert(any(ReportExportTask.class))).thenAnswer(invocation -> {
            ReportExportTask entity = invocation.getArgument(0);
            entity.setId(9301L);
            return 1;
        });
        String id = service.create(createRequest(), "k");
        assertEquals("9301", id);
        ArgumentCaptor<ReportExportTask> captor = ArgumentCaptor.forClass(ReportExportTask.class);
        verify(taskMapper).insert(captor.capture());
        ReportExportTask saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-REXP000001", saved.getExportNo());
        assertEquals(3001L, saved.getReportId());
        assertEquals(9101L, saved.getReportRunId());
        assertEquals("XLSX", saved.getExportFormat());
        assertEquals("[\"amount\",\"dept\"]", saved.getFieldSnapshot());
        assertEquals("{\"roleIds\":[1]}", saved.getPermissionSnapshot());
        assertEquals(1, saved.getMaskingApplied());
        assertEquals(2L, saved.getRequestedBy());
        assertEquals("PENDING", saved.getTaskStatus());
        assertNotNull(saved.getRequestedAt());
        verify(numberGenerator).next(ReportRunConstants.NUMBER_EXPORT, null);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9301L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("PENDING"), eq(ReportRunConstants.ACTION_CREATE), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9301L), eq(1L), eq(2L));
    }

    @Test
    void create_rejectsManualExportNo() {
        ReportExportTaskCreateRequest request = createRequest();
        request.setExportNo("GAD-REXP999999");
        assertMessage("导出任务编号由系统生成，不允许手工填写", () -> service.create(request, "k"));
        verify(taskMapper, never()).insert(any(ReportExportTask.class));
    }

    @Test
    void create_rejectsMissingOrForeignReport() {
        when(definitionMapper.selectById(3001L)).thenReturn(null);
        assertMessage("报表定义不存在或无权访问", () -> service.create(createRequest(), "k"));
        ReportDefinition foreign = new ReportDefinition();
        foreign.setId(3001L);
        foreign.setCompanyId(2L);
        when(definitionMapper.selectById(3001L)).thenReturn(foreign);
        assertMessage("报表定义不存在或无权访问", () -> service.create(createRequest(), "k"));
        verify(taskMapper, never()).insert(any(ReportExportTask.class));
    }

    @Test
    void create_validatesReportRunCompanyAndReportMatch() {
        when(runMapper.selectById(9101L)).thenReturn(null);
        assertMessage("报表运行记录不存在或无权访问", () -> service.create(createRequest(), "k"));

        when(runMapper.selectById(9101L)).thenReturn(run(9101L, 2L, 3001L));
        assertMessage("报表运行记录不存在或无权访问", () -> service.create(createRequest(), "k"));

        when(runMapper.selectById(9101L)).thenReturn(run(9101L, 1L, 3002L));
        assertMessage("报表运行记录与报表不匹配", () -> service.create(createRequest(), "k"));

        ReportExportTaskCreateRequest badRunId = createRequest();
        badRunId.setReportRunId(0L);
        assertMessage("报表运行记录ID格式不正确", () -> service.create(badRunId, "k"));
        verify(taskMapper, never()).insert(any(ReportExportTask.class));
    }

    @Test
    void create_validatesFormatSnapshotsMaskingAndRequester() {
        ReportExportTaskCreateRequest badFormat = createRequest();
        badFormat.setExportFormat("DOC");
        assertMessage("导出格式不正确：DOC", () -> service.create(badFormat, "k"));

        ReportExportTaskCreateRequest missingFields = createRequest();
        missingFields.setFieldSnapshot(" ");
        assertMessage("导出字段快照不能为空", () -> service.create(missingFields, "k"));

        ReportExportTaskCreateRequest badPermission = createRequest();
        badPermission.setPermissionSnapshot("{bad");
        assertMessage("导出权限快照必须是合法的 JSON", () -> service.create(badPermission, "k"));

        ReportExportTaskCreateRequest badMasking = createRequest();
        badMasking.setMaskingApplied(2);
        assertMessage("脱敏标志只能为 0 或 1", () -> service.create(badMasking, "k"));

        ReportExportTaskCreateRequest badParameters = createRequest();
        badParameters.setExportParameters("not-json");
        assertMessage("导出参数快照必须是合法的 JSON", () -> service.create(badParameters, "k"));

        ReportExportTaskCreateRequest badRequester = createRequest();
        badRequester.setRequestedBy(9L);
        assertMessage("申请人必须为当前操作人", () -> service.create(badRequester, "k"));
        verify(taskMapper, never()).insert(any(ReportExportTask.class));
    }

    @Test
    void create_allowsOptionalRunAndExplicitMaskingFlag() {
        when(taskMapper.insert(any(ReportExportTask.class))).thenAnswer(invocation -> {
            ReportExportTask entity = invocation.getArgument(0);
            entity.setId(9302L);
            return 1;
        });
        ReportExportTaskCreateRequest request = createRequest();
        request.setReportRunId(null);
        request.setMaskingApplied(0);
        request.setExportParameters("{\"withHeader\":true}");
        service.create(request, "k");
        ArgumentCaptor<ReportExportTask> captor = ArgumentCaptor.forClass(ReportExportTask.class);
        verify(taskMapper).insert(captor.capture());
        assertNull(captor.getValue().getReportRunId());
        assertEquals(0, captor.getValue().getMaskingApplied());
        assertEquals("{\"withHeader\":true}", captor.getValue().getExportParameters());
    }

    @Test
    void create_replaysAndTranslatesDuplicateKey() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(4321L);
        assertEquals("4321", service.create(createRequest(), "k"));
        verify(taskMapper, never()).insert(any(ReportExportTask.class));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(taskMapper.insert(any(ReportExportTask.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertMessage("导出任务编号已存在", () -> service.create(createRequest(), "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void start_movesPendingToRunningWithAuditAndRecord() {
        ReportExportTask current = task(9301L, 1L, "PENDING");
        when(taskMapper.selectById(9301L)).thenReturn(current);
        when(taskMapper.lockById(9301L)).thenReturn(current);
        service.start(1L, 9301L, actionRequest(), "k");
        verify(taskMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9301L), eq(StatusLog.DIM_BUSINESS),
                eq("PENDING"), eq("RUNNING"), eq(ReportRunConstants.ACTION_START), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9301L), eq(1L), eq(2L));
    }

    @Test
    void start_rejectsNonPendingAndCasConflict() {
        when(taskMapper.selectById(9301L)).thenReturn(task(9301L, 1L, "RUNNING"));
        assertMessage("仅待执行(PENDING)的导出任务可开始，当前状态：RUNNING",
                () -> service.start(1L, 9301L, actionRequest(), "k"));

        ReportExportTask current = task(9301L, 1L, "PENDING");
        when(taskMapper.selectById(9301L)).thenReturn(current);
        when(taskMapper.lockById(9301L)).thenReturn(current);
        when(taskMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("报表导出任务已被他人修改或删除，请刷新后重试",
                () -> service.start(1L, 9301L, actionRequest(), "k"));
    }

    @Test
    void complete_requiresExportArtifactFieldsAndFutureExpiry() {
        ReportExportTaskActionRequest missingFile = actionRequest();
        missingFile.setFileName("export.xlsx");
        missingFile.setFileSize(100L);
        assertMessage("导出文件公共附件关系ID不能为空",
                () -> service.complete(1L, 9301L, missingFile, "k"));

        ReportExportTaskActionRequest missingName = actionRequest();
        missingName.setFileRelationId(4001L);
        missingName.setFileSize(100L);
        assertMessage("导出文件名不能为空",
                () -> service.complete(1L, 9301L, missingName, "k"));

        ReportExportTaskActionRequest missingSize = actionRequest();
        missingSize.setFileRelationId(4001L);
        missingSize.setFileName("export.xlsx");
        assertMessage("文件大小不能为空",
                () -> service.complete(1L, 9301L, missingSize, "k"));

        ReportExportTaskActionRequest negativeSize = actionRequest();
        negativeSize.setFileRelationId(4001L);
        negativeSize.setFileName("export.xlsx");
        negativeSize.setFileSize(-1L);
        assertMessage("文件大小不能为负数",
                () -> service.complete(1L, 9301L, negativeSize, "k"));

        ReportExportTaskActionRequest pastExpiry = actionRequest();
        pastExpiry.setFileRelationId(4001L);
        pastExpiry.setFileName("export.xlsx");
        pastExpiry.setFileSize(100L);
        pastExpiry.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        assertMessage("文件过期时间必须晚于当前时间",
                () -> service.complete(1L, 9301L, pastExpiry, "k"));
        verify(taskMapper, never()).update(isNull(), any());
    }

    @Test
    void complete_runningToSuccessAuditsAndRecords() {
        ReportExportTask current = task(9301L, 1L, "RUNNING");
        when(taskMapper.selectById(9301L)).thenReturn(current);
        when(taskMapper.lockById(9301L)).thenReturn(current);
        ReportExportTaskActionRequest request = actionRequest();
        request.setFileRelationId(4001L);
        request.setFileName("export.xlsx");
        request.setFileSize(2048L);
        request.setExpiresAt(LocalDateTime.now().plusDays(7));
        service.complete(1L, 9301L, request, "k");
        verify(taskMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9301L), eq(StatusLog.DIM_BUSINESS),
                eq("RUNNING"), eq("SUCCESS"), eq(ReportRunConstants.ACTION_COMPLETE),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9301L), eq(1L), eq(2L));
    }

    @Test
    void complete_rejectsNonRunningTask() {
        when(taskMapper.selectById(9301L)).thenReturn(task(9301L, 1L, "PENDING"));
        ReportExportTaskActionRequest request = actionRequest();
        request.setFileRelationId(4001L);
        request.setFileName("export.xlsx");
        request.setFileSize(2048L);
        assertMessage("仅执行中(RUNNING)的导出任务可完成，当前状态：PENDING",
                () -> service.complete(1L, 9301L, request, "k"));
        verify(taskMapper, never()).update(isNull(), any());
    }

    @Test
    void fail_requiresErrorMessageAndRunningState() {
        ReportExportTaskActionRequest blank = actionRequest();
        blank.setErrorMessage(" ");
        assertMessage("失败原因不能为空", () -> service.fail(1L, 9301L, blank, "k"));

        when(taskMapper.selectById(9301L)).thenReturn(task(9301L, 1L, "PENDING"));
        ReportExportTaskActionRequest request = actionRequest();
        request.setErrorMessage("数据量超限");
        assertMessage("仅执行中(RUNNING)的导出任务可标记失败，当前状态：PENDING",
                () -> service.fail(1L, 9301L, request, "k"));

        ReportExportTask current = task(9301L, 1L, "RUNNING");
        when(taskMapper.selectById(9301L)).thenReturn(current);
        when(taskMapper.lockById(9301L)).thenReturn(current);
        service.fail(1L, 9301L, request, "k");
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9301L), eq(StatusLog.DIM_BUSINESS),
                eq("RUNNING"), eq("FAILED"), eq(ReportRunConstants.ACTION_FAIL), eq(operator),
                anyString());
    }

    @Test
    void cancel_allowsPendingAndRunningButRejectsTerminalStates() {
        ReportExportTask pending = task(9301L, 1L, "PENDING");
        when(taskMapper.selectById(9301L)).thenReturn(pending);
        when(taskMapper.lockById(9301L)).thenReturn(pending);
        service.cancel(1L, 9301L, actionRequest(), "k");
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9301L), eq(StatusLog.DIM_BUSINESS),
                eq("PENDING"), eq("CANCELLED"), eq(ReportRunConstants.ACTION_CANCEL),
                eq(operator), anyString());

        ReportExportTask running = task(9302L, 1L, "RUNNING");
        when(taskMapper.selectById(9302L)).thenReturn(running);
        when(taskMapper.lockById(9302L)).thenReturn(running);
        service.cancel(1L, 9302L, actionRequest(), "k");

        for (String terminal : List.of("SUCCESS", "FAILED", "CANCELLED", "EXPIRED")) {
            when(taskMapper.selectById(9303L)).thenReturn(task(9303L, 1L, terminal));
            assertMessage("当前状态 " + terminal + " 不允许取消导出任务",
                    () -> service.cancel(1L, 9303L, actionRequest(), "k"));
        }
    }

    @Test
    void expire_onlySuccessToExpiredWithAuditAndRecord() {
        ReportExportTask current = task(9301L, 1L, "SUCCESS");
        when(taskMapper.selectById(9301L)).thenReturn(current);
        when(taskMapper.lockById(9301L)).thenReturn(current);
        service.expire(1L, 9301L, actionRequest(), "k");
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9301L), eq(StatusLog.DIM_BUSINESS),
                eq("SUCCESS"), eq("EXPIRED"), eq(ReportRunConstants.ACTION_EXPIRE),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9301L), eq(1L), eq(2L));

        when(taskMapper.selectById(9302L)).thenReturn(task(9302L, 1L, "RUNNING"));
        assertMessage("仅执行成功(SUCCESS)的导出任务可标记过期，当前状态：RUNNING",
                () -> service.expire(1L, 9302L, actionRequest(), "k"));

        when(taskMapper.lockById(9301L)).thenReturn(task(9301L, 1L, "SUCCESS"));
        when(taskMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("报表导出任务已被他人修改或删除，请刷新后重试",
                () -> service.expire(1L, 9301L, actionRequest(), "k"));
    }

    @Test
    void detail_enforcesCompanyIsolationAndMapsVo() {
        ReportExportTask task = task(9301L, 1L, "SUCCESS");
        task.setFileRelationId(4001L);
        task.setFileName("export.xlsx");
        task.setFileSize(2048L);
        task.setMaskingApplied(1);
        task.setExpiresAt(LocalDateTime.of(2026, 2, 7, 9, 0));
        task.setCompletedAt(LocalDateTime.of(2026, 1, 31, 9, 5));
        when(taskMapper.selectById(9301L)).thenReturn(task);
        ReportExportTaskVO vo = service.detail(1L, 9301L);
        assertEquals("9301", vo.getId());
        assertEquals("GAD-REXP000001", vo.getExportNo());
        assertEquals("4001", vo.getFileRelationId());
        assertEquals("export.xlsx", vo.getFileName());
        assertEquals("XLSX", vo.getExportFormat());
        assertEquals(Integer.valueOf(1), vo.getMaskingApplied());
        assertEquals(Long.valueOf(2048L), vo.getFileSize());

        when(taskMapper.selectById(9302L)).thenReturn(task(9302L, 2L, "PENDING"));
        assertMessage("报表导出任务不存在或无权访问", () -> service.detail(1L, 9302L));
        when(taskMapper.selectById(9303L)).thenReturn(null);
        assertMessage("报表导出任务不存在或无权访问", () -> service.detail(1L, 9303L));
    }

    @Test
    void page_validatesFiltersAndMapsRecords() {
        assertMessage("查询条件不能为空", () -> service.page(null));
        ReportExportTaskQuery badFormat = new ReportExportTaskQuery();
        badFormat.setCompanyId(1L);
        badFormat.setExportFormat("DOC");
        assertMessage("导出格式不正确：DOC", () -> service.page(badFormat));
        ReportExportTaskQuery badStatus = new ReportExportTaskQuery();
        badStatus.setCompanyId(1L);
        badStatus.setTaskStatus("DONE");
        assertMessage("任务状态不正确：DONE", () -> service.page(badStatus));

        when(taskMapper.selectPage(any(), any())).thenReturn(null);
        ReportExportTaskQuery empty = new ReportExportTaskQuery();
        empty.setCompanyId(1L);
        assertEquals(0L, service.page(empty).getTotal());

        Page<ReportExportTask> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(task(9301L, 1L, "PENDING")));
        when(taskMapper.selectPage(any(), any())).thenReturn(page);
        ReportExportTaskQuery query = new ReportExportTaskQuery();
        query.setCompanyId(1L);
        query.setTaskStatus("pending");
        query.setKeyword("GAD-REXP");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("9301", result.getRecords().get(0).getId());
    }

    @Test
    void actions_enforceCompanyResolutionWritableAndReplay() {
        ReportExportTaskActionRequest mismatch = actionRequest();
        mismatch.setCompanyId(2L);
        assertMessage("公司ID不一致", () -> service.start(1L, 9301L, mismatch, "k"));
        ReportExportTaskActionRequest noCompany = actionRequest();
        noCompany.setCompanyId(null);
        assertMessage("缺少公司ID", () -> service.start(null, 9301L, noCompany, "k"));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(1L);
        service.start(1L, 9301L, actionRequest(), "k");
        verify(taskMapper, never()).selectById(any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        ReportExportTask current = task(9301L, 1L, "PENDING");
        when(taskMapper.selectById(9301L)).thenReturn(current);
        when(taskMapper.lockById(9301L)).thenReturn(current);
        org.mockito.Mockito.clearInvocations(companyScopeResolver);
        service.start(1L, 9301L, actionRequest(), "k");
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void constants_taskStatusesAndTransitions() {
        assertEquals(6, ReportRunConstants.TASK_STATUSES.size());
        assertTrue(ReportRunConstants.canTaskTransit("PENDING", "CANCELLED"));
        assertTrue(ReportRunConstants.canTaskTransit("RUNNING", "CANCELLED"));
        assertTrue(ReportRunConstants.canTaskTransit("SUCCESS", "EXPIRED"));
        assertFalse(ReportRunConstants.canTaskTransit("SUCCESS", "CANCELLED"));
        assertFalse(ReportRunConstants.canTaskTransit("FAILED", "RUNNING"));
        assertFalse(ReportRunConstants.canTaskTransit("EXPIRED", "SUCCESS"));
        assertFalse(ReportRunConstants.canTaskTransit(null, "EXPIRED"));
        assertEquals(List.of("CSV", "PDF", "XLSX"),
                ReportRunConstants.EXPORT_FORMATS.stream().sorted().toList());
    }
}
