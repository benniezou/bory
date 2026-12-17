package com.bory.gad.resource.allocation;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.allocation.constants.AllocationConstants;
import com.bory.gad.resource.allocation.domain.ResourceAllocation;
import com.bory.gad.resource.allocation.domain.ResourceRecovery;
import com.bory.gad.resource.allocation.dto.ResourceRecoveryActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceRecoveryQuery;
import com.bory.gad.resource.allocation.dto.ResourceRecoveryUpsertRequest;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationMapper;
import com.bory.gad.resource.allocation.mapper.ResourceRecoveryMapper;
import com.bory.gad.resource.allocation.service.impl.ResourceRecoveryServiceImpl;
import com.bory.gad.resource.allocation.service.impl.ResourceRecoveryTxService;
import com.bory.gad.resource.allocation.vo.ResourceRecoveryVO;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * 资源回收记录守卫：建单校验（资源可回收/回收类型/原因/关联分配匹配）、单号生成与幂等重放、
 * 草稿独占修改、提交、确认时仅 ACTIVE 分配传递为召回对象、驳回/取消原因与状态边界。
 */
class ResourceRecoveryGuardTest extends ResourceAllocationGuardTestBase {

    private static final String BIZ = AllocationConstants.BIZ_RECOVERY;

    private ResourceRecoveryTxService txService;

    private ResourceRecoveryMapper recoveryMapper;

    private ResourceArchiveMapper archiveMapper;

    private ResourceAllocationMapper allocationMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceRecoveryServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceRecoveryTxService.class);
        recoveryMapper = mock(ResourceRecoveryMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        allocationMapper = mock(ResourceAllocationMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceRecoveryServiceImpl(txService, recoveryMapper, archiveMapper, allocationMapper,
                numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceRecovery recovery(long id, long companyId, String status) {
        ResourceRecovery recovery = new ResourceRecovery();
        recovery.setId(id);
        recovery.setCompanyId(companyId);
        recovery.setRecoveryNo("GAD-RR-000001");
        recovery.setResourceId(10L);
        recovery.setAllocationId(300L);
        recovery.setRecoveryType(AllocationConstants.RECOVERY_TYPE_VOLUNTARY);
        recovery.setRecoveryReason("不再使用");
        recovery.setRecoveryLocationId(20L);
        recovery.setResourceCondition("完好");
        recovery.setStatus(status);
        return recovery;
    }

    private ResourceArchive resource(long id, long companyId) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setCategoryId(5L);
        resource.setResourceCode("GAD-RS-000010");
        resource.setResourceName("笔记本");
        resource.setManagementMode(ResourceArchiveConstants.MODE_INDIVIDUAL);
        resource.setStatus(ResourceArchiveConstants.STATUS_IN_USE);
        resource.setManagerDeptId(9L);
        return resource;
    }

    private ResourceAllocation allocation(long id, long companyId, long resourceId, String status) {
        ResourceAllocation allocation = new ResourceAllocation();
        allocation.setId(id);
        allocation.setCompanyId(companyId);
        allocation.setResourceId(resourceId);
        allocation.setStatus(status);
        return allocation;
    }

    private ResourceRecoveryUpsertRequest createRequest() {
        ResourceRecoveryUpsertRequest request = new ResourceRecoveryUpsertRequest();
        request.setCompanyId(1L);
        request.setResourceId(10L);
        request.setAllocationId(300L);
        request.setRecoveryType("voluntary");
        request.setRecoveryReason("不再使用");
        request.setRecoveryLocationId(20L);
        request.setResourceCondition("完好");
        return request;
    }

    private ResourceRecoveryActionRequest actionRequest(String reason) {
        ResourceRecoveryActionRequest request = new ResourceRecoveryActionRequest();
        request.setChangeReason(reason);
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
                () -> service.page(new ResourceRecoveryQuery()));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(recoveryMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_returnsMappedRecords() {
        ResourceRecoveryQuery query = new ResourceRecoveryQuery();
        query.setCompanyId(1L);
        query.setResourceId(10L);
        query.setStatus("submitted");
        query.setRecoveryType("voluntary");
        query.setKeyword(" GAD-RR ");
        Page<ResourceRecovery> source = new Page<>(1, 10);
        source.setTotal(1);
        source.setRecords(List.of(recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED)));
        when(recoveryMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        ResourceRecoveryVO vo = result.getRecords().get(0);
        assertEquals("320", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-RR-000001", vo.getRecoveryNo());
        assertEquals("10", vo.getResourceId());
        assertEquals("300", vo.getAllocationId());
        assertEquals("VOLUNTARY", vo.getRecoveryType());
        assertEquals("不再使用", vo.getRecoveryReason());
        assertEquals("20", vo.getRecoveryLocationId());
        assertEquals("完好", vo.getResourceCondition());
        assertEquals("SUBMITTED", vo.getStatus());
    }

    @Test
    void page_handlesNullMapperResult() {
        ResourceRecoveryQuery query = new ResourceRecoveryQuery();
        query.setCompanyId(1L);
        when(recoveryMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void detail_rejectsCompanyMismatch() {
        when(recoveryMapper.selectById(320L)).thenReturn(
                recovery(320L, 2L, AllocationConstants.RECOVERY_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 320L));

        assertTrue(ex.getMessage().contains("资源回收记录不存在或无权访问"));
    }

    @Test
    void detail_returnsMappedRecord() {
        when(recoveryMapper.selectById(320L)).thenReturn(
                recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_DRAFT));

        ResourceRecoveryVO detail = service.detail(1L, 320L);

        assertEquals("320", detail.getId());
        assertEquals("1", detail.getCompanyId());
        assertEquals("GAD-RR-000001", detail.getRecoveryNo());
        assertEquals("10", detail.getResourceId());
        assertEquals("300", detail.getAllocationId());
        assertEquals("VOLUNTARY", detail.getRecoveryType());
        assertEquals("不再使用", detail.getRecoveryReason());
        assertEquals("20", detail.getRecoveryLocationId());
        assertEquals("完好", detail.getResourceCondition());
        assertEquals("DRAFT", detail.getStatus());
        assertNull(detail.getRecoveredBy());
        assertNull(detail.getConfirmedBy());
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsMissingCompanyId() {
        ResourceRecoveryUpsertRequest request = createRequest();
        request.setCompanyId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void create_rejectsMissingResourceId() {
        ResourceRecoveryUpsertRequest request = createRequest();
        request.setResourceId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("回收资源ID不能为空"));
    }

    @Test
    void create_rejectsInvalidRecoveryType() {
        ResourceRecoveryUpsertRequest request = createRequest();
        request.setRecoveryType("BAD");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("回收类型不正确：BAD"));
    }

    @Test
    void create_rejectsBlankReason() {
        ResourceRecoveryUpsertRequest request = createRequest();
        request.setRecoveryReason("  ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("回收原因不能为空"));
    }

    @Test
    void create_rejectsMissingResource() {
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("回收资源不存在或无权访问"));
    }

    @Test
    void create_rejectsBlockedResource() {
        ResourceArchive resource = resource(10L, 1L);
        resource.setStatus(ResourceArchiveConstants.STATUS_SCRAPPED);
        when(archiveMapper.selectById(10L)).thenReturn(resource);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("资源当前状态不允许回收：SCRAPPED"));
    }

    @Test
    void create_rejectsMissingAllocation() {
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(allocationMapper.selectById(300L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("分配关系不存在或无权访问"));
    }

    @Test
    void create_rejectsAllocationResourceMismatch() {
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(allocationMapper.selectById(300L)).thenReturn(
                allocation(300L, 1L, 99L, AllocationConstants.ALLOCATION_STATUS_ACTIVE));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("分配关系与回收资源不匹配"));
    }

    @Test
    void create_rejectsFailedNumberGeneration() {
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(allocationMapper.selectById(300L)).thenReturn(
                allocation(300L, 1L, 10L, AllocationConstants.ALLOCATION_STATUS_ACTIVE));
        when(numberGenerator.next(AllocationConstants.NUMBER_RECOVERY, null)).thenReturn("");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("回收单号生成失败"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_generatesNumberAndPersistsDraft() {
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(allocationMapper.selectById(300L)).thenReturn(
                allocation(300L, 1L, 10L, AllocationConstants.ALLOCATION_STATUS_ACTIVE));
        when(numberGenerator.next(AllocationConstants.NUMBER_RECOVERY, null)).thenReturn("GAD-RR-000001");
        when(txService.create(any(), any(), anyString(), anyString())).thenReturn(320L);

        String id = service.create(createRequest(), "k");

        assertEquals("320", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<ResourceRecovery> captor = ArgumentCaptor.forClass(ResourceRecovery.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        ResourceRecovery saved = captor.getValue();
        assertNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-RR-000001", saved.getRecoveryNo());
        assertEquals(AllocationConstants.RECOVERY_STATUS_DRAFT, saved.getStatus());
        assertEquals(10L, saved.getResourceId());
        assertEquals(300L, saved.getAllocationId());
        assertEquals(AllocationConstants.RECOVERY_TYPE_VOLUNTARY, saved.getRecoveryType());
        assertEquals("不再使用", saved.getRecoveryReason());
        assertEquals(20L, saved.getRecoveryLocationId());
        assertEquals("完好", saved.getResourceCondition());
    }

    @Test
    void create_withoutAllocationSkipsAllocationLookup() {
        ResourceRecoveryUpsertRequest request = createRequest();
        request.setAllocationId(null);
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(numberGenerator.next(AllocationConstants.NUMBER_RECOVERY, null)).thenReturn("GAD-RR-000001");
        when(txService.create(any(), any(), anyString(), anyString())).thenReturn(320L);

        String id = service.create(request, "k");

        assertEquals("320", id);
        verify(allocationMapper, never()).selectById(any());
        ArgumentCaptor<ResourceRecovery> captor = ArgumentCaptor.forClass(ResourceRecovery.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertNull(captor.getValue().getAllocationId());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(320L);

        String id = service.create(createRequest(), "k");

        assertEquals("320", id);
        verify(archiveMapper, never()).selectById(any());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(320L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void update_rejectsNonDraftRecovery() {
        when(recoveryMapper.selectById(320L)).thenReturn(
                recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(320L, createRequest(), "k"));

        assertTrue(ex.getMessage().contains("仅草稿状态的回收记录允许修改，当前状态：SUBMITTED"));
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_updatesDraft() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_DRAFT);
        when(recoveryMapper.selectById(320L)).thenReturn(current);
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(allocationMapper.selectById(300L)).thenReturn(
                allocation(300L, 1L, 10L, AllocationConstants.ALLOCATION_STATUS_ACTIVE));
        ResourceRecoveryUpsertRequest request = createRequest();
        request.setRecoveryReason("改为其他");
        request.setRecoveryType("other");

        service.update(320L, request, "k");

        ArgumentCaptor<ResourceRecovery> captor = ArgumentCaptor.forClass(ResourceRecovery.class);
        verify(txService).update(eq(current), captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(320L, captor.getValue().getId());
        assertEquals("改为其他", captor.getValue().getRecoveryReason());
        assertEquals(AllocationConstants.RECOVERY_TYPE_OTHER, captor.getValue().getRecoveryType());
    }

    @Test
    void update_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(320L);

        service.update(320L, createRequest(), "k");

        verify(recoveryMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 提交

    @Test
    void submit_rejectsNonDraftRecovery() {
        when(recoveryMapper.selectById(320L)).thenReturn(
                recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_CONFIRMED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 320L, "k"));

        assertTrue(ex.getMessage().contains("仅草稿状态的回收记录允许提交，当前状态：CONFIRMED"));
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    @Test
    void submit_succeedsForDraft() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_DRAFT);
        when(recoveryMapper.selectById(320L)).thenReturn(current);

        service.submit(1L, 320L, "k");

        verify(txService).submit(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void submit_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(320L);

        service.submit(1L, 320L, "k");

        verify(recoveryMapper, never()).selectById(any());
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 确认

    @Test
    void confirm_rejectsNonSubmittedRecovery() {
        when(recoveryMapper.selectById(320L)).thenReturn(
                recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 320L, "k"));

        assertTrue(ex.getMessage().contains("仅已提交状态的回收记录允许确认，当前状态：DRAFT"));
        verify(txService, never()).confirm(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void confirm_rejectsMissingResource() {
        when(recoveryMapper.selectById(320L)).thenReturn(
                recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED));
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 320L, "k"));

        assertTrue(ex.getMessage().contains("回收资源不存在或无权访问"));
    }

    @Test
    void confirm_passesActiveAllocation() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        when(recoveryMapper.selectById(320L)).thenReturn(current);
        ResourceArchive resource = resource(10L, 1L);
        when(archiveMapper.selectById(10L)).thenReturn(resource);
        ResourceAllocation allocation = allocation(300L, 1L, 10L, AllocationConstants.ALLOCATION_STATUS_ACTIVE);
        when(allocationMapper.selectById(300L)).thenReturn(allocation);

        service.confirm(1L, 320L, "k");

        verify(txService).confirm(eq(current), eq(resource), eq(allocation), eq(operator), eq("k"), anyString());
    }

    @Test
    void confirm_passesNullAllocationWhenInactive() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        when(recoveryMapper.selectById(320L)).thenReturn(current);
        ResourceArchive resource = resource(10L, 1L);
        when(archiveMapper.selectById(10L)).thenReturn(resource);
        when(allocationMapper.selectById(300L)).thenReturn(
                allocation(300L, 1L, 10L, AllocationConstants.ALLOCATION_STATUS_RECALLED));

        service.confirm(1L, 320L, "k");

        verify(txService).confirm(eq(current), eq(resource), isNull(), eq(operator), eq("k"), anyString());
    }

    @Test
    void confirm_passesNullAllocationWhenNoAllocationId() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        current.setAllocationId(null);
        when(recoveryMapper.selectById(320L)).thenReturn(current);
        ResourceArchive resource = resource(10L, 1L);
        when(archiveMapper.selectById(10L)).thenReturn(resource);

        service.confirm(1L, 320L, "k");

        verify(allocationMapper, never()).selectById(any());
        verify(txService).confirm(eq(current), eq(resource), isNull(), eq(operator), eq("k"), anyString());
    }

    @Test
    void confirm_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(320L);

        service.confirm(1L, 320L, "k");

        verify(recoveryMapper, never()).selectById(any());
        verify(txService, never()).confirm(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 驳回 / 取消

    @Test
    void reject_rejectsMissingReason() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reject(1L, 320L, null, "k"));
        assertTrue(ex.getMessage().contains("驳回原因不能为空"));
    }

    @Test
    void reject_rejectsNonSubmittedRecovery() {
        when(recoveryMapper.selectById(320L)).thenReturn(
                recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reject(1L, 320L, actionRequest("物品损坏"), "k"));

        assertTrue(ex.getMessage().contains("仅已提交状态的回收记录允许驳回，当前状态：DRAFT"));
        verify(txService, never()).reject(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void reject_succeedsForSubmitted() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        when(recoveryMapper.selectById(320L)).thenReturn(current);

        service.reject(1L, 320L, actionRequest("物品损坏"), "k");

        verify(txService).reject(eq(current), eq("物品损坏"), eq(operator), eq("k"), anyString());
    }

    @Test
    void reject_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(320L);

        service.reject(1L, 320L, actionRequest("物品损坏"), "k");

        verify(recoveryMapper, never()).selectById(any());
        verify(txService, never()).reject(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void cancel_rejectsMissingReason() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 320L, null, "k"));
        assertTrue(ex.getMessage().contains("取消原因不能为空"));
    }

    @Test
    void cancel_rejectsNonCancellableRecovery() {
        when(recoveryMapper.selectById(320L)).thenReturn(
                recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_CONFIRMED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 320L, actionRequest("取消"), "k"));

        assertTrue(ex.getMessage().contains("当前状态不允许取消回收记录：CONFIRMED"));
        verify(txService, never()).cancel(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void cancel_succeedsForDraft() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_DRAFT);
        when(recoveryMapper.selectById(320L)).thenReturn(current);

        service.cancel(1L, 320L, actionRequest("取消回收"), "k");

        verify(txService).cancel(eq(current), eq("取消回收"), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_succeedsForSubmittedWithReasonAlias() {
        ResourceRecovery current = recovery(320L, 1L, AllocationConstants.RECOVERY_STATUS_SUBMITTED);
        when(recoveryMapper.selectById(320L)).thenReturn(current);
        ResourceRecoveryActionRequest request = new ResourceRecoveryActionRequest();
        request.setReason("取消回收");

        service.cancel(1L, 320L, request, "k");

        verify(txService).cancel(eq(current), eq("取消回收"), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(320L);

        service.cancel(1L, 320L, actionRequest("取消回收"), "k");

        verify(recoveryMapper, never()).selectById(any());
        verify(txService, never()).cancel(any(), any(), any(), anyString(), anyString());
    }
}
