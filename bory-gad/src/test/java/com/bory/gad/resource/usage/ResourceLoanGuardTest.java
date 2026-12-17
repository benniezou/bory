package com.bory.gad.resource.usage;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.allocation.domain.ResourceAllocation;
import com.bory.gad.resource.allocation.mapper.ResourceAllocationMapper;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceLoan;
import com.bory.gad.resource.usage.domain.ResourceLoanLine;
import com.bory.gad.resource.usage.dto.ResourceLoanActionRequest;
import com.bory.gad.resource.usage.dto.ResourceLoanLineRequest;
import com.bory.gad.resource.usage.dto.ResourceLoanQuery;
import com.bory.gad.resource.usage.dto.ResourceLoanReturnLineRequest;
import com.bory.gad.resource.usage.dto.ResourceLoanReturnRequest;
import com.bory.gad.resource.usage.dto.ResourceLoanUpsertRequest;
import com.bory.gad.resource.usage.mapper.ResourceLoanLineMapper;
import com.bory.gad.resource.usage.mapper.ResourceLoanMapper;
import com.bory.gad.resource.usage.service.impl.ResourceLoanServiceImpl;
import com.bory.gad.resource.usage.service.impl.ResourceLoanTxService;
import com.bory.gad.resource.usage.vo.ResourceLoanLineVO;
import com.bory.gad.resource.usage.vo.ResourceLoanVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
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
 * 办公资源借用守卫：建单校验（用途/预计归还时间/明细资源去重/可借用资源/原分配关系）、
 * 单号生成与幂等重放、草稿修改明细替换、借用人提交、借出确认角色分离与资源可借出校验、
 * 归还验收（行归属/剩余数量/全部与部分归还/资源释放）、逾期时间校验与取消。
 */
class ResourceLoanGuardTest extends ResourceUsageGuardTestBase {

    private static final String BIZ = UsageConstants.BIZ_LOAN;

    private ResourceLoanTxService txService;

    private ResourceLoanMapper loanMapper;

    private ResourceLoanLineMapper lineMapper;

    private ResourceArchiveMapper archiveMapper;

    private ResourceAllocationMapper allocationMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceLoanServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceLoanTxService.class);
        loanMapper = mock(ResourceLoanMapper.class);
        lineMapper = mock(ResourceLoanLineMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        allocationMapper = mock(ResourceAllocationMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceLoanServiceImpl(txService, loanMapper, lineMapper, archiveMapper,
                allocationMapper, numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceLoan loan(long id, long companyId, String status) {
        ResourceLoan loan = new ResourceLoan();
        loan.setId(id);
        loan.setCompanyId(companyId);
        loan.setLoanNo("GAD-RL-000001");
        loan.setBorrowerId(5L);
        loan.setBorrowerDeptId(3L);
        loan.setLoanPurpose("项目外借");
        loan.setExpectedReturnAt(LocalDateTime.now().plusDays(7));
        loan.setRuleVersion(1);
        loan.setRemark("备注");
        loan.setStatus(status);
        return loan;
    }

    private ResourceLoanLine line(long id, long loanId, int lineNo, long resourceId, String loanQty,
                                  String returnedQty, String lineStatus) {
        ResourceLoanLine line = new ResourceLoanLine();
        line.setId(id);
        line.setLoanId(loanId);
        line.setLineNo(lineNo);
        line.setResourceId(resourceId);
        line.setLoanQty(new BigDecimal(loanQty));
        line.setReturnedQty(returnedQty == null ? BigDecimal.ZERO : new BigDecimal(returnedQty));
        line.setConditionBefore("良好");
        line.setLineStatus(lineStatus);
        return line;
    }

    private ResourceArchive resource(long id, long companyId, String status) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setResourceName("投影仪");
        resource.setManagementMode(ResourceArchiveConstants.MODE_INDIVIDUAL);
        resource.setStatus(status);
        return resource;
    }

    private ResourceAllocation allocation(long id, long companyId, long resourceId) {
        ResourceAllocation allocation = new ResourceAllocation();
        allocation.setId(id);
        allocation.setCompanyId(companyId);
        allocation.setResourceId(resourceId);
        return allocation;
    }

    private ResourceLoanLineRequest lineRequest(Long resourceId, Long allocationId, BigDecimal loanQty,
                                                String conditionBefore) {
        ResourceLoanLineRequest request = new ResourceLoanLineRequest();
        request.setResourceId(resourceId);
        request.setAllocationId(allocationId);
        request.setLoanQty(loanQty);
        request.setConditionBefore(conditionBefore);
        return request;
    }

    private ResourceLoanUpsertRequest createRequest() {
        ResourceLoanUpsertRequest request = new ResourceLoanUpsertRequest();
        request.setCompanyId(1L);
        request.setBorrowerDeptId(3L);
        request.setLoanPurpose(" 项目外借 ");
        request.setExpectedReturnAt(LocalDateTime.now().plusDays(7));
        request.setRemark(" 备注 ");
        request.setRuleVersion(1);
        request.setLines(List.of(lineRequest(10L, null, new BigDecimal("2"), " 良好 ")));
        return request;
    }

    private ResourceLoanActionRequest actionRequest(String reason) {
        ResourceLoanActionRequest request = new ResourceLoanActionRequest();
        request.setReason(reason);
        return request;
    }

    private ResourceLoanReturnLineRequest returnLine(long lineId, String returnQty, String conditionAfter) {
        ResourceLoanReturnLineRequest request = new ResourceLoanReturnLineRequest();
        request.setLineId(lineId);
        request.setReturnQty(new BigDecimal(returnQty));
        request.setConditionAfter(conditionAfter);
        return request;
    }

    private ResourceLoanReturnRequest returnRequest(ResourceLoanReturnLineRequest... lines) {
        ResourceLoanReturnRequest request = new ResourceLoanReturnRequest();
        request.setLines(List.of(lines));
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
        ResourceLoanQuery query = new ResourceLoanQuery();

        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(loanMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_returnsMappedRecords() {
        ResourceLoanQuery query = new ResourceLoanQuery();
        query.setCompanyId(1L);
        query.setBorrowerId(5L);
        query.setStatus("borrowed");
        query.setKeyword(" GAD-RL ");
        Page<ResourceLoan> source = new Page<>(1, 10);
        source.setTotal(1);
        ResourceLoan loan = loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED);
        loan.setSubmittedAt(LocalDateTime.of(2026, 12, 18, 10, 30));
        loan.setConfirmedBy(6L);
        loan.setConfirmedAt(LocalDateTime.of(2026, 12, 18, 11, 0));
        loan.setActualReturnAt(LocalDateTime.of(2026, 12, 20, 9, 0));
        loan.setReturnConfirmedBy(7L);
        loan.setReturnConfirmedAt(LocalDateTime.of(2026, 12, 20, 9, 5));
        loan.setCreatedAt(LocalDateTime.of(2026, 12, 17, 8, 0));
        source.setRecords(List.of(loan));
        when(loanMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        ResourceLoanVO vo = result.getRecords().get(0);
        assertEquals("300", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-RL-000001", vo.getLoanNo());
        assertEquals("5", vo.getBorrowerId());
        assertEquals("3", vo.getBorrowerDeptId());
        assertEquals("项目外借", vo.getLoanPurpose());
        assertEquals("BORROWED", vo.getStatus());
        assertEquals("2026-12-18 10:30:00", vo.getSubmittedAt());
        assertEquals("6", vo.getConfirmedBy());
        assertEquals("2026-12-18 11:00:00", vo.getConfirmedAt());
        assertEquals("2026-12-20 09:00:00", vo.getActualReturnAt());
        assertEquals("7", vo.getReturnConfirmedBy());
        assertEquals("2026-12-20 09:05:00", vo.getReturnConfirmedAt());
        assertEquals(1, vo.getRuleVersion());
        assertEquals("备注", vo.getRemark());
        assertEquals("2026-12-17 08:00:00", vo.getCreatedAt());
        assertNull(vo.getLines());
    }

    @Test
    void page_handlesNullMapperResult() {
        ResourceLoanQuery query = new ResourceLoanQuery();
        query.setCompanyId(1L);
        when(loanMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void detail_rejectsCompanyMismatch() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 2L, UsageConstants.LOAN_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 300L));

        assertTrue(ex.getMessage().contains("借用单不存在或无权访问"));
        verify(lineMapper, never()).selectList(any());
    }

    @Test
    void detail_includesLines() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT));
        ResourceLoanLine line = line(400L, 300L, 1, 10L, "2", "0", UsageConstants.LOAN_LINE_STATUS_PENDING);
        line.setAllocationId(50L);
        line.setConditionAfter("完好");
        line.setCreatedAt(LocalDateTime.of(2026, 12, 17, 8, 0));
        line.setUpdatedAt(LocalDateTime.of(2026, 12, 17, 8, 0));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));

        ResourceLoanVO detail = service.detail(1L, 300L);

        assertEquals("300", detail.getId());
        assertNotNull(detail.getLines());
        assertEquals(1, detail.getLines().size());
        ResourceLoanLineVO lineVO = detail.getLines().get(0);
        assertEquals("400", lineVO.getId());
        assertEquals("300", lineVO.getLoanId());
        assertEquals(1, lineVO.getLineNo());
        assertEquals("10", lineVO.getResourceId());
        assertEquals("50", lineVO.getAllocationId());
        assertEquals("2", lineVO.getLoanQty());
        assertEquals("0", lineVO.getReturnedQty());
        assertEquals("良好", lineVO.getConditionBefore());
        assertEquals("完好", lineVO.getConditionAfter());
        assertEquals("PENDING", lineVO.getLineStatus());
        assertEquals("2026-12-17 08:00:00", lineVO.getCreatedAt());
        assertEquals("2026-12-17 08:00:00", lineVO.getUpdatedAt());
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsMissingCompanyId() {
        ResourceLoanUpsertRequest request = createRequest();
        request.setCompanyId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void create_rejectsBlankPurpose() {
        ResourceLoanUpsertRequest request = createRequest();
        request.setLoanPurpose("  ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("借用用途不能为空"));
    }

    @Test
    void create_rejectsMissingExpectedReturnAt() {
        ResourceLoanUpsertRequest request = createRequest();
        request.setExpectedReturnAt(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("预计归还时间不能为空"));
    }

    @Test
    void create_rejectsPastExpectedReturnAt() {
        ResourceLoanUpsertRequest request = createRequest();
        request.setExpectedReturnAt(LocalDateTime.now().minusDays(1));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("预计归还时间必须晚于当前时间"));
    }

    @Test
    void create_rejectsDuplicateResourceLine() {
        ResourceLoanUpsertRequest request = createRequest();
        request.setLines(List.of(
                lineRequest(10L, null, BigDecimal.ONE, null),
                lineRequest(10L, null, BigDecimal.ONE, null)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("同一借用单资源重复：10"));
        verify(archiveMapper, never()).selectById(any());
    }

    @Test
    void create_rejectsNonPositiveLoanQty() {
        ResourceLoanUpsertRequest request = createRequest();
        request.setLines(List.of(lineRequest(10L, null, BigDecimal.ZERO, null)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("借用数量必须大于 0"));
    }

    @Test
    void create_rejectsMissingResource() {
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("借用资源不存在或无权访问"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsBlockedResource() {
        when(archiveMapper.selectById(10L)).thenReturn(
                resource(10L, 1L, ResourceArchiveConstants.STATUS_SCRAPPED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("资源当前状态不允许借用：SCRAPPED"));
    }

    @Test
    void create_rejectsMismatchedAllocation() {
        ResourceLoanUpsertRequest request = createRequest();
        request.setLines(List.of(lineRequest(10L, 50L, BigDecimal.ONE, null)));
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE));
        when(allocationMapper.selectById(50L)).thenReturn(allocation(50L, 1L, 11L));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("原分配关系不存在或与借用资源不匹配"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsFailedNumberGeneration() {
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE));
        when(numberGenerator.next(UsageConstants.NUMBER_LOAN, null)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("借用单号生成失败"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_generatesNumberAndPersistsDraft() {
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE));
        when(numberGenerator.next(UsageConstants.NUMBER_LOAN, null)).thenReturn("GAD-RL-000001");
        when(txService.create(any(), any(), any(), anyString(), anyString())).thenReturn(300L);

        String id = service.create(createRequest(), "k");

        assertEquals("300", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<ResourceLoan> loanCaptor = ArgumentCaptor.forClass(ResourceLoan.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceLoanLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(loanCaptor.capture(), linesCaptor.capture(), eq(operator), eq("k"), anyString());
        ResourceLoan saved = loanCaptor.getValue();
        assertNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-RL-000001", saved.getLoanNo());
        assertEquals(2L, saved.getBorrowerId());
        assertEquals(3L, saved.getBorrowerDeptId());
        assertEquals("项目外借", saved.getLoanPurpose());
        assertEquals("备注", saved.getRemark());
        assertEquals(UsageConstants.LOAN_STATUS_DRAFT, saved.getStatus());
        assertEquals(1, saved.getRuleVersion());
        List<ResourceLoanLine> lines = linesCaptor.getValue();
        assertEquals(1, lines.size());
        ResourceLoanLine line = lines.get(0);
        assertEquals(1, line.getLineNo());
        assertEquals(10L, line.getResourceId());
        assertNull(line.getAllocationId());
        assertEquals(new BigDecimal("2"), line.getLoanQty());
        assertEquals(BigDecimal.ZERO, line.getReturnedQty());
        assertEquals("良好", line.getConditionBefore());
        assertEquals(UsageConstants.LOAN_LINE_STATUS_PENDING, line.getLineStatus());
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
    void update_rejectsNonDraftStatus() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 1L, UsageConstants.LOAN_STATUS_SUBMITTED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(300L, createRequest(), "k"));

        assertTrue(ex.getMessage().contains("仅草稿状态的借用单允许修改，当前状态：SUBMITTED"));
        verify(txService, never()).update(any(), any(), any(), anyBoolean(), any(), anyString(), anyString());
    }

    @Test
    void update_replacesLinesWhenProvided() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT);
        when(loanMapper.selectById(300L)).thenReturn(current);
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE));
        ResourceLoanUpsertRequest request = createRequest();
        request.setLoanPurpose("新增用途");
        request.setLines(List.of(lineRequest(10L, null, new BigDecimal("3"), "良好")));

        service.update(300L, request, "k");

        ArgumentCaptor<ResourceLoan> patchCaptor = ArgumentCaptor.forClass(ResourceLoan.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceLoanLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).update(eq(current), patchCaptor.capture(), linesCaptor.capture(), eq(true),
                eq(operator), eq("k"), anyString());
        assertEquals(300L, patchCaptor.getValue().getId());
        assertEquals("新增用途", patchCaptor.getValue().getLoanPurpose());
        assertEquals(1, linesCaptor.getValue().size());
        assertEquals(new BigDecimal("3"), linesCaptor.getValue().get(0).getLoanQty());
    }

    @Test
    void update_keepsLinesWhenNull() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT);
        when(loanMapper.selectById(300L)).thenReturn(current);
        ResourceLoanUpsertRequest request = createRequest();
        request.setLines(null);

        service.update(300L, request, "k");

        verify(txService).update(eq(current), any(ResourceLoan.class), isNull(), eq(false), eq(operator),
                eq("k"), anyString());
        verify(archiveMapper, never()).selectById(any());
    }

    @Test
    void update_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.update(300L, createRequest(), "k");

        verify(loanMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), anyBoolean(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 提交

    @Test
    void submit_rejectsNonDraftStatus() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("仅草稿状态的借用单允许提交，当前状态：BORROWED"));
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    @Test
    void submit_rejectsNonBorrower() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("仅借用人可提交借用单"));
        verify(lineMapper, never()).selectCount(any());
    }

    @Test
    void submit_rejectsEmptyLines() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT);
        current.setBorrowerId(2L);
        when(loanMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectCount(any())).thenReturn(0L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("借用明细不能为空"));
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    @Test
    void submit_succeedsForBorrower() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT);
        current.setBorrowerId(2L);
        when(loanMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectCount(any())).thenReturn(1L);

        service.submit(1L, 300L, "k");

        verify(txService).submit(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void submit_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.submit(1L, 300L, "k");

        verify(loanMapper, never()).selectById(any());
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 借出确认 / 驳回

    @Test
    void confirm_rejectsNonSubmittedStatus() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("仅已提交状态的借用单允许确认，当前状态：DRAFT"));
        verify(lineMapper, never()).selectList(any());
    }

    @Test
    void confirm_rejectsBorrowerSelfConfirm() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_SUBMITTED);
        current.setBorrowerId(2L);
        when(loanMapper.selectById(300L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("借出确认人不得为借用人"));
        verify(txService, never()).confirm(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void confirm_rejectsEmptyLines() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 1L, UsageConstants.LOAN_STATUS_SUBMITTED));
        when(lineMapper.selectList(any())).thenReturn(new ArrayList<>());

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("借用明细不能为空"));
        verify(archiveMapper, never()).selectById(any());
    }

    @Test
    void confirm_rejectsBlockedResourceForConfirm() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 1L, UsageConstants.LOAN_STATUS_SUBMITTED));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", "0", UsageConstants.LOAN_LINE_STATUS_PENDING)));
        when(archiveMapper.selectById(10L)).thenReturn(
                resource(10L, 1L, ResourceArchiveConstants.STATUS_BORROWED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("资源当前状态不可借出：BORROWED"));
        verify(txService, never()).confirm(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void confirm_succeedsAndPassesLinesAndResources() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_SUBMITTED);
        when(loanMapper.selectById(300L)).thenReturn(current);
        ResourceLoanLine line = line(400L, 300L, 1, 10L, "2", "0", UsageConstants.LOAN_LINE_STATUS_PENDING);
        when(lineMapper.selectList(any())).thenReturn(List.of(line));
        ResourceArchive resource = resource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE);
        when(archiveMapper.selectById(10L)).thenReturn(resource);

        service.confirm(1L, 300L, "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceLoanLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceArchive>> resourcesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).confirm(eq(current), linesCaptor.capture(), resourcesCaptor.capture(), eq(operator),
                eq("k"), anyString());
        assertEquals(1, linesCaptor.getValue().size());
        assertEquals(400L, linesCaptor.getValue().get(0).getId());
        assertEquals(1, resourcesCaptor.getValue().size());
        assertEquals(10L, resourcesCaptor.getValue().get(0).getId());
    }

    @Test
    void confirm_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.confirm(1L, 300L, "k");

        verify(loanMapper, never()).selectById(any());
        verify(txService, never()).confirm(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void reject_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class
                , () -> service.reject(1L, 300L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void reject_rejectsBlankReason() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reject(1L, 300L, actionRequest(" "), "k"));
        assertTrue(ex.getMessage().contains("驳回原因不能为空"));
    }

    @Test
    void reject_rejectsNonSubmittedStatus() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reject(1L, 300L, actionRequest("资料不全"), "k"));

        assertTrue(ex.getMessage().contains("仅已提交状态的借用单允许驳回，当前状态：DRAFT"));
        verify(txService, never()).reject(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void reject_succeeds() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_SUBMITTED);
        when(loanMapper.selectById(300L)).thenReturn(current);

        service.reject(1L, 300L, actionRequest(" 资料不全 "), "k");

        verify(txService).reject(eq(current), eq("资料不全"), eq(operator), eq("k"), anyString());
    }

    @Test
    void reject_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.reject(1L, 300L, actionRequest("资料不全"), "k");

        verify(loanMapper, never()).selectById(any());
        verify(txService, never()).reject(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 归还验收

    @Test
    void returnLoan_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.returnLoan(1L, 300L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void returnLoan_rejectsEmptyLines() {
        ResourceLoanReturnRequest request = new ResourceLoanReturnRequest();
        request.setLines(List.of());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.returnLoan(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("归还明细不能为空"));
        verify(loanMapper, never()).selectById(any());
    }

    @Test
    void returnLoan_rejectsDuplicateLine() {
        ResourceLoanReturnRequest request = returnRequest(
                returnLine(400L, "1", null), returnLine(400L, "1", null));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.returnLoan(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("归还明细重复：400"));
        verify(loanMapper, never()).selectById(any());
    }

    @Test
    void returnLoan_rejectsNonPositiveReturnQty() {
        ResourceLoanReturnRequest request = returnRequest(returnLine(400L, "0", null));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.returnLoan(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("归还数量必须大于 0"));
    }

    @Test
    void returnLoan_rejectsNonReturnableStatus() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.returnLoan(1L, 300L, returnRequest(returnLine(400L, "1", null)), "k"));

        assertTrue(ex.getMessage().contains("当前状态不允许归还借用单：DRAFT"));
        verify(lineMapper, never()).selectList(any());
    }

    @Test
    void returnLoan_rejectsBorrowerSelfReturn() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED);
        current.setBorrowerId(2L);
        when(loanMapper.selectById(300L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.returnLoan(1L, 300L, returnRequest(returnLine(400L, "1", null)), "k"));

        assertTrue(ex.getMessage().contains("归还验收人不得为借用人"));
        verify(lineMapper, never()).selectList(any());
    }

    @Test
    void returnLoan_rejectsUnknownLine() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", "0", UsageConstants.LOAN_LINE_STATUS_BORROWED)));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.returnLoan(1L, 300L, returnRequest(returnLine(999L, "1", null)), "k"));

        assertTrue(ex.getMessage().contains("归还明细不属于当前借用单：999"));
        verify(txService, never()).returnLines(any(), any(), any(), anyBoolean(), any(), anyString(), anyString());
    }

    @Test
    void returnLoan_rejectsOverReturn() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", "1", UsageConstants.LOAN_LINE_STATUS_PARTIAL_RETURN)));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.returnLoan(1L, 300L, returnRequest(returnLine(400L, "2", null)), "k"));

        assertTrue(ex.getMessage().contains("归还数量不能超过剩余未归还数量"));
        verify(txService, never()).returnLines(any(), any(), any(), anyBoolean(), any(), anyString(), anyString());
    }

    @Test
    void returnLoan_rejectsAlreadyReturnedLine() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 1L, UsageConstants.LOAN_STATUS_PARTIAL_RETURN));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", "2", UsageConstants.LOAN_LINE_STATUS_RETURNED)));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.returnLoan(1L, 300L, returnRequest(returnLine(400L, "1", null)), "k"));

        assertTrue(ex.getMessage().contains("借用明细已全部归还：400"));
    }

    @Test
    void returnLoan_partialReturnsMarksPartialAndNoRelease() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED);
        when(loanMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", "0", UsageConstants.LOAN_LINE_STATUS_BORROWED)));

        service.returnLoan(1L, 300L, returnRequest(returnLine(400L, "1", " 轻微磨损 ")), "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceLoanLine>> updatesCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Long>> releaseCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).returnLines(eq(current), updatesCaptor.capture(), releaseCaptor.capture(),
                eq(false), eq(operator), eq("k"), anyString());
        List<ResourceLoanLine> updates = updatesCaptor.getValue();
        assertEquals(1, updates.size());
        assertEquals(400L, updates.get(0).getId());
        assertEquals(0, new BigDecimal("1").compareTo(updates.get(0).getReturnedQty()));
        assertEquals(UsageConstants.LOAN_LINE_STATUS_PARTIAL_RETURN, updates.get(0).getLineStatus());
        assertEquals("轻微磨损", updates.get(0).getConditionAfter());
        assertTrue(releaseCaptor.getValue().isEmpty());
    }

    @Test
    void returnLoan_fullReturnMarksReturnedAndReleasesResource() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED);
        when(loanMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "2", "0", UsageConstants.LOAN_LINE_STATUS_BORROWED),
                line(401L, 300L, 2, 11L, "1", "1", UsageConstants.LOAN_LINE_STATUS_RETURNED)));

        service.returnLoan(1L, 300L, returnRequest(returnLine(400L, "2", null)), "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceLoanLine>> updatesCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Long>> releaseCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).returnLines(eq(current), updatesCaptor.capture(), releaseCaptor.capture(),
                eq(true), eq(operator), eq("k"), anyString());
        ResourceLoanLine update = updatesCaptor.getValue().get(0);
        assertEquals(400L, update.getId());
        assertEquals(UsageConstants.LOAN_LINE_STATUS_RETURNED, update.getLineStatus());
        assertEquals(0, new BigDecimal("2").compareTo(update.getReturnedQty()));
        assertNull(update.getConditionAfter());
        assertEquals(List.of(10L), releaseCaptor.getValue());
    }

    @Test
    void returnLoan_rejectsDuplicateLineWithinSameRequest() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.returnLoan(1L, 300L,
                returnRequest(returnLine(400L, "1", null), returnLine(400L, "1", null)), "k"));

        assertTrue(ex.getMessage().contains("归还明细重复：400"));
        verify(lineMapper, never()).selectList(any());
        verify(txService, never()).returnLines(any(), any(), any(), anyBoolean(), any(), anyString(), anyString());
    }

    @Test
    void returnLoan_fullReturnAfterPartialAccumulates() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_PARTIAL_RETURN);
        when(loanMapper.selectById(300L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(400L, 300L, 1, 10L, "3", "1", UsageConstants.LOAN_LINE_STATUS_PARTIAL_RETURN)));

        service.returnLoan(1L, 300L, returnRequest(returnLine(400L, "2", "完好")), "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceLoanLine>> updatesCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Long>> releaseCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).returnLines(eq(current), updatesCaptor.capture(), releaseCaptor.capture(),
                eq(true), eq(operator), eq("k"), anyString());
        ResourceLoanLine update = updatesCaptor.getValue().get(0);
        assertEquals(0, new BigDecimal("3").compareTo(update.getReturnedQty()));
        assertEquals(UsageConstants.LOAN_LINE_STATUS_RETURNED, update.getLineStatus());
        assertEquals("完好", update.getConditionAfter());
        assertEquals(List.of(10L), releaseCaptor.getValue());
    }

    @Test
    void returnLoan_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.returnLoan(1L, 300L, returnRequest(returnLine(400L, "1", null)), "k");

        verify(loanMapper, never()).selectById(any());
        verify(txService, never()).returnLines(any(), any(), any(), anyBoolean(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 逾期标记 / 取消

    @Test
    void overdue_rejectsNonOverdueableStatus() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.overdue(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("当前状态不允许标记逾期：DRAFT"));
        verify(txService, never()).overdue(any(), any(), anyString(), anyString());
    }

    @Test
    void overdue_rejectsBeforeExpectedReturnAt() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED);
        current.setExpectedReturnAt(LocalDateTime.now().plusDays(1));
        when(loanMapper.selectById(300L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.overdue(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("未到预计归还时间不允许标记逾期"));
        verify(txService, never()).overdue(any(), any(), anyString(), anyString());
    }

    @Test
    void overdue_succeedsAfterExpectedReturnAt() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED);
        current.setExpectedReturnAt(LocalDateTime.now().minusDays(1));
        when(loanMapper.selectById(300L)).thenReturn(current);

        service.overdue(1L, 300L, "k");

        verify(txService).overdue(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void overdue_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.overdue(1L, 300L, "k");

        verify(loanMapper, never()).selectById(any());
        verify(txService, never()).overdue(any(), any(), anyString(), anyString());
    }

    @Test
    void cancel_rejectsNonCancellableStatus() {
        when(loanMapper.selectById(300L)).thenReturn(loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 300L, actionRequest("不需要了"), "k"));

        assertTrue(ex.getMessage().contains("当前状态不允许取消借用单：BORROWED"));
        verify(txService, never()).cancel(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void cancel_succeedsWithNullRequest() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT);
        when(loanMapper.selectById(300L)).thenReturn(current);

        service.cancel(1L, 300L, null, "k");

        verify(txService).cancel(eq(current), isNull(), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_succeedsWithReason() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_SUBMITTED);
        when(loanMapper.selectById(300L)).thenReturn(current);

        service.cancel(1L, 300L, actionRequest(" 需求取消 "), "k");

        verify(txService).cancel(eq(current), eq("需求取消"), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.cancel(1L, 300L, null, "k");

        verify(loanMapper, never()).selectById(any());
        verify(txService, never()).cancel(any(), any(), any(), anyString(), anyString());
    }
}
