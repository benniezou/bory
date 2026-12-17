package com.bory.gad.vehicle.cost;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.cost.constants.VehicleExpenseConstants;
import com.bory.gad.vehicle.cost.domain.VehicleExpense;
import com.bory.gad.vehicle.cost.domain.VehicleExpenseSyncLog;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseActionRequest;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseQuery;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseUpsertRequest;
import com.bory.gad.vehicle.cost.service.impl.VehicleExpenseServiceImpl;
import com.bory.gad.vehicle.cost.service.impl.VehicleExpenseTxService;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.history.service.IVehicleHistoryService;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;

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
 * 车辆费用登记：DRAFT/PENDING 默认值、类型/日期/金额校验、确认时生成 GAD-10 交接记录与 sync_key 唯一、
 * 取消（草稿直接取消、已确认冲回交接记录、已归集禁止取消）、幂等重放与公司隔离。
 */
class VehicleExpenseGuardTest extends VehicleCostGuardTestBase {

    private VehicleExpenseTxService txService;

    private VehicleMapper vehicleMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private IVehicleHistoryService historyService;

    private VehicleExpenseServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleExpenseTxService.class);
        vehicleMapper = mock(VehicleMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        historyService = mock(IVehicleHistoryService.class);
        service = new VehicleExpenseServiceImpl(txService, vehicleMapper, idempotencyGuard,
                companyScopeResolver, numberGenerator, historyService);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(anyString(), any())).thenReturn("GAD-VEX-000001");
        when(vehicleMapper.selectById(5L)).thenReturn(vehicle(5L, 1L, "IDLE", "0"));
    }

    private Vehicle vehicle(long id, long companyId, String status, String delFlag) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(id);
        vehicle.setCompanyId(companyId);
        vehicle.setVehicleStatus(status);
        vehicle.setDelFlag(delFlag);
        return vehicle;
    }

    private VehicleExpenseUpsertRequest request() {
        VehicleExpenseUpsertRequest request = new VehicleExpenseUpsertRequest();
        request.setCompanyId(1L);
        request.setSiteId(3L);
        request.setVehicleId(5L);
        request.setExpenseType("fuel");
        request.setExpenseDate(LocalDate.of(2026, 2, 1));
        request.setExpenseDescription("加注95号汽油");
        request.setSourceType("ENERGY");
        request.setAmount(new BigDecimal("420.50"));
        request.setTaxAmount(new BigDecimal("48.37"));
        request.setCurrencyCode("CNY");
        return request;
    }

    private VehicleExpense expense(long id, String status, String collectStatus) {
        VehicleExpense expense = new VehicleExpense();
        expense.setId(id);
        expense.setCompanyId(1L);
        expense.setSiteId(3L);
        expense.setExpenseNo("GAD-VEX-000001");
        expense.setVehicleId(5L);
        expense.setExpenseType("FUEL");
        expense.setExpenseDate(LocalDate.of(2026, 2, 1));
        expense.setExpenseDescription("加注95号汽油");
        expense.setAmount(new BigDecimal("420.50"));
        expense.setCurrencyCode("CNY");
        expense.setStatus(status);
        expense.setGad10CollectStatus(collectStatus);
        return expense;
    }

    @Test
    void create_defaultsDraftPendingAndRecordsHistory() {
        when(txService.create(any(VehicleExpense.class), eq(operator), eq("k"), anyString())).thenReturn(600L);

        String result = service.create(request(), "k");

        assertEquals("600", result);
        ArgumentCaptor<VehicleExpense> captor = ArgumentCaptor.forClass(VehicleExpense.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleExpense saved = captor.getValue();
        assertEquals(VehicleExpenseConstants.STATUS_DRAFT, saved.getStatus());
        assertEquals(VehicleExpenseConstants.COLLECT_PENDING, saved.getGad10CollectStatus());
        assertNull(saved.getGad10ExpenseId());
        assertEquals("FUEL", saved.getExpenseType());
        assertEquals("GAD-VEX-000001", saved.getExpenseNo());
        assertEquals(2L, saved.getCreatedBy());
        verify(historyService).record(eq(1L), eq(VehicleExpenseConstants.HISTORY_BUSINESS_TYPE), eq(600L),
                eq("CREATE"), eq(null), anyString(), eq(null), eq(2L));
    }

    @Test
    void create_validatesFieldsAndVehicleStatus() {
        VehicleExpenseUpsertRequest badType = request();
        badType.setExpenseType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badType, "k"))
                .getMessage().contains("费用类型不正确"));

        VehicleExpenseUpsertRequest noDate = request();
        noDate.setExpenseDate(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noDate, "k"))
                .getMessage().contains("费用发生日期不能为空"));

        VehicleExpenseUpsertRequest zeroAmount = request();
        zeroAmount.setAmount(BigDecimal.ZERO);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(zeroAmount, "k"))
                .getMessage().contains("费用金额必须大于 0"));

        VehicleExpenseUpsertRequest negativeTax = request();
        negativeTax.setTaxAmount(new BigDecimal("-0.01"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(negativeTax, "k"))
                .getMessage().contains("税额不能为负数"));

        VehicleExpenseUpsertRequest badSource = request();
        badSource.setSourceType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badSource, "k"))
                .getMessage().contains("来源类型不正确，仅支持 ENERGY/MAINTENANCE/INSURANCE/INSPECTION/MANUAL/OTHER"));

        VehicleExpenseUpsertRequest noCurrency = request();
        noCurrency.setCurrencyCode(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(noCurrency, "k"))
                .getMessage().contains("币种不能为空"));

        when(vehicleMapper.selectById(8L)).thenReturn(vehicle(8L, 1L, "SCRAPPED", "0"));
        VehicleExpenseUpsertRequest scrapped = request();
        scrapped.setVehicleId(8L);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(scrapped, "k"))
                .getMessage().contains("车辆已报废，不能登记车辆费用"));

        when(vehicleMapper.selectById(9L)).thenReturn(vehicle(9L, 1L, "IDLE", "2"));
        VehicleExpenseUpsertRequest deleted = request();
        deleted.setVehicleId(9L);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(deleted, "k"))
                .getMessage().contains("车辆不存在或已删除"));

        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void update_blockedWhenNotDraft() {
        VehicleExpenseUpsertRequest request = request();
        request.setId(10L);
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(expense(10L, VehicleExpenseConstants.STATUS_CONFIRMED,
                        VehicleExpenseConstants.COLLECT_PENDING));

        assertTrue(assertThrows(ServiceException.class, () -> service.update(request, "k"))
                .getMessage().contains("仅草稿状态的车辆费用可修改"));
        verify(txService, never()).updateDraft(any(), any(), any(), any(), any(), any());

        VehicleExpenseUpsertRequest noId = request();
        assertTrue(assertThrows(ServiceException.class, () -> service.update(noId, "k"))
                .getMessage().contains("缺少车辆费用ID"));
    }

    @Test
    void confirm_createsPendingSyncLogAndHistory() {
        VehicleExpense draft = expense(10L, VehicleExpenseConstants.STATUS_DRAFT,
                VehicleExpenseConstants.COLLECT_PENDING);
        when(txService.selectInCompany(1L, 10L)).thenReturn(draft);
        when(txService.countSyncLogBySyncKey(1L, "VEHICLE_EXPENSE:GAD-VEX-000001")).thenReturn(0L);

        service.confirm(1L, 10L, "k");

        ArgumentCaptor<VehicleExpense> patchCaptor = ArgumentCaptor.forClass(VehicleExpense.class);
        ArgumentCaptor<VehicleExpenseSyncLog> logCaptor = ArgumentCaptor.forClass(VehicleExpenseSyncLog.class);
        verify(txService).confirm(eq(1L), eq(draft), patchCaptor.capture(), logCaptor.capture(), eq(operator),
                eq("k"), anyString());
        VehicleExpense patch = patchCaptor.getValue();
        assertEquals(VehicleExpenseConstants.STATUS_CONFIRMED, patch.getStatus());
        assertEquals(2L, patch.getConfirmedBy());
        assertEquals(10L, patch.getId());
        VehicleExpenseSyncLog syncLog = logCaptor.getValue();
        assertEquals(VehicleExpenseConstants.SYNC_SOURCE_VEHICLE_EXPENSE, syncLog.getSourceType());
        assertEquals(10L, syncLog.getSourceId());
        assertEquals("VEHICLE_EXPENSE:GAD-VEX-000001", syncLog.getSyncKey());
        assertEquals(VehicleExpenseConstants.SYNC_TARGET_MODULE, syncLog.getTargetModule());
        assertEquals(VehicleExpenseConstants.SYNC_STATUS_PENDING, syncLog.getSyncStatus());
        assertEquals(0, syncLog.getAttemptCount());
        assertTrue(syncLog.getPayloadSnapshot().contains("\"expenseNo\":\"GAD-VEX-000001\""));
        verify(historyService).record(eq(1L), eq(VehicleExpenseConstants.HISTORY_BUSINESS_TYPE), eq(10L),
                eq("STATUS_CHANGE"), anyString(), anyString(), eq(null), eq(2L));
    }

    @Test
    void confirm_blocksNonDraftAndExistingSyncKey() {
        when(txService.selectInCompany(1L, 10L))
                .thenReturn(expense(10L, VehicleExpenseConstants.STATUS_CANCELLED,
                        VehicleExpenseConstants.COLLECT_REVERSED));
        assertTrue(assertThrows(ServiceException.class, () -> service.confirm(1L, 10L, "k"))
                .getMessage().contains("仅草稿状态的车辆费用可确认"));

        VehicleExpense draft = expense(11L, VehicleExpenseConstants.STATUS_DRAFT,
                VehicleExpenseConstants.COLLECT_PENDING);
        when(txService.selectInCompany(1L, 11L)).thenReturn(draft);
        when(txService.countSyncLogBySyncKey(1L, "VEHICLE_EXPENSE:GAD-VEX-000001")).thenReturn(1L);
        assertTrue(assertThrows(ServiceException.class, () -> service.confirm(1L, 11L, "k"))
                .getMessage().contains("费用归集交接记录已存在"));
        verify(txService, never()).confirm(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void cancel_draftCancelsDirectlyWithoutSyncLog() {
        VehicleExpense draft = expense(10L, VehicleExpenseConstants.STATUS_DRAFT,
                VehicleExpenseConstants.COLLECT_PENDING);
        when(txService.selectInCompany(1L, 10L)).thenReturn(draft);

        service.cancel(1L, 10L, null, "k");

        ArgumentCaptor<VehicleExpense> patchCaptor = ArgumentCaptor.forClass(VehicleExpense.class);
        verify(txService).cancel(eq(1L), eq(draft), patchCaptor.capture(), eq(null), eq(operator), eq("k"),
                anyString(), eq(null));
        assertEquals(VehicleExpenseConstants.STATUS_CANCELLED, patchCaptor.getValue().getStatus());
        assertNull(patchCaptor.getValue().getGad10CollectStatus());
    }

    @Test
    void cancel_confirmedReversesSyncLogButBlocksSynced() {
        VehicleExpense confirmed = expense(10L, VehicleExpenseConstants.STATUS_CONFIRMED,
                VehicleExpenseConstants.COLLECT_FAILED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(confirmed);
        VehicleExpenseSyncLog log = new VehicleExpenseSyncLog();
        log.setId(77L);
        when(txService.selectSyncLogBySource(1L, 10L)).thenReturn(log);
        VehicleExpenseActionRequest request = new VehicleExpenseActionRequest();
        request.setReason("金额录错");

        service.cancel(1L, 10L, request, "k");

        ArgumentCaptor<VehicleExpense> patchCaptor = ArgumentCaptor.forClass(VehicleExpense.class);
        verify(txService).cancel(eq(1L), eq(confirmed), patchCaptor.capture(), eq(log), eq(operator), eq("k"),
                anyString(), eq("金额录错"));
        assertEquals(VehicleExpenseConstants.STATUS_CANCELLED, patchCaptor.getValue().getStatus());
        assertEquals(VehicleExpenseConstants.COLLECT_REVERSED, patchCaptor.getValue().getGad10CollectStatus());

        when(txService.selectInCompany(1L, 11L))
                .thenReturn(expense(11L, VehicleExpenseConstants.STATUS_CONFIRMED,
                        VehicleExpenseConstants.COLLECT_SYNCED));
        assertTrue(assertThrows(ServiceException.class, () -> service.cancel(1L, 11L, null, "k"))
                .getMessage().contains("已归集至GAD-10的费用不可取消"));

        when(txService.selectInCompany(1L, 12L))
                .thenReturn(expense(12L, VehicleExpenseConstants.STATUS_CANCELLED,
                        VehicleExpenseConstants.COLLECT_REVERSED));
        assertTrue(assertThrows(ServiceException.class, () -> service.cancel(1L, 12L, null, "k"))
                .getMessage().contains("当前状态不可取消：CANCELLED"));
    }

    @Test
    void replayAndCompanyIsolation() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(88L);
        assertEquals("88", service.create(request(), "k"));
        service.confirm(1L, 10L, "k");
        service.cancel(1L, 10L, null, "k");
        verify(txService, never()).create(any(), any(), any(), any());
        verify(txService, never()).selectInCompany(any(), any());
        verify(txService, never()).confirm(any(), any(), any(), any(), any(), any(), any());
        verify(txService, never()).cancel(any(), any(), any(), any(), any(), any(), any(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.selectInCompany(2L, 10L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(2L, 10L))
                .getMessage().contains("车辆费用不存在或无权访问"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(null))
                .getMessage().contains("查询条件不能为空"));
        assertTrue(assertThrows(ServiceException.class, () -> service.page(new VehicleExpenseQuery()))
                .getMessage().contains("缺少公司ID"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(null, "k"))
                .getMessage().contains("请求体不能为空"));
    }
}
