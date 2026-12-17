package com.bory.gad.report.run;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.run.constants.ReportRunConstants;
import com.bory.gad.report.run.domain.ReportRun;
import com.bory.gad.report.run.domain.ReportRunFile;
import com.bory.gad.report.run.dto.ReportRunFileActionRequest;
import com.bory.gad.report.run.dto.ReportRunFileBindRequest;
import com.bory.gad.report.run.dto.ReportRunFileQuery;
import com.bory.gad.report.run.mapper.ReportRunFileMapper;
import com.bory.gad.report.run.mapper.ReportRunMapper;
import com.bory.gad.report.run.service.impl.ReportRunFileServiceImpl;
import com.bory.gad.report.run.service.impl.ReportRunFileTxService;
import com.bory.gad.report.run.vo.ReportRunFileVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
 * 报表运行结果文件守卫（GAD-11 批次9B）：
 * 仅 SUCCESS 运行可绑定；同运行同附件唯一；下载有效期须晚于当前；详情拒绝已过期；
 * 失效仅 ACTIVE→INACTIVE；公司隔离；行锁+CAS+审计+幂等；不物理删除。
 */
class ReportRunFileGuardTest extends ReportRunGuardTestBase {

    private static final String BIZ = ReportRunConstants.BIZ_RUN_FILE;

    private ReportRunFileMapper runFileMapper;
    private ReportRunMapper runMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportRunFileServiceImpl service;

    @BeforeEach
    void setUp() {
        runFileMapper = mock(ReportRunFileMapper.class);
        runMapper = mock(ReportRunMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ReportRunFileTxService tx = new ReportRunFileTxService(runFileMapper, auditTrail,
                idempotencyGuard);
        service = new ReportRunFileServiceImpl(tx, runFileMapper, runMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(runFileMapper.update(isNull(), any())).thenReturn(1);
        when(runMapper.selectById(9101L)).thenReturn(run(9101L, 1L, "SUCCESS"));
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    private static ReportRun run(long id, long companyId, String status) {
        ReportRun run = new ReportRun();
        run.setId(id);
        run.setCompanyId(companyId);
        run.setReportId(3001L);
        run.setExecutionStatus(status);
        return run;
    }

    private static ReportRunFileBindRequest bindRequest() {
        ReportRunFileBindRequest request = new ReportRunFileBindRequest();
        request.setCompanyId(1L);
        request.setReportRunId(9101L);
        request.setFileRelationId(4001L);
        request.setFileType("excel");
        request.setFileName(" report.xlsx ");
        request.setFileSize(2048L);
        request.setExpiresAt(LocalDateTime.now().plusDays(1));
        return request;
    }

    private static ReportRunFile file(long id, long companyId, String status, LocalDateTime expiresAt) {
        ReportRunFile file = new ReportRunFile();
        file.setId(id);
        file.setCompanyId(companyId);
        file.setReportRunId(9101L);
        file.setFileRelationId(4001L);
        file.setFileType("EXCEL");
        file.setFileName("report.xlsx");
        file.setFileSize(2048L);
        file.setFileStatus(status);
        file.setExpiresAt(expiresAt);
        file.setCreatedAt(LocalDateTime.of(2026, 1, 31, 9, 0));
        return file;
    }

    @Test
    void bind_successCreatesActiveWithAuditAndRecord() {
        when(runFileMapper.selectCount(any())).thenReturn(0L);
        when(runFileMapper.insert(any(ReportRunFile.class))).thenAnswer(invocation -> {
            ReportRunFile entity = invocation.getArgument(0);
            entity.setId(9201L);
            return 1;
        });
        String id = service.bind(bindRequest(), "k");
        assertEquals("9201", id);
        ArgumentCaptor<ReportRunFile> captor = ArgumentCaptor.forClass(ReportRunFile.class);
        verify(runFileMapper).insert(captor.capture());
        ReportRunFile saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(9101L, saved.getReportRunId());
        assertEquals(4001L, saved.getFileRelationId());
        assertEquals("EXCEL", saved.getFileType());
        assertEquals("report.xlsx", saved.getFileName());
        assertEquals(Long.valueOf(2048L), saved.getFileSize());
        assertEquals("ACTIVE", saved.getFileStatus());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getExpiresAt());
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9201L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("ACTIVE"), eq(ReportRunConstants.ACTION_CREATE), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9201L), eq(1L), eq(2L));
    }

    @Test
    void bind_rejectsNonSuccessRunAndForeignOrMissingRun() {
        when(runMapper.selectById(9101L)).thenReturn(run(9101L, 1L, "PENDING"));
        assertMessage("仅执行成功(SUCCESS)的报表运行可绑定结果文件，当前状态：PENDING",
                () -> service.bind(bindRequest(), "k"));

        when(runMapper.selectById(9101L)).thenReturn(null);
        assertMessage("报表运行记录不存在或无权访问", () -> service.bind(bindRequest(), "k"));

        when(runMapper.selectById(9101L)).thenReturn(run(9101L, 2L, "SUCCESS"));
        assertMessage("报表运行记录不存在或无权访问", () -> service.bind(bindRequest(), "k"));
        verify(runFileMapper, never()).insert(any(ReportRunFile.class));
    }

    @Test
    void bind_rejectsDuplicateBindingByCountAndUniqueKey() {
        when(runFileMapper.selectCount(any())).thenReturn(1L);
        assertMessage("报表运行结果文件关联已存在，请勿重复绑定",
                () -> service.bind(bindRequest(), "k"));
        verify(runFileMapper, never()).insert(any(ReportRunFile.class));

        when(runFileMapper.selectCount(any())).thenReturn(0L);
        when(runFileMapper.insert(any(ReportRunFile.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertMessage("报表运行结果文件关联已存在，请勿重复绑定",
                () -> service.bind(bindRequest(), "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void bind_validatesFileTypeNameSizeExpiryAndIds() {
        ReportRunFileBindRequest badType = bindRequest();
        badType.setFileType("BAD");
        assertMessage("文件类型不正确：BAD", () -> service.bind(badType, "k"));

        ReportRunFileBindRequest blankName = bindRequest();
        blankName.setFileName(" ");
        assertMessage("文件名称不能为空", () -> service.bind(blankName, "k"));

        ReportRunFileBindRequest negativeSize = bindRequest();
        negativeSize.setFileSize(-1L);
        assertMessage("文件大小不能为负数", () -> service.bind(negativeSize, "k"));

        ReportRunFileBindRequest pastExpiry = bindRequest();
        pastExpiry.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        assertMessage("下载有效期必须晚于当前时间", () -> service.bind(pastExpiry, "k"));

        ReportRunFileBindRequest missingFile = bindRequest();
        missingFile.setFileRelationId(null);
        assertMessage("公共附件关系ID不能为空", () -> service.bind(missingFile, "k"));

        ReportRunFileBindRequest missingRun = bindRequest();
        missingRun.setReportRunId(null);
        assertMessage("报表运行ID不能为空", () -> service.bind(missingRun, "k"));
        verify(runFileMapper, never()).insert(any(ReportRunFile.class));
    }

    @Test
    void bind_replaysIdempotencyAndRequiresKey() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(99L);
        assertEquals("99", service.bind(bindRequest(), "k"));
        verify(runMapper, never()).selectById(any());

        when(idempotencyGuard.requireKey(isNull()))
                .thenThrow(new ServiceException("缺少幂等键"));
        assertMessage("缺少幂等键", () -> service.bind(bindRequest(), null));
    }

    @Test
    void detail_rejectsExpiredAndForeignFileAndMapsFlags() {
        when(runFileMapper.selectById(9201L))
                .thenReturn(file(9201L, 1L, "ACTIVE", LocalDateTime.now().plusDays(1)));
        ReportRunFileVO vo = service.detail(1L, 9201L);
        assertEquals("9201", vo.getId());
        assertEquals("4001", vo.getFileRelationId());
        assertEquals("EXCEL", vo.getFileType());
        assertEquals(Boolean.FALSE, vo.getExpired());
        assertEquals("ACTIVE", vo.getFileStatus());

        when(runFileMapper.selectById(9202L))
                .thenReturn(file(9202L, 1L, "ACTIVE", LocalDateTime.now().minusMinutes(1)));
        assertMessage("报表运行结果文件已过期或不可用", () -> service.detail(1L, 9202L));

        when(runFileMapper.selectById(9203L))
                .thenReturn(file(9203L, 2L, "ACTIVE", LocalDateTime.now().plusDays(1)));
        assertMessage("报表运行结果文件不存在或无权访问", () -> service.detail(1L, 9203L));

        when(runFileMapper.selectById(9204L)).thenReturn(null);
        assertMessage("报表运行结果文件不存在或无权访问", () -> service.detail(1L, 9204L));
    }

    @Test
    void page_marksExpiredFlagWithoutRejecting() {
        Page<ReportRunFile> page = new Page<>(1, 10, 2);
        page.setRecords(List.of(
                file(9201L, 1L, "ACTIVE", LocalDateTime.now().minusMinutes(1)),
                file(9202L, 1L, "ACTIVE", null)));
        when(runFileMapper.selectPage(any(), any())).thenReturn(page);
        ReportRunFileQuery query = new ReportRunFileQuery();
        query.setCompanyId(1L);
        query.setFileType("excel");
        query.setFileStatus("active");
        var result = service.page(query);
        assertEquals(2, result.getRecords().size());
        assertEquals(Boolean.TRUE, result.getRecords().get(0).getExpired());
        assertEquals(Boolean.FALSE, result.getRecords().get(1).getExpired());
    }

    @Test
    void invalidate_movesActiveToInactiveWithAuditAndRecord() {
        ReportRunFile current = file(9201L, 1L, "ACTIVE", null);
        when(runFileMapper.selectById(9201L)).thenReturn(current);
        when(runFileMapper.lockById(9201L)).thenReturn(current);
        service.invalidate(1L, 9201L, new ReportRunFileActionRequest(), "k");
        verify(runFileMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9201L), eq(StatusLog.DIM_BUSINESS),
                eq("ACTIVE"), eq("INACTIVE"), eq(ReportRunConstants.ACTION_INVALIDATE),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9201L), eq(1L), eq(2L));
    }

    @Test
    void invalidate_rejectsInactiveAndCasConflict() {
        when(runFileMapper.selectById(9201L)).thenReturn(file(9201L, 1L, "INACTIVE", null));
        assertMessage("报表运行结果文件已失效，不能重复停用",
                () -> service.invalidate(1L, 9201L, new ReportRunFileActionRequest(), "k"));

        ReportRunFile current = file(9201L, 1L, "ACTIVE", null);
        when(runFileMapper.selectById(9201L)).thenReturn(current);
        when(runFileMapper.lockById(9201L)).thenReturn(current);
        when(runFileMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("报表运行结果文件已被他人修改或删除，请刷新后重试",
                () -> service.invalidate(1L, 9201L, new ReportRunFileActionRequest(), "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void invalidate_replaysAndEnforcesCompanyResolution() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(1L);
        service.invalidate(1L, 9201L, new ReportRunFileActionRequest(), "k");
        verify(runFileMapper, never()).selectById(any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        ReportRunFileActionRequest mismatch = new ReportRunFileActionRequest();
        mismatch.setCompanyId(2L);
        assertMessage("公司ID不一致", () -> service.invalidate(1L, 9201L, mismatch, "k"));
        assertMessage("缺少公司ID",
                () -> service.invalidate(null, 9201L, new ReportRunFileActionRequest(), "k"));

        ReportRunFile current = file(9201L, 1L, "ACTIVE", null);
        when(runFileMapper.selectById(9201L)).thenReturn(current);
        when(runFileMapper.lockById(9201L)).thenReturn(current);
        org.mockito.Mockito.clearInvocations(companyScopeResolver);
        service.invalidate(1L, 9201L, new ReportRunFileActionRequest(), "k");
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void page_validatesFiltersAndHandlesNullSource() {
        assertMessage("查询条件不能为空", () -> service.page(null));
        ReportRunFileQuery badType = new ReportRunFileQuery();
        badType.setCompanyId(1L);
        badType.setFileType("BAD");
        assertMessage("文件类型不正确：BAD", () -> service.page(badType));
        ReportRunFileQuery badStatus = new ReportRunFileQuery();
        badStatus.setCompanyId(1L);
        badStatus.setFileStatus("BAD");
        assertMessage("文件状态不正确：BAD", () -> service.page(badStatus));

        when(runFileMapper.selectPage(any(), any())).thenReturn(null);
        ReportRunFileQuery empty = new ReportRunFileQuery();
        empty.setCompanyId(1L);
        assertEquals(0L, service.page(empty).getTotal());
    }
}
