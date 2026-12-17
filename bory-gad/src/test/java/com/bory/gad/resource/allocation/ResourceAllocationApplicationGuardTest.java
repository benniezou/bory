package com.bory.gad.resource.allocation;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.allocation.constants.AllocationConstants;
import com.bory.gad.resource.allocation.domain.ResourceAllocation;
import com.bory.gad.resource.allocation.domain.ResourceAllocationApplication;
import com.bory.gad.resource.allocation.domain.ResourceAllocationApplicationLine;
import com.bory.gad.resource.allocation.domain.ResourceAllocationDepartment;
import com.bory.gad.resource.allocation.domain.ResourceAllocationHistory;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationConfirmRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationLineDecision;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationLineRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationQuery;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationReviewRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationUpsertRequest;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationApplicationLineMapper;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationApplicationMapper;
import com.bory.gad.resource.allocation.service.impl.ResourceAllocationApplicationServiceImpl;
import com.bory.gad.resource.allocation.service.impl.ResourceAllocationApplicationTxService;
import com.bory.gad.resource.allocation.vo.ResourceAllocationApplicationLineVO;
import com.bory.gad.resource.allocation.vo.ResourceAllocationApplicationVO;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 资源分配申请守卫：建单校验（申请类型/分配对象/用途/时间/明细数量与资源可分配）、
 * 单号生成与幂等重放、草稿独占修改、申请人提交/撤回、审核角色分离与逐行批准数量、
 * 交付确认角色分离（确认人不得为审核人）及按目标类型生成正式分配/共享部门/分配历史。
 */
class ResourceAllocationApplicationGuardTest extends ResourceAllocationGuardTestBase {

    private static final String BIZ = AllocationConstants.BIZ_APPLICATION;

    private ResourceAllocationApplicationTxService txService;

    private ResourceAllocationApplicationMapper applicationMapper;

    private ResourceAllocationApplicationLineMapper lineMapper;

    private ResourceArchiveMapper archiveMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceAllocationApplicationServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceAllocationApplicationTxService.class);
        applicationMapper = mock(ResourceAllocationApplicationMapper.class);
        lineMapper = mock(ResourceAllocationApplicationLineMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceAllocationApplicationServiceImpl(txService, applicationMapper, lineMapper,
                archiveMapper, numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceAllocationApplication application(long id, long companyId, String status) {
        ResourceAllocationApplication application = new ResourceAllocationApplication();
        application.setId(id);
        application.setCompanyId(companyId);
        application.setApplicationNo("GAD-RAP-000001");
        application.setApplicationType(AllocationConstants.APPLICATION_TYPE_LONG_TERM);
        application.setApplicantId(5L);
        application.setApplicantDeptId(3L);
        application.setTargetType(AllocationConstants.TARGET_PERSON);
        application.setTargetEmployeeId(8L);
        application.setPurpose("办公用途");
        application.setExpectedStartAt(LocalDateTime.of(2026, 3, 1, 9, 0));
        application.setExpectedEndAt(LocalDateTime.of(2026, 9, 1, 18, 0));
        application.setStatus(status);
        application.setCreatedBy(5L);
        return application;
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
        resource.setManagerEmployeeId(4L);
        resource.setCurrentLocationId(20L);
        return resource;
    }

    private ResourceAllocationApplicationLine line(long id, long applicationId, int lineNo, long resourceId,
                                                   String requestedQty, String approvedQty, String lineStatus) {
        ResourceAllocationApplicationLine line = new ResourceAllocationApplicationLine();
        line.setId(id);
        line.setApplicationId(applicationId);
        line.setLineNo(lineNo);
        line.setResourceId(resourceId);
        line.setManagementMode(ResourceArchiveConstants.MODE_INDIVIDUAL);
        line.setRequestedQty(new BigDecimal(requestedQty));
        line.setApprovedQty(approvedQty == null ? null : new BigDecimal(approvedQty));
        line.setResourceCodeSnapshot("GAD-RS-000010");
        line.setResourceNameSnapshot("笔记本");
        line.setCategoryId(5L);
        line.setCurrentStatusSnapshot(ResourceArchiveConstants.STATUS_AVAILABLE);
        line.setCurrentLocationSnapshot(20L);
        line.setLineStatus(lineStatus);
        return line;
    }

    private ResourceAllocationApplicationUpsertRequest createRequest() {
        ResourceAllocationApplicationUpsertRequest request = new ResourceAllocationApplicationUpsertRequest();
        request.setCompanyId(1L);
        request.setApplicationType("long_term");
        request.setApplicantDeptId(3L);
        request.setTargetType("person");
        request.setTargetEmployeeId(8L);
        request.setPurpose("办公用途");
        request.setExpectedStartAt(LocalDateTime.of(2026, 3, 1, 9, 0));
        request.setExpectedEndAt(LocalDateTime.of(2026, 9, 1, 18, 0));
        request.setLines(List.of(lineRequest(10L, new BigDecimal("2"), null)));
        return request;
    }

    private ResourceAllocationApplicationLineRequest lineRequest(Long resourceId, BigDecimal requestedQty,
                                                                 String remark) {
        ResourceAllocationApplicationLineRequest request = new ResourceAllocationApplicationLineRequest();
        request.setResourceId(resourceId);
        request.setRequestedQty(requestedQty);
        request.setRemark(remark);
        return request;
    }

    private ResourceAllocationApplicationReviewRequest reviewRequest(String result, String comment) {
        ResourceAllocationApplicationReviewRequest request = new ResourceAllocationApplicationReviewRequest();
        request.setReviewResult(result);
        request.setReviewComment(comment);
        return request;
    }

    private ResourceAllocationApplicationLineDecision decision(Long lineId, BigDecimal approvedQty) {
        ResourceAllocationApplicationLineDecision decision = new ResourceAllocationApplicationLineDecision();
        decision.setLineId(lineId);
        decision.setApprovedQty(approvedQty);
        return decision;
    }

    private ResourceAllocationApplicationActionRequest actionRequest(String reason) {
        ResourceAllocationApplicationActionRequest request = new ResourceAllocationApplicationActionRequest();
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
        ResourceAllocationApplicationQuery query = new ResourceAllocationApplicationQuery();

        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(applicationMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_returnsMappedRecords() {
        ResourceAllocationApplicationQuery query = new ResourceAllocationApplicationQuery();
        query.setCompanyId(1L);
        query.setApplicationType("long_term");
        query.setTargetType("person");
        query.setStatus("draft");
        query.setApplicantId(5L);
        query.setKeyword(" GAD-RAP ");
        Page<ResourceAllocationApplication> source = new Page<>(1, 10);
        source.setTotal(1);
        source.setRecords(List.of(application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT)));
        when(applicationMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        ResourceAllocationApplicationVO vo = result.getRecords().get(0);
        assertEquals("300", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-RAP-000001", vo.getApplicationNo());
        assertEquals("LONG_TERM", vo.getApplicationType());
        assertEquals("5", vo.getApplicantId());
        assertEquals("3", vo.getApplicantDeptId());
        assertEquals("PERSON", vo.getTargetType());
        assertEquals("8", vo.getTargetEmployeeId());
        assertEquals("办公用途", vo.getPurpose());
        assertEquals("2026-03-01 09:00:00", vo.getExpectedStartAt());
        assertEquals("2026-09-01 18:00:00", vo.getExpectedEndAt());
        assertEquals("DRAFT", vo.getStatus());
        assertEquals("5", vo.getCreatedBy());
        assertNull(vo.getLines());
    }

    @Test
    void page_handlesNullMapperResult() {
        ResourceAllocationApplicationQuery query = new ResourceAllocationApplicationQuery();
        query.setCompanyId(1L);
        when(applicationMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void detail_rejectsCompanyMismatch() {
        when(applicationMapper.selectById(300L)).thenReturn(
                application(300L, 2L, AllocationConstants.APP_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 300L));

        assertTrue(ex.getMessage().contains("分配申请单不存在或无权访问"));
        verify(lineMapper, never()).selectList(any());
    }

    @Test
    void detail_includesLines() {
        when(applicationMapper.selectById(300L)).thenReturn(
                application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", null, AllocationConstants.LINE_STATUS_PENDING)));

        ResourceAllocationApplicationVO detail = service.detail(1L, 300L);

        assertEquals("300", detail.getId());
        assertNotNull(detail.getLines());
        assertEquals(1, detail.getLines().size());
        ResourceAllocationApplicationLineVO lineVO = detail.getLines().get(0);
        assertEquals("400", lineVO.getId());
        assertEquals("300", lineVO.getApplicationId());
        assertEquals(1, lineVO.getLineNo());
        assertEquals("10", lineVO.getResourceId());
        assertEquals("INDIVIDUAL", lineVO.getManagementMode());
        assertEquals("2", lineVO.getRequestedQty());
        assertNull(lineVO.getApprovedQty());
        assertEquals("GAD-RS-000010", lineVO.getResourceCodeSnapshot());
        assertEquals("笔记本", lineVO.getResourceNameSnapshot());
        assertEquals("5", lineVO.getCategoryId());
        assertEquals("AVAILABLE", lineVO.getCurrentStatusSnapshot());
        assertEquals("20", lineVO.getCurrentLocationSnapshot());
        assertEquals("PENDING", lineVO.getLineStatus());
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsMissingCompanyId() {
        ResourceAllocationApplicationUpsertRequest request = createRequest();
        request.setCompanyId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void create_rejectsInvalidApplicationType() {
        ResourceAllocationApplicationUpsertRequest request = createRequest();
        request.setApplicationType("BAD");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("申请类型不正确：BAD"));
    }

    @Test
    void create_rejectsInvalidTargetType() {
        ResourceAllocationApplicationUpsertRequest request = createRequest();
        request.setTargetType("BAD");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("分配对象类型不正确：BAD"));
    }

    @Test
    void create_rejectsPersonWithoutEmployee() {
        ResourceAllocationApplicationUpsertRequest request = createRequest();
        request.setTargetEmployeeId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("个人分配必须指定目标员工"));
    }

    @Test
    void create_rejectsDepartmentWithoutDept() {
        ResourceAllocationApplicationUpsertRequest request = createRequest();
        request.setTargetType("department");
        request.setTargetEmployeeId(null);
        request.setTargetDeptId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("部门分配必须指定目标部门"));
    }

    @Test
    void create_rejectsPublicAreaWithoutLocation() {
        ResourceAllocationApplicationUpsertRequest request = createRequest();
        request.setTargetType("public_area");
        request.setTargetEmployeeId(null);
        request.setTargetLocationId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("公共区域分配必须指定目标地点"));
    }

    @Test
    void create_rejectsBlankPurpose() {
        ResourceAllocationApplicationUpsertRequest request = createRequest();
        request.setPurpose("  ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("申请用途不能为空"));
    }

    @Test
    void create_rejectsMissingExpectedStartAt() {
        ResourceAllocationApplicationUpsertRequest request = createRequest();
        request.setExpectedStartAt(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("期望开始时间不能为空"));
    }

    @Test
    void create_rejectsEndNotAfterStart() {
        ResourceAllocationApplicationUpsertRequest request = createRequest();
        request.setExpectedEndAt(request.getExpectedStartAt());

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("期望结束时间必须晚于期望开始时间"));
    }

    @Test
    void create_rejectsMissingResourceLine() {
        ResourceAllocationApplicationUpsertRequest request = createRequest();
        request.setLines(List.of(lineRequest(null, BigDecimal.ONE, null)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("申请资源ID不能为空"));
    }

    @Test
    void create_rejectsNonPositiveRequestedQty() {
        ResourceAllocationApplicationUpsertRequest request = createRequest();
        request.setLines(List.of(lineRequest(10L, BigDecimal.ZERO, null)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("申请数量必须大于 0"));
    }

    @Test
    void create_rejectsMissingResource() {
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("申请资源不存在或无权访问"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsBlockedResource() {
        ResourceArchive resource = resource(10L, 1L);
        resource.setStatus(ResourceArchiveConstants.STATUS_SCRAPPED);
        when(archiveMapper.selectById(10L)).thenReturn(resource);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("资源当前状态不允许分配：SCRAPPED"));
    }

    @Test
    void create_rejectsFailedNumberGeneration() {
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(numberGenerator.next(AllocationConstants.NUMBER_APPLICATION, null)).thenReturn(" ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("分配申请单号生成失败"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_generatesNumberAndPersistsDraft() {
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(numberGenerator.next(AllocationConstants.NUMBER_APPLICATION, null)).thenReturn("GAD-RAP-000001");
        when(txService.create(any(), any(), any(), anyString(), anyString())).thenReturn(300L);

        String id = service.create(createRequest(), "k");

        assertEquals("300", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<ResourceAllocationApplication> appCaptor =
                ArgumentCaptor.forClass(ResourceAllocationApplication.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceAllocationApplicationLine>> linesCaptor =
                ArgumentCaptor.forClass(List.class);
        verify(txService).create(appCaptor.capture(), linesCaptor.capture(), eq(operator), eq("k"),
                anyString());
        ResourceAllocationApplication saved = appCaptor.getValue();
        assertNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-RAP-000001", saved.getApplicationNo());
        assertEquals(AllocationConstants.APP_STATUS_DRAFT, saved.getStatus());
        assertEquals(2L, saved.getApplicantId());
        assertEquals(AllocationConstants.APPLICATION_TYPE_LONG_TERM, saved.getApplicationType());
        assertEquals(AllocationConstants.TARGET_PERSON, saved.getTargetType());
        assertEquals(8L, saved.getTargetEmployeeId());
        assertEquals("办公用途", saved.getPurpose());
        assertNull(saved.getRemark());
        List<ResourceAllocationApplicationLine> lines = linesCaptor.getValue();
        assertEquals(1, lines.size());
        ResourceAllocationApplicationLine line = lines.get(0);
        assertEquals(1, line.getLineNo());
        assertEquals(10L, line.getResourceId());
        assertEquals(ResourceArchiveConstants.MODE_INDIVIDUAL, line.getManagementMode());
        assertEquals(new BigDecimal("2"), line.getRequestedQty());
        assertNull(line.getApprovedQty());
        assertEquals("GAD-RS-000010", line.getResourceCodeSnapshot());
        assertEquals("笔记本", line.getResourceNameSnapshot());
        assertEquals(5L, line.getCategoryId());
        assertEquals(ResourceArchiveConstants.STATUS_AVAILABLE, line.getCurrentStatusSnapshot());
        assertEquals(20L, line.getCurrentLocationSnapshot());
        assertEquals(AllocationConstants.LINE_STATUS_PENDING, line.getLineStatus());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        String id = service.create(createRequest(), "k");

        assertEquals("300", id);
        verify(archiveMapper, never()).selectById(any());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(300L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void update_rejectsNonEditableStatus() {
        ResourceAllocationApplicationUpsertRequest request = createRequest();
        request.setLines(null);
        when(applicationMapper.selectById(300L)).thenReturn(
                application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(300L, request, "k"));

        assertTrue(ex.getMessage().contains("仅草稿或退回状态的分配申请允许修改，当前状态：SUBMITTED"));
        verify(txService, never()).update(any(), any(), any(), anyBoolean(), any(), anyString(), anyString());
    }

    @Test
    void update_replacesLinesWhenProvided() {
        ResourceAllocationApplicationUpsertRequest request = createRequest();
        request.setPurpose("新增用途");
        request.setLines(List.of(lineRequest(10L, new BigDecimal("3"), "备注")));
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT);
        when(applicationMapper.selectById(300L)).thenReturn(current);
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));

        service.update(300L, request, "k");

        ArgumentCaptor<ResourceAllocationApplication> patchCaptor =
                ArgumentCaptor.forClass(ResourceAllocationApplication.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceAllocationApplicationLine>> linesCaptor =
                ArgumentCaptor.forClass(List.class);
        verify(txService).update(eq(current), patchCaptor.capture(), linesCaptor.capture(), eq(true),
                eq(operator), eq("k"), anyString());
        assertEquals(300L, patchCaptor.getValue().getId());
        assertEquals("新增用途", patchCaptor.getValue().getPurpose());
        assertEquals(1, linesCaptor.getValue().size());
        assertEquals(new BigDecimal("3"), linesCaptor.getValue().get(0).getRequestedQty());
        assertEquals("备注", linesCaptor.getValue().get(0).getRemark());
    }

    @Test
    void update_keepsLinesWhenNull() {
        ResourceAllocationApplicationUpsertRequest request = createRequest();
        request.setLines(null);
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT);
        when(applicationMapper.selectById(300L)).thenReturn(current);

        service.update(300L, request, "k");

        verify(txService).update(eq(current), any(ResourceAllocationApplication.class), isNull(), eq(false),
                eq(operator), eq("k"), anyString());
        verify(archiveMapper, never()).selectById(any());
    }

    @Test
    void update_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.update(300L, createRequest(), "k");

        verify(applicationMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), anyBoolean(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 提交

    @Test
    void submit_rejectsNonSubmittableStatus() {
        when(applicationMapper.selectById(300L)).thenReturn(
                application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("仅草稿或退回状态的分配申请允许提交，当前状态：APPROVED"));
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    @Test
    void submit_rejectsNonApplicant() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT);
        when(applicationMapper.selectById(300L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("仅申请人可提交分配申请"));
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    @Test
    void submit_rejectsEmptyLines() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT);
        current.setApplicantId(2L);
        when(applicationMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectCount(any())).thenReturn(0L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("分配申请明细不能为空"));
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    @Test
    void submit_succeedsForDraft() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT);
        current.setApplicantId(2L);
        when(applicationMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectCount(any())).thenReturn(1L);

        service.submit(1L, 300L, "k");

        verify(companyScopeResolver, times(2)).assertWritable(2L, 1L);
        verify(txService).submit(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void submit_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.submit(1L, 300L, "k");

        verify(applicationMapper, never()).selectById(any());
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 审核

    @Test
    void review_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, 300L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void review_rejectsInvalidResult() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, 300L, reviewRequest("MAYBE", null), "k"));
        assertTrue(ex.getMessage().contains("审核结果不正确：MAYBE"));
    }

    @Test
    void review_rejectsDecisionsWhenNotApproved() {
        ResourceAllocationApplicationReviewRequest request = reviewRequest("REJECTED", "不同意");
        request.setLineDecisions(List.of(decision(400L, BigDecimal.ONE)));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("仅审核通过时允许调整明细批准数量"));
    }

    @Test
    void review_rejectsNonSubmittedStatus() {
        when(applicationMapper.selectById(300L)).thenReturn(
                application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, 300L, reviewRequest("APPROVED", null), "k"));

        assertTrue(ex.getMessage().contains("仅已提交状态的分配申请允许审核，当前状态：DRAFT"));
        verify(txService, never()).review(any(), any(), any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void review_rejectsApplicantSelfReview() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        current.setApplicantId(2L);
        when(applicationMapper.selectById(300L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, 300L, reviewRequest("APPROVED", null), "k"));

        assertTrue(ex.getMessage().contains("审核人不得为申请人或制单人"));
        verify(txService, never()).review(any(), any(), any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void review_rejectsCreatorSelfReview() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        current.setApplicantId(5L);
        current.setCreatedBy(2L);
        when(applicationMapper.selectById(300L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, 300L, reviewRequest("APPROVED", null), "k"));

        assertTrue(ex.getMessage().contains("审核人不得为申请人或制单人"));
    }

    @Test
    void review_rejectsUnknownDecisionLine() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        when(applicationMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", null, AllocationConstants.LINE_STATUS_PENDING)));
        ResourceAllocationApplicationReviewRequest request = reviewRequest("APPROVED", null);
        request.setLineDecisions(List.of(decision(999L, BigDecimal.ONE)));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("审核明细决策不属于当前分配申请：999"));
    }

    @Test
    void review_rejectsApprovedQtyExceedsRequested() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        when(applicationMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", null, AllocationConstants.LINE_STATUS_PENDING)));
        ResourceAllocationApplicationReviewRequest request = reviewRequest("APPROVED", null);
        request.setLineDecisions(List.of(decision(400L, new BigDecimal("3"))));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("批准数量必须大于 0 且不超过申请数量"));
    }

    @Test
    void review_approvesWithLineDecisionsAndDefaults() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        when(applicationMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", null, AllocationConstants.LINE_STATUS_PENDING),
                line(401L, 300L, 2, 11L, "3", null, AllocationConstants.LINE_STATUS_PENDING)));
        ResourceAllocationApplicationReviewRequest request = reviewRequest("approved", " 同意 ");
        request.setLineDecisions(List.of(decision(400L, BigDecimal.ONE)));

        service.review(1L, 300L, request, "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceAllocationApplicationLine>> linesCaptor =
                ArgumentCaptor.forClass(List.class);
        verify(txService).review(eq(current), eq(AllocationConstants.APP_STATUS_APPROVED), eq("同意"),
                linesCaptor.capture(), eq(AllocationConstants.REVIEW_ACTION_APPROVE), eq(operator), eq("k"),
                anyString());
        List<ResourceAllocationApplicationLine> updates = linesCaptor.getValue();
        assertEquals(2, updates.size());
        assertEquals(400L, updates.get(0).getId());
        assertEquals(AllocationConstants.LINE_STATUS_APPROVED, updates.get(0).getLineStatus());
        assertEquals(new BigDecimal("1"), updates.get(0).getApprovedQty());
        assertEquals(401L, updates.get(1).getId());
        assertEquals(AllocationConstants.LINE_STATUS_APPROVED, updates.get(1).getLineStatus());
        assertEquals(new BigDecimal("3"), updates.get(1).getApprovedQty());
    }

    @Test
    void review_rejectsMarksLinesRejected() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        when(applicationMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", null, AllocationConstants.LINE_STATUS_PENDING)));

        service.review(1L, 300L, reviewRequest("REJECTED", "资料不全"), "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceAllocationApplicationLine>> linesCaptor =
                ArgumentCaptor.forClass(List.class);
        verify(txService).review(eq(current), eq(AllocationConstants.APP_STATUS_REJECTED), eq("资料不全"),
                linesCaptor.capture(), eq(AllocationConstants.REVIEW_ACTION_REJECT), eq(operator), eq("k"),
                anyString());
        assertEquals(1, linesCaptor.getValue().size());
        assertEquals(AllocationConstants.LINE_STATUS_REJECTED,
                linesCaptor.getValue().get(0).getLineStatus());
        assertNull(linesCaptor.getValue().get(0).getApprovedQty());
    }

    @Test
    void review_returnsApplication() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        when(applicationMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", null, AllocationConstants.LINE_STATUS_PENDING)));

        service.review(1L, 300L, reviewRequest("RETURNED", null), "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceAllocationApplicationLine>> linesCaptor =
                ArgumentCaptor.forClass(List.class);
        verify(txService).review(eq(current), eq(AllocationConstants.APP_STATUS_RETURNED), isNull(),
                linesCaptor.capture(), eq(AllocationConstants.REVIEW_ACTION_RETURN), eq(operator), eq("k"),
                anyString());
        assertTrue(linesCaptor.getValue().isEmpty());
    }

    @Test
    void review_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.review(1L, 300L, reviewRequest("APPROVED", null), "k");

        verify(applicationMapper, never()).selectById(any());
        verify(txService, never()).review(any(), any(), any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 交付确认

    @Test
    void confirm_rejectsNonApprovedStatus() {
        when(applicationMapper.selectById(300L)).thenReturn(
                application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 300L, null, "k"));

        assertTrue(ex.getMessage().contains("仅审核通过状态的分配申请允许交付确认，当前状态：SUBMITTED"));
        verify(txService, never()).confirm(any(), any(), any(), any(), any(), any(), any(), anyString(),
                anyString());
    }

    @Test
    void confirm_rejectsReviewerSelfConfirm() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED);
        current.setReviewerId(2L);
        when(applicationMapper.selectById(300L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 300L, null, "k"));

        assertTrue(ex.getMessage().contains("交付确认人不得为审核人"));
    }

    @Test
    void confirm_rejectsMultiDepartmentWithoutDeptIds() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED);
        current.setReviewerId(5L);
        current.setTargetType(AllocationConstants.TARGET_MULTI_DEPARTMENT);
        current.setTargetEmployeeId(null);
        when(applicationMapper.selectById(300L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 300L, null, "k"));

        assertTrue(ex.getMessage().contains("多部门共享分配必须指定共享部门"));
    }

    @Test
    void confirm_rejectsDuplicateTargetDept() {
        ResourceAllocationApplicationConfirmRequest request = new ResourceAllocationApplicationConfirmRequest();
        request.setTargetDeptIds(List.of(6L, 6L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("共享部门不能重复：6"));
        verify(applicationMapper, never()).selectById(any());
    }

    @Test
    void confirm_rejectsLineNotApproved() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED);
        current.setReviewerId(5L);
        when(applicationMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", "2", AllocationConstants.LINE_STATUS_PENDING)));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 300L, null, "k"));

        assertTrue(ex.getMessage().contains("存在未审核通过的分配申请明细，无法交付确认"));
        verify(archiveMapper, never()).selectById(any());
    }

    @Test
    void confirm_rejectsMissingManagerDept() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED);
        current.setReviewerId(5L);
        when(applicationMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", "2", AllocationConstants.LINE_STATUS_APPROVED)));
        ResourceArchive resource = resource(10L, 1L);
        resource.setManagerDeptId(null);
        when(archiveMapper.selectById(10L)).thenReturn(resource);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 300L, null, "k"));

        assertTrue(ex.getMessage().contains("资源未设置管理部门，无法确认分配：GAD-RS-000010"));
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void confirm_rejectsFailedAllocationNo() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED);
        current.setReviewerId(5L);
        when(applicationMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", "2", AllocationConstants.LINE_STATUS_APPROVED)));
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(numberGenerator.next(AllocationConstants.NUMBER_ALLOCATION, null)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 300L, null, "k"));

        assertTrue(ex.getMessage().contains("分配单号生成失败"));
        verify(txService, never()).confirm(any(), any(), any(), any(), any(), any(), any(), anyString(),
                anyString());
    }

    @Test
    void confirm_generatesAllocationDepartmentsAndHistory() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED);
        current.setReviewerId(5L);
        when(applicationMapper.selectById(300L)).thenReturn(current);
        ResourceAllocationApplicationLine line = line(400L, 300L, 1, 10L, "2", "2",
                AllocationConstants.LINE_STATUS_APPROVED);
        when(lineMapper.selectList(any())).thenReturn(List.of(line));
        ResourceArchive resource = resource(10L, 1L);
        when(archiveMapper.selectById(10L)).thenReturn(resource);
        when(numberGenerator.next(AllocationConstants.NUMBER_ALLOCATION, null)).thenReturn("GAD-RA-000001");

        service.confirm(1L, 300L, null, "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceAllocationApplicationLine>> linesCaptor =
                ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceArchive>> resourcesCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceAllocation>> allocationsCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<List<ResourceAllocationDepartment>>> deptsCaptor =
                ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceAllocationHistory>> historiesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).confirm(eq(current), linesCaptor.capture(), resourcesCaptor.capture(),
                allocationsCaptor.capture(), deptsCaptor.capture(), historiesCaptor.capture(), eq(operator),
                eq("k"), anyString());
        assertEquals(1, linesCaptor.getValue().size());
        assertEquals(400L, linesCaptor.getValue().get(0).getId());
        assertEquals(1, resourcesCaptor.getValue().size());
        assertEquals(10L, resourcesCaptor.getValue().get(0).getId());
        List<ResourceAllocation> allocations = allocationsCaptor.getValue();
        assertEquals(1, allocations.size());
        ResourceAllocation allocation = allocations.get(0);
        assertEquals("GAD-RA-000001", allocation.getAllocationNo());
        assertEquals(10L, allocation.getResourceId());
        assertEquals(300L, allocation.getApplicationId());
        assertEquals(400L, allocation.getApplicationLineId());
        assertEquals(AllocationConstants.APPLICATION_TYPE_LONG_TERM, allocation.getAllocationType());
        assertEquals(AllocationConstants.TARGET_PERSON, allocation.getTargetType());
        assertEquals(8L, allocation.getTargetEmployeeId());
        assertEquals(new BigDecimal("2"), allocation.getAllocatedQty());
        assertEquals(AllocationConstants.ALLOCATION_STATUS_ACTIVE, allocation.getStatus());
        assertEquals(9L, allocation.getManagerDeptId());
        assertEquals(4L, allocation.getManagerEmployeeId());
        assertEquals(2L, allocation.getConfirmedBy());
        assertNotNull(allocation.getValidFrom());
        assertNotNull(allocation.getConfirmedAt());
        assertEquals(current.getExpectedEndAt(), allocation.getValidTo());
        assertEquals(1, deptsCaptor.getValue().size());
        assertTrue(deptsCaptor.getValue().get(0).isEmpty());
        List<ResourceAllocationHistory> histories = historiesCaptor.getValue();
        assertEquals(1, histories.size());
        ResourceAllocationHistory history = histories.get(0);
        assertEquals(AllocationConstants.CHANGE_TYPE_ALLOCATE, history.getChangeType());
        assertEquals(AllocationConstants.DEFAULT_ALLOCATE_REASON, history.getChangeReason());
        assertEquals(AllocationConstants.SOURCE_TYPE_APPLICATION, history.getSourceType());
        assertEquals(300L, history.getSourceId());
        assertTrue(history.getBeforeSnapshot().contains("\"resourceStatus\":\"AVAILABLE\""));
        assertTrue(history.getBeforeSnapshot().contains("\"allocationStatus\":null"));
        assertTrue(history.getAfterSnapshot().contains("\"resourceStatus\":\"IN_USE\""));
        assertTrue(history.getAfterSnapshot().contains("\"assignmentStatus\":\"ALLOCATED\""));
        assertTrue(history.getAfterSnapshot().contains("\"allocationStatus\":\"ACTIVE\""));
        assertTrue(history.getAfterSnapshot().contains("\"allocationNo\":\"GAD-RA-000001\""));
        assertTrue(history.getAfterSnapshot().contains("\"targetType\":\"PERSON\""));
    }

    @Test
    void confirm_departmentTargetCreatesDepartmentRow() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED);
        current.setReviewerId(5L);
        current.setTargetType(AllocationConstants.TARGET_DEPARTMENT);
        current.setTargetDeptId(6L);
        current.setTargetEmployeeId(null);
        when(applicationMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", "2", AllocationConstants.LINE_STATUS_APPROVED)));
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(numberGenerator.next(AllocationConstants.NUMBER_ALLOCATION, null)).thenReturn("GAD-RA-000001");

        service.confirm(1L, 300L, null, "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceAllocation>> allocationsCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<List<ResourceAllocationDepartment>>> deptsCaptor =
                ArgumentCaptor.forClass(List.class);
        verify(txService).confirm(eq(current), any(), any(), allocationsCaptor.capture(),
                deptsCaptor.capture(), any(), eq(operator), eq("k"), anyString());
        assertEquals(6L, allocationsCaptor.getValue().get(0).getTargetDeptId());
        List<ResourceAllocationDepartment> departments = deptsCaptor.getValue().get(0);
        assertEquals(1, departments.size());
        assertEquals(6L, departments.get(0).getDeptId());
        assertEquals(AllocationConstants.DEPT_STATUS_ACTIVE, departments.get(0).getStatus());
        assertNotNull(departments.get(0).getValidFrom());
        assertNull(departments.get(0).getValidTo());
    }

    @Test
    void confirm_multiDepartmentCreatesRowsPerDept() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED);
        current.setReviewerId(5L);
        current.setTargetType(AllocationConstants.TARGET_MULTI_DEPARTMENT);
        current.setTargetEmployeeId(null);
        when(applicationMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", "2", AllocationConstants.LINE_STATUS_APPROVED)));
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L));
        when(numberGenerator.next(AllocationConstants.NUMBER_ALLOCATION, null)).thenReturn("GAD-RA-000001");
        ResourceAllocationApplicationConfirmRequest request = new ResourceAllocationApplicationConfirmRequest();
        request.setTargetDeptIds(List.of(6L, 7L));

        service.confirm(1L, 300L, request, "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<List<ResourceAllocationDepartment>>> deptsCaptor =
                ArgumentCaptor.forClass(List.class);
        verify(txService).confirm(eq(current), any(), any(), any(), deptsCaptor.capture(), any(),
                eq(operator), eq("k"), anyString());
        List<ResourceAllocationDepartment> departments = deptsCaptor.getValue().get(0);
        assertEquals(2, departments.size());
        assertEquals(6L, departments.get(0).getDeptId());
        assertEquals(7L, departments.get(1).getDeptId());
        assertNull(departments.get(0).getUsageScope());
    }

    @Test
    void confirm_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.confirm(1L, 300L, null, "k");

        verify(applicationMapper, never()).selectById(any());
        verify(txService, never()).confirm(any(), any(), any(), any(), any(), any(), any(), anyString(),
                anyString());
    }

    // ------------------------------------------------------------ 撤回 / 取消

    @Test
    void withdraw_rejectsNonSubmittedStatus() {
        when(applicationMapper.selectById(300L)).thenReturn(
                application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.withdraw(1L, 300L, actionRequest("撤回"), "k"));

        assertTrue(ex.getMessage().contains("仅已提交状态的分配申请允许撤回，当前状态：DRAFT"));
        verify(txService, never()).withdraw(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void withdraw_rejectsNonApplicant() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        when(applicationMapper.selectById(300L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.withdraw(1L, 300L, actionRequest("撤回"), "k"));

        assertTrue(ex.getMessage().contains("仅申请人可撤回分配申请"));
        verify(txService, never()).withdraw(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void withdraw_succeedsForApplicant() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_SUBMITTED);
        current.setApplicantId(2L);
        when(applicationMapper.selectById(300L)).thenReturn(current);

        service.withdraw(1L, 300L, actionRequest("需求变更"), "k");

        verify(txService).withdraw(eq(current), eq("需求变更"), eq(operator), eq("k"), anyString());
    }

    @Test
    void withdraw_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.withdraw(1L, 300L, actionRequest("需求变更"), "k");

        verify(applicationMapper, never()).selectById(any());
        verify(txService, never()).withdraw(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void cancel_rejectsNonCancellableStatus() {
        when(applicationMapper.selectById(300L)).thenReturn(
                application(300L, 1L, AllocationConstants.APP_STATUS_CONFIRMED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 300L, actionRequest("取消"), "k"));

        assertTrue(ex.getMessage().contains("当前状态不允许取消分配申请：CONFIRMED"));
        verify(txService, never()).cancel(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void cancel_rejectsUnauthorizedOperator() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT);
        current.setApplicantId(5L);
        current.setCreatedBy(5L);
        when(applicationMapper.selectById(300L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 300L, actionRequest("取消"), "k"));

        assertTrue(ex.getMessage().contains("仅申请人或制单人可取消分配申请"));
        verify(txService, never()).cancel(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void cancel_succeedsForCreator() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_DRAFT);
        current.setApplicantId(5L);
        current.setCreatedBy(2L);
        when(applicationMapper.selectById(300L)).thenReturn(current);
        ResourceAllocationApplicationActionRequest request = new ResourceAllocationApplicationActionRequest();
        request.setReason("不需要了");

        service.cancel(1L, 300L, request, "k");

        verify(txService).cancel(eq(current), eq("不需要了"), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_succeedsForApplicant() {
        ResourceAllocationApplication current = application(300L, 1L, AllocationConstants.APP_STATUS_APPROVED);
        current.setApplicantId(2L);
        current.setCreatedBy(5L);
        when(applicationMapper.selectById(300L)).thenReturn(current);

        service.cancel(1L, 300L, actionRequest("计划变更"), "k");

        verify(txService).cancel(eq(current), eq("计划变更"), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.cancel(1L, 300L, actionRequest("取消"), "k");

        verify(applicationMapper, never()).selectById(any());
        verify(txService, never()).cancel(any(), any(), any(), anyString(), anyString());
    }
}
