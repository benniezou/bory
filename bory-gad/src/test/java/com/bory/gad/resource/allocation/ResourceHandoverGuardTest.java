package com.bory.gad.resource.allocation;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.allocation.constants.AllocationConstants;
import com.bory.gad.resource.allocation.domain.ResourceAllocation;
import com.bory.gad.resource.allocation.domain.ResourceHandover;
import com.bory.gad.resource.allocation.domain.ResourceHandoverLine;
import com.bory.gad.resource.allocation.dto.ResourceHandoverActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceHandoverLineRequest;
import com.bory.gad.resource.allocation.dto.ResourceHandoverQuery;
import com.bory.gad.resource.allocation.dto.ResourceHandoverUpsertRequest;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationMapper;
import com.bory.gad.resource.allocation.mapper.ResourceHandoverLineMapper;
import com.bory.gad.resource.allocation.mapper.ResourceHandoverMapper;
import com.bory.gad.resource.allocation.service.impl.ResourceHandoverServiceImpl;
import com.bory.gad.resource.allocation.service.impl.ResourceHandoverTxService;
import com.bory.gad.resource.allocation.vo.ResourceHandoverLineVO;
import com.bory.gad.resource.allocation.vo.ResourceHandoverVO;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 资源交接单守卫：建单校验（交接类型/日期/原因/明细资源可交接/关联分配匹配）、单号生成与幂等重放、
 * 草稿独占修改、提交明细非空、接收确认人不得为提交人及确认时逐行装载资源、驳回/取消原因与状态边界。
 */
class ResourceHandoverGuardTest extends ResourceAllocationGuardTestBase {

    private static final String BIZ = AllocationConstants.BIZ_HANDOVER;

    private ResourceHandoverTxService txService;

    private ResourceHandoverMapper handoverMapper;

    private ResourceHandoverLineMapper lineMapper;

    private ResourceArchiveMapper archiveMapper;

    private ResourceAllocationMapper allocationMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceHandoverServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceHandoverTxService.class);
        handoverMapper = mock(ResourceHandoverMapper.class);
        lineMapper = mock(ResourceHandoverLineMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        allocationMapper = mock(ResourceAllocationMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceHandoverServiceImpl(txService, handoverMapper, lineMapper, archiveMapper,
                allocationMapper, numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceHandover handover(long id, long companyId, String status) {
        ResourceHandover handover = new ResourceHandover();
        handover.setId(id);
        handover.setCompanyId(companyId);
        handover.setHandoverNo("GAD-RH-000001");
        handover.setHandoverType(AllocationConstants.HANDOVER_TYPE_PERSON_CHANGE);
        handover.setHandoverDate(LocalDateTime.of(2026, 3, 5, 10, 0));
        handover.setFromEmployeeId(4L);
        handover.setToEmployeeId(8L);
        handover.setFromDeptId(3L);
        handover.setToDeptId(6L);
        handover.setReason("人员离职交接");
        handover.setStatus(status);
        handover.setSubmittedBy(5L);
        return handover;
    }

    private ResourceHandoverLine line(long id, long handoverId, int lineNo, long resourceId, Long allocationId) {
        ResourceHandoverLine line = new ResourceHandoverLine();
        line.setId(id);
        line.setHandoverId(handoverId);
        line.setLineNo(lineNo);
        line.setResourceId(resourceId);
        line.setAllocationId(allocationId);
        line.setHandoverQty(BigDecimal.ONE);
        line.setBeforeStatus(ResourceArchiveConstants.STATUS_IN_USE);
        line.setAfterStatus(ResourceArchiveConstants.STATUS_IN_USE);
        line.setConditionNote("完好");
        line.setReceiverConfirmed(0);
        return line;
    }

    private ResourceArchive resource(long id, long companyId) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setCategoryId(5L);
        resource.setResourceCode("GAD-RS-000010");
        resource.setResourceName("笔记本");
        resource.setManagementMode(ResourceArchiveConstants.MODE_INDIVIDUAL);
        resource.setStatus(ResourceArchiveConstants.STATUS_AVAILABLE);
        resource.setManagerDeptId(9L);
        return resource;
    }

    private ResourceAllocation allocation(long id, long companyId, long resourceId) {
        ResourceAllocation allocation = new ResourceAllocation();
        allocation.setId(id);
        allocation.setCompanyId(companyId);
        allocation.setResourceId(resourceId);
        allocation.setStatus(AllocationConstants.ALLOCATION_STATUS_ACTIVE);
        return allocation;
    }

    private ResourceHandoverUpsertRequest createRequest() {
        ResourceHandoverUpsertRequest request = new ResourceHandoverUpsertRequest();
        request.setCompanyId(1L);
        request.setHandoverType("person_change");
        request.setHandoverDate(LocalDateTime.of(2026, 3, 5, 10, 0));
        request.setFromEmployeeId(4L);
        request.setToEmployeeId(8L);
        request.setFromDeptId(3L);
        request.setToDeptId(6L);
        request.setReason("人员离职交接");
        request.setLines(List.of(lineRequest(10L, null, BigDecimal.ONE, "完好")));
        return request;
    }

    private ResourceHandoverLineRequest lineRequest(Long resourceId, Long allocationId, BigDecimal qty,
                                                    String conditionNote) {
        ResourceHandoverLineRequest request = new ResourceHandoverLineRequest();
        request.setResourceId(resourceId);
        request.setAllocationId(allocationId);
        request.setHandoverQty(qty);
        request.setConditionNote(conditionNote);
        return request;
    }

    private ResourceHandoverActionRequest actionRequest(String reason) {
        ResourceHandoverActionRequest request = new ResourceHandoverActionRequest();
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
                () -> service.page(new ResourceHandoverQuery()));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(handoverMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_returnsMappedRecords() {
        ResourceHandoverQuery query = new ResourceHandoverQuery();
        query.setCompanyId(1L);
        query.setHandoverType("person_change");
        query.setStatus("submitted");
        query.setKeyword(" GAD-RH ");
        Page<ResourceHandover> source = new Page<>(1, 10);
        source.setTotal(1);
        source.setRecords(List.of(handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED)));
        when(handoverMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        ResourceHandoverVO vo = result.getRecords().get(0);
        assertEquals("310", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-RH-000001", vo.getHandoverNo());
        assertEquals("PERSON_CHANGE", vo.getHandoverType());
        assertEquals("2026-03-05 10:00:00", vo.getHandoverDate());
        assertEquals("4", vo.getFromEmployeeId());
        assertEquals("8", vo.getToEmployeeId());
        assertEquals("3", vo.getFromDeptId());
        assertEquals("6", vo.getToDeptId());
        assertEquals("人员离职交接", vo.getReason());
        assertEquals("SUBMITTED", vo.getStatus());
        assertEquals("5", vo.getSubmittedBy());
        assertNull(vo.getLines());
    }

    @Test
    void page_handlesNullMapperResult() {
        ResourceHandoverQuery query = new ResourceHandoverQuery();
        query.setCompanyId(1L);
        when(handoverMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void detail_rejectsCompanyMismatch() {
        when(handoverMapper.selectById(310L)).thenReturn(
                handover(310L, 2L, AllocationConstants.HANDOVER_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 310L));

        assertTrue(ex.getMessage().contains("资源交接单不存在或无权访问"));
        verify(lineMapper, never()).selectList(any());
    }

    @Test
    void detail_includesLines() {
        when(handoverMapper.selectById(310L)).thenReturn(
                handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT));
        when(lineMapper.selectList(any())).thenReturn(List.of(line(700L, 310L, 1, 10L, 300L)));

        ResourceHandoverVO detail = service.detail(1L, 310L);

        assertEquals("310", detail.getId());
        assertNotNull(detail.getLines());
        assertEquals(1, detail.getLines().size());
        ResourceHandoverLineVO lineVO = detail.getLines().get(0);
        assertEquals("700", lineVO.getId());
        assertEquals("310", lineVO.getHandoverId());
        assertEquals(1, lineVO.getLineNo());
        assertEquals("10", lineVO.getResourceId());
        assertEquals("300", lineVO.getAllocationId());
        assertEquals("1", lineVO.getHandoverQty());
        assertEquals("IN_USE", lineVO.getBeforeStatus());
        assertEquals("IN_USE", lineVO.getAfterStatus());
        assertEquals("完好", lineVO.getConditionNote());
        assertEquals(0, lineVO.getReceiverConfirmed());
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsMissingCompanyId() {
        ResourceHandoverUpsertRequest request = createRequest();
        request.setCompanyId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void create_rejectsInvalidHandoverType() {
        ResourceHandoverUpsertRequest request = createRequest();
        request.setHandoverType("BAD");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("交接类型不正确：BAD"));
    }

    @Test
    void create_rejectsMissingHandoverDate() {
        ResourceHandoverUpsertRequest request = createRequest();
        request.setHandoverDate(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("交接日期不能为空"));
    }

    @Test
    void create_rejectsBlankReason() {
        ResourceHandoverUpsertRequest request = createRequest();
        request.setReason("  ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("交接原因不能为空"));
    }

    @Test
    void create_rejectsMissingLineResource() {
        ResourceHandoverUpsertRequest request = createRequest();
        request.setLines(List.of(lineRequest(null, null, BigDecimal.ONE, null)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("交接资源ID不能为空"));
    }

    @Test
    void create_rejectsMissingResource() {
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("交接资源不存在或无权访问"));
    }

    @Test
    void create_rejectsBlockedResource() {
        ResourceArchive resource = resource(10L, 1L);
        resource.setStatus(ResourceArchiveConstants.STATUS_SCRAPPED);
        when(archiveMapper.selectById(10L)).thenReturn(resource);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("资源当前状态不允许交接：SCRAPPED"));
    }

    @Test
    void create_rejectsMissingAllocation() {
        ResourceHandoverUpsertRequest request = createRequest();
        request.setLines(List.of(lineRequest(10L, 300L, BigDecimal.ONE, "完好")));
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(allocationMapper.selectById(300L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("分配关系不存在或无权访问"));
    }

    @Test
    void create_rejectsAllocationResourceMismatch() {
        ResourceHandoverUpsertRequest request = createRequest();
        request.setLines(List.of(lineRequest(10L, 300L, BigDecimal.ONE, "完好")));
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(allocationMapper.selectById(300L)).thenReturn(allocation(300L, 1L, 99L));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("分配关系与交接资源不匹配"));
    }

    @Test
    void create_rejectsFailedNumberGeneration() {
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(numberGenerator.next(AllocationConstants.NUMBER_HANDOVER, null)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("交接单号生成失败"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_generatesNumberAndPersistsDraft() {
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(numberGenerator.next(AllocationConstants.NUMBER_HANDOVER, null)).thenReturn("GAD-RH-000001");
        when(txService.create(any(), any(), any(), anyString(), anyString())).thenReturn(310L);

        String id = service.create(createRequest(), "k");

        assertEquals("310", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<ResourceHandover> handoverCaptor = ArgumentCaptor.forClass(ResourceHandover.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceHandoverLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(handoverCaptor.capture(), linesCaptor.capture(), eq(operator), eq("k"),
                anyString());
        ResourceHandover saved = handoverCaptor.getValue();
        assertNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-RH-000001", saved.getHandoverNo());
        assertEquals(AllocationConstants.HANDOVER_STATUS_DRAFT, saved.getStatus());
        assertEquals(AllocationConstants.HANDOVER_TYPE_PERSON_CHANGE, saved.getHandoverType());
        assertEquals(LocalDateTime.of(2026, 3, 5, 10, 0), saved.getHandoverDate());
        assertEquals(4L, saved.getFromEmployeeId());
        assertEquals(8L, saved.getToEmployeeId());
        assertEquals(3L, saved.getFromDeptId());
        assertEquals(6L, saved.getToDeptId());
        assertEquals("人员离职交接", saved.getReason());
        assertNull(saved.getRemark());
        List<ResourceHandoverLine> lines = linesCaptor.getValue();
        assertEquals(1, lines.size());
        ResourceHandoverLine line = lines.get(0);
        assertEquals(1, line.getLineNo());
        assertEquals(10L, line.getResourceId());
        assertNull(line.getAllocationId());
        assertEquals(BigDecimal.ONE, line.getHandoverQty());
        assertEquals(ResourceArchiveConstants.STATUS_AVAILABLE, line.getBeforeStatus());
        assertEquals(ResourceArchiveConstants.STATUS_AVAILABLE, line.getAfterStatus());
        assertEquals("完好", line.getConditionNote());
        assertEquals(0, line.getReceiverConfirmed());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(310L);

        String id = service.create(createRequest(), "k");

        assertEquals("310", id);
        verify(archiveMapper, never()).selectById(any());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(310L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void update_rejectsNonDraftHandover() {
        ResourceHandoverUpsertRequest request = createRequest();
        request.setLines(null);
        when(handoverMapper.selectById(310L)).thenReturn(
                handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(310L, request, "k"));

        assertTrue(ex.getMessage().contains("仅草稿状态的交接单允许修改，当前状态：SUBMITTED"));
        verify(txService, never()).update(any(), any(), any(), anyBoolean(), any(), anyString(), anyString());
    }

    @Test
    void update_replacesLinesWhenProvided() {
        ResourceHandoverUpsertRequest request = createRequest();
        request.setReason("调整原因");
        request.setLines(List.of(lineRequest(10L, null, new BigDecimal("2"), "良好")));
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT);
        when(handoverMapper.selectById(310L)).thenReturn(current);
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));

        service.update(310L, request, "k");

        ArgumentCaptor<ResourceHandover> patchCaptor = ArgumentCaptor.forClass(ResourceHandover.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceHandoverLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).update(eq(current), patchCaptor.capture(), linesCaptor.capture(), eq(true),
                eq(operator), eq("k"), anyString());
        assertEquals(310L, patchCaptor.getValue().getId());
        assertEquals("调整原因", patchCaptor.getValue().getReason());
        assertEquals(1, linesCaptor.getValue().size());
        assertEquals(new BigDecimal("2"), linesCaptor.getValue().get(0).getHandoverQty());
        assertEquals("良好", linesCaptor.getValue().get(0).getConditionNote());
    }

    @Test
    void update_keepsLinesWhenNull() {
        ResourceHandoverUpsertRequest request = createRequest();
        request.setLines(null);
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT);
        when(handoverMapper.selectById(310L)).thenReturn(current);

        service.update(310L, request, "k");

        verify(txService).update(eq(current), any(ResourceHandover.class), isNull(), eq(false), eq(operator),
                eq("k"), anyString());
        verify(archiveMapper, never()).selectById(any());
    }

    @Test
    void update_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(310L);

        service.update(310L, createRequest(), "k");

        verify(handoverMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), anyBoolean(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 提交

    @Test
    void submit_rejectsNonDraftHandover() {
        when(handoverMapper.selectById(310L)).thenReturn(
                handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_CONFIRMED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 310L, "k"));

        assertTrue(ex.getMessage().contains("仅草稿状态的交接单允许提交，当前状态：CONFIRMED"));
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    @Test
    void submit_rejectsEmptyLines() {
        when(handoverMapper.selectById(310L)).thenReturn(
                handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT));
        when(lineMapper.selectCount(any())).thenReturn(0L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 310L, "k"));

        assertTrue(ex.getMessage().contains("交接单明细不能为空"));
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    @Test
    void submit_succeedsForDraft() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT);
        when(handoverMapper.selectById(310L)).thenReturn(current);
        when(lineMapper.selectCount(any())).thenReturn(1L);

        service.submit(1L, 310L, "k");

        verify(txService).submit(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void submit_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(310L);

        service.submit(1L, 310L, "k");

        verify(handoverMapper, never()).selectById(any());
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 接收确认

    @Test
    void confirm_rejectsNonSubmittedHandover() {
        when(handoverMapper.selectById(310L)).thenReturn(
                handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 310L, "k"));

        assertTrue(ex.getMessage().contains("仅已提交状态的交接单允许接收确认，当前状态：DRAFT"));
        verify(txService, never()).confirm(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void confirm_rejectsSubmitterSelfConfirm() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED);
        current.setSubmittedBy(2L);
        when(handoverMapper.selectById(310L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 310L, "k"));

        assertTrue(ex.getMessage().contains("接收确认人不得为提交人"));
        verify(txService, never()).confirm(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void confirm_rejectsEmptyLines() {
        when(handoverMapper.selectById(310L)).thenReturn(
                handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED));
        when(lineMapper.selectList(any())).thenReturn(List.of());

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 310L, "k"));

        assertTrue(ex.getMessage().contains("交接单明细不能为空"));
    }

    @Test
    void confirm_rejectsMissingResource() {
        when(handoverMapper.selectById(310L)).thenReturn(
                handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED));
        when(lineMapper.selectList(any())).thenReturn(List.of(line(700L, 310L, 1, 10L, null)));
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 310L, "k"));

        assertTrue(ex.getMessage().contains("交接资源不存在或无权访问"));
        verify(txService, never()).confirm(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void confirm_rejectsResourceOfOtherCompany() {
        when(handoverMapper.selectById(310L)).thenReturn(
                handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED));
        when(lineMapper.selectList(any())).thenReturn(List.of(line(700L, 310L, 1, 10L, null)));
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 2L));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 310L, "k"));

        assertTrue(ex.getMessage().contains("交接资源不存在或无权访问"));
    }

    @Test
    void confirm_succeedsForSubmitted() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED);
        when(handoverMapper.selectById(310L)).thenReturn(current);
        ResourceHandoverLine line = line(700L, 310L, 1, 10L, 300L);
        when(lineMapper.selectList(any())).thenReturn(List.of(line));
        ResourceArchive resource = resource(10L, 1L);
        when(archiveMapper.selectById(10L)).thenReturn(resource);

        service.confirm(1L, 310L, "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceHandoverLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceArchive>> resourcesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).confirm(eq(current), linesCaptor.capture(), resourcesCaptor.capture(), eq(operator),
                eq("k"), anyString());
        assertEquals(1, linesCaptor.getValue().size());
        assertEquals(700L, linesCaptor.getValue().get(0).getId());
        assertEquals(1, resourcesCaptor.getValue().size());
        assertEquals(10L, resourcesCaptor.getValue().get(0).getId());
    }

    @Test
    void confirm_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(310L);

        service.confirm(1L, 310L, "k");

        verify(handoverMapper, never()).selectById(any());
        verify(txService, never()).confirm(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 驳回 / 取消

    @Test
    void reject_rejectsMissingReason() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reject(1L, 310L, null, "k"));
        assertTrue(ex.getMessage().contains("驳回原因不能为空"));
    }

    @Test
    void reject_rejectsNonSubmittedHandover() {
        when(handoverMapper.selectById(310L)).thenReturn(
                handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reject(1L, 310L, actionRequest("物品不符"), "k"));

        assertTrue(ex.getMessage().contains("仅已提交状态的交接单允许驳回，当前状态：DRAFT"));
        verify(txService, never()).reject(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void reject_succeedsForSubmitted() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED);
        when(handoverMapper.selectById(310L)).thenReturn(current);

        service.reject(1L, 310L, actionRequest("物品不符"), "k");

        verify(txService).reject(eq(current), eq("物品不符"), eq(operator), eq("k"), anyString());
    }

    @Test
    void reject_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(310L);

        service.reject(1L, 310L, actionRequest("物品不符"), "k");

        verify(handoverMapper, never()).selectById(any());
        verify(txService, never()).reject(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void cancel_rejectsMissingReason() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 310L, null, "k"));
        assertTrue(ex.getMessage().contains("取消原因不能为空"));
    }

    @Test
    void cancel_rejectsNonCancellableHandover() {
        when(handoverMapper.selectById(310L)).thenReturn(
                handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_CONFIRMED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 310L, actionRequest("取消"), "k"));

        assertTrue(ex.getMessage().contains("当前状态不允许取消交接单：CONFIRMED"));
        verify(txService, never()).cancel(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void cancel_succeedsForDraft() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_DRAFT);
        when(handoverMapper.selectById(310L)).thenReturn(current);

        service.cancel(1L, 310L, actionRequest("计划取消"), "k");

        verify(txService).cancel(eq(current), eq("计划取消"), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_succeedsForSubmittedWithReasonAlias() {
        ResourceHandover current = handover(310L, 1L, AllocationConstants.HANDOVER_STATUS_SUBMITTED);
        when(handoverMapper.selectById(310L)).thenReturn(current);
        ResourceHandoverActionRequest request = new ResourceHandoverActionRequest();
        request.setReason("计划取消");

        service.cancel(1L, 310L, request, "k");

        verify(txService).cancel(eq(current), eq("计划取消"), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(310L);

        service.cancel(1L, 310L, actionRequest("计划取消"), "k");

        verify(handoverMapper, never()).selectById(any());
        verify(txService, never()).cancel(any(), any(), any(), anyString(), anyString());
    }
}
