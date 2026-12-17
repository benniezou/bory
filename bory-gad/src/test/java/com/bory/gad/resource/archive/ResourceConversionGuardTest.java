package com.bory.gad.resource.archive;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.domain.ResourceConversion;
import com.bory.gad.resource.archive.domain.ResourceConversionLine;
import com.bory.gad.resource.archive.domain.ResourceStatusHistory;
import com.bory.gad.resource.archive.domain.ResourceVersion;
import com.bory.gad.resource.archive.dto.ResourceConversionActionRequest;
import com.bory.gad.resource.archive.dto.ResourceConversionLineRequest;
import com.bory.gad.resource.archive.dto.ResourceConversionQuery;
import com.bory.gad.resource.archive.dto.ResourceConversionUpsertRequest;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceConversionLineMapper;
import com.bory.gad.resource.archive.mapper.ResourceConversionMapper;
import com.bory.gad.resource.archive.service.impl.ResourceConversionServiceImpl;
import com.bory.gad.resource.archive.service.impl.ResourceConversionTxService;
import com.bory.gad.resource.archive.vo.ResourceConversionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 资源形态转换守卫：建单校验（来源档案/形态/数量/行号）、单号生成、
 * 草稿独占修改、提交审核角色分离（审核人不得为制单人）、
 * 完成时 INDIVIDUAL 逐件发号/BATCH 初始批次/SHARED 单档案且不回写原档案、取消状态边界与幂等重放。
 */
class ResourceConversionGuardTest extends ResourceArchiveGuardTestBase {

    private static final String BIZ = ResourceArchiveConstants.BIZ_CONVERSION;

    private ResourceConversionTxService txService;

    private ResourceConversionMapper conversionMapper;

    private ResourceConversionLineMapper lineMapper;

    private ResourceArchiveMapper archiveMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceConversionServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceConversionTxService.class);
        conversionMapper = mock(ResourceConversionMapper.class);
        lineMapper = mock(ResourceConversionLineMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceConversionServiceImpl(txService, conversionMapper, lineMapper, archiveMapper,
                numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceArchive sourceArchive(long id, long companyId) {
        ResourceArchive source = new ResourceArchive();
        source.setId(id);
        source.setCompanyId(companyId);
        source.setCategoryId(5L);
        source.setResourceCode("GAD-RS-000010");
        source.setResourceName("打印机");
        source.setManagementMode(ResourceArchiveConstants.MODE_BATCH);
        source.setBrand("HP");
        source.setModel("M1");
        source.setSpecification("A4");
        source.setAcquisitionType(ResourceArchiveConstants.ACQUISITION_PURCHASE);
        source.setAcquisitionDate(LocalDate.of(2026, 1, 1));
        source.setWarrantyStart(LocalDate.of(2026, 1, 2));
        source.setWarrantyEnd(LocalDate.of(2028, 1, 2));
        source.setUsefulLifeMonths(36);
        source.setQuantity(new BigDecimal("2"));
        source.setUnitCode("台");
        source.setStatus(ResourceArchiveConstants.STATUS_AVAILABLE);
        source.setManagerDeptId(9L);
        source.setOwnershipStatus(ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED);
        source.setVersionNo(3);
        source.setDescription("说明");
        source.setRemark("备注");
        return source;
    }

    private void stubSourceOk() {
        when(archiveMapper.selectById(10L)).thenReturn(sourceArchive(10L, 1L));
    }

    private ResourceConversion conversion(long id, long companyId, String status) {
        ResourceConversion conversion = new ResourceConversion();
        conversion.setId(id);
        conversion.setCompanyId(companyId);
        conversion.setConversionNo("GAD-RCV-000001");
        conversion.setSourceResourceId(10L);
        conversion.setSourceMode(ResourceArchiveConstants.MODE_BATCH);
        conversion.setTargetMode(ResourceArchiveConstants.MODE_INDIVIDUAL);
        conversion.setSourceQty(new BigDecimal("2"));
        conversion.setTargetQty(new BigDecimal("2"));
        conversion.setConversionReason("拆分为逐件管理");
        conversion.setStatus(status);
        conversion.setApplicantId(5L);
        return conversion;
    }

    private ResourceConversionUpsertRequest createRequest() {
        ResourceConversionUpsertRequest request = new ResourceConversionUpsertRequest();
        request.setCompanyId(1L);
        request.setSourceResourceId(10L);
        request.setSourceMode("batch");
        request.setTargetMode("individual");
        request.setSourceQty(new BigDecimal("2"));
        request.setTargetQty(new BigDecimal("2"));
        request.setConversionReason("拆分为逐件管理");
        request.setLines(List.of(lineRequest(null, null, new BigDecimal("2"))));
        return request;
    }

    private ResourceConversionLineRequest lineRequest(Integer lineNo, Long sourceResourceId, BigDecimal qty) {
        ResourceConversionLineRequest request = new ResourceConversionLineRequest();
        request.setLineNo(lineNo);
        request.setSourceResourceId(sourceResourceId);
        request.setConvertedQty(qty);
        return request;
    }

    private ResourceConversionActionRequest actionRequest(Boolean approved, String decision) {
        ResourceConversionActionRequest request = new ResourceConversionActionRequest();
        request.setApproved(approved);
        request.setDecision(decision);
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
        ResourceConversionQuery query = new ResourceConversionQuery();

        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(conversionMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_returnsMappedRecords() {
        ResourceConversionQuery query = new ResourceConversionQuery();
        query.setCompanyId(1L);
        query.setSourceResourceId(10L);
        query.setStatus("approved");
        query.setKeyword(" GAD-RCV ");
        Page<ResourceConversion> source = new Page<>(1, 10);
        source.setTotal(1);
        source.setRecords(List.of(conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED)));
        when(conversionMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        ResourceConversionVO vo = result.getRecords().get(0);
        assertEquals("300", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-RCV-000001", vo.getConversionNo());
        assertEquals("10", vo.getSourceResourceId());
        assertEquals("BATCH", vo.getSourceMode());
        assertEquals("INDIVIDUAL", vo.getTargetMode());
        assertEquals("2", vo.getSourceQty());
        assertEquals("2", vo.getTargetQty());
        assertEquals("APPROVED", vo.getStatus());
        assertEquals("5", vo.getApplicantId());
        assertNull(vo.getLines());
    }

    @Test
    void page_handlesNullMapperResult() {
        ResourceConversionQuery query = new ResourceConversionQuery();
        query.setCompanyId(1L);
        when(conversionMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void detail_rejectsCompanyMismatch() {
        when(conversionMapper.selectById(300L)).thenReturn(
                conversion(300L, 2L, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 300L));

        assertTrue(ex.getMessage().contains("资源转换单不存在或无权访问"));
        verify(lineMapper, never()).selectList(any());
    }

    @Test
    void detail_includesLines() {
        when(conversionMapper.selectById(300L)).thenReturn(
                conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT));
        ResourceConversionLine line = new ResourceConversionLine();
        line.setId(400L);
        line.setConversionId(300L);
        line.setLineNo(1);
        line.setSourceResourceId(10L);
        line.setTargetResourceId(200L);
        line.setConvertedQty(BigDecimal.ONE);
        when(lineMapper.selectList(any())).thenReturn(List.of(line));

        ResourceConversionVO detail = service.detail(1L, 300L);

        assertEquals("300", detail.getId());
        assertNotNull(detail.getLines());
        assertEquals(1, detail.getLines().size());
        assertEquals("400", detail.getLines().get(0).getId());
        assertEquals(1, detail.getLines().get(0).getLineNo());
        assertEquals("10", detail.getLines().get(0).getSourceResourceId());
        assertEquals("200", detail.getLines().get(0).getTargetResourceId());
        assertEquals("1", detail.getLines().get(0).getConvertedQty());
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsMissingCompanyId() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setCompanyId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void create_rejectsMissingSourceResourceId() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setSourceResourceId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("原资源档案ID不能为空"));
    }

    @Test
    void create_rejectsSameSourceAndTargetMode() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setTargetMode("batch");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("原管理形态与目标管理形态不能相同"));
    }

    @Test
    void create_rejectsInvalidTargetMode() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setTargetMode("BAD");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("目标管理形态不正确：BAD"));
    }

    @Test
    void create_rejectsInvalidSourceMode() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setSourceMode("BAD");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("原管理形态不正确：BAD"));
    }

    @Test
    void create_rejectsMissingSourceQty() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setSourceQty(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("转换来源数量不能为空"));
    }

    @Test
    void create_rejectsNonPositiveTargetQty() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setTargetQty(BigDecimal.ZERO);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("转换目标数量必须大于 0"));
    }

    @Test
    void create_rejectsBlankReason() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setConversionReason("  ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("转换原因不能为空"));
    }

    @Test
    void create_rejectsMissingSourceArchive() {
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("原资源档案不存在或无权访问"));
    }

    @Test
    void create_rejectsSourceArchiveOfOtherCompany() {
        when(archiveMapper.selectById(10L)).thenReturn(sourceArchive(10L, 2L));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("原资源档案不存在或无权访问"));
    }

    @Test
    void create_rejectsTerminalSourceArchive() {
        ResourceArchive source = sourceArchive(10L, 1L);
        source.setStatus(ResourceArchiveConstants.STATUS_SCRAPPED);
        when(archiveMapper.selectById(10L)).thenReturn(source);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("原资源档案已处于终态 SCRAPPED，不允许发起形态转换"));
    }

    @Test
    void create_rejectsSourceModeMismatch() {
        ResourceArchive source = sourceArchive(10L, 1L);
        source.setManagementMode(ResourceArchiveConstants.MODE_SHARED);
        when(archiveMapper.selectById(10L)).thenReturn(source);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("原资源档案管理形态与转换来源形态不一致"));
    }

    @Test
    void create_rejectsDuplicateLineNo() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setLines(List.of(lineRequest(1, null, BigDecimal.ONE), lineRequest(1, null, BigDecimal.ONE)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("转换明细行号重复：1"));
    }

    @Test
    void create_rejectsInvalidLineNo() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setLines(List.of(lineRequest(0, null, BigDecimal.ONE)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("明细行号必须大于 0"));
    }

    @Test
    void create_rejectsMissingLineQty() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setLines(List.of(lineRequest(1, null, null)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("转换数量不能为空"));
    }

    @Test
    void create_rejectsNonPositiveLineQty() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setLines(List.of(lineRequest(1, null, new BigDecimal("-1"))));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("转换数量必须大于 0"));
    }

    @Test
    void create_rejectsBlankConversionNo() {
        stubSourceOk();
        when(numberGenerator.next(ResourceArchiveConstants.NUMBER_CONVERSION, null)).thenReturn(" ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("转换单号生成失败"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_generatesNumberAndPersistsDraft() {
        stubSourceOk();
        when(numberGenerator.next(ResourceArchiveConstants.NUMBER_CONVERSION, null)).thenReturn("GAD-RCV-000001");
        when(txService.create(any(), any(), any(), anyString(), anyString())).thenReturn(300L);

        String id = service.create(createRequest(), "k");

        assertEquals("300", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<ResourceConversion> conversionCaptor = ArgumentCaptor.forClass(ResourceConversion.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceConversionLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(conversionCaptor.capture(), linesCaptor.capture(), eq(operator),
                eq("k"), anyString());
        ResourceConversion saved = conversionCaptor.getValue();
        assertNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-RCV-000001", saved.getConversionNo());
        assertEquals(ResourceArchiveConstants.CONVERSION_STATUS_DRAFT, saved.getStatus());
        assertEquals(2L, saved.getApplicantId());
        assertEquals(10L, saved.getSourceResourceId());
        assertEquals(ResourceArchiveConstants.MODE_BATCH, saved.getSourceMode());
        assertEquals(ResourceArchiveConstants.MODE_INDIVIDUAL, saved.getTargetMode());
        assertEquals("拆分为逐件管理", saved.getConversionReason());
        assertEquals(1, linesCaptor.getValue().size());
        ResourceConversionLine line = linesCaptor.getValue().get(0);
        assertEquals(1, line.getLineNo());
        assertEquals(10L, line.getSourceResourceId());
        assertEquals(new BigDecimal("2"), line.getConvertedQty());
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
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void update_rejectsNonDraftConversion() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setId(300L);
        when(conversionMapper.selectById(300L)).thenReturn(
                conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("仅草稿状态的转换单允许修改，当前状态：SUBMITTED"));
        verify(txService, never()).update(any(), any(), any(), eq(true), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsTerminalSourceArchive() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setId(300L);
        when(conversionMapper.selectById(300L)).thenReturn(
                conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT));
        ResourceArchive source = sourceArchive(10L, 1L);
        source.setStatus(ResourceArchiveConstants.STATUS_CLOSED);
        when(archiveMapper.selectById(10L)).thenReturn(source);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("原资源档案已处于终态 CLOSED，不允许发起形态转换"));
    }

    @Test
    void update_replacesLinesWhenProvided() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setId(300L);
        request.setTargetQty(new BigDecimal("4"));
        request.setLines(List.of(lineRequest(1, null, new BigDecimal("4"))));
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT);
        when(conversionMapper.selectById(300L)).thenReturn(current);
        stubSourceOk();

        service.update(request, "k");

        ArgumentCaptor<ResourceConversion> patchCaptor = ArgumentCaptor.forClass(ResourceConversion.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceConversionLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).update(eq(current), patchCaptor.capture(), linesCaptor.capture(), eq(true),
                eq(operator), eq("k"), anyString());
        assertEquals(300L, patchCaptor.getValue().getId());
        assertEquals(new BigDecimal("4"), patchCaptor.getValue().getTargetQty());
        assertEquals(1, linesCaptor.getValue().size());
        assertEquals(10L, linesCaptor.getValue().get(0).getSourceResourceId());
        assertEquals(new BigDecimal("4"), linesCaptor.getValue().get(0).getConvertedQty());
    }

    @Test
    void update_keepsLinesWhenNull() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setId(300L);
        request.setLines(null);
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT);
        when(conversionMapper.selectById(300L)).thenReturn(current);
        stubSourceOk();

        service.update(request, "k");

        verify(txService).update(eq(current), any(ResourceConversion.class), isNull(), eq(false),
                eq(operator), eq("k"), anyString());
    }

    @Test
    void update_replaysIdempotentResult() {
        ResourceConversionUpsertRequest request = createRequest();
        request.setId(300L);
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.update(request, "k");

        verify(conversionMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), eq(false), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 提交

    @Test
    void submit_rejectsNonDraftConversion() {
        when(conversionMapper.selectById(300L)).thenReturn(
                conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("仅草稿状态的转换单允许提交，当前状态：APPROVED"));
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    @Test
    void submit_succeedsForDraft() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT);
        when(conversionMapper.selectById(300L)).thenReturn(current);

        service.submit(1L, 300L, "k");

        verify(companyScopeResolver, times(2)).assertWritable(2L, 1L);
        verify(txService).submit(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void submit_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.submit(1L, 300L, "k");

        verify(conversionMapper, never()).selectById(any());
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
    void review_rejectsMissingDecision() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, 300L, actionRequest(null, null), "k"));
        assertTrue(ex.getMessage().contains("审核结论不能为空"));
    }

    @Test
    void review_rejectsInvalidDecision() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, 300L, actionRequest(null, "MAYBE"), "k"));
        assertTrue(ex.getMessage().contains("审核结论不正确：MAYBE"));
    }

    @Test
    void review_rejectsInconsistentDecision() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, 300L, actionRequest(true, "REJECT"), "k"));
        assertTrue(ex.getMessage().contains("审核结论不一致"));
    }

    @Test
    void review_rejectsNonSubmittedConversion() {
        when(conversionMapper.selectById(300L)).thenReturn(
                conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, 300L, actionRequest(true, null), "k"));

        assertTrue(ex.getMessage().contains("仅已提交状态的转换单允许审核，当前状态：DRAFT"));
        verify(txService, never()).review(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void review_rejectsApplicantSelfReview() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED);
        current.setApplicantId(2L);
        when(conversionMapper.selectById(300L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, 300L, actionRequest(true, null), "k"));

        assertTrue(ex.getMessage().contains("审核人不得为制单人"));
        verify(txService, never()).review(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void review_approvesWithBooleanAndOpinion() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED);
        when(conversionMapper.selectById(300L)).thenReturn(current);
        ResourceConversionActionRequest request = actionRequest(true, null);
        request.setReviewOpinion("同意转换");

        service.review(1L, 300L, request, "k");

        ArgumentCaptor<ResourceConversion> patchCaptor = ArgumentCaptor.forClass(ResourceConversion.class);
        verify(txService).review(eq(current), patchCaptor.capture(), eq("同意转换"), eq(operator),
                eq("k"), anyString());
        ResourceConversion patch = patchCaptor.getValue();
        assertEquals(300L, patch.getId());
        assertEquals(ResourceArchiveConstants.CONVERSION_STATUS_APPROVED, patch.getStatus());
        assertEquals(ResourceArchiveConstants.CONVERSION_STATUS_APPROVED, patch.getReviewResult());
        assertEquals(2L, patch.getReviewerId());
        assertNotNull(patch.getReviewedAt());
    }

    @Test
    void review_rejectsByDecisionString() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED);
        when(conversionMapper.selectById(300L)).thenReturn(current);

        service.review(1L, 300L, actionRequest(null, "rejected"), "k");

        ArgumentCaptor<ResourceConversion> patchCaptor = ArgumentCaptor.forClass(ResourceConversion.class);
        verify(txService).review(eq(current), patchCaptor.capture(), isNull(), eq(operator),
                eq("k"), anyString());
        assertEquals(ResourceArchiveConstants.CONVERSION_STATUS_REJECTED, patchCaptor.getValue().getStatus());
        assertEquals(ResourceArchiveConstants.CONVERSION_STATUS_REJECTED,
                patchCaptor.getValue().getReviewResult());
    }

    @Test
    void review_approvesByDecisionString() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED);
        when(conversionMapper.selectById(300L)).thenReturn(current);

        service.review(1L, 300L, actionRequest(null, "approve"), "k");

        ArgumentCaptor<ResourceConversion> patchCaptor = ArgumentCaptor.forClass(ResourceConversion.class);
        verify(txService).review(eq(current), patchCaptor.capture(), isNull(), eq(operator),
                eq("k"), anyString());
        assertEquals(ResourceArchiveConstants.CONVERSION_STATUS_APPROVED, patchCaptor.getValue().getStatus());
    }

    @Test
    void review_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.review(1L, 300L, actionRequest(true, null), "k");

        verify(conversionMapper, never()).selectById(any());
        verify(txService, never()).review(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 完成

    @Test
    void complete_rejectsNonApprovedConversion() {
        when(conversionMapper.selectById(300L)).thenReturn(
                conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.complete(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("仅审核通过状态的转换单允许完成，当前状态：SUBMITTED"));
        verify(archiveMapper, never()).selectById(any());
    }

    @Test
    void complete_rejectsCompanyMismatch() {
        when(conversionMapper.selectById(300L)).thenReturn(
                conversion(300L, 2L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.complete(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("资源转换单不存在或无权访问"));
    }

    @Test
    void complete_rejectsMissingSourceArchive() {
        when(conversionMapper.selectById(300L)).thenReturn(
                conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED));
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.complete(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("原资源档案不存在或无权访问"));
    }

    @Test
    void complete_rejectsInvalidTargetQty() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED);
        current.setTargetQty(BigDecimal.ZERO);
        when(conversionMapper.selectById(300L)).thenReturn(current);
        stubSourceOk();

        ServiceException ex = assertThrows(ServiceException.class, () -> service.complete(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("转换目标数量必须大于 0"));
    }

    @Test
    void complete_rejectsFractionalIndividualQty() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED);
        current.setTargetQty(new BigDecimal("1.5"));
        when(conversionMapper.selectById(300L)).thenReturn(current);
        stubSourceOk();

        ServiceException ex = assertThrows(ServiceException.class, () -> service.complete(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("逐件转换目标数量必须为整数"));
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void complete_rejectsTooManyIndividualTargets() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED);
        current.setTargetQty(new BigDecimal("1001"));
        when(conversionMapper.selectById(300L)).thenReturn(current);
        stubSourceOk();

        ServiceException ex = assertThrows(ServiceException.class, () -> service.complete(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("单次逐件转换目标数量不能超过 1000"));
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void complete_rejectsFailedCodeGeneration() {
        when(conversionMapper.selectById(300L)).thenReturn(
                conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED));
        stubSourceOk();
        when(numberGenerator.next(ResourceArchiveConstants.NUMBER_RESOURCE, null)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.complete(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("资源编码生成失败"));
        verify(txService, never()).complete(any(), any(), any(), any(), any(), any(), any(),
                any(), anyString(), anyString());
    }

    @Test
    void complete_individualCreatesOneTargetPerUnitAndLeavesSourceIntact() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED);
        when(conversionMapper.selectById(300L)).thenReturn(current);
        ResourceArchive source = sourceArchive(10L, 1L);
        when(archiveMapper.selectById(10L)).thenReturn(source);
        when(numberGenerator.next(ResourceArchiveConstants.NUMBER_RESOURCE, null))
                .thenReturn("GAD-RS-000101", "GAD-RS-000102");

        List<String> codes = service.complete(1L, 300L, "k");

        assertEquals(List.of("GAD-RS-000101", "GAD-RS-000102"), codes);
        ArgumentCaptor<ResourceConversion> patchCaptor = ArgumentCaptor.forClass(ResourceConversion.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceArchive>> targetsCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceVersion>> versionsCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceStatusHistory>> historiesCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceBatch>> batchesCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceConversionLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).complete(eq(current), patchCaptor.capture(), targetsCaptor.capture(),
                versionsCaptor.capture(), historiesCaptor.capture(), batchesCaptor.capture(),
                linesCaptor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(ResourceArchiveConstants.CONVERSION_STATUS_COMPLETED, patchCaptor.getValue().getStatus());
        assertNotNull(patchCaptor.getValue().getCompletedAt());
        List<ResourceArchive> targets = targetsCaptor.getValue();
        assertEquals(2, targets.size());
        ResourceArchive first = targets.get(0);
        assertEquals(1L, first.getCompanyId());
        assertEquals(5L, first.getCategoryId());
        assertEquals("GAD-RS-000101", first.getResourceCode());
        assertEquals("打印机", first.getResourceName());
        assertEquals(ResourceArchiveConstants.MODE_INDIVIDUAL, first.getManagementMode());
        assertEquals(BigDecimal.ONE, first.getQuantity());
        assertEquals(ResourceArchiveConstants.STATUS_AVAILABLE, first.getStatus());
        assertEquals(ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED, first.getOwnershipStatus());
        assertEquals(1, first.getVersionNo());
        assertEquals("HP", first.getBrand());
        assertEquals("M1", first.getModel());
        assertEquals("A4", first.getSpecification());
        assertEquals(ResourceArchiveConstants.ACQUISITION_PURCHASE, first.getAcquisitionType());
        assertEquals(LocalDate.of(2026, 1, 1), first.getAcquisitionDate());
        assertEquals(LocalDate.of(2026, 1, 2), first.getWarrantyStart());
        assertEquals(LocalDate.of(2028, 1, 2), first.getWarrantyEnd());
        assertEquals(36, first.getUsefulLifeMonths());
        assertEquals("台", first.getUnitCode());
        assertEquals(9L, first.getManagerDeptId());
        assertEquals("说明", first.getDescription());
        assertEquals("备注", first.getRemark());
        assertNull(first.getSerialNo());
        assertNull(first.getAssetCardId());
        assertEquals("GAD-RS-000102", targets.get(1).getResourceCode());
        assertEquals(BigDecimal.ONE, targets.get(1).getQuantity());
        List<ResourceVersion> versions = versionsCaptor.getValue();
        assertEquals(2, versions.size());
        assertTrue(versions.get(0).getAfterSnapshot().contains("\"resourceCode\":\"GAD-RS-000101\""));
        assertTrue(versions.get(0).getAfterSnapshot().contains("\"managementMode\":\"INDIVIDUAL\""));
        assertTrue(versions.get(1).getAfterSnapshot().contains("\"resourceCode\":\"GAD-RS-000102\""));
        List<ResourceStatusHistory> histories = historiesCaptor.getValue();
        assertEquals(2, histories.size());
        assertNotNull(histories.get(0));
        assertNotNull(histories.get(1));
        List<ResourceBatch> batches = batchesCaptor.getValue();
        assertEquals(2, batches.size());
        assertNull(batches.get(0));
        assertNull(batches.get(1));
        List<ResourceConversionLine> lines = linesCaptor.getValue();
        assertEquals(2, lines.size());
        assertEquals(1, lines.get(0).getLineNo());
        assertEquals(10L, lines.get(0).getSourceResourceId());
        assertEquals(BigDecimal.ONE, lines.get(0).getConvertedQty());
        assertEquals(2, lines.get(1).getLineNo());
        assertEquals(BigDecimal.ONE, lines.get(1).getConvertedQty());
        // 原资源档案与原批次不被修改
        verify(archiveMapper, never()).update(any(ResourceArchive.class), any());
        verify(archiveMapper, never()).updateById(any(ResourceArchive.class));
        verify(archiveMapper, never()).insert(any(ResourceArchive.class));
        assertEquals(ResourceArchiveConstants.STATUS_AVAILABLE, source.getStatus());
        assertEquals(3, source.getVersionNo());
        assertEquals(0, new BigDecimal("2").compareTo(source.getQuantity()));
    }

    @Test
    void complete_batchCreatesSingleTargetWithInitialBatch() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED);
        current.setSourceMode(ResourceArchiveConstants.MODE_INDIVIDUAL);
        current.setTargetMode(ResourceArchiveConstants.MODE_BATCH);
        current.setSourceQty(BigDecimal.ONE);
        current.setTargetQty(new BigDecimal("5"));
        when(conversionMapper.selectById(300L)).thenReturn(current);
        stubSourceOk();
        when(numberGenerator.next(ResourceArchiveConstants.NUMBER_RESOURCE, null)).thenReturn("GAD-RS-000201");

        List<String> codes = service.complete(1L, 300L, "k");

        assertEquals(List.of("GAD-RS-000201"), codes);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceArchive>> targetsCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceBatch>> batchesCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceConversionLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).complete(eq(current), any(ResourceConversion.class), targetsCaptor.capture(),
                any(), any(), batchesCaptor.capture(), linesCaptor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(1, targetsCaptor.getValue().size());
        assertEquals(ResourceArchiveConstants.MODE_BATCH, targetsCaptor.getValue().get(0).getManagementMode());
        assertEquals(0, new BigDecimal("5").compareTo(targetsCaptor.getValue().get(0).getQuantity()));
        ResourceBatch batch = batchesCaptor.getValue().get(0);
        assertNotNull(batch);
        assertEquals("GAD-RS-000201-B001", batch.getBatchNo());
        assertEquals(0, new BigDecimal("5").compareTo(batch.getTotalQty()));
        assertEquals(0, new BigDecimal("5").compareTo(batch.getAvailableQty()));
        assertEquals("台", batch.getUnitCode());
        assertEquals(0L, batch.getVersionNo());
        assertEquals(1, linesCaptor.getValue().size());
        assertEquals(0, new BigDecimal("5").compareTo(linesCaptor.getValue().get(0).getConvertedQty()));
    }

    @Test
    void complete_sharedCreatesSingleTargetWithoutBatch() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED);
        current.setSourceMode(ResourceArchiveConstants.MODE_BATCH);
        current.setTargetMode(ResourceArchiveConstants.MODE_SHARED);
        current.setSourceQty(new BigDecimal("3"));
        current.setTargetQty(new BigDecimal("3"));
        when(conversionMapper.selectById(300L)).thenReturn(current);
        stubSourceOk();
        when(numberGenerator.next(ResourceArchiveConstants.NUMBER_RESOURCE, null)).thenReturn("GAD-RS-000301");

        List<String> codes = service.complete(1L, 300L, "k");

        assertEquals(List.of("GAD-RS-000301"), codes);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceArchive>> targetsCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceBatch>> batchesCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceConversionLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).complete(eq(current), any(ResourceConversion.class), targetsCaptor.capture(),
                any(), any(), batchesCaptor.capture(), linesCaptor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(1, targetsCaptor.getValue().size());
        assertEquals(ResourceArchiveConstants.MODE_SHARED, targetsCaptor.getValue().get(0).getManagementMode());
        assertEquals(0, new BigDecimal("3").compareTo(targetsCaptor.getValue().get(0).getQuantity()));
        assertNull(batchesCaptor.getValue().get(0));
        assertEquals(0, new BigDecimal("3").compareTo(linesCaptor.getValue().get(0).getConvertedQty()));
    }

    @Test
    void complete_replaysTargetCodes() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);
        ResourceConversionLine linked = new ResourceConversionLine();
        linked.setLineNo(1);
        linked.setConversionId(300L);
        linked.setTargetResourceId(200L);
        ResourceConversionLine unlinked = new ResourceConversionLine();
        unlinked.setLineNo(2);
        unlinked.setConversionId(300L);
        when(lineMapper.selectList(any())).thenReturn(List.of(linked, unlinked));
        ResourceArchive target = sourceArchive(200L, 1L);
        target.setResourceCode("GAD-RS-000009");
        when(archiveMapper.selectById(200L)).thenReturn(target);

        List<String> codes = service.complete(1L, 300L, "k");

        assertEquals(List.of("GAD-RS-000009"), codes);
        verify(conversionMapper, never()).selectById(any());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).complete(any(), any(), any(), any(), any(), any(), any(),
                any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 取消

    @Test
    void cancel_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 300L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void cancel_rejectsBlankReason() {
        ResourceConversionActionRequest request = new ResourceConversionActionRequest();
        request.setChangeReason("   ");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("取消原因不能为空"));
    }

    @Test
    void cancel_rejectsCompletedConversion() {
        when(conversionMapper.selectById(300L)).thenReturn(
                conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_COMPLETED));
        ResourceConversionActionRequest request = new ResourceConversionActionRequest();
        request.setChangeReason("需求取消");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("当前状态不允许取消转换单：COMPLETED"));
        verify(txService, never()).cancel(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void cancel_rejectsRejectedConversion() {
        when(conversionMapper.selectById(300L)).thenReturn(
                conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_REJECTED));
        ResourceConversionActionRequest request = new ResourceConversionActionRequest();
        request.setChangeReason("需求取消");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("当前状态不允许取消转换单：REJECTED"));
    }

    @Test
    void cancel_rejectsCancelledConversion() {
        when(conversionMapper.selectById(300L)).thenReturn(
                conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_CANCELLED));
        ResourceConversionActionRequest request = new ResourceConversionActionRequest();
        request.setChangeReason("重复取消");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("当前状态不允许取消转换单：CANCELLED"));
    }

    @Test
    void cancel_succeedsForApprovedConversion() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED);
        when(conversionMapper.selectById(300L)).thenReturn(current);
        ResourceConversionActionRequest request = new ResourceConversionActionRequest();
        request.setChangeReason("需求取消");

        service.cancel(1L, 300L, request, "k");

        verify(txService).cancel(eq(current), eq("需求取消"), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_supportsReasonAliasForSubmittedConversion() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED);
        when(conversionMapper.selectById(300L)).thenReturn(current);
        ResourceConversionActionRequest request = new ResourceConversionActionRequest();
        request.setReason("方案调整");

        service.cancel(1L, 300L, request, "k");

        verify(txService).cancel(eq(current), eq("方案调整"), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);
        ResourceConversionActionRequest request = new ResourceConversionActionRequest();
        request.setChangeReason("需求取消");

        service.cancel(1L, 300L, request, "k");

        verify(conversionMapper, never()).selectById(any());
        verify(txService, never()).cancel(any(), anyString(), any(), anyString(), anyString());
    }
}
