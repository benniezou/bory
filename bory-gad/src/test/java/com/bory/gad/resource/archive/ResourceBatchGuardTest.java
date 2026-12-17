package com.bory.gad.resource.archive;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.dto.ResourceBatchQuery;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceBatchMapper;
import com.bory.gad.resource.archive.service.impl.ResourceBatchServiceImpl;
import com.bory.gad.resource.archive.vo.ResourceBatchVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 资源批次查询守卫：批次表无 company_id，统一经 gad_resource 归属做公司隔离，
 * 覆盖入参校验、资源过滤、空资源集合短路与详情越权拦截。
 */
class ResourceBatchGuardTest extends ResourceArchiveGuardTestBase {

    private ResourceArchiveMapper archiveMapper;

    private ResourceBatchMapper batchMapper;

    private ResourceBatchServiceImpl service;

    @BeforeEach
    void setUp() {
        archiveMapper = mock(ResourceArchiveMapper.class);
        batchMapper = mock(ResourceBatchMapper.class);
        service = new ResourceBatchServiceImpl(archiveMapper, batchMapper);
    }

    private ResourceArchive archive(long id, long companyId) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setResourceName("投影仪");
        resource.setStatus(ResourceArchiveConstants.STATUS_AVAILABLE);
        return resource;
    }

    private ResourceBatch batch(long id, long resourceId) {
        ResourceBatch batch = new ResourceBatch();
        batch.setId(id);
        batch.setResourceId(resourceId);
        batch.setBatchNo("GAD-RS-000001-B001");
        batch.setTotalQty(new BigDecimal("10"));
        batch.setAvailableQty(new BigDecimal("6"));
        batch.setAssignedQty(new BigDecimal("2"));
        batch.setBorrowedQty(new BigDecimal("1"));
        batch.setMaintenanceQty(new BigDecimal("0"));
        batch.setScrappedQty(new BigDecimal("1"));
        batch.setUnitCode("台");
        batch.setVersionNo(3L);
        batch.setCreatedAt(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        batch.setUpdatedAt(LocalDateTime.of(2026, 1, 2, 3, 4, 6));
        return batch;
    }

    @Test
    void page_rejectsNullQuery() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(ex.getMessage().contains("查询条件不能为空"));
    }

    @Test
    void page_rejectsMissingCompanyId() {
        ResourceBatchQuery query = new ResourceBatchQuery();

        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(batchMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_rejectsResourceOfOtherCompany() {
        ResourceBatchQuery query = new ResourceBatchQuery();
        query.setCompanyId(1L);
        query.setResourceId(10L);
        when(archiveMapper.selectById(10L)).thenReturn(archive(10L, 2L));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));

        assertTrue(ex.getMessage().contains("资源批次不存在或无权访问"));
        verify(batchMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_returnsEmptyWhenCompanyHasNoResources() {
        ResourceBatchQuery query = new ResourceBatchQuery();
        query.setCompanyId(1L);
        when(archiveMapper.selectList(any())).thenReturn(List.of());

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
        verify(batchMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_filtersByResourceAndKeyword() {
        ResourceBatchQuery query = new ResourceBatchQuery();
        query.setCompanyId(1L);
        query.setResourceId(10L);
        query.setKeyword(" B001 ");
        when(archiveMapper.selectById(10L)).thenReturn(archive(10L, 1L));
        Page<ResourceBatch> source = new Page<>(1, 10);
        source.setTotal(1);
        source.setRecords(List.of(batch(600L, 10L)));
        when(batchMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        ResourceBatchVO vo = result.getRecords().get(0);
        assertEquals("600", vo.getId());
        assertEquals("10", vo.getResourceId());
        assertEquals("GAD-RS-000001-B001", vo.getBatchNo());
        assertEquals("10", vo.getTotalQty());
        assertEquals("6", vo.getAvailableQty());
        assertEquals("2", vo.getAssignedQty());
        assertEquals("1", vo.getBorrowedQty());
        assertEquals("0", vo.getMaintenanceQty());
        assertEquals("1", vo.getScrappedQty());
        assertEquals("台", vo.getUnitCode());
        assertEquals(3L, vo.getVersionNo());
        assertEquals("2026-01-02 03:04:05", vo.getCreatedAt());
        assertEquals("2026-01-02 03:04:06", vo.getUpdatedAt());
        verify(archiveMapper, never()).selectList(any());
    }

    @Test
    void page_handlesNullMapperResult() {
        ResourceBatchQuery query = new ResourceBatchQuery();
        query.setCompanyId(1L);
        query.setResourceId(10L);
        when(archiveMapper.selectById(10L)).thenReturn(archive(10L, 1L));
        when(batchMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void detail_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(null, 600L));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(batchMapper, never()).selectById(any());
    }

    @Test
    void detail_rejectsMissingBatch() {
        when(batchMapper.selectById(600L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 600L));

        assertTrue(ex.getMessage().contains("资源批次不存在或无权访问"));
        verify(archiveMapper, never()).selectById(any());
    }

    @Test
    void detail_rejectsCompanyMismatchViaResource() {
        when(batchMapper.selectById(600L)).thenReturn(batch(600L, 10L));
        when(archiveMapper.selectById(10L)).thenReturn(archive(10L, 2L));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 600L));

        assertTrue(ex.getMessage().contains("资源批次不存在或无权访问"));
    }

    @Test
    void detail_rejectsWhenOwningResourceMissing() {
        when(batchMapper.selectById(600L)).thenReturn(batch(600L, 10L));
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 600L));

        assertTrue(ex.getMessage().contains("资源批次不存在或无权访问"));
    }

    @Test
    void detail_returnsMappedVO() {
        when(batchMapper.selectById(600L)).thenReturn(batch(600L, 10L));
        when(archiveMapper.selectById(10L)).thenReturn(archive(10L, 1L));

        ResourceBatchVO vo = service.detail(1L, 600L);

        assertEquals("600", vo.getId());
        assertEquals("10", vo.getResourceId());
        assertEquals("GAD-RS-000001-B001", vo.getBatchNo());
        assertEquals("10", vo.getTotalQty());
        assertEquals("6", vo.getAvailableQty());
        assertEquals("台", vo.getUnitCode());
        assertEquals(3L, vo.getVersionNo());
    }

    @Test
    void detail_handlesNullOptionalFields() {
        ResourceBatch empty = new ResourceBatch();
        empty.setId(601L);
        empty.setResourceId(10L);
        when(batchMapper.selectById(601L)).thenReturn(empty);
        when(archiveMapper.selectById(10L)).thenReturn(archive(10L, 1L));

        ResourceBatchVO vo = service.detail(1L, 601L);

        assertEquals("601", vo.getId());
        assertEquals(null, vo.getTotalQty());
        assertEquals(null, vo.getUnitCode());
        assertEquals(null, vo.getVersionNo());
    }
}
