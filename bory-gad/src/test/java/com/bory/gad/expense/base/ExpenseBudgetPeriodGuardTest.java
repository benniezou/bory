package com.bory.gad.expense.base;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.base.constants.ExpenseBaseConstants;
import com.bory.gad.expense.base.domain.ExpenseBudgetPeriod;
import com.bory.gad.expense.base.dto.ExpenseBudgetPeriodQuery;
import com.bory.gad.expense.base.dto.ExpenseBudgetPeriodStatusRequest;
import com.bory.gad.expense.base.dto.ExpenseBudgetPeriodUpsertRequest;
import com.bory.gad.expense.base.mapper.ExpenseBudgetPeriodMapper;
import com.bory.gad.expense.base.service.impl.ExpenseBudgetPeriodServiceImpl;
import com.bory.gad.expense.base.service.impl.ExpenseBudgetPeriodTxService;
import com.bory.gad.expense.base.vo.ExpenseBudgetPeriodVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 行政费用预算期间守卫：period_code 公司内唯一不可变、period_type 枚举、起止日期校验、
 * 同公司日期重叠校验、OPEN→CLOSED 且关闭后不可编辑/不可物理删除、CAS 与幂等。
 */
class ExpenseBudgetPeriodGuardTest extends ExpenseGuardTestBase {

    private ExpenseBudgetPeriodMapper periodMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ExpenseBudgetPeriodServiceImpl service;

    @BeforeEach
    void setUp() {
        periodMapper = mock(ExpenseBudgetPeriodMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ExpenseBudgetPeriodTxService realTx = new ExpenseBudgetPeriodTxService(periodMapper, auditTrail,
                idempotencyGuard);
        service = new ExpenseBudgetPeriodServiceImpl(realTx, periodMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(periodMapper.insert(any(ExpenseBudgetPeriod.class))).thenAnswer(invocation -> {
            ExpenseBudgetPeriod entity = invocation.getArgument(0);
            entity.setId(3001L);
            return 1;
        });
        when(periodMapper.update(isNull(), any())).thenReturn(1);
        when(periodMapper.selectCount(any())).thenReturn(0L);
    }

    private static ExpenseBudgetPeriodUpsertRequest request() {
        ExpenseBudgetPeriodUpsertRequest request = new ExpenseBudgetPeriodUpsertRequest();
        request.setCompanyId(1L);
        request.setPeriodCode(" 2026Q1 ");
        request.setPeriodName(" 2026年一季度 ");
        request.setPeriodType("quarter");
        request.setStartDate(LocalDate.of(2026, 1, 1));
        request.setEndDate(LocalDate.of(2026, 3, 31));
        return request;
    }

    private static ExpenseBudgetPeriod period(long id, long companyId, String status) {
        ExpenseBudgetPeriod period = new ExpenseBudgetPeriod();
        period.setId(id);
        period.setCompanyId(companyId);
        period.setPeriodCode("2026Q1");
        period.setPeriodName("2026年一季度");
        period.setPeriodType("QUARTER");
        period.setStartDate(LocalDate.of(2026, 1, 1));
        period.setEndDate(LocalDate.of(2026, 3, 31));
        period.setPeriodStatus(status);
        period.setCreatedBy(7L);
        return period;
    }

    private static ExpenseBudgetPeriodStatusRequest statusRequest(String status) {
        ExpenseBudgetPeriodStatusRequest request = new ExpenseBudgetPeriodStatusRequest();
        request.setStatus(status);
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_normalizesFieldsDefaultsOpenAndRecordsAudit() {
        String id = service.create(request(), "k");
        assertEquals("3001", id);
        ArgumentCaptor<ExpenseBudgetPeriod> captor = ArgumentCaptor.forClass(ExpenseBudgetPeriod.class);
        verify(periodMapper).insert(captor.capture());
        ExpenseBudgetPeriod saved = captor.getValue();
        assertEquals("2026Q1", saved.getPeriodCode());
        assertEquals("2026年一季度", saved.getPeriodName());
        assertEquals("QUARTER", saved.getPeriodType());
        assertEquals(LocalDate.of(2026, 1, 1), saved.getStartDate());
        assertEquals(LocalDate.of(2026, 3, 31), saved.getEndDate());
        assertEquals("OPEN", saved.getPeriodStatus());
        assertEquals(2L, saved.getCreatedBy());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBaseConstants.BIZ_BUDGET_PERIOD), eq(3001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("OPEN"), eq("CREATE"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(ExpenseBaseConstants.BIZ_BUDGET_PERIOD), eq("k"),
                anyString(), eq(3001L), eq(1L), eq(2L));
    }

    @Test
    void create_rejectsExplicitClosedStatus() {
        ExpenseBudgetPeriodUpsertRequest request = request();
        request.setStatus("CLOSED");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("新建预算期间仅支持 OPEN 状态"));
        verify(periodMapper, never()).insert(any(ExpenseBudgetPeriod.class));
    }

    @Test
    void create_rejectsInvalidPeriodType() {
        ExpenseBudgetPeriodUpsertRequest request = request();
        request.setPeriodType("WEEK");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("预算期间类型不正确：WEEK"));
    }

    @Test
    void create_rejectsEndDateBeforeStartDate() {
        ExpenseBudgetPeriodUpsertRequest request = request();
        request.setStartDate(LocalDate.of(2026, 3, 31));
        request.setEndDate(LocalDate.of(2026, 1, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("预算期间结束日期不能早于开始日期"));
    }

    @Test
    void create_rejectsMissingDates() {
        ExpenseBudgetPeriodUpsertRequest request = request();
        request.setStartDate(null);
        assertThrows(ServiceException.class, () -> service.create(request, "k"));
        ExpenseBudgetPeriodUpsertRequest request2 = request();
        request2.setEndDate(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request2, "k"));
        assertTrue(ex.getMessage().contains("预算期间结束日期不能为空"));
    }

    @Test
    void create_rejectsDuplicatePeriodCode() {
        when(periodMapper.selectCount(any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("预算期间编码已存在"));
    }

    @Test
    void create_rejectsOverlappingPeriodDates() {
        when(periodMapper.selectCount(any())).thenReturn(0L, 1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("预算期间日期与已有期间重叠"));
        verify(periodMapper, never()).insert(any(ExpenseBudgetPeriod.class));
    }

    @Test
    void create_translatesDuplicateKeyRace() {
        when(periodMapper.insert(any(ExpenseBudgetPeriod.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("预算期间编码已存在"));
        verify(auditTrail, never()).logStatus(anyLong(), anyString(), anyLong(), anyString(),
                anyString(), anyString(), anyString(), any(), anyString());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(3001L);
        assertEquals("3001", service.create(request(), "k"));
        verify(periodMapper, never()).insert(any(ExpenseBudgetPeriod.class));
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_openPeriod_okAndRecordsAudit() {
        when(periodMapper.selectById(3001L)).thenReturn(period(3001L, 1L, "OPEN"));
        ExpenseBudgetPeriodUpsertRequest request = request();
        request.setPeriodType("month");
        request.setEndDate(LocalDate.of(2026, 1, 31));
        service.update(3001L, request, "k");
        verify(periodMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBaseConstants.BIZ_BUDGET_PERIOD), eq(3001L),
                eq(StatusLog.DIM_BUSINESS), eq("OPEN"), eq("OPEN"), eq("UPDATE"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(ExpenseBaseConstants.BIZ_BUDGET_PERIOD), eq("k"),
                anyString(), eq(3001L), eq(1L), eq(2L));
    }

    @Test
    void update_rejectsClosedPeriod() {
        when(periodMapper.selectById(3001L)).thenReturn(period(3001L, 1L, "CLOSED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(3001L, request(), "k"));
        assertTrue(ex.getMessage().contains("预算期间已关闭(CLOSED)，不允许修改"));
        verify(periodMapper, never()).update(isNull(), any());
    }

    @Test
    void update_rejectsPeriodCodeChange() {
        when(periodMapper.selectById(3001L)).thenReturn(period(3001L, 1L, "OPEN"));
        ExpenseBudgetPeriodUpsertRequest request = request();
        request.setPeriodCode("2026Q2");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(3001L, request, "k"));
        assertTrue(ex.getMessage().contains("预算期间编码不允许修改"));
    }

    @Test
    void update_rejectsStatusChangeViaEdit() {
        when(periodMapper.selectById(3001L)).thenReturn(period(3001L, 1L, "OPEN"));
        ExpenseBudgetPeriodUpsertRequest request = request();
        request.setStatus("CLOSED");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(3001L, request, "k"));
        assertTrue(ex.getMessage().contains("预算期间状态请通过状态变更接口维护"));
    }

    @Test
    void update_rejectsOverlappingDates() {
        when(periodMapper.selectById(3001L)).thenReturn(period(3001L, 1L, "OPEN"));
        when(periodMapper.selectCount(any())).thenReturn(0L, 1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(3001L, request(), "k"));
        assertTrue(ex.getMessage().contains("预算期间日期与已有期间重叠"));
    }

    @Test
    void update_casConflictThrows() {
        when(periodMapper.selectById(3001L)).thenReturn(period(3001L, 1L, "OPEN"));
        when(periodMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(3001L, request(), "k"));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
    }

    // ------------------------------------------------------------ 状态流转

    @Test
    void changeStatus_openToClosed_ok() {
        when(periodMapper.selectById(3001L)).thenReturn(period(3001L, 1L, "OPEN"));
        service.changeStatus(1L, 3001L, statusRequest("closed"), "k");
        verify(periodMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBaseConstants.BIZ_BUDGET_PERIOD), eq(3001L),
                eq(StatusLog.DIM_BUSINESS), eq("OPEN"), eq("CLOSED"), eq("STATUS_CHANGE"),
                eq(operator), anyString());
    }

    @Test
    void changeStatus_rejectsSameStatus() {
        when(periodMapper.selectById(3001L)).thenReturn(period(3001L, 1L, "CLOSED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 3001L, statusRequest("CLOSED"), "k"));
        assertTrue(ex.getMessage().contains("无需重复操作"));
    }

    @Test
    void changeStatus_rejectsReopenClosedPeriod() {
        when(periodMapper.selectById(3001L)).thenReturn(period(3001L, 1L, "CLOSED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 3001L, statusRequest("OPEN"), "k"));
        assertTrue(ex.getMessage().contains("预算期间状态不允许从 CLOSED 变更为 OPEN"));
    }

    @Test
    void changeStatus_rejectsInvalidTargetStatus() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 3001L, statusRequest("ARCHIVED"), "k"));
        assertTrue(ex.getMessage().contains("预算期间状态不正确：ARCHIVED"));
    }

    @Test
    void changeStatus_rejectsCompanyMismatch() {
        ExpenseBudgetPeriodStatusRequest request = statusRequest("CLOSED");
        request.setCompanyId(2L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 3001L, request, "k"));
        assertTrue(ex.getMessage().contains("请求体公司ID与路径公司ID不一致"));
    }

    @Test
    void changeStatus_casConflictThrows() {
        when(periodMapper.selectById(3001L)).thenReturn(period(3001L, 1L, "OPEN"));
        when(periodMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 3001L, statusRequest("CLOSED"), "k"));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
    }

    @Test
    void changeStatus_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(3001L);
        service.changeStatus(1L, 3001L, statusRequest("CLOSED"), "k");
        verify(periodMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_rejectsCrossCompanyAccess() {
        when(periodMapper.selectById(3001L)).thenReturn(period(3001L, 2L, "OPEN"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 3001L));
        assertTrue(ex.getMessage().contains("预算期间不存在或无权访问"));
    }

    @Test
    void page_mapsRecordsToVO() {
        Page<ExpenseBudgetPeriod> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(period(3001L, 1L, "OPEN")));
        when(periodMapper.selectPage(any(), any())).thenReturn(page);
        ExpenseBudgetPeriodQuery query = new ExpenseBudgetPeriodQuery();
        query.setCompanyId(1L);
        query.setPeriodType("quarter");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        ExpenseBudgetPeriodVO vo = result.getRecords().get(0);
        assertEquals("3001", vo.getId());
        assertEquals("2026Q1", vo.getPeriodCode());
        assertEquals("OPEN", vo.getPeriodStatus());
        assertEquals("2026-01-01", vo.getStartDate());
    }
}
