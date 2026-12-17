package com.bory.gad.resource.usage;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceException;
import com.bory.gad.resource.usage.dto.ResourceExceptionAssignRequest;
import com.bory.gad.resource.usage.dto.ResourceExceptionQuery;
import com.bory.gad.resource.usage.dto.ResourceExceptionResolveRequest;
import com.bory.gad.resource.usage.dto.ResourceExceptionUpsertRequest;
import com.bory.gad.resource.usage.mapper.ResourceExceptionMapper;
import com.bory.gad.resource.usage.service.impl.ResourceExceptionServiceImpl;
import com.bory.gad.resource.usage.service.impl.ResourceExceptionTxService;
import com.bory.gad.resource.usage.vo.ResourceExceptionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 办公资源异常记录守卫：查询/详情、创建字段与枚举校验（严重度默认 MEDIUM、异常资源不限制状态）、
 * 编号生成与幂等重放、仅 OPEN/ASSIGNED 可修改、OPEN→ASSIGNED→PROCESSING→RESOLVED→CLOSED
 * 各动作状态门槛与复核人回避。
 */
class ResourceExceptionGuardTest extends ResourceUsageGuardTestBase {

    private static final String BIZ = UsageConstants.BIZ_EXCEPTION;

    private ResourceExceptionTxService txService;

    private ResourceExceptionMapper exceptionMapper;

    private ResourceArchiveMapper archiveMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceExceptionServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceExceptionTxService.class);
        exceptionMapper = mock(ResourceExceptionMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceExceptionServiceImpl(txService, exceptionMapper, archiveMapper,
                numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceException exception(long id, long companyId, String status) {
        ResourceException exception = new ResourceException();
        exception.setId(id);
        exception.setCompanyId(companyId);
        exception.setExceptionNo("GAD-REP-000001");
        exception.setResourceId(10L);
        exception.setExceptionType("DAMAGE");
        exception.setSeverity("MEDIUM");
        exception.setDescription("外壳破损");
        exception.setReportedBy(5L);
        exception.setStatus(status);
        return exception;
    }

    private ResourceArchive resource(long id, long companyId, String status) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setResourceName("投影仪");
        resource.setStatus(status);
        return resource;
    }

    private ResourceExceptionUpsertRequest createRequest() {
        ResourceExceptionUpsertRequest request = new ResourceExceptionUpsertRequest();
        request.setCompanyId(1L);
        request.setResourceId(10L);
        request.setExceptionType(" damage ");
        request.setSeverity(" high ");
        request.setDescription(" 外壳破损 ");
        request.setOccurredAt(LocalDateTime.of(2026, 12, 18, 15, 30));
        return request;
    }

    private ResourceExceptionAssignRequest assignRequest(Long assignedTo) {
        ResourceExceptionAssignRequest request = new ResourceExceptionAssignRequest();
        request.setAssignedTo(assignedTo);
        return request;
    }

    private ResourceExceptionResolveRequest resolveRequest(String resolution) {
        ResourceExceptionResolveRequest request = new ResourceExceptionResolveRequest();
        request.setResolution(resolution);
        return request;
    }

    // ------------------------------------------------------------ 查询 / 详情

    @Test
    void page_rejectsNullQuery() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(ex.getMessage().contains("查询条件不能为空"));
    }

    @Test
    void page_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.page(new ResourceExceptionQuery()));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(exceptionMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_returnsMappedRecords() {
        ResourceExceptionQuery query = new ResourceExceptionQuery();
        query.setCompanyId(1L);
        query.setResourceId(10L);
        query.setStatus("resolved");
        query.setExceptionType("damage");
        query.setSeverity("high");
        query.setKeyword(" 破损 ");
        ResourceException exception = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_RESOLVED);
        exception.setSeverity("HIGH");
        exception.setOccurredAt(LocalDateTime.of(2026, 12, 18, 15, 30));
        exception.setAssignedTo(9L);
        exception.setResolution("更换外壳");
        exception.setResolvedBy(9L);
        exception.setResolvedAt(LocalDateTime.of(2026, 12, 19, 10, 0));
        exception.setVerifiedBy(8L);
        exception.setVerifiedAt(LocalDateTime.of(2026, 12, 19, 11, 0));
        exception.setCreatedAt(LocalDateTime.of(2026, 12, 18, 16, 0));
        Page<ResourceException> source = new Page<>(1, 10);
        source.setTotal(1);
        source.setRecords(List.of(exception));
        when(exceptionMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        ResourceExceptionVO vo = result.getRecords().get(0);
        assertEquals("700", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-REP-000001", vo.getExceptionNo());
        assertEquals("10", vo.getResourceId());
        assertEquals("DAMAGE", vo.getExceptionType());
        assertEquals("HIGH", vo.getSeverity());
        assertEquals("外壳破损", vo.getDescription());
        assertEquals("2026-12-18 15:30:00", vo.getOccurredAt());
        assertEquals("5", vo.getReportedBy());
        assertEquals("RESOLVED", vo.getStatus());
        assertEquals("9", vo.getAssignedTo());
        assertEquals("更换外壳", vo.getResolution());
        assertEquals("9", vo.getResolvedBy());
        assertEquals("2026-12-19 10:00:00", vo.getResolvedAt());
        assertEquals("8", vo.getVerifiedBy());
        assertEquals("2026-12-19 11:00:00", vo.getVerifiedAt());
        assertEquals("2026-12-18 16:00:00", vo.getCreatedAt());
    }

    @Test
    void page_handlesNullMapperResult() {
        ResourceExceptionQuery query = new ResourceExceptionQuery();
        query.setCompanyId(1L);
        when(exceptionMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void detail_rejectsCompanyMismatch() {
        when(exceptionMapper.selectById(700L)).thenReturn(
                exception(700L, 2L, UsageConstants.EXCEPTION_STATUS_OPEN));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 700L));

        assertTrue(ex.getMessage().contains("异常记录不存在或无权访问"));
    }

    @Test
    void detail_returnsMappedVO() {
        when(exceptionMapper.selectById(700L)).thenReturn(
                exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_OPEN));

        ResourceExceptionVO vo = service.detail(1L, 700L);

        assertEquals("700", vo.getId());
        assertEquals("GAD-REP-000001", vo.getExceptionNo());
        assertEquals("OPEN", vo.getStatus());
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsMissingCompanyId() {
        ResourceExceptionUpsertRequest request = createRequest();
        request.setCompanyId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void create_rejectsMissingResourceId() {
        ResourceExceptionUpsertRequest request = createRequest();
        request.setResourceId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("异常资源ID不能为空"));
    }

    @Test
    void create_rejectsInvalidExceptionType() {
        ResourceExceptionUpsertRequest request = createRequest();
        request.setExceptionType("UNKNOWN");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("异常类型不正确：UNKNOWN"));
    }

    @Test
    void create_rejectsInvalidSeverity() {
        ResourceExceptionUpsertRequest request = createRequest();
        request.setSeverity("EXTREME");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("严重程度不正确：EXTREME"));
    }

    @Test
    void create_rejectsBlankDescription() {
        ResourceExceptionUpsertRequest request = createRequest();
        request.setDescription("  ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("异常描述不能为空"));
    }

    @Test
    void create_rejectsMissingResource() {
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("异常资源不存在或无权访问"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsFailedNumberGeneration() {
        when(archiveMapper.selectById(10L)).thenReturn(
                resource(10L, 1L, UsageConstants.RESOURCE_STATUS_AVAILABLE));
        when(numberGenerator.next(UsageConstants.NUMBER_EXCEPTION, null)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("异常编号生成失败"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_persistsOpenRecordAndDefaultsSeverity() {
        ResourceExceptionUpsertRequest request = createRequest();
        request.setSeverity(null);
        when(archiveMapper.selectById(10L)).thenReturn(
                resource(10L, 1L, UsageConstants.RESOURCE_STATUS_AVAILABLE));
        when(numberGenerator.next(UsageConstants.NUMBER_EXCEPTION, null)).thenReturn("GAD-REP-000001");
        when(txService.create(any(), any(), anyString(), anyString())).thenReturn(700L);

        String id = service.create(request, "k");

        assertEquals("700", id);
        ArgumentCaptor<ResourceException> captor = ArgumentCaptor.forClass(ResourceException.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        ResourceException saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-REP-000001", saved.getExceptionNo());
        assertEquals(10L, saved.getResourceId());
        assertEquals("DAMAGE", saved.getExceptionType());
        assertEquals(UsageConstants.EXCEPTION_SEVERITY_DEFAULT, saved.getSeverity());
        assertEquals("外壳破损", saved.getDescription());
        assertEquals(LocalDateTime.of(2026, 12, 18, 15, 30), saved.getOccurredAt());
        assertEquals(2L, saved.getReportedBy());
        assertEquals(UsageConstants.EXCEPTION_STATUS_OPEN, saved.getStatus());
    }

    @Test
    void create_allowsResourceInBlockedStatus() {
        when(archiveMapper.selectById(10L)).thenReturn(
                resource(10L, 1L, UsageConstants.RESOURCE_STATUS_SCRAPPED));
        when(numberGenerator.next(UsageConstants.NUMBER_EXCEPTION, null)).thenReturn("GAD-REP-000001");
        when(txService.create(any(), any(), anyString(), anyString())).thenReturn(700L);

        String id = service.create(createRequest(), "k");

        assertEquals("700", id);
        ArgumentCaptor<ResourceException> captor = ArgumentCaptor.forClass(ResourceException.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals("HIGH", captor.getValue().getSeverity());
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(700L);

        String id = service.create(createRequest(), "k");

        assertEquals("700", id);
        verify(archiveMapper, never()).selectById(any());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(700L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void update_rejectsNonEditableStatus() {
        when(exceptionMapper.selectById(700L)).thenReturn(
                exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_PROCESSING));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(700L, createRequest(), "k"));

        assertTrue(ex.getMessage().contains("仅待处理或已分配状态的异常记录允许修改，当前状态：PROCESSING"));
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_succeedsForOpenRecord() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_OPEN);
        when(exceptionMapper.selectById(700L)).thenReturn(current);
        ResourceExceptionUpsertRequest request = createRequest();
        request.setExceptionType("fault");
        request.setSeverity(null);
        request.setDescription(" 无法开机 ");
        request.setOccurredAt(LocalDateTime.of(2026, 12, 19, 8, 0));

        service.update(700L, request, "k");

        ArgumentCaptor<ResourceException> patchCaptor = ArgumentCaptor.forClass(ResourceException.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(operator), eq("k"), anyString());
        ResourceException patch = patchCaptor.getValue();
        assertEquals(700L, patch.getId());
        assertEquals("FAULT", patch.getExceptionType());
        assertEquals(UsageConstants.EXCEPTION_SEVERITY_DEFAULT, patch.getSeverity());
        assertEquals("无法开机", patch.getDescription());
        assertEquals(LocalDateTime.of(2026, 12, 19, 8, 0), patch.getOccurredAt());
    }

    @Test
    void update_succeedsForAssignedRecord() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_ASSIGNED);
        when(exceptionMapper.selectById(700L)).thenReturn(current);

        service.update(700L, createRequest(), "k");

        verify(txService).update(eq(current), any(ResourceException.class), eq(operator), eq("k"), anyString());
    }

    @Test
    void update_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(700L);

        service.update(700L, createRequest(), "k");

        verify(exceptionMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 分配 / 处理 / 解决 / 复核

    @Test
    void assign_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.assign(1L, 700L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void assign_rejectsMissingAssignedTo() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.assign(1L, 700L, assignRequest(null), "k"));
        assertTrue(ex.getMessage().contains("处理责任人ID不能为空"));
    }

    @Test
    void assign_rejectsNonOpenStatus() {
        when(exceptionMapper.selectById(700L)).thenReturn(
                exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_ASSIGNED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.assign(1L, 700L, assignRequest(9L), "k"));

        assertTrue(ex.getMessage().contains("仅待处理状态的异常记录允许分配，当前状态：ASSIGNED"));
        verify(txService, never()).assign(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void assign_succeeds() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_OPEN);
        when(exceptionMapper.selectById(700L)).thenReturn(current);

        service.assign(1L, 700L, assignRequest(9L), "k");

        verify(txService).assign(eq(current), eq(9L), eq(operator), eq("k"), anyString());
    }

    @Test
    void assign_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(700L);

        service.assign(1L, 700L, assignRequest(9L), "k");

        verify(exceptionMapper, never()).selectById(any());
        verify(txService, never()).assign(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void process_rejectsNonAssignedStatus() {
        when(exceptionMapper.selectById(700L)).thenReturn(
                exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_OPEN));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.process(1L, 700L, "k"));

        assertTrue(ex.getMessage().contains("仅已分配状态的异常记录允许开始处理，当前状态：OPEN"));
        verify(txService, never()).process(any(), any(), anyString(), anyString());
    }

    @Test
    void process_succeeds() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_ASSIGNED);
        when(exceptionMapper.selectById(700L)).thenReturn(current);

        service.process(1L, 700L, "k");

        verify(txService).process(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void process_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(700L);

        service.process(1L, 700L, "k");

        verify(exceptionMapper, never()).selectById(any());
        verify(txService, never()).process(any(), any(), anyString(), anyString());
    }

    @Test
    void resolve_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.resolve(1L, 700L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void resolve_rejectsBlankResolution() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.resolve(1L, 700L, resolveRequest("  "), "k"));
        assertTrue(ex.getMessage().contains("处理结果不能为空"));
    }

    @Test
    void resolve_rejectsNonProcessingStatus() {
        when(exceptionMapper.selectById(700L)).thenReturn(
                exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_ASSIGNED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.resolve(1L, 700L, resolveRequest("已更换外壳"), "k"));

        assertTrue(ex.getMessage().contains("仅处理中状态的异常记录允许解决，当前状态：ASSIGNED"));
        verify(txService, never()).resolve(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void resolve_succeeds() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_PROCESSING);
        when(exceptionMapper.selectById(700L)).thenReturn(current);

        service.resolve(1L, 700L, resolveRequest(" 已更换外壳 "), "k");

        verify(txService).resolve(eq(current), eq("已更换外壳"), eq(operator), eq("k"), anyString());
    }

    @Test
    void resolve_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(700L);

        service.resolve(1L, 700L, resolveRequest("已更换外壳"), "k");

        verify(exceptionMapper, never()).selectById(any());
        verify(txService, never()).resolve(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void verify_rejectsNonResolvedStatus() {
        when(exceptionMapper.selectById(700L)).thenReturn(
                exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_PROCESSING));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.verify(1L, 700L, "k"));

        assertTrue(ex.getMessage().contains("仅已解决状态的异常记录允许复核，当前状态：PROCESSING"));
        verify(txService, never()).verify(any(), any(), anyString(), anyString());
    }

    @Test
    void verify_rejectsResolverSelfVerify() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_RESOLVED);
        current.setResolvedBy(2L);
        when(exceptionMapper.selectById(700L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.verify(1L, 700L, "k"));

        assertTrue(ex.getMessage().contains("复核人不得为解决人"));
        verify(txService, never()).verify(any(), any(), anyString(), anyString());
    }

    @Test
    void verify_succeedsForOtherOperator() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_RESOLVED);
        current.setResolvedBy(7L);
        when(exceptionMapper.selectById(700L)).thenReturn(current);

        service.verify(1L, 700L, "k");

        verify(txService).verify(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void verify_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(700L);

        service.verify(1L, 700L, "k");

        verify(exceptionMapper, never()).selectById(any());
        verify(txService, never()).verify(any(), any(), anyString(), anyString());
    }
}
