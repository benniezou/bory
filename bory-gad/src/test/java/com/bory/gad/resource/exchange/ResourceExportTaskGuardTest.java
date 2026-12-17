package com.bory.gad.resource.exchange;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.exchange.constants.ExchangeConstants;
import com.bory.gad.resource.exchange.domain.ResourceExportTask;
import com.bory.gad.resource.exchange.dto.ResourceExportCompleteRequest;
import com.bory.gad.resource.exchange.dto.ResourceExportFailRequest;
import com.bory.gad.resource.exchange.dto.ResourceExportTaskCreateRequest;
import com.bory.gad.resource.exchange.dto.ResourceExportTaskQuery;
import com.bory.gad.resource.exchange.mapper.ResourceExportTaskMapper;
import com.bory.gad.resource.exchange.service.impl.ResourceExportTaskServiceImpl;
import com.bory.gad.resource.exchange.service.impl.ResourceExportTaskTxService;
import com.bory.gad.resource.exchange.vo.ResourceExportTaskVO;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 导出任务服务守卫：分页/详情公司隔离、申请快照与字段配置 JSON 校验及发号、
 * 完成/失败/过期状态边界与有效期校验、幂等重放。
 */
class ResourceExportTaskGuardTest extends ResourceExchangeGuardTestBase {

    private ResourceExportTaskTxService txService;

    private ResourceExportTaskMapper exportTaskMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceExportTaskServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceExportTaskTxService.class);
        exportTaskMapper = mock(ResourceExportTaskMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceExportTaskServiceImpl(txService, exportTaskMapper, numberGenerator,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceExportTask task(long id, long companyId, String status) {
        ResourceExportTask task = new ResourceExportTask();
        task.setId(id);
        task.setCompanyId(companyId);
        task.setExportNo("GAD-REX-000001");
        task.setExportType(ExchangeConstants.EXPORT_TYPE_RESOURCE);
        task.setQuerySnapshot("{\"status\":\"AVAILABLE\"}");
        task.setFieldConfig("[\"resourceCode\"]");
        task.setPermissionSnapshot("{\"scope\":\"company\"}");
        task.setMaskConfig("{\"phone\":true}");
        task.setStatus(status);
        task.setOperatorId(2L);
        task.setRequestedAt(LocalDateTime.of(2026, 12, 17, 10, 0));
        task.setCreatedAt(LocalDateTime.of(2026, 12, 17, 10, 0));
        return task;
    }

    private ResourceExportTaskCreateRequest createRequest() {
        ResourceExportTaskCreateRequest request = new ResourceExportTaskCreateRequest();
        request.setCompanyId(1L);
        request.setExportType("resource");
        request.setQuerySnapshot(" {\"status\":\"AVAILABLE\"} ");
        request.setFieldConfig("[\"resourceCode\",\"resourceName\"]");
        request.setPermissionSnapshot("{\"scope\":\"company\"}");
        request.setMaskConfig("{\"phone\":true}");
        return request;
    }

    private ResourceExportCompleteRequest completeRequest(int totalRows, Long fileRelationId,
                                                          LocalDateTime expireAt) {
        ResourceExportCompleteRequest request = new ResourceExportCompleteRequest();
        request.setTotalRows(totalRows);
        request.setFileRelationId(fileRelationId);
        request.setExpireAt(expireAt);
        return request;
    }

    private ResourceExportCompleteRequest validCompleteRequest() {
        return completeRequest(12, 88L, LocalDateTime.now().plusDays(7));
    }

    private ResourceExportFailRequest failRequest(String errorMessage) {
        ResourceExportFailRequest request = new ResourceExportFailRequest();
        request.setErrorMessage(errorMessage);
        return request;
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_rejectsNullQuery() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(ex.getMessage().contains("查询条件不能为空"));
    }

    @Test
    void page_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.page(new ResourceExportTaskQuery()));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(exportTaskMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_returnsMappedRecords() {
        ResourceExportTaskQuery query = new ResourceExportTaskQuery();
        query.setCompanyId(1L);
        query.setExportType("history");
        query.setStatus("completed");
        query.setKeyword(" GAD-REX ");
        ResourceExportTask task = task(300L, 1L, ExchangeConstants.EXPORT_STATUS_COMPLETED);
        task.setFileRelationId(88L);
        task.setTotalRows(12);
        task.setCompletedAt(LocalDateTime.of(2026, 12, 17, 10, 5));
        task.setExpireAt(LocalDateTime.of(2026, 12, 24, 10, 5));
        task.setErrorMessage(null);
        Page<ResourceExportTask> source = new Page<>(1, 10);
        source.setTotal(1);
        source.setRecords(List.of(task));
        when(exportTaskMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        ResourceExportTaskVO vo = result.getRecords().get(0);
        assertEquals("300", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-REX-000001", vo.getExportNo());
        assertEquals("RESOURCE", vo.getExportType());
        assertEquals("{\"status\":\"AVAILABLE\"}", vo.getQuerySnapshot());
        assertEquals("[\"resourceCode\"]", vo.getFieldConfig());
        assertEquals("{\"scope\":\"company\"}", vo.getPermissionSnapshot());
        assertEquals("{\"phone\":true}", vo.getMaskConfig());
        assertEquals("COMPLETED", vo.getStatus());
        assertEquals("2", vo.getOperatorId());
        assertEquals("2026-12-17 10:00:00", vo.getRequestedAt());
        assertEquals("2026-12-17 10:05:00", vo.getCompletedAt());
        assertEquals("88", vo.getFileRelationId());
        assertEquals("2026-12-24 10:05:00", vo.getExpireAt());
        assertEquals(12, vo.getTotalRows());
        assertNull(vo.getErrorMessage());
        assertEquals("2026-12-17 10:00:00", vo.getCreatedAt());
    }

    @Test
    void page_handlesNullMapperResult() {
        ResourceExportTaskQuery query = new ResourceExportTaskQuery();
        query.setCompanyId(1L);
        when(exportTaskMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void detail_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(null, 300L));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void detail_rejectsMissingTask() {
        when(exportTaskMapper.selectById(300L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 300L));

        assertTrue(ex.getMessage().contains("导出任务不存在或无权访问"));
    }

    @Test
    void detail_rejectsCompanyMismatch() {
        when(exportTaskMapper.selectById(300L)).thenReturn(
                task(300L, 2L, ExchangeConstants.EXPORT_STATUS_PENDING));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 300L));

        assertTrue(ex.getMessage().contains("导出任务不存在或无权访问"));
    }

    @Test
    void detail_returnsTaskWithRawJsonSnapshots() {
        ResourceExportTask task = task(300L, 1L, ExchangeConstants.EXPORT_STATUS_PENDING);
        when(exportTaskMapper.selectById(300L)).thenReturn(task);

        ResourceExportTaskVO vo = service.detail(1L, 300L);

        assertEquals("300", vo.getId());
        assertEquals("GAD-REX-000001", vo.getExportNo());
        assertEquals("RESOURCE", vo.getExportType());
        assertEquals("{\"status\":\"AVAILABLE\"}", vo.getQuerySnapshot());
        assertEquals("[\"resourceCode\"]", vo.getFieldConfig());
        assertEquals("{\"scope\":\"company\"}", vo.getPermissionSnapshot());
        assertEquals("{\"phone\":true}", vo.getMaskConfig());
        assertEquals("PENDING", vo.getStatus());
        assertEquals("2", vo.getOperatorId());
        assertEquals("2026-12-17 10:00:00", vo.getRequestedAt());
    }

    // ------------------------------------------------------------ 创建

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsMissingCompanyId() {
        ResourceExportTaskCreateRequest request = createRequest();
        request.setCompanyId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void create_rejectsInvalidExportType() {
        ResourceExportTaskCreateRequest request = createRequest();
        request.setExportType("BAD");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("导出类型不正确：BAD"));
    }

    @Test
    void create_rejectsBlankQuerySnapshot() {
        ResourceExportTaskCreateRequest request = createRequest();
        request.setQuerySnapshot("  ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("查询条件快照不能为空"));
    }

    @Test
    void create_rejectsInvalidQuerySnapshotJson() {
        ResourceExportTaskCreateRequest request = createRequest();
        request.setQuerySnapshot("{broken");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("查询条件快照必须是合法的 JSON"));
    }

    @Test
    void create_rejectsBlankFieldConfig() {
        ResourceExportTaskCreateRequest request = createRequest();
        request.setFieldConfig(" ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("导出字段配置不能为空"));
    }

    @Test
    void create_rejectsInvalidPermissionSnapshot() {
        ResourceExportTaskCreateRequest request = createRequest();
        request.setPermissionSnapshot("not-json");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("授权范围快照必须是合法的 JSON"));
    }

    @Test
    void create_rejectsInvalidMaskConfig() {
        ResourceExportTaskCreateRequest request = createRequest();
        request.setMaskConfig("{bad");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("脱敏配置必须是合法的 JSON"));
    }

    @Test
    void create_createsPendingTask() {
        ResourceExportTaskCreateRequest request = createRequest();
        when(numberGenerator.next(eq(ExchangeConstants.NUMBER_EXPORT), any())).thenReturn("GAD-REX-000001");
        when(txService.create(any(ResourceExportTask.class), eq(operator), eq("k"), anyString()))
                .thenReturn(300L);

        String result = service.create(request, "k");

        assertEquals("300", result);
        verify(companyScopeResolver, atLeastOnce()).assertWritable(2L, 1L);
        ArgumentCaptor<ResourceExportTask> captor = ArgumentCaptor.forClass(ResourceExportTask.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        ResourceExportTask task = captor.getValue();
        assertEquals(1L, task.getCompanyId());
        assertEquals("GAD-REX-000001", task.getExportNo());
        assertEquals(ExchangeConstants.EXPORT_TYPE_RESOURCE, task.getExportType());
        assertEquals("{\"status\":\"AVAILABLE\"}", task.getQuerySnapshot());
        assertEquals("[\"resourceCode\",\"resourceName\"]", task.getFieldConfig());
        assertEquals("{\"scope\":\"company\"}", task.getPermissionSnapshot());
        assertEquals("{\"phone\":true}", task.getMaskConfig());
        assertEquals(ExchangeConstants.EXPORT_STATUS_PENDING, task.getStatus());
        assertEquals(2L, task.getOperatorId());
    }

    @Test
    void create_allowsNullMaskConfig() {
        ResourceExportTaskCreateRequest request = createRequest();
        request.setMaskConfig(null);
        when(numberGenerator.next(eq(ExchangeConstants.NUMBER_EXPORT), any())).thenReturn("GAD-REX-000002");
        when(txService.create(any(ResourceExportTask.class), eq(operator), eq("k"), anyString()))
                .thenReturn(301L);

        String result = service.create(request, "k");

        assertEquals("301", result);
        ArgumentCaptor<ResourceExportTask> captor = ArgumentCaptor.forClass(ResourceExportTask.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertNull(captor.getValue().getMaskConfig());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(300L);

        String result = service.create(createRequest(), "k");

        assertEquals("300", result);
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsBlankGeneratedExportNo() {
        when(numberGenerator.next(eq(ExchangeConstants.NUMBER_EXPORT), any())).thenReturn(" ");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("导出任务编号生成失败"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 完成

    @Test
    void complete_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.complete(1L, 300L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void complete_rejectsNullTotalRows() {
        ResourceExportCompleteRequest request = validCompleteRequest();
        request.setTotalRows(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.complete(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("导出记录数不能为空"));
    }

    @Test
    void complete_rejectsNegativeTotalRows() {
        ResourceExportCompleteRequest request = validCompleteRequest();
        request.setTotalRows(-1);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.complete(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("导出记录数不能小于 0"));
    }

    @Test
    void complete_rejectsInvalidFileRelationId() {
        ResourceExportCompleteRequest request = validCompleteRequest();
        request.setFileRelationId(0L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.complete(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("导出文件附件关系ID不能为空"));
    }

    @Test
    void complete_rejectsMissingExpireAt() {
        ResourceExportCompleteRequest request = validCompleteRequest();
        request.setExpireAt(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.complete(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("下载有效期不能为空"));
    }

    @Test
    void complete_rejectsExpireAtNotInFuture() {
        ResourceExportCompleteRequest request = validCompleteRequest();
        request.setExpireAt(LocalDateTime.now().minusMinutes(1));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.complete(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("下载有效期必须晚于当前时间"));
        verify(exportTaskMapper, never()).selectById(any());
    }

    @Test
    void complete_rejectsMissingTask() {
        when(exportTaskMapper.selectById(300L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.complete(1L, 300L, validCompleteRequest(), "k"));

        assertTrue(ex.getMessage().contains("导出任务不存在或无权访问"));
        verify(txService, never()).complete(any(), anyInt(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void complete_rejectsNonCompletableStatus() {
        when(exportTaskMapper.selectById(300L)).thenReturn(
                task(300L, 1L, ExchangeConstants.EXPORT_STATUS_COMPLETED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.complete(1L, 300L, validCompleteRequest(), "k"));

        assertTrue(ex.getMessage().contains("仅待处理或处理中的导出任务允许完成，当前状态：COMPLETED"));
        verify(txService, never()).complete(any(), anyInt(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void complete_completesTask() {
        ResourceExportTask current = task(300L, 1L, ExchangeConstants.EXPORT_STATUS_PROCESSING);
        when(exportTaskMapper.selectById(300L)).thenReturn(current);
        ResourceExportCompleteRequest request = completeRequest(0, 88L, LocalDateTime.now().plusDays(1));

        service.complete(1L, 300L, request, "k");

        verify(companyScopeResolver, atLeastOnce()).assertWritable(2L, 1L);
        verify(txService).complete(eq(current), eq(0), eq(88L), eq(request.getExpireAt()), eq(operator),
                eq("k"), anyString());
    }

    @Test
    void complete_replaysIdempotently() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(300L);

        service.complete(1L, 300L, validCompleteRequest(), "k");

        verify(exportTaskMapper, never()).selectById(any());
        verify(txService, never()).complete(any(), anyInt(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 失败

    @Test
    void fail_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.fail(1L, 300L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void fail_rejectsBlankErrorMessage() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.fail(1L, 300L, failRequest("  "), "k"));
        assertTrue(ex.getMessage().contains("失败原因不能为空"));
    }

    @Test
    void fail_rejectsTooLongErrorMessage() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.fail(1L, 300L, failRequest("e".repeat(1001)), "k"));
        assertTrue(ex.getMessage().contains("失败原因超长，最多 1000 字符"));
    }

    @Test
    void fail_rejectsNonFailableStatus() {
        when(exportTaskMapper.selectById(300L)).thenReturn(
                task(300L, 1L, ExchangeConstants.EXPORT_STATUS_FAILED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.fail(1L, 300L, failRequest("导出异常"), "k"));

        assertTrue(ex.getMessage().contains("仅待处理或处理中的导出任务允许标记失败，当前状态：FAILED"));
        verify(txService, never()).fail(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void fail_marksTaskFailed() {
        ResourceExportTask current = task(300L, 1L, ExchangeConstants.EXPORT_STATUS_PENDING);
        when(exportTaskMapper.selectById(300L)).thenReturn(current);

        service.fail(1L, 300L, failRequest(" 导出超时 "), "k");

        verify(txService).fail(eq(current), eq("导出超时"), eq(operator), eq("k"), anyString());
    }

    @Test
    void fail_replaysIdempotently() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(300L);

        service.fail(1L, 300L, failRequest("导出超时"), "k");

        verify(exportTaskMapper, never()).selectById(any());
        verify(txService, never()).fail(any(), anyString(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 过期

    @Test
    void expire_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.expire(null, 300L, "k"));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void expire_rejectsTerminalStatus() {
        when(exportTaskMapper.selectById(300L)).thenReturn(
                task(300L, 1L, ExchangeConstants.EXPORT_STATUS_EXPIRED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.expire(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("当前状态不允许过期导出任务：EXPIRED"));
        verify(txService, never()).expire(any(), any(), anyString(), anyString());
    }

    @Test
    void expire_expiresCompletedTask() {
        ResourceExportTask current = task(300L, 1L, ExchangeConstants.EXPORT_STATUS_COMPLETED);
        when(exportTaskMapper.selectById(300L)).thenReturn(current);

        service.expire(1L, 300L, "k");

        verify(companyScopeResolver, atLeastOnce()).assertWritable(2L, 1L);
        verify(txService).expire(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void expire_replaysIdempotently() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(300L);

        service.expire(1L, 300L, "k");

        verify(exportTaskMapper, never()).selectById(any());
        verify(txService, never()).expire(any(), any(), anyString(), anyString());
    }
}
