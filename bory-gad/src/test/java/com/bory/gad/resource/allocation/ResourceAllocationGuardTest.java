package com.bory.gad.resource.allocation;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.allocation.constants.AllocationConstants;
import com.bory.gad.resource.allocation.domain.ResourceAllocation;
import com.bory.gad.resource.allocation.domain.ResourceAllocationDepartment;
import com.bory.gad.resource.allocation.domain.ResourceAllocationHistory;
import com.bory.gad.resource.allocation.dto.ResourceAllocationActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationHistoryQuery;
import com.bory.gad.resource.allocation.dto.ResourceAllocationQuery;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationDepartmentMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationHistoryMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationMapper;
import com.bory.gad.resource.allocation.service.impl.ResourceAllocationServiceImpl;
import com.bory.gad.resource.allocation.service.impl.ResourceAllocationTxService;
import com.bory.gad.resource.allocation.vo.ResourceAllocationDepartmentVO;
import com.bory.gad.resource.allocation.vo.ResourceAllocationHistoryVO;
import com.bory.gad.resource.allocation.vo.ResourceAllocationVO;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * 正式分配关系守卫：列表/详情/分配历史映射、仅生效中分配允许结束/召回/过期且必须说明原因、
 * 资源已无其他 ACTIVE 分配时回收资源状态、存在其他生效分配时保留资源状态、幂等重放。
 */
class ResourceAllocationGuardTest extends ResourceAllocationGuardTestBase {

    private static final String BIZ = AllocationConstants.BIZ_ALLOCATION;

    private ResourceAllocationTxService txService;

    private ResourceAllocationMapper allocationMapper;

    private ResourceAllocationDepartmentMapper departmentMapper;

    private ResourceAllocationHistoryMapper historyMapper;

    private ResourceArchiveMapper archiveMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceAllocationServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceAllocationTxService.class);
        allocationMapper = mock(ResourceAllocationMapper.class);
        departmentMapper = mock(ResourceAllocationDepartmentMapper.class);
        historyMapper = mock(ResourceAllocationHistoryMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceAllocationServiceImpl(txService, allocationMapper, departmentMapper, historyMapper,
                archiveMapper, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceAllocation allocation(long id, long companyId, String status) {
        ResourceAllocation allocation = new ResourceAllocation();
        allocation.setId(id);
        allocation.setCompanyId(companyId);
        allocation.setAllocationNo("GAD-RA-000001");
        allocation.setResourceId(10L);
        allocation.setApplicationId(300L);
        allocation.setApplicationLineId(400L);
        allocation.setAllocationType(AllocationConstants.APPLICATION_TYPE_LONG_TERM);
        allocation.setTargetType(AllocationConstants.TARGET_PERSON);
        allocation.setTargetEmployeeId(8L);
        allocation.setAllocatedQty(new BigDecimal("2"));
        allocation.setValidFrom(LocalDateTime.of(2026, 3, 1, 9, 0));
        allocation.setValidTo(LocalDateTime.of(2026, 9, 1, 18, 0));
        allocation.setStatus(status);
        allocation.setManagerDeptId(9L);
        allocation.setManagerEmployeeId(4L);
        allocation.setConfirmedBy(5L);
        allocation.setConfirmedAt(LocalDateTime.of(2026, 3, 1, 10, 0));
        allocation.setCreatedAt(LocalDateTime.of(2026, 3, 1, 10, 0));
        return allocation;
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
        resource.setAssignmentStatus(AllocationConstants.ASSIGNMENT_ALLOCATED);
        resource.setManagerDeptId(9L);
        return resource;
    }

    private ResourceAllocationDepartment department(long id, long allocationId, long companyId, long deptId) {
        ResourceAllocationDepartment department = new ResourceAllocationDepartment();
        department.setId(id);
        department.setAllocationId(allocationId);
        department.setCompanyId(companyId);
        department.setDeptId(deptId);
        department.setUsageScope("共享");
        department.setValidFrom(LocalDateTime.of(2026, 3, 1, 9, 0));
        department.setStatus(AllocationConstants.DEPT_STATUS_ACTIVE);
        department.setCreatedAt(LocalDateTime.of(2026, 3, 1, 9, 0));
        return department;
    }

    private ResourceAllocationActionRequest actionRequest(String reason) {
        ResourceAllocationActionRequest request = new ResourceAllocationActionRequest();
        request.setChangeReason(reason);
        return request;
    }

    private void stubActiveAllocation() {
        ResourceAllocation current = allocation(300L, 1L, AllocationConstants.ALLOCATION_STATUS_ACTIVE);
        when(allocationMapper.selectById(300L)).thenReturn(current);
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
                () -> service.page(new ResourceAllocationQuery()));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(allocationMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_returnsMappedRecords() {
        ResourceAllocationQuery query = new ResourceAllocationQuery();
        query.setCompanyId(1L);
        query.setResourceId(10L);
        query.setStatus("active");
        query.setTargetType("person");
        query.setTargetDeptId(6L);
        query.setTargetEmployeeId(8L);
        query.setKeyword(" GAD-RA ");
        ResourceAllocation entity = allocation(300L, 1L, AllocationConstants.ALLOCATION_STATUS_ACTIVE);
        entity.setTargetDeptId(6L);
        Page<ResourceAllocation> source = new Page<>(1, 10);
        source.setTotal(1);
        source.setRecords(List.of(entity));
        when(allocationMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        ResourceAllocationVO vo = result.getRecords().get(0);
        assertEquals("300", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-RA-000001", vo.getAllocationNo());
        assertEquals("10", vo.getResourceId());
        assertEquals("300", vo.getApplicationId());
        assertEquals("400", vo.getApplicationLineId());
        assertEquals("LONG_TERM", vo.getAllocationType());
        assertEquals("PERSON", vo.getTargetType());
        assertEquals("6", vo.getTargetDeptId());
        assertEquals("8", vo.getTargetEmployeeId());
        assertEquals("2", vo.getAllocatedQty());
        assertEquals("2026-03-01 09:00:00", vo.getValidFrom());
        assertEquals("2026-09-01 18:00:00", vo.getValidTo());
        assertEquals("ACTIVE", vo.getStatus());
        assertEquals("9", vo.getManagerDeptId());
        assertEquals("4", vo.getManagerEmployeeId());
        assertEquals("5", vo.getConfirmedBy());
        assertEquals("2026-03-01 10:00:00", vo.getConfirmedAt());
        assertNull(vo.getEndedBy());
        assertNull(vo.getEndedAt());
        assertNull(vo.getEndReason());
        assertEquals("2026-03-01 10:00:00", vo.getCreatedAt());
        assertNull(vo.getDepartments());
    }

    @Test
    void page_handlesNullMapperResult() {
        ResourceAllocationQuery query = new ResourceAllocationQuery();
        query.setCompanyId(1L);
        when(allocationMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void detail_rejectsCompanyMismatch() {
        when(allocationMapper.selectById(300L)).thenReturn(
                allocation(300L, 2L, AllocationConstants.ALLOCATION_STATUS_ACTIVE));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 300L));

        assertTrue(ex.getMessage().contains("资源分配关系不存在或无权访问"));
        verify(departmentMapper, never()).selectList(any());
    }

    @Test
    void detail_includesDepartments() {
        when(allocationMapper.selectById(300L)).thenReturn(
                allocation(300L, 1L, AllocationConstants.ALLOCATION_STATUS_ACTIVE));
        when(departmentMapper.selectList(any())).thenReturn(List.of(department(500L, 300L, 1L, 6L)));

        ResourceAllocationVO detail = service.detail(1L, 300L);

        assertEquals("300", detail.getId());
        assertNotNull(detail.getDepartments());
        assertEquals(1, detail.getDepartments().size());
        ResourceAllocationDepartmentVO deptVO = detail.getDepartments().get(0);
        assertEquals("500", deptVO.getId());
        assertEquals("300", deptVO.getAllocationId());
        assertEquals("1", deptVO.getCompanyId());
        assertEquals("6", deptVO.getDeptId());
        assertEquals("共享", deptVO.getUsageScope());
        assertEquals("2026-03-01 09:00:00", deptVO.getValidFrom());
        assertNull(deptVO.getValidTo());
        assertEquals("ACTIVE", deptVO.getStatus());
        assertEquals("2026-03-01 09:00:00", deptVO.getCreatedAt());
    }

    @Test
    void detail_handlesNullDepartments() {
        when(allocationMapper.selectById(300L)).thenReturn(
                allocation(300L, 1L, AllocationConstants.ALLOCATION_STATUS_ACTIVE));
        when(departmentMapper.selectList(any())).thenReturn(null);

        ResourceAllocationVO detail = service.detail(1L, 300L);

        assertNotNull(detail.getDepartments());
        assertTrue(detail.getDepartments().isEmpty());
    }

    // ------------------------------------------------------------ 结束

    @Test
    void end_rejectsBlankReason() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.end(1L, 300L, actionRequest("  "), "k"));
        assertTrue(ex.getMessage().contains("结束原因不能为空"));
        verify(allocationMapper, never()).selectById(any());
    }

    @Test
    void end_rejectsNonActiveAllocation() {
        when(allocationMapper.selectById(300L)).thenReturn(
                allocation(300L, 1L, AllocationConstants.ALLOCATION_STATUS_RECALLED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.end(1L, 300L, actionRequest("合同到期"), "k"));

        assertTrue(ex.getMessage().contains("仅生效中的分配关系允许结束，当前状态：RECALLED"));
        verify(archiveMapper, never()).selectById(any());
        verify(txService, never()).terminate(any(), anyString(), anyString(), anyString(), anyString(), any(),
                any(), anyString(), anyString());
    }

    @Test
    void end_rejectsMissingResource() {
        stubActiveAllocation();
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.end(1L, 300L, actionRequest("合同到期"), "k"));

        assertTrue(ex.getMessage().contains("分配资源不存在或无权访问"));
    }

    @Test
    void end_rejectsResourceOfOtherCompany() {
        stubActiveAllocation();
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 2L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.end(1L, 300L, actionRequest("合同到期"), "k"));

        assertTrue(ex.getMessage().contains("分配资源不存在或无权访问"));
    }

    @Test
    void end_releasesResourceWhenNoOtherActive() {
        ResourceAllocation current = allocation(300L, 1L, AllocationConstants.ALLOCATION_STATUS_ACTIVE);
        when(allocationMapper.selectById(300L)).thenReturn(current);
        ResourceArchive resource = resource(10L, 1L);
        when(archiveMapper.selectById(10L)).thenReturn(resource);
        when(allocationMapper.selectCount(any())).thenReturn(0L);

        service.end(1L, 300L, actionRequest("合同到期"), "k");

        verify(txService).terminate(
                eq(current),
                eq(AllocationConstants.ALLOCATION_STATUS_CLOSED),
                eq(AllocationConstants.CHANGE_TYPE_CLOSE),
                eq(AllocationConstants.ACTION_END),
                eq("合同到期"), eq(resource), eq(operator), eq("k"), anyString());
    }

    @Test
    void end_keepsResourceWhenOtherActiveExists() {
        stubActiveAllocation();
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(allocationMapper.selectCount(any())).thenReturn(1L);

        service.end(1L, 300L, actionRequest("合同到期"), "k");

        verify(txService).terminate(any(ResourceAllocation.class),
                eq(AllocationConstants.ALLOCATION_STATUS_CLOSED),
                eq(AllocationConstants.CHANGE_TYPE_CLOSE),
                eq(AllocationConstants.ACTION_END),
                eq("合同到期"), isNull(), eq(operator), eq("k"), anyString());
    }

    @Test
    void end_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.end(1L, 300L, actionRequest("合同到期"), "k");

        verify(allocationMapper, never()).selectById(any());
        verify(txService, never()).terminate(any(), anyString(), anyString(), anyString(), anyString(), any(),
                any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 召回 / 过期

    @Test
    void recall_rejectsMissingReason() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.recall(1L, 300L, null, "k"));
        assertTrue(ex.getMessage().contains("召回原因不能为空"));
    }

    @Test
    void recall_terminatesToRecalled() {
        stubActiveAllocation();
        ResourceArchive resource = resource(10L, 1L);
        when(archiveMapper.selectById(10L)).thenReturn(resource);
        when(allocationMapper.selectCount(any())).thenReturn(0L);
        ResourceAllocationActionRequest request = new ResourceAllocationActionRequest();
        request.setReason("岗位调整");

        service.recall(1L, 300L, request, "k");

        verify(txService).terminate(any(ResourceAllocation.class),
                eq(AllocationConstants.ALLOCATION_STATUS_RECALLED),
                eq(AllocationConstants.CHANGE_TYPE_RECALL),
                eq(AllocationConstants.ACTION_RECALL),
                eq("岗位调整"), eq(resource), eq(operator), eq("k"), anyString());
    }

    @Test
    void expire_rejectsNonActiveAllocation() {
        when(allocationMapper.selectById(300L)).thenReturn(
                allocation(300L, 1L, AllocationConstants.ALLOCATION_STATUS_EXPIRED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.expire(1L, 300L, actionRequest("到期"), "k"));

        assertTrue(ex.getMessage().contains("仅生效中的分配关系允许标记过期，当前状态：EXPIRED"));
    }

    @Test
    void expire_terminatesToExpired() {
        stubActiveAllocation();
        ResourceArchive resource = resource(10L, 1L);
        when(archiveMapper.selectById(10L)).thenReturn(resource);
        when(allocationMapper.selectCount(any())).thenReturn(0L);

        service.expire(1L, 300L, actionRequest("到期"), "k");

        verify(txService).terminate(any(ResourceAllocation.class),
                eq(AllocationConstants.ALLOCATION_STATUS_EXPIRED),
                eq(AllocationConstants.CHANGE_TYPE_EXPIRE),
                eq(AllocationConstants.ACTION_EXPIRE),
                eq("到期"), eq(resource), eq(operator), eq("k"), anyString());
    }

    // ------------------------------------------------------------ 分配历史

    @Test
    void history_rejectsNullQuery() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.history(null));
        assertTrue(ex.getMessage().contains("查询条件不能为空"));
    }

    @Test
    void history_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.history(new ResourceAllocationHistoryQuery()));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(historyMapper, never()).selectPage(any(), any());
    }

    @Test
    void history_returnsMappedRecords() {
        ResourceAllocationHistoryQuery query = new ResourceAllocationHistoryQuery();
        query.setCompanyId(1L);
        query.setResourceId(10L);
        query.setAllocationId(300L);
        query.setChangeType("recall");
        ResourceAllocationHistory entity = new ResourceAllocationHistory();
        entity.setId(600L);
        entity.setCompanyId(1L);
        entity.setResourceId(10L);
        entity.setAllocationId(300L);
        entity.setChangeType(AllocationConstants.CHANGE_TYPE_RECALL);
        entity.setBeforeSnapshot("{\"status\":\"ACTIVE\"}");
        entity.setAfterSnapshot("{\"status\":\"RECALLED\"}");
        entity.setChangeReason("岗位调整");
        entity.setSourceType(AllocationConstants.SOURCE_TYPE_ALLOCATION);
        entity.setSourceId(300L);
        entity.setOperatorId(2L);
        entity.setOperatedAt(LocalDateTime.of(2026, 3, 2, 10, 0));
        entity.setCreatedAt(LocalDateTime.of(2026, 3, 2, 10, 0));
        Page<ResourceAllocationHistory> source = new Page<>(1, 10);
        source.setTotal(1);
        source.setRecords(List.of(entity));
        when(historyMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.history(query);

        assertEquals(1, result.getRecords().size());
        ResourceAllocationHistoryVO vo = result.getRecords().get(0);
        assertEquals("600", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("10", vo.getResourceId());
        assertEquals("300", vo.getAllocationId());
        assertEquals("RECALL", vo.getChangeType());
        assertEquals("{\"status\":\"ACTIVE\"}", vo.getBeforeSnapshot());
        assertEquals("{\"status\":\"RECALLED\"}", vo.getAfterSnapshot());
        assertEquals("岗位调整", vo.getChangeReason());
        assertEquals("ALLOCATION", vo.getSourceType());
        assertEquals("300", vo.getSourceId());
        assertEquals("2", vo.getOperatorId());
        assertEquals("2026-03-02 10:00:00", vo.getOperatedAt());
        assertEquals("2026-03-02 10:00:00", vo.getCreatedAt());
    }

    @Test
    void history_handlesNullMapperResult() {
        ResourceAllocationHistoryQuery query = new ResourceAllocationHistoryQuery();
        query.setCompanyId(1L);
        when(historyMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.history(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }
}
